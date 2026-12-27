package com.aria.music.data.backup

import com.aria.music.models.MediaMetadata
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class ExportedPlaylistJson(
    val name: String,
    val description: String = "",
    val exportedBy: String = "Aria",
    val trackCount: Int,
    val tracks: List<ExportedTrackJson>,
)

@Serializable
private data class ExportedTrackJson(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationSec: Int = 0,
    val url: String? = null,
)

/**
 * Exports any Aria local or remote playlist as `.m3u8`, `.json`, or `.csv` (ArchiveTune #17).
 */
object PlaylistExportManager {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun toM3u8(playlistName: String, tracks: List<MediaMetadata>): String = buildString {
        appendLine("#EXTM3U")
        appendLine("#PLAYLIST:$playlistName")
        tracks.forEach { t ->
            appendLine("#EXTINF:${t.duration.coerceAtLeast(-1)},${t.artistText} - ${t.title}")
            val link = t.localUri?.takeIf { it.isNotBlank() } ?: "https://music.youtube.com/watch?v=${t.id}"
            appendLine(link)
        }
    }

    fun toJson(playlistName: String, description: String, tracks: List<MediaMetadata>): String {
        val payload = ExportedPlaylistJson(
            name = playlistName,
            description = description,
            trackCount = tracks.size,
            tracks = tracks.map { t ->
                ExportedTrackJson(
                    id = t.id,
                    title = t.title,
                    artist = t.artistText,
                    album = t.album?.title,
                    durationSec = t.duration,
                    url = t.localUri?.takeIf { it.isNotBlank() } ?: "https://music.youtube.com/watch?v=${t.id}",
                )
            },
        )
        return json.encodeToString(payload)
    }

    fun toCsv(tracks: List<MediaMetadata>): String = buildString {
        appendLine("id,title,artist,album,duration_sec,url")
        tracks.forEach { t ->
            val url = t.localUri?.takeIf { it.isNotBlank() } ?: "https://music.youtube.com/watch?v=${t.id}"
            appendLine(
                listOf(
                    csvEsc(t.id),
                    csvEsc(t.title),
                    csvEsc(t.artistText),
                    csvEsc(t.album?.title.orEmpty()),
                    t.duration.toString(),
                    csvEsc(url),
                ).joinToString(","),
            )
        }
    }

    private fun csvEsc(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun sanitizeFileName(name: String, ext: String): String {
        val base = name.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifBlank { "aria_playlist" }.take(64)
        return "$base.$ext"
    }
}
