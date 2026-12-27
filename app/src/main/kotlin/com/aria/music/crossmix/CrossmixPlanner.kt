package com.aria.music.crossmix

import com.aria.music.constants.AutoMixMode
import com.aria.music.models.MediaMetadata

data class CrossmixPlan(
    val recommendedMode: AutoMixMode,
    val recommendedSeconds: Int,
    val note: String,
)

/**
 * Lightweight CrossMix transition planner inspired by Sora (`crossmix/CrossmixPlanner.kt`).
 * Suggests transition curve and overlap duration from track length & genre keywords
 * without adding extra decoder memory overhead.
 */
object CrossmixPlanner {
    private val AMBIENT_RE = Regex("""\b(ambient|acoustic|ballad|piano|lullaby|classical|interlude|outro)\b""", RegexOption.IGNORE_CASE)
    private val DANCE_RE = Regex("""\b(remix|mix|edm|house|techno|phonk|club|dance|beat|drill|trap)\b""", RegexOption.IGNORE_CASE)

    fun recommend(current: MediaMetadata?, next: MediaMetadata?): CrossmixPlan {
        if (current == null || next == null) {
            return CrossmixPlan(AutoMixMode.OFF, 0, "Need two queued tracks to plan transition")
        }
        val minDur = minOf(
            if (current.duration > 0) current.duration else 180,
            if (next.duration > 0) next.duration else 180,
        )
        return when {
            minDur < 75 -> CrossmixPlan(AutoMixMode.OFF, 0, "Short tracks — gapless cut recommended")
            AMBIENT_RE.containsMatchIn(current.title) || AMBIENT_RE.containsMatchIn(next.title) ->
                CrossmixPlan(AutoMixMode.CROSSFADE, 8, "Gentle 8s equal-power blend for atmospheric tracks")
            DANCE_RE.containsMatchIn(current.title) || DANCE_RE.containsMatchIn(next.title) ->
                CrossmixPlan(AutoMixMode.SOFT_BEAT_MIX, 6, "6s DJ low-pass sweep for upbeat transition")
            else ->
                CrossmixPlan(AutoMixMode.CROSSFADE, 4, "Balanced 4s crossfade")
        }
    }
}
