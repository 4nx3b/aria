package com.aria.music.data.local

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.aria.music.models.MediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Queries device audio files via MediaStore (inspired by Mornye & Sora's Local Library).
 * Caller must check READ_MEDIA_AUDIO (API 33+) or READ_EXTERNAL_STORAGE (API 24-32)
 * before invoking [scanDeviceAudio].
 */
object LocalMusicScanner {
    private val ALBUM_ART_URI = Uri.parse("content://media/external/audio/albumart")
    private const val HEADER_SCAN_BYTES = 65_536
    private val REPLAYGAIN_REGEX = Regex(
        """REPLAYGAIN_TRACK_GAIN[\u0000=:\s]{1,4}([+-]?\d+(?:\.\d+)?)\s*dB""",
        RegexOption.IGNORE_CASE,
    )
    private val R128_REGEX = Regex(
        """R128_TRACK_GAIN=([+-]?\d+)""",
        RegexOption.IGNORE_CASE,
    )

    /** Lightweight bounded 64 KB header scan for ReplayGain / R128 track gain metadata. */
    private fun extractReplayGainDb(context: Context, uri: Uri): Double? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val buf = ByteArray(HEADER_SCAN_BYTES)
                val read = stream.read(buf)
                if (read <= 0) return@use null
                val headerText = String(buf, 0, read, Charsets.ISO_8859_1)
                REPLAYGAIN_REGEX.find(headerText)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.let {
                    return@use it.coerceIn(-18.0, 12.0)
                }
                R128_REGEX.find(headerText)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { q78 ->
                    // R128 is Q7.8 dB relative to -23 LUFS; shift +5 dB toward ReplayGain's -18 LUFS reference
                    return@use ((q78 / 256.0) + 5.0).coerceIn(-18.0, 12.0)
                }
                null
            }
        }.getOrNull()
    }

    suspend fun scanDeviceAudio(context: Context): List<MediaMetadata> = withContext(Dispatchers.IO) {
        val results = ArrayList<MediaMetadata>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 15000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol).orEmpty().ifBlank { "Unknown Track" }
                    val artist = cursor.getString(artistCol).orEmpty().let {
                        if (it == "<unknown>" || it.isBlank()) "Local Artist" else it
                    }
                    val album = cursor.getString(albumCol).orEmpty().takeIf { it != "<unknown>" && it.isNotBlank() }
                    val albumId = cursor.getLong(albumIdCol)
                    val durationSec = (cursor.getLong(durCol) / 1000L).toInt().coerceAtLeast(0)
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId)
                    val artUri = if (albumId > 0L) ContentUris.withAppendedId(ALBUM_ART_URI, albumId).toString() else null
                    val rgDb = extractReplayGainDb(context, contentUri)
                    results.add(
                        MediaMetadata(
                            id = "local_media_$mediaId",
                            title = title,
                            artists = listOf(MediaMetadata.Artist(null, artist)),
                            duration = durationSec,
                            thumbnailUrl = artUri,
                            album = album?.let { MediaMetadata.Album("local_alb_$albumId", it) },
                            localUri = contentUri.toString(),
                            replayGainDb = rgDb,
                        ),
                    )
                }
            }
        }
        results
    }
}
