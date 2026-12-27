package com.aria.music.playback

import android.content.Context
import android.graphics.Bitmap
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import androidx.core.content.getSystemService
import com.aria.music.constants.AudioQuality
import com.aria.music.models.MediaMetadata
import com.aria.music.nativecore.RustCore
import com.aria.music.youtube.YTPlayerUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class AcousticVerdict(val label: String, val summary: String) {
    TRUE_LOSSLESS(
        "True Lossless",
        "Natural ultrasonic extension with no artificial brickwall shelf.",
    ),
    HIGH_QUALITY(
        "High Quality Lossy",
        "Healthy frequency response consistent with modern Opus/AAC encoding.",
    ),
    SUSPECTED_UPSCALED(
        "Suspected Upscaled",
        "Container claims lossless, but spectrum cuts off early like a lossy transcode.",
    ),
    TRANSCODED_LOW(
        "Low-Cutoff / Transcoded",
        "Energy drops sharply below 15.5 kHz, indicating heavy compression or older source.",
    ),
}

data class AcousticAuditResult(
    val trackTitle: String,
    val codec: String,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val bitrateKbps: Int,
    val channels: Int,
    val analyzedStartSec: Float,
    val analyzedDurationSec: Float,
    val estimatedCutoffHz: Int,
    val dynamicRangeDb: Float,
    val verdict: AcousticVerdict,
    val usedRustFft: Boolean,
    val spectrogramBitmap: Bitmap,
)

/**
 * Bounded 20-second Spek-style acoustic quality auditor inspired by ArchiveTune's
 * SpectrogramGenerator.kt. Uses MediaExtractor + MediaCodec PCM decoding strictly on
 * Dispatchers.IO and feeds 1024-pt Hann windows into Aria's zero-alloc Rust FFT core.
 */
@Singleton
class AcousticAuditor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val stateBus: PlaybackStateBus,
) {
    private companion object {
        const val FFT_SIZE = 1024
        const val SPEC_ROWS = 256
        const val MAX_COLUMNS = 120
        const val MAX_WINDOW_US = 20_000_000L // Bounded 20s window
        const val CODEC_TIMEOUT_US = 10_000L
        const val MAX_DECODE_ITERATIONS = 4_000
    }

    suspend fun analyze(
        track: MediaMetadata,
        audioQuality: AudioQuality,
        onProgress: (Float) -> Unit = {},
    ): Result<AcousticAuditResult> = withContext(Dispatchers.IO) {
        runCatching {
            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            try {
                // 1. Open local URI directly or reuse active/fresh HTTP stream URL
                if (!track.localUri.isNullOrBlank()) {
                    extractor.setDataSource(context, Uri.parse(track.localUri), null)
                } else {
                    val cached = stateBus.getResolvedSource(track.id)
                    if (cached != null) {
                        extractor.setDataSource(cached.url, cached.headers)
                    } else {
                        val cm = context.getSystemService<ConnectivityManager>()
                            ?: error("Network service unavailable")
                        val resolved = YTPlayerUtils.playerResponseForPlayback(
                            videoId = track.id,
                            audioQuality = audioQuality,
                            connectivityManager = cm,
                        ).getOrThrow()
                        stateBus.recordResolvedSource(track.id, resolved.streamUrl, resolved.streamHeaders)
                        extractor.setDataSource(resolved.streamUrl, resolved.streamHeaders)
                    }
                }

                // 2. Locate first audio track
                var audioTrackIdx = -1
                var format: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        audioTrackIdx = i
                        format = fmt
                        break
                    }
                }
                if (audioTrackIdx < 0 || format == null) {
                    error("No decodable audio stream found")
                }
                extractor.selectTrack(audioTrackIdx)

                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8_000)
                } else 48_000
                val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                } else 2
                val bitrateKbps = if (format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                    (format.getInteger(MediaFormat.KEY_BIT_RATE) / 1000).coerceAtLeast(0)
                } else (stateBus.getStats(track.id)?.bitrateKbps ?: 0)
                val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                    format.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(0L)
                } else (track.duration.toLong() * 1_000_000L)
                val bitDepth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                    format.containsKey(MediaFormat.KEY_PCM_ENCODING)
                ) {
                    when (format.getInteger(MediaFormat.KEY_PCM_ENCODING)) {
                        AudioFormat.ENCODING_PCM_FLOAT -> 32
                        AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
                        AudioFormat.ENCODING_PCM_8BIT -> 8
                        else -> 16
                    }
                } else 16

                // Skip quiet intro if track is long enough
                val startUs = if (durationUs > 45_000_000L) (durationUs * 0.15).toLong() else 0L
                if (startUs > 0L) {
                    extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                }
                val windowUs = if (durationUs > 0L) min(MAX_WINDOW_US, max(4_000_000L, durationUs - startUs)) else MAX_WINDOW_US
                val endUs = startUs + windowUs
                val targetSamplesTotal = ((windowUs / 1_000_000.0) * sampleRate).toLong().coerceAtLeast(FFT_SIZE.toLong())
                val hopSamples = (targetSamplesTotal / MAX_COLUMNS).toInt().coerceAtLeast(FFT_SIZE)

                // 3. Configure MediaCodec PCM decoder
                codec = MediaCodec.createDecoderByType(mime).apply {
                    configure(format, null, null, 0)
                    start()
                }

                val columns = ArrayList<FloatArray>(MAX_COLUMNS)
                val monoWindow = FloatArray(FFT_SIZE)
                var windowFill = 0
                var samplesSinceLastHop = 0
                var inputDone = false
                var outputDone = false
                var decodedSamples = 0L
                var sumSq = 0.0
                var peakAbs = 0f
                val info = MediaCodec.BufferInfo()
                var usedRust = false
                var iter = 0

                while (!outputDone && columns.size < MAX_COLUMNS && iter++ < MAX_DECODE_ITERATIONS) {
                    currentCoroutineContext().ensureActive()

                    if (!inputDone) {
                        val inIdx = codec.dequeueInputBuffer(CODEC_TIMEOUT_US)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                val sampleTime = extractor.sampleTime
                                val size = extractor.readSampleData(inBuf, 0)
                                if (size < 0 || (sampleTime > endUs && sampleTime > 0L)) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    inputDone = true
                                } else {
                                    codec.queueInputBuffer(inIdx, 0, size, max(0L, sampleTime), 0)
                                    extractor.advance()
                                }
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, CODEC_TIMEOUT_US)
                    if (outIdx >= 0) {
                        try {
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                            if (info.size > 0) {
                                val outBuf = codec.getOutputBuffer(outIdx)
                                if (outBuf != null) {
                                    outBuf.position(info.offset)
                                    outBuf.limit(info.offset + info.size)
                                    outBuf.order(ByteOrder.LITTLE_ENDIAN)
                                    val shorts = outBuf.asShortBuffer()
                                    val frameCount = shorts.remaining() / channels
                                    for (f in 0 until frameCount) {
                                        var mono = 0f
                                        for (c in 0 until channels) {
                                            mono += shorts.get() / 32768f
                                        }
                                        mono /= channels.toFloat()
                                        sumSq += (mono * mono).toDouble()
                                        val ab = kotlin.math.abs(mono)
                                        if (ab > peakAbs) peakAbs = ab
                                        decodedSamples++

                                        if (windowFill < FFT_SIZE) {
                                            monoWindow[windowFill++] = mono
                                        }
                                        samplesSinceLastHop++
                                        if (samplesSinceLastHop >= hopSamples && windowFill == FFT_SIZE && columns.size < MAX_COLUMNS) {
                                            val colDb = FloatArray(SPEC_ROWS)
                                            if (RustCore.computeSpectrogramColumn(monoWindow, colDb)) {
                                                usedRust = true
                                            } else {
                                                computeKotlinSpectrogramColumn(monoWindow, colDb)
                                            }
                                            columns.add(colDb)
                                            windowFill = 0
                                            samplesSinceLastHop = 0
                                            onProgress(columns.size.toFloat() / MAX_COLUMNS.toFloat())
                                        }
                                    }
                                }
                            }
                        } finally {
                            codec.releaseOutputBuffer(outIdx, false)
                        }
                    }
                }

                if (columns.size < 4) {
                    error("Insufficient decoded audio frames to build spectrogram")
                }

                val rms = sqrt((sumSq / max(1L, decodedSamples)).toFloat()).coerceAtLeast(1e-5f)
                val crestDb = (20f * log10((peakAbs.coerceAtLeast(1e-5f) / rms))).coerceIn(0f, 36f)

                val codecLabel = when {
                    mime.contains("flac", true) -> "FLAC"
                    mime.contains("opus", true) -> "OPUS"
                    mime.contains("mp4a", true) || mime.contains("aac", true) -> "AAC"
                    mime.contains("mpeg", true) -> "MP3"
                    mime.contains("vorbis", true) -> "VORBIS"
                    mime.contains("alac", true) -> "ALAC"
                    mime.contains("raw", true) || mime.contains("pcm", true) -> "WAV"
                    else -> mime.substringAfter('/').uppercase()
                }
                val isLosslessCodec = codecLabel in setOf("FLAC", "WAV", "ALAC")
                val nyquistHz = sampleRate / 2
                val cutoffHz = estimateCutoffHz(columns, nyquistHz)
                val verdict = when {
                    isLosslessCodec && cutoffHz >= 19_500 -> AcousticVerdict.TRUE_LOSSLESS
                    isLosslessCodec && cutoffHz < 18_500 -> AcousticVerdict.SUSPECTED_UPSCALED
                    cutoffHz >= 16_500 -> AcousticVerdict.HIGH_QUALITY
                    else -> AcousticVerdict.TRANSCODED_LOW
                }

                val bitmap = renderSpectrogramBitmap(columns)
                AcousticAuditResult(
                    trackTitle = track.title,
                    codec = codecLabel,
                    sampleRateHz = sampleRate,
                    bitDepth = bitDepth,
                    bitrateKbps = bitrateKbps,
                    channels = channels,
                    analyzedStartSec = startUs / 1_000_000f,
                    analyzedDurationSec = decodedSamples.toFloat() / sampleRate.toFloat(),
                    estimatedCutoffHz = cutoffHz,
                    dynamicRangeDb = crestDb,
                    verdict = verdict,
                    usedRustFft = usedRust,
                    spectrogramBitmap = bitmap,
                )
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
            }
        }
    }

    /** Estimates effective high-frequency cutoff walking downward from Nyquist across columns. */
    private fun estimateCutoffHz(columns: List<FloatArray>, nyquistHz: Int): Int {
        val colCount = columns.size
        val activeDb = FloatArray(colCount)
        var maxRowAboveFloor = 0
        for (row in SPEC_ROWS - 1 downTo 8) {
            for (c in 0 until colCount) activeDb[c] = columns[c][row]
            activeDb.sort()
            // 85th percentile resists isolated clicks/cymbals while catching sustained brickwalls
            val p85 = activeDb[(colCount * 0.85f).toInt().coerceIn(0, colCount - 1)]
            if (p85 > -82f) {
                maxRowAboveFloor = row
                break
            }
        }
        return ((maxRowAboveFloor.toFloat() / (SPEC_ROWS - 1).toFloat()) * nyquistHz).toInt()
    }

    private fun renderSpectrogramBitmap(columns: List<FloatArray>): Bitmap {
        val width = columns.size
        val height = SPEC_ROWS
        val pixels = IntArray(width * height)
        for (x in 0 until width) {
            val col = columns[x]
            for (row in 0 until height) {
                val y = height - 1 - row // High frequencies at top, bass at bottom
                val db = col[row]
                val norm = ((db + 100f) / 92f).coerceIn(0f, 1f)
                pixels[y * width + x] = infernoColor(norm)
            }
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    /** Perceptual scientific Spek/Inferno color ramp: black -> indigo -> magenta -> amber -> white. */
    private fun infernoColor(t: Float): Int {
        val v = t.coerceIn(0f, 1f)
        val r: Int
        val g: Int
        val b: Int
        when {
            v < 0.25f -> {
                val k = v / 0.25f
                r = (k * 42).toInt()
                g = (k * 10).toInt()
                b = (8 + k * 88).toInt()
            }
            v < 0.50f -> {
                val k = (v - 0.25f) / 0.25f
                r = (42 + k * 116).toInt()
                g = (10 + k * 24).toInt()
                b = (96 + k * 34).toInt()
            }
            v < 0.78f -> {
                val k = (v - 0.50f) / 0.28f
                r = (158 + k * 88).toInt()
                g = (34 + k * 116).toInt()
                b = (130 - k * 96).toInt()
            }
            else -> {
                val k = (v - 0.78f) / 0.22f
                r = (246 + k * 9).toInt()
                g = (150 + k * 98).toInt()
                b = (34 + k * 168).toInt()
            }
        }
        return (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)
    }

    /** Lightweight Kotlin fallback radix-2 FFT when `libaria_core.so` is unavailable. */
    private fun computeKotlinSpectrogramColumn(samples: FloatArray, outDb: FloatArray) {
        val re = FloatArray(FFT_SIZE)
        val im = FloatArray(FFT_SIZE)
        for (i in 0 until FFT_SIZE) {
            val w = 0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))
            re[i] = (samples[i] * w).toFloat()
        }
        var j = 0
        for (i in 1 until FFT_SIZE) {
            var bit = FFT_SIZE shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
            }
        }
        var len = 2
        while (len <= FFT_SIZE) {
            val half = len shr 1
            val ang = -2.0 * PI / len
            val wLenR = cos(ang).toFloat()
            val wLenI = sin(ang).toFloat()
            var start = 0
            while (start < FFT_SIZE) {
                var wr = 1f
                var wi = 0f
                for (k in 0 until half) {
                    val uR = re[start + k]
                    val uI = im[start + k]
                    val vR = re[start + k + half] * wr - im[start + k + half] * wi
                    val vI = re[start + k + half] * wi + im[start + k + half] * wr
                    re[start + k] = uR + vR
                    im[start + k] = uI + vI
                    re[start + k + half] = uR - vR
                    im[start + k + half] = uI - vI
                    val nwr = wr * wLenR - wi * wLenI
                    wi = wr * wLenI + wi * wLenR
                    wr = nwr
                }
                start += len
            }
            len = len shl 1
        }
        val halfFft = FFT_SIZE / 2
        val scale = 1f / (FFT_SIZE * 0.25f)
        for (r in outDb.indices) {
            val lo = (r * halfFft) / outDb.size
            val hi = max(lo + 1, ((r + 1) * halfFft) / outDb.size).coerceAtMost(halfFft)
            var maxM = 0f
            for (k in lo until hi) {
                val m = sqrt(re[k] * re[k] + im[k] * im[k]) * scale
                if (m > maxM) maxM = m
            }
            outDb[r] = (20f * log10(maxM.coerceAtLeast(1e-6f))).coerceIn(-110f, 0f)
        }
    }
}
