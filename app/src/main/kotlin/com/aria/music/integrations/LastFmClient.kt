package com.aria.music.integrations

import com.aria.music.youtube.AppProxy
import com.aria.music.youtube.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.FormBody
import okhttp3.Request
import java.security.MessageDigest

data class LastFmConfig(
    val apiKey: String = "",
    val apiSecret: String = "",
    val sessionKey: String = "",
    val username: String = "",
) {
    val canScrobble: Boolean get() = apiKey.isNotBlank() && apiSecret.isNotBlank() && sessionKey.isNotBlank()
}

data class LastFmTrackRow(
    val title: String,
    val artist: String,
    val subtitle: String,
)

/**
 * Last.fm Web Services 2.0 scrobbling & stats client (ArchiveTune #34).
 * Uses authentic MD5 `api_sig` signing over user-supplied API key, secret & session.
 */
object LastFmClient {
    private const val ENDPOINT = "https://ws.audioscrobbler.com/2.0/"
    private val json = Json { ignoreUnknownKeys = true }
    private val http = AppProxy.sharedClient

    fun signParams(params: Map<String, String>, secret: String): String {
        val raw = params.toSortedMap().entries.joinToString("") { (k, v) -> "$k$v" } + secret
        val digest = MessageDigest.getInstance("MD5").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    suspend fun getMobileSession(
        apiKey: String,
        apiSecret: String,
        username: String,
        password: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val params = mapOf(
                "method" to "auth.getMobileSession",
                "username" to username.trim(),
                "password" to password,
                "api_key" to apiKey.trim(),
            )
            val sig = signParams(params, apiSecret.trim())
            val form = FormBody.Builder().apply {
                params.forEach { (k, v) -> add(k, v) }
                add("api_sig", sig)
                add("format", "json")
            }.build()
            val req = Request.Builder().url(ENDPOINT).post(form).build()
            val body = http.newCall(req).await().use { r -> r.body.string() }
            val obj = json.parseToJsonElement(body).jsonObject
            obj["error"]?.let { error(obj["message"]?.jsonPrimitive?.content ?: "Last.fm auth error") }
            obj["session"]?.jsonObject?.get("key")?.jsonPrimitive?.content
                ?: error("Missing session key in Last.fm response")
        }
    }

    suspend fun updateNowPlaying(cfg: LastFmConfig, title: String, artist: String, durationSec: Int): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(cfg.canScrobble) { "Last.fm credentials incomplete" }
                val params = buildMap {
                    put("method", "track.updateNowPlaying")
                    put("artist", artist)
                    put("track", title)
                    if (durationSec > 0) put("duration", durationSec.toString())
                    put("api_key", cfg.apiKey.trim())
                    put("sk", cfg.sessionKey.trim())
                }
                postSigned(params, cfg.apiSecret.trim())
            }
        }

    suspend fun scrobble(
        cfg: LastFmConfig,
        title: String,
        artist: String,
        timestampSec: Long = System.currentTimeMillis() / 1000L,
        album: String? = null,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(cfg.canScrobble) { "Last.fm credentials incomplete" }
            val params = buildMap {
                put("method", "track.scrobble")
                put("artist", artist)
                put("track", title)
                put("timestamp", timestampSec.toString())
                if (!album.isNullOrBlank()) put("album", album)
                put("api_key", cfg.apiKey.trim())
                put("sk", cfg.sessionKey.trim())
            }
            postSigned(params, cfg.apiSecret.trim())
        }
    }

    suspend fun getRecentTracks(cfg: LastFmConfig, limit: Int = 15): Result<List<LastFmTrackRow>> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(cfg.apiKey.isNotBlank() && cfg.username.isNotBlank()) { "Set Last.fm API key & username" }
                val url = "$ENDPOINT?method=user.getrecenttracks&user=${cfg.username.trim()}&api_key=${cfg.apiKey.trim()}&limit=$limit&format=json"
                val body = http.newCall(Request.Builder().url(url).build()).await().use { r ->
                    if (!r.isSuccessful) error("HTTP ${r.code}")
                    r.body.string()
                }
                val tracks = json.parseToJsonElement(body).jsonObject["recenttracks"]
                    ?.jsonObject?.get("track") as? JsonArray ?: return@runCatching emptyList()
                tracks.mapNotNull { el ->
                    val o = el.jsonObject
                    val t = o["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val a = o["artist"]?.jsonObject?.get("#text")?.jsonPrimitive?.content.orEmpty()
                    val now = o["@attr"]?.jsonObject?.get("nowplaying")?.jsonPrimitive?.content == "true"
                    LastFmTrackRow(t, a, if (now) "Scrobbling now" else o["date"]?.jsonObject?.get("#text")?.jsonPrimitive?.content.orEmpty())
                }
            }
        }

    suspend fun getTopTracks(cfg: LastFmConfig, limit: Int = 15): Result<List<LastFmTrackRow>> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(cfg.apiKey.isNotBlank() && cfg.username.isNotBlank()) { "Set Last.fm API key & username" }
                val url = "$ENDPOINT?method=user.gettoptracks&user=${cfg.username.trim()}&api_key=${cfg.apiKey.trim()}&period=1month&limit=$limit&format=json"
                val body = http.newCall(Request.Builder().url(url).build()).await().use { r ->
                    if (!r.isSuccessful) error("HTTP ${r.code}")
                    r.body.string()
                }
                val tracks = json.parseToJsonElement(body).jsonObject["toptracks"]
                    ?.jsonObject?.get("track")?.jsonArray ?: return@runCatching emptyList()
                tracks.mapNotNull { el ->
                    val o = el.jsonObject
                    val t = o["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val a = o["artist"]?.jsonObject?.get("name")?.jsonPrimitive?.content.orEmpty()
                    val pc = o["playcount"]?.jsonPrimitive?.content.orEmpty()
                    LastFmTrackRow(t, a, if (pc.isNotBlank()) "$pc plays" else "")
                }
            }
        }

    private suspend fun postSigned(params: Map<String, String>, secret: String) {
        val sig = signParams(params, secret)
        val form = FormBody.Builder().apply {
            params.forEach { (k, v) -> add(k, v) }
            add("api_sig", sig)
            add("format", "json")
        }.build()
        val req = Request.Builder().url(ENDPOINT).post(form).build()
        http.newCall(req).await().use { r ->
            if (!r.isSuccessful) error("Last.fm HTTP ${r.code}")
        }
    }
}
