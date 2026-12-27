package com.aria.music.playback

import com.aria.music.youtube.AppProxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Request
import java.util.LinkedHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class SponsorSegment(
    val startMs: Long,
    val endMs: Long,
    val category: String,
) {
    val label: String
        get() = when (category) {
            "music_offtopic" -> "non-music section"
            "intro" -> "intro"
            "outro" -> "outro"
            "selfpromo" -> "self-promo"
            "interaction" -> "reminder"
            else -> "segment"
        }
}

@Serializable
private data class RawSponsorSegment(
    val category: String = "",
    val segment: List<Double> = emptyList(),
)

/**
 * Lightweight, zero-key SponsorBlock client (inspired by ArchiveTune)
 * skipping non-music intros, outros, and off-topic breaks in YouTube music videos.
 */
@Singleton
class SponsorBlockClient @Inject constructor() {
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = object : LinkedHashMap<String, List<SponsorSegment>>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<SponsorSegment>>?): Boolean =
            size > 128
    }

    suspend fun getSegments(videoId: String): List<SponsorSegment> {
        if (videoId.isBlank() || videoId.startsWith("local_")) return emptyList()
        synchronized(cache) {
            cache[videoId]?.let { return it }
        }
        return withContext(Dispatchers.IO) {
            val result = runCatching {
                val url = "https://sponsor.ajay.app/api/skipSegments" +
                    "?videoID=$videoId" +
                    "&categories=%5B%22music_offtopic%22,%22intro%22,%22outro%22,%22selfpromo%22,%22interaction%22%5D"
                val req = Request.Builder().url(url).get().build()
                AppProxy.sharedClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching emptyList()
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@runCatching emptyList()
                    json.decodeFromString<List<RawSponsorSegment>>(body)
                        .filter { it.segment.size >= 2 && it.segment[1] > it.segment[0] + 0.5 }
                        .map {
                            SponsorSegment(
                                startMs = (it.segment[0] * 1000.0).toLong(),
                                endMs = (it.segment[1] * 1000.0).toLong(),
                                category = it.category,
                            )
                        }
                        .sortedBy { it.startMs }
                }
            }.getOrDefault(emptyList())
            synchronized(cache) { cache[videoId] = result }
            result
        }
    }
}
