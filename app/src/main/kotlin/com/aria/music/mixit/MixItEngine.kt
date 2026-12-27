package com.aria.music.mixit

import com.aria.music.data.db.PlayEventEntity
import com.aria.music.data.db.SongEntity
import com.aria.music.data.recommendation.RecommendationEngine
import com.aria.music.models.MediaMetadata
import kotlin.math.ln

enum class MixItSeed(val label: String) {
    ALL("All library"),
    LIKED("Liked songs"),
    RECENT("Recently played"),
    LOCAL("Local files"),
}

enum class MixItVibe(val label: String) {
    BALANCED("Balanced"),
    FRESH("Fresh picks"),
    HEAVY("Most played"),
    DEEP_SHUFFLE("Deep shuffle"),
}

/**
 * MixIt Smart DJ Queue Builder inspired by Sora (`mixit/MixItEngine.kt`).
 * Builds tailored, non-repetitive queues locally with optional AI/low-effort filtering.
 */
object MixItEngine {
    fun buildQueue(
        seed: MixItSeed,
        vibe: MixItVibe,
        targetCount: Int,
        filterAiAndSpam: Boolean,
        likedSongs: List<SongEntity>,
        recentSongs: List<SongEntity>,
        localTracks: List<MediaMetadata>,
        history: List<PlayEventEntity>,
        nowMs: Long = System.currentTimeMillis(),
    ): List<MediaMetadata> {
        val pool = when (seed) {
            MixItSeed.LIKED -> likedSongs.map { it.toMediaMetadata() }
            MixItSeed.RECENT -> recentSongs.map { it.toMediaMetadata() }
            MixItSeed.LOCAL -> localTracks
            MixItSeed.ALL -> (likedSongs.map { it.toMediaMetadata() } +
                recentSongs.map { it.toMediaMetadata() } +
                localTracks).distinctBy { it.id }
        }
        val cleaned = RecommendationEngine.filterIfEnabled(pool, filterAiAndSpam)
        if (cleaned.isEmpty()) return emptyList()

        val countById = history.groupingBy { it.songId }.eachCount()
        val lastPlayedById = history.groupBy { it.songId }.mapValues { (_, evs) -> evs.maxOf { it.timestampMs } }
        val dayMs = 86_400_000f

        val ordered = when (vibe) {
            MixItVibe.BALANCED -> cleaned.sortedByDescending { m ->
                val plays = countById[m.id] ?: 0
                val ageDays = ((nowMs - (lastPlayedById[m.id] ?: 0L)).coerceAtLeast(0L)) / dayMs
                (ln(plays + 1f) * 1.8f) + (if (ageDays in 1f..14f) 2.5f else 0.8f) + Math.random().toFloat() * 1.6f
            }
            MixItVibe.FRESH -> cleaned.sortedBy { lastPlayedById[it.id] ?: 0L }
            MixItVibe.HEAVY -> cleaned.sortedByDescending { countById[it.id] ?: 0 }
            MixItVibe.DEEP_SHUFFLE -> cleaned.shuffled()
        }

        // Light artist-spread pass so back-to-back tracks don't clump on one artist
        val remaining = ordered.toMutableList()
        val spread = mutableListOf<MediaMetadata>()
        var lastArtist = ""
        while (remaining.isNotEmpty() && spread.size < targetCount.coerceIn(5, 100)) {
            val idx = remaining.indexOfFirst { !it.artistText.equals(lastArtist, ignoreCase = true) }
            val chosen = if (idx >= 0) remaining.removeAt(idx) else remaining.removeAt(0)
            lastArtist = chosen.artistText
            spread.add(chosen)
        }
        return spread
    }
}
