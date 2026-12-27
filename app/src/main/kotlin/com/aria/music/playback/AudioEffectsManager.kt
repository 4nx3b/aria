package com.aria.music.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import com.aria.music.models.AriaSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Hardware/framework DSP manager attached to ExoPlayer's audio session:
 * - 5-band Equalizer (interpolating nicely to device band count)
 * - BassBoost & Virtualizer
 * - LoudnessEnhancer for YouTube loudnessDb normalization
 */
@Singleton
class AudioEffectsManager @Inject constructor() {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var currentSessionId: Int = 0
    private var lastSettings: AriaSettings = AriaSettings()
    private var currentLoudnessDb: Double? = null

    private val _bandFrequenciesHz = MutableStateFlow(listOf(60, 230, 910, 3600, 14000))
    val bandFrequenciesHz: StateFlow<List<Int>> = _bandFrequenciesHz.asStateFlow()

    private val _bandRangeMb = MutableStateFlow(-1500 to 1500)
    val bandRangeMb: StateFlow<Pair<Int, Int>> = _bandRangeMb.asStateFlow()

    fun attachToSession(sessionId: Int) {
        if (sessionId == 0 || sessionId == currentSessionId) return
        release()
        currentSessionId = sessionId
        runCatching {
            equalizer = Equalizer(0, sessionId).apply {
                val range = bandLevelRange
                if (range != null && range.size == 2) {
                    _bandRangeMb.value = range[0].toInt() to range[1].toInt()
                }
                val num = numberOfBands.toInt()
                if (num > 0) {
                    _bandFrequenciesHz.value = (0 until num).map { idx ->
                        getCenterFreq(idx.toShort()) / 1000
                    }
                }
            }
        }.onFailure { Timber.w(it, "Equalizer unavailable on session $sessionId") }

        runCatching { bassBoost = BassBoost(0, sessionId) }
            .onFailure { Timber.w(it, "BassBoost unavailable") }

        runCatching { virtualizer = Virtualizer(0, sessionId) }
            .onFailure { Timber.w(it, "Virtualizer unavailable") }

        runCatching { loudnessEnhancer = LoudnessEnhancer(sessionId) }
            .onFailure { Timber.w(it, "LoudnessEnhancer unavailable") }

        applySettings(lastSettings)
        applyNormalization(currentLoudnessDb)
    }

    fun applySettings(settings: AriaSettings) {
        lastSettings = settings
        runCatching {
            equalizer?.let { eq ->
                eq.enabled = settings.eqEnabled
                val count = eq.numberOfBands.toInt()
                val range = _bandRangeMb.value
                val levels = settings.eqBandLevels
                for (band in 0 until count) {
                    val srcIdx = if (count == 1) 0f else (band * (levels.size - 1)).toFloat() / (count - 1).toFloat()
                    val lo = srcIdx.toInt().coerceIn(0, levels.lastIndex)
                    val hi = (lo + 1).coerceIn(0, levels.lastIndex)
                    val frac = srcIdx - lo
                    val target = (levels[lo] * (1f - frac) + levels[hi] * frac).roundToInt()
                        .coerceIn(range.first, range.second)
                    eq.setBandLevel(band.toShort(), target.toShort())
                }
            }
        }.onFailure { Timber.w(it, "Failed updating EQ") }

        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = settings.eqEnabled && settings.bassBoostStrength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(settings.bassBoostStrength.coerceIn(0, 1000).toShort())
                }
            }
        }

        runCatching {
            virtualizer?.let { v ->
                v.enabled = settings.eqEnabled && settings.virtualizerStrength > 0
                if (v.strengthSupported) {
                    v.setStrength(settings.virtualizerStrength.coerceIn(0, 1000).toShort())
                }
            }
        }

        applyNormalization(currentLoudnessDb)
    }

    /** Applies gentle loudnessDb normalization targeting -14 LUFS, similar to YouTube Music. */
    fun applyNormalization(loudnessDb: Double?) {
        currentLoudnessDb = loudnessDb
        runCatching {
            loudnessEnhancer?.let { le ->
                val enabled = lastSettings.audioNormalization && loudnessDb != null
                le.enabled = enabled
                if (enabled && loudnessDb != null) {
                    // Positive YouTube loudnessDb means track is louder than target; clamp safely to [-6dB, +6dB]
                    val targetGainDb = (-loudnessDb).coerceIn(-6.0, 6.0)
                    le.setTargetGain((targetGainDb * 100.0).roundToInt())
                }
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        currentSessionId = 0
    }
}
