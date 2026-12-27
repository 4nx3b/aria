package com.aria.music.lyrics

import com.aria.music.constants.LyricsProviderId
import com.aria.music.models.LyricLine
import com.aria.music.models.LyricWord
import com.aria.music.models.LyricsData
import com.aria.music.models.LyricsSearchCandidate
import com.aria.music.models.MediaMetadata
import com.aria.music.youtube.AppProxy
import com.aria.music.youtube.await
import com.music.innertube.YouTube
import com.music.innertube.models.WatchEndpoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Multi-provider lyrics engine inspired by Mornye:
 * supports BetterLyrics (word-synced), LRCLib (synced + plain),
 * YouTube Music lyrics, and YouTube timed captions in user-configurable priority order.
 */
@Singleton
class AriaLyricsRepository @Inject constructor() {
    private val json = Json { ignoreUnknownKeys = true }
    private val http = AppProxy.sharedClient
    private val cache = ConcurrentHashMap<String, LyricsData>()

    fun clearCache(videoId: String? = null) {
        if (videoId == null) cache.clear() else cache.remove(videoId)
    }

    fun applyManualLyrics(videoId: String, data: LyricsData) {
        cache[videoId] = data
    }

    /** Interactive manual search against LRCLib (inspired by ArchiveTune). */
    suspend fun searchLrcLib(query: String): List<LyricsSearchCandidate> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        val url = "https://lrclib.net/api/search?q=${encode(q)}"
        val req = Request.Builder().url(url).header("User-Agent", "Aria/1.0 (https://github.com/4nx3b/aria)").build()
        val body = runCatching {
            http.newCall(req).await().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body.string()
            }
        }.getOrNull() ?: return@withContext emptyList()
        val arr = runCatching { json.parseToJsonElement(body).jsonArray }.getOrNull() ?: return@withContext emptyList()
        arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val data = parseLrcLibObject(obj) ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val trackName = obj["trackName"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val artistName = obj["artistName"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val albumName = obj["albumName"]?.jsonPrimitive?.contentOrNull
            val duration = obj["duration"]?.jsonPrimitive?.doubleOrNull?.toInt() ?: 0
            LyricsSearchCandidate(
                id = id,
                trackName = trackName,
                artistName = artistName,
                albumName = albumName,
                durationSec = duration,
                synced = data.synced,
                lyricsData = data,
            )
        }
    }

    suspend fun getLyrics(
        metadata: MediaMetadata,
        providerOrder: List<LyricsProviderId> = LyricsProviderId.entries,
        disabledProviders: Set<LyricsProviderId> = emptySet(),
        forceRefresh: Boolean = false,
    ): LyricsData? = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            cache[metadata.id]?.let { return@withContext it }
        }
        val active = providerOrder.filterNot { it in disabledProviders }
        for (provider in active) {
            val result = runCatching {
                when (provider) {
                    LyricsProviderId.BETTER_LYRICS -> fetchBetterLyrics(metadata)
                    LyricsProviderId.LRCLIB -> fetchLrcLib(metadata)
                    LyricsProviderId.YOUTUBE_MUSIC -> fetchYouTubeLyrics(metadata)
                    LyricsProviderId.YOUTUBE_CAPTIONS -> fetchYouTubeCaptions(metadata)
                }
            }.getOrNull()
            if (result != null && result.lines.isNotEmpty()) {
                cache[metadata.id] = result
                return@withContext result
            }
        }
        null
    }

    private suspend fun fetchBetterLyrics(meta: MediaMetadata): LyricsData? {
        val artist = encode(meta.artists.firstOrNull()?.name ?: meta.artistText)
        val title = encode(cleanTitle(meta.title))
        val durationParam = if (meta.duration > 0) "&duration=${meta.duration}" else ""
        val url = "https://lyrics-api.boidu.dev/getLyrics?s=$title&a=$artist$durationParam"
        val req = Request.Builder().url(url).header("User-Agent", "Aria/1.0").build()
        val body = http.newCall(req).await().use { resp ->
            if (!resp.isSuccessful) return null
            resp.body.string()
        }
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val ttml = root["ttml"]?.jsonPrimitive?.contentOrNull ?: return null
        return parseTtml(ttml, LyricsProviderId.BETTER_LYRICS)
    }

    private suspend fun fetchLrcLib(meta: MediaMetadata): LyricsData? {
        val artist = encode(meta.artists.firstOrNull()?.name ?: meta.artistText)
        val title = encode(cleanTitle(meta.title))
        val album = meta.album?.title?.takeIf { it.isNotBlank() }?.let { "&album_name=${encode(it)}" }.orEmpty()
        val duration = if (meta.duration > 0) "&duration=${meta.duration}" else ""
        val exactUrl = "https://lrclib.net/api/get?track_name=$title&artist_name=$artist$album$duration"
        fetchLrcLibSingle(exactUrl)?.let { return it }

        // Fallback to search endpoint for slight title/duration variations
        val searchUrl = "https://lrclib.net/api/search?track_name=$title&artist_name=$artist"
        val req = Request.Builder().url(searchUrl).header("User-Agent", "Aria/1.0 (https://github.com/4nx3b/aria)").build()
        val body = http.newCall(req).await().use { resp ->
            if (!resp.isSuccessful) return null
            resp.body.string()
        }
        val arr = runCatching { json.parseToJsonElement(body).jsonArray }.getOrNull() ?: return null
        val best = arr.mapNotNull { it as? JsonObject }.firstOrNull {
            !it["syncedLyrics"]?.jsonPrimitive?.contentOrNull.isNullOrBlank()
        } ?: arr.mapNotNull { it as? JsonObject }.firstOrNull {
            !it["plainLyrics"]?.jsonPrimitive?.contentOrNull.isNullOrBlank()
        } ?: return null
        return parseLrcLibObject(best)
    }

    private suspend fun fetchLrcLibSingle(url: String): LyricsData? {
        val req = Request.Builder().url(url).header("User-Agent", "Aria/1.0 (https://github.com/4nx3b/aria)").build()
        val body = http.newCall(req).await().use { resp ->
            if (!resp.isSuccessful) return null
            resp.body.string()
        }
        val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        return parseLrcLibObject(obj)
    }

    private fun parseLrcLibObject(obj: JsonObject): LyricsData? {
        val synced = obj["syncedLyrics"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        if (synced != null) {
            val lines = parseLrc(synced)
            if (lines.isNotEmpty()) {
                return LyricsData(
                    lines = lines,
                    synced = true,
                    wordSynced = lines.any { it.isWordSynced },
                    provider = LyricsProviderId.LRCLIB,
                    plainFallback = obj["plainLyrics"]?.jsonPrimitive?.contentOrNull,
                )
            }
        }
        val plain = obj["plainLyrics"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        return LyricsData(
            lines = plain.lines().map { LyricLine(startMs = 0L, text = it.trim()) },
            synced = false,
            wordSynced = false,
            provider = LyricsProviderId.LRCLIB,
            plainFallback = plain,
        )
    }

    private suspend fun fetchYouTubeLyrics(meta: MediaMetadata): LyricsData? {
        val next = YouTube.next(WatchEndpoint(videoId = meta.id)).getOrNull() ?: return null
        val endpoint = next.lyricsEndpoint ?: return null
        val text = YouTube.lyrics(endpoint).getOrNull()?.takeIf { it.isNotBlank() } ?: return null
        return LyricsData(
            lines = text.lines().map { LyricLine(startMs = 0L, text = it.trim()) },
            synced = false,
            wordSynced = false,
            provider = LyricsProviderId.YOUTUBE_MUSIC,
            plainFallback = text,
        )
    }

    private suspend fun fetchYouTubeCaptions(meta: MediaMetadata): LyricsData? {
        val lrc = YouTube.captions(meta.id).getOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val lines = parseLrc(lrc)
        if (lines.isEmpty()) return null
        return LyricsData(
            lines = lines,
            synced = true,
            wordSynced = lines.any { it.isWordSynced },
            provider = LyricsProviderId.YOUTUBE_CAPTIONS,
            plainFallback = lines.joinToString("\n") { it.text },
        )
    }

    /** Parses standard LRC + enhanced word-level `<mm:ss.xx>word` timestamps. */
    private fun parseLrc(raw: String): List<LyricLine> {
        val lineRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?](.*)""")
        val wordRegex = Regex("""<(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?>([^<]+)""")
        val result = mutableListOf<LyricLine>()
        raw.lineSequence().forEach { line ->
            val match = lineRegex.find(line.trim()) ?: return@forEach
            val min = match.groupValues[1].toLongOrNull() ?: return@forEach
            val sec = match.groupValues[2].toLongOrNull() ?: return@forEach
            val fracRaw = match.groupValues[3]
            val fracMs = when (fracRaw.length) {
                1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                3 -> fracRaw.toLongOrNull() ?: 0L
                else -> 0L
            }
            val startMs = min * 60_000L + sec * 1_000L + fracMs
            val body = match.groupValues[4].trim()
            val wordMatches = wordRegex.findAll(body).toList()
            if (wordMatches.isNotEmpty()) {
                val words = wordMatches.mapIndexed { idx, wm ->
                    val wMin = wm.groupValues[1].toLongOrNull() ?: 0L
                    val wSec = wm.groupValues[2].toLongOrNull() ?: 0L
                    val wFrac = wm.groupValues[3]
                    val wFracMs = when (wFrac.length) {
                        1 -> (wFrac.toLongOrNull() ?: 0L) * 100L
                        2 -> (wFrac.toLongOrNull() ?: 0L) * 10L
                        3 -> wFrac.toLongOrNull() ?: 0L
                        else -> 0L
                    }
                    val wStart = wMin * 60_000L + wSec * 1_000L + wFracMs
                    val nextStart = wordMatches.getOrNull(idx + 1)?.let { nm ->
                        val nmMin = nm.groupValues[1].toLongOrNull() ?: 0L
                        val nmSec = nm.groupValues[2].toLongOrNull() ?: 0L
                        val nmFrac = nm.groupValues[3]
                        val nmFracMs = when (nmFrac.length) {
                            1 -> (nmFrac.toLongOrNull() ?: 0L) * 100L
                            2 -> (nmFrac.toLongOrNull() ?: 0L) * 10L
                            3 -> nmFrac.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                        nmMin * 60_000L + nmSec * 1_000L + nmFracMs
                    } ?: (wStart + 500L)
                    LyricWord(wm.groupValues[4], wStart, maxOf(nextStart, wStart + 100L))
                }
                result += LyricLine(
                    startMs = startMs,
                    text = words.joinToString("") { it.text }.trim(),
                    words = words,
                )
            } else {
                result += LyricLine(startMs = startMs, text = body)
            }
        }
        return result.sortedBy { it.startMs }.mapIndexed { idx, l ->
            if (l.endMs == null && idx < result.lastIndex) l.copy(endMs = result[idx + 1].startMs) else l
        }
    }

    /** Parses BetterLyrics TTML with line + word-level span timing. */
    private fun parseTtml(ttml: String, provider: LyricsProviderId): LyricsData? {
        val pRegex = Regex("""<p\s+begin="([^"]+)"(?:\s+end="([^"]+)")?[^>]*>(.*?)</p>""", setOf(RegexOption.DOT_MATCHES_ALL))
        val spanRegex = Regex("""<span\s+begin="([^"]+)"(?:\s+end="([^"]+)")?[^>]*>(.*?)</span>""", setOf(RegexOption.DOT_MATCHES_ALL))
        val lines = mutableListOf<LyricLine>()
        pRegex.findAll(ttml).forEach { pMatch ->
            val lineStart = parseTtmlTime(pMatch.groupValues[1]) ?: return@forEach
            val lineEnd = pMatch.groupValues[2].takeIf { it.isNotBlank() }?.let(::parseTtmlTime)
            val inner = pMatch.groupValues[3]
            val words = spanRegex.findAll(inner).mapNotNull { sm ->
                val ws = parseTtmlTime(sm.groupValues[1]) ?: return@mapNotNull null
                val we = sm.groupValues[2].takeIf { it.isNotBlank() }?.let(::parseTtmlTime) ?: (ws + 400L)
                val wt = unescapeXml(sm.groupValues[3].replace(Regex("<[^>]+>"), ""))
                if (wt.isBlank()) null else LyricWord(text = "$wt ", startMs = ws, endMs = maxOf(we, ws + 80L))
            }.toList()
            val plain = if (words.isNotEmpty()) {
                words.joinToString("") { it.text }.trim()
            } else {
                unescapeXml(inner.replace(Regex("<[^>]+>"), "")).trim()
            }
            if (plain.isNotBlank()) {
                lines += LyricLine(startMs = lineStart, endMs = lineEnd, text = plain, words = words)
            }
        }
        if (lines.isEmpty()) return null
        return LyricsData(
            lines = lines.sortedBy { it.startMs },
            synced = true,
            wordSynced = lines.any { it.isWordSynced },
            provider = provider,
        )
    }

    private fun parseTtmlTime(raw: String): Long? {
        val clean = raw.trim().removeSuffix("s")
        if (":" !in clean) {
            return clean.toDoubleOrNull()?.let { (it * 1000.0).toLong() }
        }
        val parts = clean.split(":").map { it.toDoubleOrNull() ?: return null }
        return when (parts.size) {
            3 -> ((parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000.0).toLong()
            2 -> ((parts[0] * 60 + parts[1]) * 1000.0).toLong()
            else -> null
        }
    }

    private fun unescapeXml(input: String): String = input
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")

    private fun cleanTitle(title: String): String = title
        .replace(Regex("""\s*[\(\[](?:Official|Lyrics|Audio|Video|Music Video|HD|4K|Visualizer).*?[\)\]]""", RegexOption.IGNORE_CASE), "")
        .trim()

    private fun encode(s: String): String = URLEncoder.encode(s, "UTF-8")
}
