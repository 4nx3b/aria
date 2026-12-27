package com.aria.music.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import com.aria.music.models.AriaSettings
import com.aria.music.nativecore.RustCore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Audio DSP coordinator for Aria:
 * - Prefers Aria's lock-free zero-copy Rust DSP engine (`libaria_core.so`) for
 *   5-band RBJ biquad EQ, bass boost shelf, M/S stereo spatializer, smooth loudness
 *   normalization gain ramping, and soft-knee tanh limiting.
 * - Falls back gracefully to Android framework AudioEffects if the native library
 *   is unavailable on a device architecture.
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

    val usingRustDsp: Boolean get() = RustCore.isAvailable

    private val _bandFrequenciesHz = MutableStateFlow(listOf(60, 230, 910, 3600, 14000))
    val bandFrequenciesHz: StateFlow<List<Int>> = _bandFrequenciesHz.asStateFlow()

    private val _bandRangeMb = MutableStateFlow(-1500 to 1500)
    val bandRangeMb: StateFlow<Pair<Int, Int>> = _bandRangeMb.asStateFlow()

    fun attachToSession(sessionId: Int) {
        if (RustCore.isAvailable) {
            // Rust DSP runs inline on ExoPlayer's audio thread; no hardware AudioEffect needed!
            release()
            applySettings(lastSettings)
            return
        }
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
        runCatching { virtualizer = Virtualizer(0, sessionId) }
        runCatching { loudnessEnhancer = LoudnessEnhancer(sessionId) }

        applySettings(lastSettings)
        applyNormalization(currentLoudnessDb)
    }

    fun applySettings(settings: AriaSettings) {
        lastSettings = settings
        val normMb = if (settings.audioNormalization && currentLoudnessDb != null) {
            ((-currentLoudnessDb!!).coerceIn(-6.0, 6.0) * 100.0).roundToInt()
        } else 0

        if (RustCore.isAvailable) {
            val bands = IntArray(5) { idx -> settings.eqBandLevels.getOrElse(idx) { 0 } }
            RustCore.setDspParams(
                enabled = settings.eqEnabled,
                bandLevelsMb = bands,
                bassBoost = settings.bassBoostStrength,
                virtualizer = settings.virtualizerStrength,
                normGainMb = normMb,
            )
            RustCore.setReverb(if (settings.eqEnabled) settings.reverbStrength else 0)
            return
        }

        // Legacy fallback when native lib isn't present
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
        }
        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = settings.eqEnabled && settings.bassBoostStrength > 0
                if (bb.strengthSupported) bb.setStrength(settings.bassBoostStrength.coerceIn(0, 1000).toShort())
            }
        }
        runCatching {
            virtualizer?.let { v ->
                v.enabled = settings.eqEnabled && settings.virtualizerStrength > 0
                if (v.strengthSupported) v.setStrength(settings.virtualizerStrength.coerceIn(0, 1000).toShort())
            }
        }
        applyNormalization(currentLoudnessDb)
    }

    /** Applies smooth loudnessDb normalization targeting -14 LUFS. */
    fun applyNormalization(loudnessDb: Double?) {
        currentLoudnessDb = loudnessDb
        if (RustCore.isAvailable) {
            applySettings(lastSettings)
            return
        }
        runCatching {
            loudnessEnhancer?.let { le ->
                val enabled = lastSettings.audioNormalization && loudnessDb != null
                le.enabled = enabled
                if (enabled && loudnessDb != null) {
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
