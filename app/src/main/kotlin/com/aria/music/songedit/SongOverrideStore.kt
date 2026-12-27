package com.aria.music.songedit

import android.content.Context
import com.aria.music.models.MediaMetadata
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class SongMetadataOverride(
    val songId: String,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val coverUrl: String? = null,
    val customLyrics: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

/**
 * Non-destructive per-song metadata, cover, and custom lyrics override store
 * inspired by Sora (`songedit`). Stored as JSON in `filesDir/aria_song_overrides.json`
 * so both YouTube and local tracks stay customizable with zero risky DB migrations.
 */
object SongOverrideStore {
    private const val FILE_NAME = "aria_song_overrides.json"
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
    private val mapSer = MapSerializer(String.serializer(), SongMetadataOverride.serializer())
    private val cache = ConcurrentHashMap<String, SongMetadataOverride>()
    @Volatile private var loaded = false

    private fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val f = file(context)
            if (f.exists()) {
                runCatching {
                    val decoded = json.decodeFromString(mapSer, f.readText())
                    cache.putAll(decoded)
                }
            }
            loaded = true
        }
    }

    fun get(context: Context, songId: String): SongMetadataOverride? {
        ensureLoaded(context)
        return cache[songId]
    }

    fun save(context: Context, override: SongMetadataOverride) {
        ensureLoaded(context)
        cache[override.songId] = override
        persist(context)
    }

    fun clear(context: Context, songId: String) {
        ensureLoaded(context)
        cache.remove(songId)
        persist(context)
    }

    fun applyTo(context: Context, meta: MediaMetadata): MediaMetadata {
        val ov = get(context, meta.id) ?: return meta
        return meta.copy(
            title = ov.title?.takeIf { it.isNotBlank() } ?: meta.title,
            artists = ov.artist?.takeIf { it.isNotBlank() }?.let {
                listOf(MediaMetadata.Artist(meta.primaryArtistId, it))
            } ?: meta.artists,
            album = ov.album?.takeIf { it.isNotBlank() }?.let {
                MediaMetadata.Album(meta.album?.id ?: "override_${meta.id}", it)
            } ?: meta.album,
            thumbnailUrl = ov.coverUrl?.takeIf { it.isNotBlank() } ?: meta.thumbnailUrl,
        )
    }

    private fun persist(context: Context) {
        runCatching {
            file(context).writeText(json.encodeToString(mapSer, cache.toMap()))
        }
    }
}
