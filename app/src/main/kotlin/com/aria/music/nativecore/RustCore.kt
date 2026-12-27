package com.aria.music.nativecore

import java.nio.ByteBuffer
import timber.log.Timber

/**
 * Bridge to Aria's native Rust processing core (`libaria_core.so`).
 * All heavy DSP (5/10-band RBJ biquad EQ, bass shelf, M/S spatializer, BS.2B crossfeed,
 * Schroeder room reverb, AutoMix LPF sweep, Bit-Perfect bypass, smooth loudness normalization,
 * soft-knee tanh limiter, radix-2 FFT + 1024-pt Spek spectrogram) and artwork palette extraction
 * run off the JVM heap with zero GC allocations.
 */
object RustCore {
    val isAvailable: Boolean = runCatching {
        System.loadLibrary("aria_core")
        true
    }.onFailure { err ->
        Timber.tag("RustCore").w(err, "Native libaria_core unavailable; using Kotlin fallback")
    }.getOrDefault(false)

    @JvmStatic
    private external fun nativeSetDspParams(
        enabled: Boolean,
        bandLevelsMb: IntArray,
        bassBoost: Int,
        virtualizer: Int,
        normGainMb: Int,
    )

    @JvmStatic
    private external fun nativeSetDspExtendedParams(
        enabled: Boolean,
        bandCount: Int,
        bandLevelsMb: IntArray,
        bassBoost: Int,
        virtualizer: Int,
        reverb: Int,
        normGainMb: Int,
        bitPerfect: Boolean,
        crossfeedMode: Int,
        crossfeedAngleDeg: Int,
    )

    @JvmStatic
    private external fun nativeSetAutoMixLpf(cutoffHz: Int)

    @JvmStatic
    private external fun nativeSetReverb(reverb: Int)

    @JvmStatic
    private external fun nativeResetDsp()

    @JvmStatic
    private external fun nativeProcessPcm16(
        buffer: ByteBuffer,
        byteLength: Int,
        sampleRate: Int,
        channels: Int,
    )

    @JvmStatic
    private external fun nativeGetRms(): Float

    @JvmStatic
    private external fun nativeGetPeak(): Float

    @JvmStatic
    private external fun nativeEvaluateEqCurve(
        bandLevelsMb: IntArray,
        bassBoost: Int,
        sampleRate: Int,
        outDb: FloatArray,
    )

    @JvmStatic
    private external fun nativeEvaluateEqCurveEx(
        bandCount: Int,
        bandLevelsMb: IntArray,
        bassBoost: Int,
        sampleRate: Int,
        outDb: FloatArray,
    )

    @JvmStatic
    private external fun nativeComputeSpectrum(outBins: FloatArray)

    @JvmStatic
    private external fun nativeComputeSpectrogramColumn(
        samples: FloatArray,
        outDb: FloatArray,
    ): Boolean

    @JvmStatic
    private external fun nativeExtractPalette(
        argbPixels: IntArray,
        outPalette: IntArray,
    ): Boolean

    @JvmStatic
    private external fun nativeSetProFx(
        eightDSpeed: Int,
        stageWidthPct: Int,
        tubeWarmth: Int,
        compAmount: Int,
    )

    @JvmStatic
    private external fun nativeSetParametricEq(
        enabled: Boolean,
        preampCb: Int,
        count: Int,
        types: IntArray,
        freqs: IntArray,
        gainsCb: IntArray,
        qX100: IntArray,
    )

    @JvmStatic
    private external fun nativeGetStereoMeters(outMeters: FloatArray): Boolean

    fun setDspParams(
        enabled: Boolean,
        bandLevelsMb: IntArray,
        bassBoost: Int,
        virtualizer: Int,
        normGainMb: Int,
    ) {
        if (!isAvailable) return
        val five = if (bandLevelsMb.size == 5) bandLevelsMb else IntArray(5) { bandLevelsMb.getOrElse(it) { 0 } }
        nativeSetDspParams(enabled, five, bassBoost, virtualizer, normGainMb)
    }

    fun setDspExtendedParams(
        enabled: Boolean,
        bandCount: Int,
        bandLevelsMb: IntArray,
        bassBoost: Int,
        virtualizer: Int,
        reverb: Int,
        normGainMb: Int,
        bitPerfect: Boolean,
        crossfeedMode: Int,
        crossfeedAngleDeg: Int,
    ) {
        if (!isAvailable) return
        val clampedCount = if (bandCount >= 10) 10 else 5
        val clampedBands = IntArray(clampedCount) { idx ->
            bandLevelsMb.getOrElse(idx) { 0 }.coerceIn(-1500, 1500)
        }
        nativeSetDspExtendedParams(
            enabled = enabled,
            bandCount = clampedCount,
            bandLevelsMb = clampedBands,
            bassBoost = bassBoost.coerceIn(0, 1000),
            virtualizer = virtualizer.coerceIn(0, 1000),
            reverb = reverb.coerceIn(0, 1000),
            normGainMb = normGainMb.coerceIn(-600, 600),
            bitPerfect = bitPerfect,
            crossfeedMode = crossfeedMode.coerceIn(0, 4),
            crossfeedAngleDeg = crossfeedAngleDeg.coerceIn(30, 180),
        )
    }

    fun setAutoMixLpf(cutoffHz: Int) {
        if (!isAvailable) return
        nativeSetAutoMixLpf(if (cutoffHz <= 0) 0 else cutoffHz.coerceIn(150, 20_000))
    }

    fun setReverb(strength: Int) {
        if (!isAvailable) return
        nativeSetReverb(strength.coerceIn(0, 1000))
    }

    fun resetDsp() {
        if (!isAvailable) return
        nativeResetDsp()
    }

    fun processPcm16(buffer: ByteBuffer, byteLength: Int, sampleRate: Int, channels: Int) {
        if (!isAvailable || !buffer.isDirect || byteLength <= 0) return
        nativeProcessPcm16(buffer, byteLength, sampleRate, channels)
    }

    fun getRms(): Float = if (isAvailable) nativeGetRms() else 0f

    fun getPeak(): Float = if (isAvailable) nativeGetPeak() else 0f

    fun evaluateEqCurve(bandLevelsMb: IntArray, bassBoost: Int, sampleRate: Int = 48_000, pointCount: Int = 48): FloatArray? {
        if (!isAvailable) return null
        val five = if (bandLevelsMb.size == 5) bandLevelsMb else IntArray(5) { bandLevelsMb.getOrElse(it) { 0 } }
        val out = FloatArray(pointCount.coerceIn(16, 256))
        nativeEvaluateEqCurve(five, bassBoost.coerceIn(0, 1000), sampleRate.coerceAtLeast(8_000), out)
        return out
    }

    fun evaluateEqCurveEx(
        bandCount: Int,
        bandLevelsMb: IntArray,
        bassBoost: Int,
        sampleRate: Int = 48_000,
        pointCount: Int = 48,
    ): FloatArray? {
        if (!isAvailable) return null
        val clampedCount = if (bandCount >= 10) 10 else 5
        val clampedBands = IntArray(clampedCount) { bandLevelsMb.getOrElse(it) { 0 }.coerceIn(-1500, 1500) }
        val out = FloatArray(pointCount.coerceIn(16, 256))
        nativeEvaluateEqCurveEx(clampedCount, clampedBands, bassBoost.coerceIn(0, 1000), sampleRate.coerceAtLeast(8_000), out)
        return out
    }

    fun computeSpectrum(bins: FloatArray): Boolean {
        if (!isAvailable || bins.isEmpty() || bins.size > 32) return false
        nativeComputeSpectrum(bins)
        return true
    }

    /** Computes one 1024-pt Hann-windowed FFT spectrogram column in dB (-110..0). */
    fun computeSpectrogramColumn(samples: FloatArray, outDb: FloatArray): Boolean {
        if (!isAvailable || samples.isEmpty() || samples.size > 1024 || outDb.isEmpty() || outDb.size > 512) return false
        return nativeComputeSpectrogramColumn(samples, outDb)
    }

    /** Returns `[primary, secondary, tertiary, deepBg, midBg, isGrayscale]` ARGB ints or null. */
    fun extractArtworkPalette(argbPixels: IntArray): IntArray? {
        if (!isAvailable || argbPixels.isEmpty()) return null
        val out = IntArray(6)
        return if (nativeExtractPalette(argbPixels, out)) out else null
    }

    /** Sora Wave 2: 8D orbit speed (0..1000), stereo stage width (0..200%), tube warmth & RMS compressor (0..1000). */
    fun setProFx(
        eightDSpeed: Int,
        stageWidthPct: Int,
        tubeWarmth: Int,
        compAmount: Int,
    ) {
        if (!isAvailable) return
        nativeSetProFx(
            eightDSpeed = eightDSpeed.coerceIn(0, 1000),
            stageWidthPct = stageWidthPct.coerceIn(0, 200),
            tubeWarmth = tubeWarmth.coerceIn(0, 1000),
            compAmount = compAmount.coerceIn(0, 1000),
        )
    }

    /** Sora Wave 2: up to 10 arbitrary AutoEQ / Parametric EQ biquad bands. */
    fun setParametricEq(
        enabled: Boolean,
        preampCb: Int,
        types: IntArray,
        freqs: IntArray,
        gainsCb: IntArray,
        qX100: IntArray,
    ) {
        if (!isAvailable) return
        val n = minOf(types.size, freqs.size, gainsCb.size, qX100.size, 10)
        if (n <= 0) {
            nativeSetParametricEq(false, 0, 0, IntArray(0), IntArray(0), IntArray(0), IntArray(0))
            return
        }
        nativeSetParametricEq(
            enabled = enabled,
            preampCb = preampCb.coerceIn(-180, 120),
            count = n,
            types = types,
            freqs = freqs,
            gainsCb = gainsCb,
            qX100 = qX100,
        )
    }

    /** Writes `[rmsL, rmsR, peakL, peakR]` (0..1) with zero allocations. */
    fun getStereoMeters(outMeters: FloatArray): Boolean {
        if (!isAvailable || outMeters.size < 4) return false
        return nativeGetStereoMeters(outMeters)
    }
}
