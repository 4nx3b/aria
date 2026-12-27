package com.aria.music.data.importer

import android.content.Context
import android.net.Uri
import com.aria.music.extensions.toAriaMetadata
import com.aria.music.models.MediaMetadata
import com.aria.music.youtube.AppProxy
import com.aria.music.youtube.await
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * CSV (Spotify/Exportify) & SoundCloud link importer + non-music filter
 * inspired by Sora (`importer/CsvImport.kt`, `importer/SoundCloudLink.kt`, `importer/NonMusicFilter.kt`).
 */
object CsvAndSoundCloudImporter {
    private val NON_MUSIC_WORDS = Regex(
        """\b(podcast|audiobook|episode\s+\d+|full\s+movie|interview|commentary|asmr\s+sleep|rain\s+sounds|white\s+noise|lecture)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun isLikelyNonMusic(title: String, durationSec: Int): Boolean =
        durationSec > 1_200 || NON_MUSIC_WORDS.containsMatchIn(title)

    suspend fun importFromCsvUri(
        context: Context,
        uri: Uri,
        onProgress: (String) -> Unit,
    ): Result<ImportedPlaylistResult> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("Cannot read CSV file")
            val rows = parseCsv(raw)
            if (rows.size < 2) error("CSV file has no track rows.")
            val header = rows.first().map { it.trim().lowercase() }
            val titleIdx = header.indexOfFirst { it.contains("track name") || it == "title" || it == "name" }.takeIf { it >= 0 } ?: 0
            val artistIdx = header.indexOfFirst { it.contains("artist") }.takeIf { it >= 0 } ?: 1

            val queries = rows.drop(1).mapNotNull { cols ->
                val t = cols.getOrNull(titleIdx)?.trim().orEmpty()
                val a = cols.getOrNull(artistIdx)?.trim().orEmpty()
                if (t.isBlank()) null else "$t $a".trim()
            }.take(100)
            if (queries.isEmpty()) error("No valid track titles found in CSV.")

            val matched = mutableListOf<MediaMetadata>()
            var unmatched = 0
            queries.forEachIndexed { idx, q ->
                onProgress("Matching ${idx + 1}/${queries.size}: ${q.take(28)}")
                val hit = YouTube.search(q, YouTube.SearchFilter.FILTER_SONG).getOrNull()
                    ?.items?.filterIsInstance<SongItem>()?.firstOrNull()
                if (hit != null) matched.add(hit.toAriaMetadata()) else unmatched++
            }
            ImportedPlaylistResult(
                title = "Imported CSV Playlist",
                sourceService = "CSV",
                matchedTracks = matched.distinctBy { it.id },
                unmatchedCount = unmatched,
            )
        }
    }

    suspend fun importFromSoundCloudUrl(
        url: String,
        onProgress: (String) -> Unit,
    ): Result<ImportedPlaylistResult> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress("Fetching SoundCloud metadata…")
            val req = Request.Builder()
                .url(url.trim())
                .header("User-Agent", "Mozilla/5.0")
                .build()
            val html = AppProxy.sharedClient.newCall(req).await().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                resp.body.string()
            }
            val pageTitle = Regex("""<meta\s+property="og:title"\s+content="([^"]+)"""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.get(1)?.replace("&amp;", "&")?.trim()
                ?: error("Could not read SoundCloud title metadata")
            onProgress("Searching YouTube Music for $pageTitle…")
            val hit = YouTube.search(pageTitle, YouTube.SearchFilter.FILTER_SONG).getOrNull()
                ?.items?.filterIsInstance<SongItem>()?.firstOrNull()
                ?: error("No matching track found on YouTube Music")
            ImportedPlaylistResult(
                title = pageTitle,
                sourceService = "SoundCloud",
                matchedTracks = listOf(hit.toAriaMetadata()),
                unmatchedCount = 0,
            )
        }
    }

    private fun parseCsv(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        input.lineSequence().filter { it.isNotBlank() }.forEach { line ->
            val cols = mutableListOf<String>()
            val sb = StringBuilder()
            var inQuotes = false
            for (ch in line) {
                when {
                    ch == '"' -> inQuotes = !inQuotes
                    ch == ',' && !inQuotes -> {
                        cols.add(sb.toString())
                        sb.setLength(0)
                    }
                    else -> sb.append(ch)
                }
            }
            cols.add(sb.toString())
            rows.add(cols)
        }
        return rows
    }
}
