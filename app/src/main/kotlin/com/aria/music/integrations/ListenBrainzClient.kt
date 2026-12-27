package com.aria.music.integrations

import com.aria.music.youtube.AppProxy
import com.aria.music.youtube.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * ListenBrainz scrobbling client (ArchiveTune #35).
 * Posts authentic `playing_now` and `single` listen payloads using the user's token.
 */
object ListenBrainzClient {
    private const val ENDPOINT = "https://api.listenbrainz.org/1/submit-listens"
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val http = AppProxy.sharedClient

    suspend fun submitNowPlaying(token: String, title: String, artist: String, album: String? = null): Result<Unit> =
        submit(token, listenType = "playing_now", title = title, artist = artist, album = album, listenedAt = null)

    suspend fun submitListen(
        token: String,
        title: String,
        artist: String,
        album: String? = null,
        listenedAtSec: Long = System.currentTimeMillis() / 1000L,
    ): Result<Unit> = submit(token, listenType = "single", title = title, artist = artist, album = album, listenedAt = listenedAtSec)

    private suspend fun submit(
        token: String,
        listenType: String,
        title: String,
        artist: String,
        album: String?,
        listenedAt: Long?,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val tok = token.trim()
            require(tok.isNotEmpty()) { "ListenBrainz user token required" }
            val payload = buildJsonObject {
                put("listen_type", listenType)
                put(
                    "payload",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                if (listenedAt != null) put("listened_at", listenedAt)
                                put(
                                    "track_metadata",
                                    buildJsonObject {
                                        put("artist_name", artist)
                                        put("track_name", title)
                                        if (!album.isNullOrBlank()) put("release_name", album)
                                        put(
                                            "additional_info",
                                            buildJsonObject { put("media_player", "Aria") },
                                        )
                                    },
                                )
                            },
                        )
                    },
                )
            }.toString()
            val req = Request.Builder()
                .url(ENDPOINT)
                .header("Authorization", "Token $tok")
                .header("User-Agent", "Aria/1.0 (https://github.com/4nx3b/aria)")
                .post(payload.toRequestBody(jsonType))
                .build()
            http.newCall(req).await().use { r ->
                if (!r.isSuccessful) error("ListenBrainz HTTP ${r.code}")
            }
        }
    }
}
