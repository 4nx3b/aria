package com.aria.music.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.aria.music.nativecore.RustCore
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Zero-copy, zero-allocation Media3 AudioProcessor forwarding interleaved 16-bit PCM
 * straight into Aria's Rust DSP engine (`libaria_core.so`) via a DirectByteBuffer.
 */
@UnstableApi
class RustDspAudioProcessor : BaseAudioProcessor() {
    private var sampleRate: Int = 48_000
    private var channelCount: Int = 2

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (!RustCore.isAvailable) return AudioFormat.NOT_SET
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioFormat.NOT_SET
        }
        if (inputAudioFormat.channelCount !in 1..2) {
            return AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        // BaseAudioProcessor.replaceOutputBuffer returns a reusable direct ByteBuffer (native order).
        val out = replaceOutputBuffer(remaining)
        out.order(ByteOrder.nativeOrder())
        out.put(inputBuffer)
        out.flip()

        if (out.isDirect && RustCore.isAvailable) {
            RustCore.processPcm16(out, remaining, sampleRate, channelCount)
        }
    }

    override fun onFlush() {
        RustCore.resetDsp()
    }

    override fun onReset() {
        RustCore.resetDsp()
    }
}
