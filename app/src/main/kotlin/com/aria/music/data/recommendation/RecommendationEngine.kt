package com.aria.music.data.recommendation

import com.aria.music.data.db.PlayEventEntity
import com.aria.music.data.db.SongEntity
import com.aria.music.models.MediaMetadata
import kotlin.math.ln

data class SmartMix(
    val id: String,
    val title: String,
    val subtitle: String,
    val tracks: List<MediaMetadata>,
)

/**
 * On-device heuristic taste & recommendation engine (ArchiveTune #20 & #23).
 * Zero cloud tracking: builds personalized mixes strictly from Room history & likes
 * and provides an AI / low-effort content filter (sped up, slowed, nightcore, karaoke, 8D, AI spam).
 */
object RecommendationEngine {
    private val LOW_EFFORT_REGEX = Regex(
        """\b(?:sped\s*up|slowed\s*(?:\+|&|and)?\s*reverb|nightcore|daycore|8d\s*audio|16d\s*audio|bass\s*boosted\s*100|karaoke\s*version|chipmunk|ai\s*cover|suno\s*ai|udio\s*ai|tiktok\s*version|1\s*hour\s*loop|10\s*hours?)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun isLowEffortOrAiSpam(title: String, artist: String = ""): Boolean =
        LOW_EFFORT_REGEX.containsMatchIn(title) || LOW_EFFORT_REGEX.containsMatchIn(artist)

    fun filterIfEnabled(tracks: List<MediaMetadata>, enabled: Boolean): List<MediaMetadata> =
        if (!enabled) tracks else tracks.filterNot { isLowEffortOrAiSpam(it.title, it.artistText) }

    /**
     * Generates personalized mixes from local listening events:
     * - Heavy Rotation (weighted recency × log play count)
     * - Deep Cuts (liked/played tracks not heard in > 7 days)
     * - Artist Spotlight (highest-affinity artist in the last 30 days)
     */
    fun buildOnDeviceMixes(
        history: List<PlayEventEntity>,
        likedSongs: List<SongEntity>,
        aiFilterEnabled: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): List<SmartMix> {
        val mixes = mutableListOf<SmartMix>()
        val dayMs = 86_400_000L

        // 1. Heavy Rotation (recency-decayed affinity score)
        val bySong = history.groupBy { it.songId }
        val heavyTracks = bySong.values.mapNotNull { events ->
            val latest = events.maxByOrNull { it.timestampMs } ?: return@mapNotNull null
            val ageDays = ((nowMs - latest.timestampMs).coerceAtLeast(0L) / dayMs.toFloat())
            val score = (ln(events.size + 1f) * 2.5f) + (12f / (ageDays + 2f))
            score to MediaMetadata(
                id = latest.songId,
                title = latest.title,
                artists = listOf(MediaMetadata.Artist(latest.artistId, latest.artistName)),
                thumbnailUrl = latest.thumbnailUrl,
                album = latest.albumId?.let { MediaMetadata.Album(it, latest.albumTitle.orEmpty()) },
            )
        }.sortedByDescending { it.first }
            .map { it.second }
            .let { filterIfEnabled(it, aiFilterEnabled) }
            .take(25)

        if (heavyTracks.size >= 4) {
            mixes.add(
                SmartMix(
                    id = "mix_heavy",
                    title = "Heavy Rotation",
                    subtitle = "Top plays tuned to recency",
                    tracks = heavyTracks,
                ),
            )
        }

        // 2. Forgotten Favorites (liked > 3 days ago & not played recently)
        val recentIds = history.filter { nowMs - it.timestampMs < 7 * dayMs }.mapTo(HashSet()) { it.songId }
        val rediscover = likedSongs
            .filter { it.id !in recentIds }
            .map { it.toMediaMetadata() }
            .let { filterIfEnabled(it, aiFilterEnabled) }
            .shuffled()
            .take(25)
        if (rediscover.size >= 4) {
            mixes.add(
                SmartMix(
                    id = "mix_rediscover",
                    title = "Forgotten Favorites",
                    subtitle = "Likes you haven't spun lately",
                    tracks = rediscover,
                ),
            )
        }

        // 3. Top Artist Radio Seed
        val topArtist = history
            .filter { nowMs - it.timestampMs <= 30 * dayMs }
            .groupBy { it.artistName }
            .maxByOrNull { (_, evs) -> evs.sumOf { it.durationPlayedMs } }
        if (topArtist != null && topArtist.value.size >= 3) {
            val artistTracks = topArtist.value
                .distinctBy { it.songId }
                .map { ev ->
                    MediaMetadata(
                        id = ev.songId,
                        title = ev.title,
                        artists = listOf(MediaMetadata.Artist(ev.artistId, ev.artistName)),
                        thumbnailUrl = ev.thumbnailUrl,
                        album = ev.albumId?.let { MediaMetadata.Album(it, ev.albumTitle.orEmpty()) },
                    )
                }
                .let { filterIfEnabled(it, aiFilterEnabled) }
            if (artistTracks.size >= 2) {
                mixes.add(
                    SmartMix(
                        id = "mix_artist",
                        title = "${topArtist.key} Essentials",
                        subtitle = "Your #1 artist this month",
                        tracks = artistTracks,
                    ),
                )
            }
        }

        return mixes
    }
}
