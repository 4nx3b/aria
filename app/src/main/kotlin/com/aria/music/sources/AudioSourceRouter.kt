package com.aria.music.sources

import com.aria.music.models.MediaMetadata
import com.aria.music.youtube.AppProxy
import com.aria.music.youtube.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

enum class AudioSourceId(val label: String, val requiresToken: Boolean = false) {
    YOUTUBE_MUSIC("YouTube Music"),
    JIOSAAVN("JioSaavn"),
    DEEZER("Deezer", requiresToken = true),
    SOUNDCLOUD("SoundCloud", requiresToken = true),
    QOBUZ("Qobuz", requiresToken = true),
    TIDAL("Tidal", requiresToken = true),
    SPOTIFY_META("Spotify Metadata", requiresToken = true),
    TELEGRAM_BOT("Telegram Bot", requiresToken = true),
}

enum class HealthStatus { ONLINE, DEPRECATED, FAILED }

data class InstanceHealthResult(
    val url: String,
    val status: HealthStatus,
    val latencyMs: Long,
    val note: String,
)

/**
 * Unified Multi-Source Audio Router & External Clients (ArchiveTune #40–#46):
 * - Priority ordering & per-track source pinning
 * - JioSaavn public catalog search
 * - Deezer anonymous catalog search
 * - SoundCloud client_id/web search
 * - Qobuz / Tidal custom API instance health tester (`online` / `deprecated` / `failed`)
 * - Spotify metadata connector (no Widevine L1 DRM spoofing)
 * - Telegram Bot API link/audio importer (TDLib `.so` runtime remains optional external binary)
 */
object AudioSourceRouter {
    private val json = Json { ignoreUnknownKeys = true }
    private val http = AppProxy.sharedClient
    private val pinnedSourceByTrack = ConcurrentHashMap<String, AudioSourceId>()

    fun pinSource(trackId: String, source: AudioSourceId) {
        pinnedSourceByTrack[trackId] = source
    }

    fun getPinnedSource(trackId: String): AudioSourceId? = pinnedSourceByTrack[trackId]

    fun clearPin(trackId: String) {
        pinnedSourceByTrack.remove(trackId)
    }

    /** #41 JioSaavn public catalog search. */
    suspend fun searchJioSaavn(query: String): List<MediaMetadata> = withContext(Dispatchers.IO) {
        val url = "https://www.jiosaavn.com/api.php?__call=search.getResults&q=${enc(query)}&_format=json&_marker=0&n=15"
        val body = getText(url) ?: return@withContext emptyList()
        runCatching {
            val arr = json.parseToJsonElement(body).jsonObject["results"] as? JsonArray ?: return@withContext emptyList()
            arr.mapNotNull { el ->
                val o = el.jsonObject
                val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val title = o["song"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val artist = o["primary_artists"]?.jsonPrimitive?.contentOrNull ?: "JioSaavn Artist"
                val img = o["image"]?.jsonPrimitive?.contentOrNull?.replace("150x150", "500x500")
                val dur = o["duration"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0
                MediaMetadata(
                    id = "jiosaavn_$id",
                    title = title,
                    artists = listOf(MediaMetadata.Artist(null, artist)),
                    duration = dur,
                    thumbnailUrl = img,
                )
            }
        }.getOrDefault(emptyList())
    }

    /** #42 Deezer public anonymous catalog search (no login needed for search/30s preview). */
    suspend fun searchDeezerCatalog(query: String): List<MediaMetadata> = withContext(Dispatchers.IO) {
        val url = "https://api.deezer.com/search?q=${enc(query)}&limit=15"
        val body = getText(url) ?: return@withContext emptyList()
        runCatching {
            val arr = json.parseToJsonElement(body).jsonObject["data"] as? JsonArray ?: return@withContext emptyList()
            arr.mapNotNull { el ->
                val o = el.jsonObject
                val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val title = o["title"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val artist = o["artist"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull ?: "Deezer Artist"
                val img = o["album"]?.jsonObject?.get("cover_big")?.jsonPrimitive?.contentOrNull
                val dur = o["duration"]?.jsonPrimitive?.intOrNull ?: 0
                val preview = o["preview"]?.jsonPrimitive?.contentOrNull
                MediaMetadata(
                    id = "deezer_$id",
                    title = title,
                    artists = listOf(MediaMetadata.Artist(null, artist)),
                    duration = dur,
                    thumbnailUrl = img,
                    localUri = preview, // Honest 30s public preview when unauthenticated
                )
            }
        }.getOrDefault(emptyList())
    }

    /** #43 SoundCloud public v2 API search (requires user-configured `client_id`). */
    suspend fun searchSoundCloud(query: String, clientId: String): List<MediaMetadata> = withContext(Dispatchers.IO) {
        val cid = clientId.trim()
        if (cid.isEmpty()) return@withContext emptyList()
        val url = "https://api-v2.soundcloud.com/search/tracks?q=${enc(query)}&client_id=${enc(cid)}&limit=15"
        val body = getText(url) ?: return@withContext emptyList()
        runCatching {
            val arr = json.parseToJsonElement(body).jsonObject["collection"] as? JsonArray ?: return@withContext emptyList()
            arr.mapNotNull { el ->
                val o = el.jsonObject
                val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val title = o["title"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val user = o["user"]?.jsonObject?.get("username")?.jsonPrimitive?.contentOrNull ?: "SoundCloud"
                val img = o["artwork_url"]?.jsonPrimitive?.contentOrNull?.replace("-large", "-t500x500")
                val dur = (o["duration"]?.jsonPrimitive?.intOrNull ?: 0) / 1000
                MediaMetadata(
                    id = "sc_$id",
                    title = title,
                    artists = listOf(MediaMetadata.Artist(null, user)),
                    duration = dur,
                    thumbnailUrl = img,
                )
            }
        }.getOrDefault(emptyList())
    }

    /** #44 Qobuz / Tidal custom API instance health tester (`online` / `deprecated` / `failed`). */
    suspend fun testInstanceHealth(rawUrl: String): InstanceHealthResult = withContext(Dispatchers.IO) {
        val target = rawUrl.trim().trimEnd('/')
        if (!target.startsWith("https://") && !target.startsWith("http://")) {
            return@withContext InstanceHealthResult(rawUrl, HealthStatus.FAILED, 0L, "Invalid URL")
        }
        val start = System.currentTimeMillis()
        runCatching {
            val req = Request.Builder().url(target).header("User-Agent", "Aria/1.0").build()
            http.newCall(req).await().use { r ->
                val ms = System.currentTimeMillis() - start
                when {
                    r.code in 200..299 -> InstanceHealthResult(target, HealthStatus.ONLINE, ms, "HTTP ${r.code} OK")
                    r.code in setOf(301, 302, 410, 426) -> InstanceHealthResult(target, HealthStatus.DEPRECATED, ms, "HTTP ${r.code} deprecated/moved")
                    else -> InstanceHealthResult(target, HealthStatus.FAILED, ms, "HTTP ${r.code}")
                }
            }
        }.getOrElse { err ->
            InstanceHealthResult(target, HealthStatus.FAILED, System.currentTimeMillis() - start, err.message ?: "Unreachable")
        }
    }

    /** #45 Spotify Web API metadata search (no Widevine L1 DRM bypass). */
    suspend fun searchSpotifyMetadata(query: String, bearerToken: String): List<MediaMetadata> = withContext(Dispatchers.IO) {
        val tok = bearerToken.trim()
        if (tok.isEmpty()) return@withContext emptyList()
        val url = "https://api.spotify.com/v1/search?q=${enc(query)}&type=track&limit=10"
        val body = getText(url, mapOf("Authorization" to "Bearer $tok")) ?: return@withContext emptyList()
        runCatching {
            val arr = json.parseToJsonElement(body).jsonObject["tracks"]?.jsonObject?.get("items") as? JsonArray
                ?: return@withContext emptyList()
            arr.mapNotNull { el ->
                val o = el.jsonObject
                val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val title = o["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val artists = (o["artists"] as? JsonArray)?.mapNotNull { a ->
                    a.jsonObject["name"]?.jsonPrimitive?.contentOrNull?.let { MediaMetadata.Artist(null, it) }
                }.orEmpty().ifEmpty { listOf(MediaMetadata.Artist(null, "Spotify Artist")) }
                val img = (o["album"]?.jsonObject?.get("images") as? JsonArray)?.firstOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                val dur = (o["duration_ms"]?.jsonPrimitive?.intOrNull ?: 0) / 1000
                MediaMetadata("spotify_$id", title, artists, dur, img)
            }
        }.getOrDefault(emptyList())
    }

    /** #46 Telegram Bot API helper (fetches recent audio file metadata using user bot token; TDLib .so remains external optional). */
    suspend fun fetchTelegramBotAudioUpdates(botToken: String): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val tok = botToken.trim()
            require(tok.isNotEmpty()) { "Telegram Bot token required" }
            val url = "https://api.telegram.org/bot$tok/getUpdates?limit=25"
            val body = getText(url) ?: error("Telegram API unreachable")
            val arr = json.parseToJsonElement(body).jsonObject["result"]?.jsonArray ?: return@runCatching emptyList()
            arr.mapNotNull { upd ->
                val msg = upd.jsonObject["message"]?.jsonObject ?: upd.jsonObject["channel_post"]?.jsonObject
                val audio = msg?.get("audio")?.jsonObject ?: return@mapNotNull null
                val title = audio["title"]?.jsonPrimitive?.contentOrNull ?: audio["file_name"]?.jsonPrimitive?.contentOrNull ?: "Audio"
                val performer = audio["performer"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (performer.isNotBlank()) "$performer — $title" else title
            }
        }
    }

    private suspend fun getText(url: String, headers: Map<String, String> = emptyMap()): String? = runCatching {
        val b = Request.Builder().url(url).header("User-Agent", "Aria/1.0")
        headers.forEach { (k, v) -> b.header(k, v) }
        http.newCall(b.build()).await().use { r -> if (r.isSuccessful) r.body.string() else null }
    }.getOrNull()

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
}
