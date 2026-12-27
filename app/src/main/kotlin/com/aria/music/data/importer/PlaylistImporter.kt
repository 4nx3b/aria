package com.aria.music.data.importer

import com.aria.music.extensions.toAriaMetadata
import com.aria.music.models.MediaMetadata
import com.aria.music.youtube.AppProxy
import com.aria.music.youtube.await
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request

data class ImportedPlaylistResult(
    val title: String,
    val sourceService: String,
    val matchedTracks: List<MediaMetadata>,
    val unmatchedCount: Int,
)

/**
 * Cross-service playlist URL importer (ArchiveTune #18):
 * Supports YouTube Music, Spotify (public web embed/oembed scrape), Deezer (public API),
 * Apple Music, Tidal, and Qobuz (Open Graph / JSON-LD metadata matched onto YouTube Music).
 */
object PlaylistImporter {
    private val json = Json { ignoreUnknownKeys = true }
    private val http = AppProxy.sharedClient

    suspend fun importFromUrl(
        rawUrl: String,
        onProgress: (String) -> Unit = {},
    ): Result<ImportedPlaylistResult> = withContext(Dispatchers.IO) {
        runCatching {
            val url = rawUrl.trim()
            require(url.startsWith("http://") || url.startsWith("https://")) {
                "Enter a valid http(s) playlist URL"
            }
            val lower = url.lowercase()
            when {
                lower.contains("music.youtube.com") || lower.contains("youtube.com/playlist") -> {
                    val listId = Regex("""[?&]list=([A-Za-z0-9_-]+)""").find(url)?.groupValues?.getOrNull(1)
                        ?: error("Missing YouTube playlist ID (?list=...)")
                    onProgress("Loading YouTube Music playlist…")
                    val page = YouTube.playlist(listId).getOrThrow()
                    val tracks = mutableListOf<MediaMetadata>()
                    val seen = HashSet<String>()
                    page.songs.forEach { s ->
                        if (seen.add(s.id)) tracks.add(s.toAriaMetadata())
                    }
                    var cont = page.songsContinuation
                    var guard = 0
                    while (!cont.isNullOrBlank() && guard++ < 20 && tracks.size < 2000) {
                        val next = YouTube.playlistContinuation(cont).getOrNull() ?: break
                        next.songs.forEach { s -> if (seen.add(s.id)) tracks.add(s.toAriaMetadata()) }
                        cont = next.continuation
                    }
                    ImportedPlaylistResult(
                        title = page.playlist.title.ifBlank { "Imported YouTube Playlist" },
                        sourceService = "YouTube Music",
                        matchedTracks = tracks,
                        unmatchedCount = 0,
                    )
                }

                lower.contains("deezer.com") -> {
                    val pid = Regex("""playlist/(\d+)""").find(url)?.groupValues?.getOrNull(1)
                        ?: error("Could not extract Deezer playlist ID")
                    onProgress("Reading Deezer playlist…")
                    val body = fetchText("https://api.deezer.com/playlist/$pid") ?: error("Deezer API unavailable")
                    val obj = json.parseToJsonElement(body).jsonObject
                    val title = obj["title"]?.jsonPrimitive?.content ?: "Imported Deezer Playlist"
                    val queries = obj["tracks"]?.jsonObject?.get("data")?.jsonArray?.mapNotNull { el ->
                        val t = el.jsonObject
                        val name = t["title"]?.jsonPrimitive?.content.orEmpty()
                        val artist = t["artist"]?.jsonObject?.get("name")?.jsonPrimitive?.content.orEmpty()
                        if (name.isBlank()) null else "$artist $name".trim()
                    }.orEmpty().take(150)
                    matchQueriesOnYouTube(title, "Deezer", queries, onProgress)
                }

                lower.contains("spotify.com/playlist") -> {
                    val pid = Regex("""playlist/([A-Za-z0-9]+)""").find(url)?.groupValues?.getOrNull(1)
                        ?: error("Could not extract Spotify playlist ID")
                    onProgress("Reading public Spotify playlist…")
                    val html = fetchText("https://open.spotify.com/embed/playlist/$pid")
                        ?: error("Could not fetch Spotify embed page")
                    val title = extractHtmlTitle(html) ?: "Imported Spotify Playlist"
                    val jsonBlock = Regex("""<script id="__NEXT_DATA__"[^>]*>(.*?)</script>""", setOf(RegexOption.DOT_MATCHES_ALL))
                        .find(html)?.groupValues?.getOrNull(1)
                    val queries = if (jsonBlock != null) {
                        extractSpotifyEmbedTracks(jsonBlock)
                    } else {
                        extractGenericTrackPairs(html)
                    }
                    if (queries.isEmpty()) error("No public tracks exposed (private playlist or layout changed)")
                    matchQueriesOnYouTube(title, "Spotify", queries.take(150), onProgress)
                }

                lower.contains("music.apple.com") || lower.contains("tidal.com") || lower.contains("qobuz.com") -> {
                    val service = when {
                        lower.contains("apple.com") -> "Apple Music"
                        lower.contains("tidal.com") -> "Tidal"
                        else -> "Qobuz"
                    }
                    onProgress("Reading $service playlist metadata…")
                    val html = fetchText(url) ?: error("Could not reach $service page")
                    val title = extractHtmlTitle(html) ?: "Imported $service Playlist"
                    val queries = extractGenericTrackPairs(html).take(120)
                    if (queries.isEmpty()) {
                        error("Could not extract track list from public $service HTML")
                    }
                    matchQueriesOnYouTube(title, service, queries, onProgress)
                }

                else -> error("Supported: YouTube Music, Spotify, Deezer, Apple Music, Tidal, Qobuz")
            }
        }
    }

    private suspend fun matchQueriesOnYouTube(
        playlistTitle: String,
        service: String,
        queries: List<String>,
        onProgress: (String) -> Unit,
    ): ImportedPlaylistResult {
        val matched = mutableListOf<MediaMetadata>()
        val seen = HashSet<String>()
        var unmatched = 0
        queries.forEachIndexed { idx, q ->
            onProgress("Matching ${idx + 1}/${queries.size}: $q")
            val song = YouTube.search(q, YouTube.SearchFilter.FILTER_SONG).getOrNull()
                ?.items?.filterIsInstance<SongItem>()?.firstOrNull()
            if (song != null && seen.add(song.id)) {
                matched.add(song.toAriaMetadata())
            } else {
                unmatched++
            }
        }
        return ImportedPlaylistResult(
            title = playlistTitle,
            sourceService = service,
            matchedTracks = matched,
            unmatchedCount = unmatched,
        )
    }

    private fun extractSpotifyEmbedTracks(nextDataJson: String): List<String> = runCatching {
        val entity = json.parseToJsonElement(nextDataJson).jsonObject["props"]
            ?.jsonObject?.get("pageProps")?.jsonObject?.get("state")
            ?.jsonObject?.get("data")?.jsonObject?.get("entity")?.jsonObject
        val trackList = entity?.get("trackList")?.jsonArray ?: return emptyList()
        trackList.mapNotNull { el ->
            val o = el.jsonObject
            val title = o["title"]?.jsonPrimitive?.content.orEmpty()
            val subtitle = o["subtitle"]?.jsonPrimitive?.content.orEmpty()
            if (title.isBlank()) null else "$subtitle $title".trim()
        }
    }.getOrDefault(emptyList())

    private fun extractGenericTrackPairs(html: String): List<String> {
        val out = LinkedHashSet<String>()
        // Check JSON-LD MusicRecording entries common on Apple Music / Qobuz / Tidal
        Regex(""""@type"\s*:\s*"MusicRecording"[^}]{0,260}"name"\s*:\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
            .findAll(html)
            .forEach { m -> out.add(unescapeHtml(m.groupValues[1])) }
        if (out.isEmpty()) {
            // Fallback: meta music:song / og:title pairs
            Regex("""<meta[^>]+property="music:song"[^>]+content="([^"]+)"""", RegexOption.IGNORE_CASE)
                .findAll(html)
                .forEach { m -> out.add(unescapeHtml(m.groupValues[1])) }
        }
        return out.toList()
    }

    private fun extractHtmlTitle(html: String): String? =
        Regex("""<meta[^>]+property="og:title"[^>]+content="([^"]+)"""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)?.let(::unescapeHtml)
            ?: Regex("""<title[^>]*>([^<]+)</title>""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)?.let(::unescapeHtml)

    private fun unescapeHtml(raw: String): String = raw
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .trim()

    private suspend fun fetchText(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Aria/1.0")
            .build()
        http.newCall(req).await().use { r -> if (r.isSuccessful) r.body.string() else null }
    }.getOrNull()
}
