package com.example.jeffrey.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicInteger

/**
 * Zero-latency, read-only ExoPlayer AudioProcessor for real-time audio visualization.
 *
 * - 100% Bit-Perfect safe: passes ALL PCM bytes through completely unmodified.
 * - Zero allocations on the audio thread: copies downmixed mono samples into a pre-allocated
 *   power-of-two lock-free ring buffer.
 * - Supports 16-bit PCM, 24-bit PCM, 32-bit PCM, and 32-bit Float PCM gracefully.
 */
@OptIn(UnstableApi::class)
class AudioVisualizerProcessor : BaseAudioProcessor() {

    companion object {
        private const val RING_CAPACITY = 4096 // Power of two for fast bitmasking
        private const val RING_MASK = RING_CAPACITY - 1
    }

    private val ringBuffer = FloatArray(RING_CAPACITY)
    private val writeIndex = AtomicInteger(0)

    @Volatile
    var currentSampleRateHz: Int = 48000
        private set

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.channelCount <= 0) {
            return AudioFormat.NOT_SET
        }
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT,
            C.ENCODING_PCM_24BIT,
            C.ENCODING_PCM_32BIT,
            C.ENCODING_PCM_FLOAT,
            -> {
                currentSampleRateHz = inputAudioFormat.sampleRate.coerceAtLeast(8000)
                inputAudioFormat
            }
            else -> AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val startPos = inputBuffer.position()
        val endPos = inputBuffer.limit()
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val encoding = inputAudioFormat.encoding

        // 1. Tap samples into lock-free ring buffer without mutating inputBuffer's bytes
        tapSamplesZeroAlloc(inputBuffer, startPos, endPos, channels, encoding)

        // 2. Pass original PCM bytes through completely untouched (Bit-Perfect safe)
        val outputBuffer = replaceOutputBuffer(remaining)
        outputBuffer.put(inputBuffer)
        outputBuffer.flip()
    }

    private fun tapSamplesZeroAlloc(
        buf: ByteBuffer,
        startPos: Int,
        endPos: Int,
        channels: Int,
        encoding: Int,
    ) {
        var idx = writeIndex.get()
        val invChannels = 1f / channels.toFloat()

        when (encoding) {
            C.ENCODING_PCM_16BIT -> {
                val frameBytes = channels * 2
                var pos = startPos
                while (pos + frameBytes <= endPos) {
                    var sum = 0f
                    var chOff = pos
                    for (c in 0 until channels) {
                        sum += buf.getShort(chOff).toFloat() / 32768f
                        chOff += 2
                    }
                    ringBuffer[idx and RING_MASK] = sum * invChannels
                    idx++
                    pos += frameBytes
                }
            }

            C.ENCODING_PCM_24BIT -> {
                val frameBytes = channels * 3
                var pos = startPos
                while (pos + frameBytes <= endPos) {
                    var sum = 0f
                    var chOff = pos
                    for (c in 0 until channels) {
                        val b0 = buf.get(chOff).toInt() and 0xFF
                        val b1 = buf.get(chOff + 1).toInt() and 0xFF
                        val b2 = buf.get(chOff + 2).toInt() // sign-extended MSB
                        val sample24 = (b2 shl 16) or (b1 shl 8) or b0
                        sum += sample24.toFloat() / 8388608f
                        chOff += 3
                    }
                    ringBuffer[idx and RING_MASK] = sum * invChannels
                    idx++
                    pos += frameBytes
                }
            }

            C.ENCODING_PCM_32BIT -> {
                val frameBytes = channels * 4
                var pos = startPos
                while (pos + frameBytes <= endPos) {
                    var sum = 0f
                    var chOff = pos
                    for (c in 0 until channels) {
                        sum += buf.getInt(chOff).toFloat() / 2147483648f
                        chOff += 4
                    }
                    ringBuffer[idx and RING_MASK] = sum * invChannels
                    idx++
                    pos += frameBytes
                }
            }

            C.ENCODING_PCM_FLOAT -> {
                val frameBytes = channels * 4
                var pos = startPos
                while (pos + frameBytes <= endPos) {
                    var sum = 0f
                    var chOff = pos
                    for (c in 0 until channels) {
                        sum += buf.getFloat(chOff)
                        chOff += 4
                    }
                    ringBuffer[idx and RING_MASK] = (sum * invChannels).coerceIn(-1f, 1f)
                    idx++
                    pos += frameBytes
                }
            }
        }

        writeIndex.lazySet(idx)
    }

    /**
     * Copies the latest [dest].size mono samples from the lock-free ring buffer into [dest].
     * Returns the current audio sample rate in Hz.
     */
    fun copyLatestSamples(dest: FloatArray): Int {
        val count = dest.size.coerceAtMost(RING_CAPACITY)
        val head = writeIndex.get()
        val start = head - count
        for (i in 0 until count) {
            dest[i] = ringBuffer[(start + i) and RING_MASK]
        }
        return currentSampleRateHz
    }
}
