package com.aria.music.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import com.aria.music.constants.CrossfeedPreset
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
 *   5/10-band RBJ biquad EQ, bass boost shelf, M/S stereo spatializer, BS.2B Bauer crossfeed,
 *   Schroeder room reverb, AutoMix LPF sweep, Bit-Perfect bypass, smooth loudness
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
    private var currentExplicitGainDb: Double? = null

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
        applyNormalization(currentLoudnessDb, currentExplicitGainDb)
    }

    fun applySettings(settings: AriaSettings) {
        lastSettings = settings
        val bitPerfect = settings.bitPerfectMode
        val rawNormDb = when {
            bitPerfect || !settings.audioNormalization -> 0.0
            currentExplicitGainDb != null -> currentExplicitGainDb!!
            currentLoudnessDb != null -> -currentLoudnessDb!!
            else -> 0.0
        }
        val normMb = (rawNormDb.coerceIn(-6.0, 6.0) * 100.0).roundToInt()

        if (RustCore.isAvailable) {
            val useTenBand = settings.eqTenBand
            val bands = if (useTenBand) {
                IntArray(10) { idx -> settings.eq10BandLevels.getOrElse(idx) { 0 } }
            } else {
                IntArray(5) { idx -> settings.eqBandLevels.getOrElse(idx) { 0 } }
            }
            RustCore.setDspExtendedParams(
                enabled = !bitPerfect && settings.eqEnabled,
                bandCount = if (useTenBand) 10 else 5,
                bandLevelsMb = bands,
                bassBoost = if (bitPerfect) 0 else settings.bassBoostStrength,
                virtualizer = if (bitPerfect) 0 else settings.virtualizerStrength,
                reverb = if (!bitPerfect && settings.eqEnabled) settings.reverbStrength else 0,
                normGainMb = normMb,
                bitPerfect = bitPerfect,
                crossfeedMode = if (bitPerfect) CrossfeedPreset.OFF.modeId else settings.crossfeedPreset.modeId,
                crossfeedAngleDeg = settings.crossfeedSpeakerAngle,
            )
            RustCore.setProFx(
                eightDSpeed = if (bitPerfect) 0 else settings.eightDSpeed,
                stageWidthPct = if (bitPerfect) 100 else settings.stageWidthPct,
                tubeWarmth = if (bitPerfect) 0 else settings.tubeWarmth,
                compAmount = if (bitPerfect) 0 else settings.compAmount,
            )
            val peq = if (!bitPerfect && settings.peqEnabled && settings.peqProfileJson.isNotBlank()) {
                runCatching {
                    kotlinx.serialization.json.Json { ignoreUnknownKeys = true }.decodeFromString(
                        com.aria.music.audio.ParametricEqProfile.serializer(),
                        settings.peqProfileJson,
                    )
                }.getOrNull()
            } else null
            if (peq != null && peq.bands.isNotEmpty()) {
                val n = peq.bands.size.coerceAtMost(10)
                RustCore.setParametricEq(
                    enabled = true,
                    preampCb = peq.preampCb,
                    types = IntArray(n) { peq.bands[it].type },
                    freqs = IntArray(n) { peq.bands[it].freqHz },
                    gainsCb = IntArray(n) { peq.bands[it].gainCb },
                    qX100 = IntArray(n) { peq.bands[it].qX100 },
                )
            } else {
                RustCore.setParametricEq(false, 0, IntArray(0), IntArray(0), IntArray(0), IntArray(0))
            }
            if (bitPerfect) {
                RustCore.setAutoMixLpf(0)
            }
            return
        }

        // Legacy fallback when native lib isn't present
        val levels = if (settings.eqTenBand) settings.eq10BandLevels else settings.eqBandLevels
        runCatching {
            equalizer?.let { eq ->
                eq.enabled = !bitPerfect && settings.eqEnabled
                val count = eq.numberOfBands.toInt()
                val range = _bandRangeMb.value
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
                bb.enabled = !bitPerfect && settings.eqEnabled && settings.bassBoostStrength > 0
                if (bb.strengthSupported) bb.setStrength(settings.bassBoostStrength.coerceIn(0, 1000).toShort())
            }
        }
        runCatching {
            virtualizer?.let { v ->
                v.enabled = !bitPerfect && settings.eqEnabled && settings.virtualizerStrength > 0
                if (v.strengthSupported) v.setStrength(settings.virtualizerStrength.coerceIn(0, 1000).toShort())
            }
        }
        applyNormalization(currentLoudnessDb, currentExplicitGainDb)
    }

    /**
     * Applies smooth loudness normalization targeting -14 LUFS.
     * - [loudnessDb]: YouTube's reported loudness relative to target (negated internally).
     * - [explicitGainDb]: Local ReplayGain / R128 track gain offset in dB (applied directly).
     */
    fun applyNormalization(loudnessDb: Double?, explicitGainDb: Double? = null) {
        currentLoudnessDb = loudnessDb
        currentExplicitGainDb = explicitGainDb
        if (RustCore.isAvailable) {
            applySettings(lastSettings)
            return
        }
        runCatching {
            loudnessEnhancer?.let { le ->
                val rawDb = explicitGainDb ?: loudnessDb?.let { -it }
                val enabled = !lastSettings.bitPerfectMode && lastSettings.audioNormalization && rawDb != null
                le.enabled = enabled
                if (enabled && rawDb != null) {
                    val targetGainDb = rawDb.coerceIn(-6.0, 6.0)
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
