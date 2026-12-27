package com.aria.music.lyrics

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.aria.music.constants.LyricsProviderId
import com.aria.music.models.LyricLine
import com.aria.music.models.LyricsData
import com.aria.music.models.MediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Local `.lrc` sidecar & embedded audio lyrics loader inspired by Sora
 * (`lyrics/EmbeddedLyrics.kt`, `songedit/LyricsFileReader.kt`).
 *
 * Checks:
 * 1. Adjacent `<audio_basename>.lrc` sidecar file when local filesystem path is known.
 * 2. Bounded 256 KB header/tag scan inside MP3 (ID3v2 `USLT`), FLAC/OGG (`LYRICS=` / `UNSYNCEDLYRICS=`).
 */
object LocalLyricsLoader {
    suspend fun loadForLocalTrack(
        context: Context,
        meta: MediaMetadata,
    ): LyricsData? = withContext(Dispatchers.IO) {
        val uriStr = meta.localUri ?: return@withContext null
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return@withContext null

        // 1. Check sibling .lrc sidecar
        resolveRealPath(context, uri)?.let { path ->
            val audioFile = File(path)
            val lrcFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
            if (lrcFile.exists() && lrcFile.canRead() && lrcFile.length() in 1..256_000L) {
                val raw = runCatching { lrcFile.readText(Charsets.UTF_8) }.getOrNull()
                if (!raw.isNullOrBlank()) {
                    parseRawLyrics(raw, LyricsProviderId.LRCLIB)?.let { return@withContext it }
                }
            }
        }

        // 2. Bounded 256 KB header scan for embedded Vorbis/FLAC or ID3v2 USLT lyrics
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val buf = ByteArray(256 * 1024)
                var total = 0
                while (total < buf.size) {
                    val read = stream.read(buf, total, buf.size - total)
                    if (read <= 0) break
                    total += read
                }
                buf.copyOf(total)
            }
        }.getOrNull() ?: return@withContext null

        val embedded = extractVorbisLyrics(bytes) ?: extractId3Uslt(bytes) ?: return@withContext null
        parseRawLyrics(embedded, LyricsProviderId.YOUTUBE_MUSIC)
    }

    private fun parseRawLyrics(raw: String, provider: LyricsProviderId): LyricsData? {
        val lrcLines = AriaLyricsParsers.parseLrc(raw)
        if (lrcLines.size >= 2) {
            return LyricsData(
                lines = lrcLines,
                synced = true,
                wordSynced = lrcLines.any { it.isWordSynced },
                provider = provider,
                plainFallback = lrcLines.joinToString("\n") { it.text },
            )
        }
        val plain = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (plain.size < 2) return null
        return LyricsData(
            lines = plain.map { LyricLine(startMs = 0L, text = it) },
            synced = false,
            wordSynced = false,
            provider = provider,
            plainFallback = plain.joinToString("\n"),
        )
    }

    private fun extractVorbisLyrics(bytes: ByteArray): String? {
        val text = String(bytes, Charsets.ISO_8859_1)
        for (marker in listOf("LYRICS=", "UNSYNCEDLYRICS=")) {
            val idx = text.indexOf(marker, ignoreCase = true)
            if (idx < 4) continue
            val lenPos = idx - 4
            val len = ((bytes[lenPos].toInt() and 0xFF)) or
                ((bytes[lenPos + 1].toInt() and 0xFF) shl 8) or
                ((bytes[lenPos + 2].toInt() and 0xFF) shl 16) or
                ((bytes[lenPos + 3].toInt() and 0xFF) shl 24)
            val contentLen = len - marker.length
            val start = idx + marker.length
            if (contentLen in 8..100_000 && start + contentLen <= bytes.size) {
                return String(bytes, start, contentLen, Charsets.UTF_8).trim().takeIf { it.isNotBlank() }
            }
        }
        return null
    }

    private fun extractId3Uslt(bytes: ByteArray): String? {
        if (bytes.size < 24 || bytes[0].toInt() != 'I'.code || bytes[1].toInt() != 'D'.code || bytes[2].toInt() != '3'.code) {
            return null
        }
        val version = bytes[3].toInt() and 0xFF
        val tagSize = syncSafeInt(bytes, 6).coerceAtMost(bytes.size - 10)
        var pos = 10
        val end = 10 + tagSize
        while (pos + 10 < end) {
            val frameId = String(bytes, pos, 4, Charsets.ISO_8859_1)
            val frameSize = if (version >= 4) syncSafeInt(bytes, pos + 4) else bigEndianInt(bytes, pos + 4)
            if (frameSize <= 0 || pos + 10 + frameSize > bytes.size) break
            if (frameId == "USLT") {
                val encoding = bytes[pos + 10].toInt() and 0xFF
                val payloadStart = pos + 14 // encoding(1) + lang(3)
                val payloadEnd = pos + 10 + frameSize
                if (payloadStart < payloadEnd) {
                    val raw = bytes.copyOfRange(payloadStart, payloadEnd)
                    val charset = when (encoding) {
                        1, 2 -> Charsets.UTF_16
                        3 -> Charsets.UTF_8
                        else -> Charsets.ISO_8859_1
                    }
                    val decoded = String(raw, charset)
                    val body = decoded.substringAfter('\u0000', decoded).trim()
                    if (body.length >= 8) return body
                }
            }
            pos += 10 + frameSize
        }
        return null
    }

    private fun syncSafeInt(b: ByteArray, offset: Int): Int =
        ((b[offset].toInt() and 0x7F) shl 21) or
            ((b[offset + 1].toInt() and 0x7F) shl 14) or
            ((b[offset + 2].toInt() and 0x7F) shl 7) or
            (b[offset + 3].toInt() and 0x7F)

    private fun bigEndianInt(b: ByteArray, offset: Int): Int =
        ((b[offset].toInt() and 0xFF) shl 24) or
            ((b[offset + 1].toInt() and 0xFF) shl 16) or
            ((b[offset + 2].toInt() and 0xFF) shl 8) or
            (b[offset + 3].toInt() and 0xFF)

    private fun resolveRealPath(context: Context, uri: Uri): String? = runCatching {
        when (uri.scheme) {
            "file" -> uri.path
            "content" -> context.contentResolver.query(
                uri,
                arrayOf(MediaStore.Audio.Media.DATA),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
            else -> null
        }
    }.getOrNull()
}
