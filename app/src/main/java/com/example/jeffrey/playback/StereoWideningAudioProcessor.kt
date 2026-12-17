package com.example.jeffrey.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.tanh

/**
 * Custom Media3 PCM AudioProcessor implementing Mid/Side Stereo Widening.
 *
 * - Safe for mono & non-stereo streams (bypasses automatically when channelCount != 2).
 * - Supports both 16-bit signed PCM and 32-bit float PCM.
 * - Uses a transparent soft-knee limiter above 0.85 full-scale to prevent clipping at wide settings.
 */
@OptIn(UnstableApi::class)
class StereoWideningAudioProcessor : BaseAudioProcessor() {

    @Volatile
    var enabled: Boolean = false

    @Volatile
    var widthFactor: Float = 1.0f // 0.0 (Mono) .. 1.0 (Normal) .. 2.0 (Extra Wide)

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        // Only process stereo 16-bit or float PCM; bypass mono/multichannel safely
        if (inputAudioFormat.channelCount != 2) {
            return AudioFormat.NOT_SET
        }
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT -> inputAudioFormat
            else -> AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        val isActive = enabled
        val width = widthFactor.coerceIn(0f, 2f)

        // Fast pass-through when disabled or neutral width (1.0x)
        if (!isActive || abs(width - 1.0f) < 0.001f) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> processPcm16(inputBuffer, outputBuffer, width)
            C.ENCODING_PCM_FLOAT -> processPcmFloat(inputBuffer, outputBuffer, width)
            else -> outputBuffer.put(inputBuffer)
        }
        outputBuffer.flip()
    }

    private fun processPcm16(input: ByteBuffer, output: ByteBuffer, width: Float) {
        while (input.remaining() >= 4) {
            val l = input.short.toFloat() / 32768f
            val r = input.short.toFloat() / 32768f

            val mid = (l + r) * 0.5f
            val side = (l - r) * 0.5f * width

            val outL = softLimit(mid + side)
            val outR = softLimit(mid - side)

            output.putShort((outL * 32767f).toInt().coerceIn(-32768, 32767).toShort())
            output.putShort((outR * 32767f).toInt().coerceIn(-32768, 32767).toShort())
        }
        // Copy any trailing partial bytes safely
        while (input.hasRemaining()) {
            output.put(input.get())
        }
    }

    private fun processPcmFloat(input: ByteBuffer, output: ByteBuffer, width: Float) {
        while (input.remaining() >= 8) {
            val l = input.float
            val r = input.float

            val mid = (l + r) * 0.5f
            val side = (l - r) * 0.5f * width

            output.putFloat(softLimit(mid + side))
            output.putFloat(softLimit(mid - side))
        }
        while (input.hasRemaining()) {
            output.put(input.get())
        }
    }

    /**
     * Transparent below 0.85, smoothly soft-clips peaks into [-1.0, 1.0] above 0.85.
     */
    private fun softLimit(sample: Float): Float {
        val threshold = 0.85f
        val magnitude = abs(sample)
        if (magnitude <= threshold) return sample
        val headroom = 1.0f - threshold
        val excess = (magnitude - threshold) / headroom
        val limited = threshold + headroom * tanh(excess.toDouble()).toFloat()
        return if (sample >= 0f) limited else -limited
    }
}
