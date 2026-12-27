package com.aria.music.lyrics

import android.util.Base64
import com.aria.music.constants.LyricsProviderId
import com.aria.music.models.LyricLine
import com.aria.music.models.LyricWord
import com.aria.music.models.LyricsData
import com.aria.music.models.MediaMetadata
import com.aria.music.youtube.AppProxy
import com.aria.music.youtube.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

/** Optional user credentials/endpoints for ArchiveTune-ported lyrics providers. */
data class LyricsExtraConfig(
    val paxsenixEndpoint: String = "https://lyrics.paxsenix.org",
    val paxsenixApiKey: String = "",
    val deezerArl: String = "",
    val musixmatchToken: String = "",
)

/**
 * Extended lyrics providers ported cleanly for Aria Wave 2:
 * KuGou, YouLyPlus (LyricsPlus), SimpMusic, Unison/PaxSenix (with XML prefix guard),
 * Deezer (requires user ARL), and experimental Musixmatch (token auto-refresh or user token).
 */
object ExtraLyricsProviders {
    private val json = Json { ignoreUnknownKeys = true }
    private val http = AppProxy.sharedClient
    private val cachedMxmToken = AtomicReference<String?>(null)
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun encode(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun cleanTitle(title: String): String = title
        .replace(Regex("""\s*[\(\[](?:Official|Lyrics|Audio|Video|Music Video|HD|4K|Visualizer).*?[\)\]]""", RegexOption.IGNORE_CASE), "")
        .trim()

    /** XML prefix guard ensuring non-TTML error/HTML pages are rejected safely. */
    fun isValidTtmlXml(raw: String): Boolean {
        val trimmed = raw.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        return trimmed.startsWith("<?xml", ignoreCase = true) ||
            trimmed.startsWith("<tt", ignoreCase = true)
    }

    /** #8 KuGou Lyrics (public search + Base64 LRC download). */
    suspend fun fetchKuGou(meta: MediaMetadata): LyricsData? = withContext(Dispatchers.IO) {
        val keyword = "${cleanTitle(meta.title)} ${meta.artists.firstOrNull()?.name ?: meta.artistText}".trim()
        val durationMs = meta.duration * 1000L
        val searchSongUrl = "https://mobileservice.kugou.com/api/v3/search/song?keyword=${encode(keyword)}&pagesize=5&format=json"
        val songBody = getBody(searchSongUrl) ?: return@withContext null
        val songs = runCatching {
            json.parseToJsonElement(songBody).jsonObject["data"]?.jsonObject?.get("info")?.jsonArray
        }.getOrNull() ?: return@withContext null

        val bestSong = songs.mapNotNull { it as? JsonObject }.minByOrNull { s ->
            val d = (s["duration"]?.jsonPrimitive?.longOrNull ?: 0L) * 1000L
            if (durationMs > 0L) abs(d - durationMs) else 0L
        }
        val hash = bestSong?.get("hash")?.jsonPrimitive?.contentOrNull.orEmpty()
        val lrcSearchUrl = "https://lyrics.kugou.com/search?ver=1&man=yes&client=pc&keyword=${encode(keyword)}&duration=$durationMs&hash=$hash"
        val candBody = getBody(lrcSearchUrl) ?: return@withContext null
        val candidates = runCatching {
            json.parseToJsonElement(candBody).jsonObject["candidates"]?.jsonArray
        }.getOrNull() ?: return@withContext null
        val bestCand = candidates.mapNotNull { it as? JsonObject }.firstOrNull() ?: return@withContext null
        val id = bestCand["id"]?.jsonPrimitive?.contentOrNull ?: return@withContext null
        val accesskey = bestCand["accesskey"]?.jsonPrimitive?.contentOrNull ?: return@withContext null
        val dlUrl = "https://lyrics.kugou.com/download?ver=1&client=pc&id=$id&accesskey=$accesskey&fmt=lrc&charset=utf8"
        val dlBody = getBody(dlUrl) ?: return@withContext null
        val b64 = runCatching {
            json.parseToJsonElement(dlBody).jsonObject["content"]?.jsonPrimitive?.contentOrNull
        }.getOrNull() ?: return@withContext null
        val decoded = runCatching {
            String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
        }.getOrNull() ?: return@withContext null
        val lines = AriaLyricsParsers.parseLrc(decoded)
        if (lines.isEmpty()) return@withContext null
        LyricsData(
            lines = lines,
            synced = lines.any { it.startMs > 0L },
            wordSynced = lines.any { it.isWordSynced },
            provider = LyricsProviderId.KUGOU,
            plainFallback = lines.joinToString("\n") { it.text },
        )
    }

    /** #9 YouLyPlus / LyricsPlus (line & word-synced JSON). */
    suspend fun fetchYouLyPlus(meta: MediaMetadata): LyricsData? = withContext(Dispatchers.IO) {
        val artist = encode(meta.artists.firstOrNull()?.name ?: meta.artistText)
        val title = encode(cleanTitle(meta.title))
        val album = meta.album?.title?.takeIf { it.isNotBlank() }?.let { "&album=${encode(it)}" }.orEmpty()
        val dur = if (meta.duration > 0) "&duration=${meta.duration}" else ""
        val hosts = listOf(
            "https://lyricsplus.prjktla.workers.dev/v2/lyrics/get?title=$title&artist=$artist$album$dur",
            "https://lyrics-plus-backend.vercel.app/v2/lyrics/get?title=$title&artist=$artist$album$dur",
        )
        for (url in hosts) {
            val body = getBody(url) ?: continue
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: continue
            val arr = root["lyrics"] as? JsonArray ?: continue
            val lines = arr.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val text = obj["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val time = obj["time"]?.jsonPrimitive?.longOrNull ?: 0L
                val duration = obj["duration"]?.jsonPrimitive?.longOrNull ?: 0L
                val syllabus = (obj["syllabus"] as? JsonArray)?.mapNotNull { s ->
                    val so = s as? JsonObject ?: return@mapNotNull null
                    val wt = so["text"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val ws = so["time"]?.jsonPrimitive?.longOrNull ?: time
                    val wd = so["duration"]?.jsonPrimitive?.longOrNull ?: 200L
                    LyricWord(wt, ws, ws + wd.coerceAtLeast(60L))
                }.orEmpty()
                if (text.isBlank() && syllabus.isEmpty()) null
                else LyricLine(
                    startMs = time,
                    endMs = if (duration > 0L) time + duration else null,
                    text = text.ifBlank { syllabus.joinToString("") { it.text }.trim() },
                    words = syllabus,
                )
            }
            if (lines.isNotEmpty()) {
                return@withContext LyricsData(
                    lines = lines.sortedBy { it.startMs },
                    synced = true,
                    wordSynced = lines.any { it.isWordSynced },
                    provider = LyricsProviderId.YOULY_PLUS,
                )
            }
        }
        null
    }

    /** #10a SimpMusic public lyrics API (verified from 4nx3b/ArchiveTune). */
    suspend fun fetchSimpMusic(meta: MediaMetadata): LyricsData? = withContext(Dispatchers.IO) {
        if (!Regex("""[A-Za-z0-9_-]{11}""").matches(meta.id)) return@withContext null
        val body = getBody("https://api-lyrics.simpmusic.org/v1/${meta.id}") ?: return@withContext null
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return@withContext null
        if (root["success"]?.jsonPrimitive?.booleanOrNull != true) return@withContext null
        val tracks = (root["data"] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: return@withContext null
        val best = tracks.filter { t ->
            val td = t["duration"]?.jsonPrimitive?.longOrNull ?: 0L
            meta.duration <= 0 || abs(td - meta.duration) <= 10L
        }.minByOrNull { t ->
            abs((t["duration"]?.jsonPrimitive?.longOrNull ?: 0L) - meta.duration)
        } ?: return@withContext null
        val raw = best["richSyncLyrics"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: best["syncedLyrics"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: return@withContext null
        val decoded = AriaLyricsParsers.unescapeXml(raw)
        val lines = AriaLyricsParsers.parseLrc(decoded)
        if (lines.isEmpty()) return@withContext null
        LyricsData(
            lines = lines,
            synced = true,
            wordSynced = lines.any { it.isWordSynced },
            provider = LyricsProviderId.SIMP_MUSIC,
            plainFallback = lines.joinToString("\n") { it.text },
        )
    }

    /** #10b Unison / PaxSenix TTML Provider (with strict XML prefix guard). */
    suspend fun fetchUnisonPaxSenix(meta: MediaMetadata, config: LyricsExtraConfig): LyricsData? = withContext(Dispatchers.IO) {
        val base = config.paxsenixEndpoint.trim().trimEnd('/')
        if (base.isBlank() || !base.startsWith("http")) return@withContext null
        val title = encode(cleanTitle(meta.title))
        val artist = encode(meta.artists.firstOrNull()?.name ?: meta.artistText)
        val dur = if (meta.duration > 0) "&duration=${meta.duration}" else ""
        val url = "$base/lyrics/apple-music?title=$title&artist=$artist$dur"
        val headers = buildMap {
            if (config.paxsenixApiKey.isNotBlank()) put("Authorization", "Bearer ${config.paxsenixApiKey.trim()}")
        }
        val body = getBody(url, headers) ?: return@withContext null
        val candidateTtml = if (isValidTtmlXml(body)) {
            body
        } else {
            runCatching {
                val obj = json.parseToJsonElement(body).jsonObject
                obj["ttml"]?.jsonPrimitive?.contentOrNull
                    ?: obj["lyrics"]?.jsonPrimitive?.contentOrNull
            }.getOrNull()?.takeIf { isValidTtmlXml(it) }
        } ?: return@withContext null
        AriaLyricsParsers.parseTtml(candidateTtml, LyricsProviderId.UNISON_PAXSENIX)
    }

    /** #11 Deezer Lyrics Provider (requires user-configured ARL cookie). */
    suspend fun fetchDeezer(meta: MediaMetadata, config: LyricsExtraConfig): LyricsData? = withContext(Dispatchers.IO) {
        val arl = config.deezerArl.trim()
        if (arl.isEmpty()) return@withContext null
        val artist = cleanTitle(meta.artists.firstOrNull()?.name ?: meta.artistText)
        val title = cleanTitle(meta.title)
        val searchBody = getBody("https://api.deezer.com/search?q=${encode("$artist $title")}&limit=3") ?: return@withContext null
        val trackId = runCatching {
            val data = json.parseToJsonElement(searchBody).jsonObject["data"]?.jsonArray ?: return@withContext null
            data.mapNotNull { it as? JsonObject }.minByOrNull { obj ->
                val d = obj["duration"]?.jsonPrimitive?.intOrNull ?: 0
                if (meta.duration > 0) abs(d - meta.duration) else 0
            }?.get("id")?.jsonPrimitive?.contentOrNull
        }.getOrNull() ?: return@withContext null

        val cookieHeader = mapOf("Cookie" to "arl=$arl")
        val userDataBody = getBody(
            "https://www.deezer.com/ajax/gw-light.php?method=deezer.getUserData&input=3&api_version=1.0&api_token=",
            cookieHeader,
        ) ?: return@withContext null
        val apiToken = runCatching {
            json.parseToJsonElement(userDataBody).jsonObject["results"]?.jsonObject?.get("checkForm")?.jsonPrimitive?.contentOrNull
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@withContext null

        val req = Request.Builder()
            .url("https://www.deezer.com/ajax/gw-light.php?method=song.getLyrics&input=3&api_version=1.0&api_token=$apiToken")
            .header("User-Agent", "Aria/1.0")
            .header("Cookie", "arl=$arl")
            .post("""{"sng_id":"$trackId"}""".toRequestBody(jsonMediaType))
            .build()
        val lyrBody = runCatching {
            http.newCall(req).await().use { r -> if (r.isSuccessful) r.body.string() else null }
        }.getOrNull() ?: return@withContext null
        val results = runCatching { json.parseToJsonElement(lyrBody).jsonObject["results"]?.jsonObject }.getOrNull()
            ?: return@withContext null
        val syncedArr = results["LYRICS_SYNC_JSON"] as? JsonArray
        if (syncedArr != null && syncedArr.isNotEmpty()) {
            val lines = syncedArr.mapNotNull { el ->
                val o = el as? JsonObject ?: return@mapNotNull null
                val ms = o["milliseconds"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: return@mapNotNull null
                val dur = o["duration"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                val text = o["line"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (text.isBlank()) null else LyricLine(ms, dur?.let { ms + it }, text)
            }
            if (lines.isNotEmpty()) {
                return@withContext LyricsData(lines.sortedBy { it.startMs }, synced = true, wordSynced = false, provider = LyricsProviderId.DEEZER)
            }
        }
        val plain = results["LYRICS_TEXT"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@withContext null
        LyricsData(
            lines = plain.lines().map { LyricLine(0L, text = it.trim()) },
            synced = false,
            wordSynced = false,
            provider = LyricsProviderId.DEEZER,
            plainFallback = plain,
        )
    }

    /** #12 Musixmatch Experimental Provider (user token or anonymous token refresh). */
    suspend fun fetchMusixmatch(meta: MediaMetadata, config: LyricsExtraConfig): LyricsData? = withContext(Dispatchers.IO) {
        val token = config.musixmatchToken.trim().takeIf { it.isNotEmpty() }
            ?: cachedMxmToken.get()
            ?: refreshMusixmatchToken()
            ?: return@withContext null
        val artist = encode(meta.artists.firstOrNull()?.name ?: meta.artistText)
        val title = encode(cleanTitle(meta.title))
        val url = "https://apic-desktop.musixmatch.com/ws/1.1/macro.subtitles.get" +
            "?format=json&namespace=lyrics_richsynched&subtitle_format=lrc" +
            "&q_artist=$artist&q_track=$title&usertoken=${encode(token)}&app_id=web-desktop-app-v1.0"
        val body = getBody(url, mapOf("Cookie" to "x-mxm-user-id=")) ?: return@withContext null
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return@withContext null
        val statusCode = root["message"]?.jsonObject?.get("header")?.jsonObject?.get("status_code")?.jsonPrimitive?.intOrNull
        if (statusCode == 401) {
            cachedMxmToken.set(null)
            return@withContext null
        }
        val calls = root["message"]?.jsonObject?.get("body")?.jsonObject?.get("macro_calls")?.jsonObject
            ?: return@withContext null
        val lrc = calls["track.subtitles.get"]?.jsonObject
            ?.get("message")?.jsonObject?.get("body")?.jsonObject
            ?.get("subtitle_list")?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("subtitle")?.jsonObject?.get("subtitle_body")?.jsonPrimitive?.contentOrNull
        if (!lrc.isNullOrBlank()) {
            val lines = AriaLyricsParsers.parseLrc(lrc)
            if (lines.isNotEmpty()) {
                return@withContext LyricsData(lines, synced = true, wordSynced = lines.any { it.isWordSynced }, provider = LyricsProviderId.MUSIXMATCH)
            }
        }
        val plain = calls["track.lyrics.get"]?.jsonObject
            ?.get("message")?.jsonObject?.get("body")?.jsonObject
            ?.get("lyrics")?.jsonObject?.get("lyrics_body")?.jsonPrimitive?.contentOrNull
            ?.substringBefore("*******")
            ?.trim()
            ?.takeIf { it.isNotBlank() } ?: return@withContext null
        LyricsData(
            lines = plain.lines().map { LyricLine(0L, text = it.trim()) },
            synced = false,
            wordSynced = false,
            provider = LyricsProviderId.MUSIXMATCH,
            plainFallback = plain,
        )
    }

    private suspend fun refreshMusixmatchToken(): String? {
        val url = "https://apic-desktop.musixmatch.com/ws/1.1/token.get?app_id=web-desktop-app-v1.0&format=json"
        val body = getBody(url, mapOf("Cookie" to "x-mxm-user-id=")) ?: return null
        val tok = runCatching {
            json.parseToJsonElement(body).jsonObject["message"]?.jsonObject
                ?.get("body")?.jsonObject?.get("user_token")?.jsonPrimitive?.contentOrNull
        }.getOrNull()?.takeIf { it.isNotBlank() && !it.contains("UpgradeOnly", true) }
        if (tok != null) cachedMxmToken.set(tok)
        return tok
    }

    /** Sora Wave 3 #13a: NetEase Cloud Music public search + lyric API. */
    suspend fun fetchNetEase(meta: MediaMetadata): LyricsData? = withContext(Dispatchers.IO) {
        val keyword = "${cleanTitle(meta.title)} ${meta.artists.firstOrNull()?.name ?: meta.artistText}".trim()
        val searchUrl = "https://music.163.com/api/search/get/web?s=${encode(keyword)}&type=1&limit=5"
        val searchBody = getBody(searchUrl, mapOf("Referer" to "https://music.163.com/")) ?: return@withContext null
        val songs = runCatching {
            json.parseToJsonElement(searchBody).jsonObject["result"]?.jsonObject?.get("songs")?.jsonArray
        }.getOrNull() ?: return@withContext null
        val durationMs = meta.duration * 1000L
        val best = songs.mapNotNull { it as? JsonObject }.minByOrNull { s ->
            val d = s["duration"]?.jsonPrimitive?.longOrNull ?: 0L
            if (durationMs > 0L) abs(d - durationMs) else 0L
        } ?: return@withContext null
        val songId = best["id"]?.jsonPrimitive?.contentOrNull ?: return@withContext null
        val lyricUrl = "https://music.163.com/api/song/lyric?os=pc&id=$songId&lv=-1&kv=-1&tv=-1"
        val lyricBody = getBody(lyricUrl, mapOf("Referer" to "https://music.163.com/")) ?: return@withContext null
        val lrc = runCatching {
            json.parseToJsonElement(lyricBody).jsonObject["lrc"]?.jsonObject?.get("lyric")?.jsonPrimitive?.contentOrNull
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@withContext null
        val lines = AriaLyricsParsers.parseLrc(lrc)
        if (lines.isEmpty()) return@withContext null
        LyricsData(
            lines = lines,
            synced = lines.any { it.startMs > 0L },
            wordSynced = lines.any { it.isWordSynced },
            provider = LyricsProviderId.NETEASE,
            plainFallback = lines.joinToString("\n") { it.text },
        )
    }

    /** Sora Wave 3 #13b: LrcRed public lyrics endpoint (graceful fallback if unavailable). */
    suspend fun fetchLrcRed(meta: MediaMetadata): LyricsData? = withContext(Dispatchers.IO) {
        val artist = encode(meta.artists.firstOrNull()?.name ?: meta.artistText)
        val title = encode(cleanTitle(meta.title))
        val url = "https://lrc.red/api/lyrics?title=$title&artist=$artist"
        val body = getBody(url) ?: return@withContext null
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return@withContext null
        val synced = root["syncedLyrics"]?.jsonPrimitive?.contentOrNull
            ?: root["lrc"]?.jsonPrimitive?.contentOrNull
        if (!synced.isNullOrBlank()) {
            val lines = AriaLyricsParsers.parseLrc(synced)
            if (lines.isNotEmpty()) {
                return@withContext LyricsData(
                    lines = lines,
                    synced = true,
                    wordSynced = lines.any { it.isWordSynced },
                    provider = LyricsProviderId.LRCRED,
                    plainFallback = lines.joinToString("\n") { it.text },
                )
            }
        }
        val plain = root["plainLyrics"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@withContext null
        LyricsData(
            lines = plain.lines().map { LyricLine(0L, text = it.trim()) },
            synced = false,
            wordSynced = false,
            provider = LyricsProviderId.LRCRED,
            plainFallback = plain,
        )
    }

    private suspend fun getBody(url: String, extraHeaders: Map<String, String> = emptyMap()): String? = runCatching {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", "Aria/1.0 (https://github.com/4nx3b/aria)")
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        http.newCall(builder.build()).await().use { resp ->
            if (!resp.isSuccessful) return@use null
            resp.body.string()
        }
    }.getOrNull()
}
