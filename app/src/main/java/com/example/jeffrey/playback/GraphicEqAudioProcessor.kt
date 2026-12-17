package com.example.jeffrey.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.jeffrey.data.settings.EqBandCount
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * ISO-spaced frequency tables for 5, 10, 15, and 35-band graphic EQ.
 */
object IsoEqFrequencies {
    val BANDS_5 = listOf(60, 230, 910, 3600, 14000)

    val BANDS_10 = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

    val BANDS_15 = listOf(
        25, 40, 63, 100, 160, 250, 400, 630,
        1000, 1600, 2500, 4000, 6300, 10000, 16000,
    )

    val BANDS_35 = listOf(
        20, 25, 31, 40, 50, 63, 80, 100, 125, 160,
        200, 250, 315, 400, 500, 630, 800, 1000, 1250, 1600,
        2000, 2500, 3150, 4000, 5000, 6300, 8000, 10000, 12500, 14000,
        16000, 17500, 18500, 19200, 20000,
    )

    fun frequenciesFor(bandCount: EqBandCount): List<Int> = when (bandCount) {
        EqBandCount.BANDS_5 -> BANDS_5
        EqBandCount.BANDS_10 -> BANDS_10
        EqBandCount.BANDS_15 -> BANDS_15
        EqBandCount.BANDS_35 -> BANDS_35
    }

    fun qFactorFor(bandCount: EqBandCount): Double = when (bandCount) {
        EqBandCount.BANDS_5 -> 1.10
        EqBandCount.BANDS_10 -> 1.41
        EqBandCount.BANDS_15 -> 2.15
        EqBandCount.BANDS_35 -> 4.30
    }
}

/**
 * Real-time multi-band Biquad Peaking Graphic EQ + Preamp Gain + Soft-Knee Headroom Limiter (-0.1 dBFS).
 *
 * - Supports 5, 10, 15, and 35 ISO-spaced bands simultaneously in Direct Form II Transposed.
 * - Supports mono & stereo 16-bit signed PCM and 32-bit float PCM.
 * - Zero-touch bit-exact pass-through when disabled (e.g., Bit-Perfect Mode).
 */
@OptIn(UnstableApi::class)
class GraphicEqAudioProcessor : BaseAudioProcessor() {

    private class FilterBank(
        val b0: DoubleArray,
        val b1: DoubleArray,
        val b2: DoubleArray,
        val a1: DoubleArray,
        val a2: DoubleArray,
        val preampLinear: Double,
        val limiterEnabled: Boolean,
    ) {
        val activeBandCount: Int get() = b0.size
    }

    @Volatile
    private var enabled: Boolean = false

    @Volatile
    private var currentBandCount: EqBandCount = EqBandCount.BANDS_10

    @Volatile
    private var currentGainsDb: FloatArray = FloatArray(10)

    @Volatile
    private var currentPreampDb: Float = 0f

    @Volatile
    private var currentAutoLimiter: Boolean = true

    @Volatile
    private var sampleRateHz: Int = 48000

    @Volatile
    private var filterBank: FilterBank? = null

    // Per-channel biquad delay states [channel][band]
    private var z1: Array<DoubleArray> = emptyArray()
    private var z2: Array<DoubleArray> = emptyArray()

    fun updateConfiguration(
        isEnabled: Boolean,
        bandCount: EqBandCount,
        gainsDb: List<Float>,
        preampDb: Float,
        autoPreampLimiter: Boolean,
    ) {
        enabled = isEnabled
        currentBandCount = bandCount
        currentGainsDb = FloatArray(bandCount.count) { idx -> gainsDb.getOrElse(idx) { 0f } }
        currentPreampDb = preampDb.coerceIn(-12f, 12f)
        currentAutoLimiter = autoPreampLimiter
        rebuildFilterBank()
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.channelCount !in 1..2) {
            return AudioFormat.NOT_SET
        }
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT -> {
                sampleRateHz = inputAudioFormat.sampleRate.coerceAtLeast(8000)
                rebuildFilterBank()
                resetStates(inputAudioFormat.channelCount)
                inputAudioFormat
            }
            else -> AudioFormat.NOT_SET
        }
    }

    override fun onFlush() {
        resetStates(inputAudioFormat.channelCount.coerceIn(1, 2))
    }

    override fun onReset() {
        z1 = emptyArray()
        z2 = emptyArray()
    }

    private fun resetStates(channels: Int) {
        val maxBands = 35
        z1 = Array(channels) { DoubleArray(maxBands) }
        z2 = Array(channels) { DoubleArray(maxBands) }
    }

    private fun rebuildFilterBank() {
        val sr = sampleRateHz.toDouble().coerceAtLeast(8000.0)
        val freqs = IsoEqFrequencies.frequenciesFor(currentBandCount)
        val q = IsoEqFrequencies.qFactorFor(currentBandCount)
        val gains = currentGainsDb

        // Collect only bands with non-zero gain and below Nyquist safety limit
        val activeIndices = mutableListOf<Int>()
        var maxPositiveBoostDb = 0f
        for (i in freqs.indices) {
            val g = gains.getOrElse(i) { 0f }
            if (g > maxPositiveBoostDb) maxPositiveBoostDb = g
            if (abs(g) >= 0.05f && freqs[i] < sr * 0.45) {
                activeIndices.add(i)
            }
        }

        val count = activeIndices.size
        val b0 = DoubleArray(count)
        val b1 = DoubleArray(count)
        val b2 = DoubleArray(count)
        val a1 = DoubleArray(count)
        val a2 = DoubleArray(count)

        for (k in 0 until count) {
            val idx = activeIndices[k]
            val f0 = freqs[idx].toDouble()
            val gainDb = gains[idx].toDouble()
            val a = 10.0.pow(gainDb / 40.0)
            val omega = 2.0 * PI * f0 / sr
            val sinW = sin(omega)
            val cosW = cos(omega)
            val alpha = sinW / (2.0 * q)

            val rawB0 = 1.0 + alpha * a
            val rawB1 = -2.0 * cosW
            val rawB2 = 1.0 - alpha * a
            val rawA0 = 1.0 + alpha / a
            val rawA1 = -2.0 * cosW
            val rawA2 = 1.0 - alpha / a

            b0[k] = rawB0 / rawA0
            b1[k] = rawB1 / rawA0
            b2[k] = rawB2 / rawA0
            a1[k] = rawA1 / rawA0
            a2[k] = rawA2 / rawA0
        }

        // Auto-preamp gently offsets heavy positive EQ boosts to preserve dynamic headroom
        val effectivePreampDb = if (currentAutoLimiter && maxPositiveBoostDb > 1.5f) {
            currentPreampDb - (maxPositiveBoostDb * 0.40f)
        } else {
            currentPreampDb
        }
        val preampLinear = 10.0.pow(effectivePreampDb / 20.0)

        filterBank = FilterBank(
            b0 = b0,
            b1 = b1,
            b2 = b2,
            a1 = a1,
            a2 = a2,
            preampLinear = preampLinear,
            limiterEnabled = currentAutoLimiter,
        )
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        val bank = filterBank
        if (!enabled || bank == null || (bank.activeBandCount == 0 && abs(bank.preampLinear - 1.0) < 0.001)) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val channels = inputAudioFormat.channelCount
        if (z1.size != channels) resetStates(channels)

        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> processPcm16(inputBuffer, outputBuffer, channels, bank)
            C.ENCODING_PCM_FLOAT -> processPcmFloat(inputBuffer, outputBuffer, channels, bank)
            else -> outputBuffer.put(inputBuffer)
        }
        outputBuffer.flip()
    }

    private fun processPcm16(
        input: ByteBuffer,
        output: ByteBuffer,
        channels: Int,
        bank: FilterBank,
    ) {
        val bytesPerFrame = channels * 2
        while (input.remaining() >= bytesPerFrame) {
            for (ch in 0 until channels) {
                val sample = input.short.toDouble() / 32768.0
                val processed = processSample(sample, ch, bank)
                val pcm = (processed * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
                output.putShort(pcm)
            }
        }
        while (input.hasRemaining()) {
            output.put(input.get())
        }
    }

    private fun processPcmFloat(
        input: ByteBuffer,
        output: ByteBuffer,
        channels: Int,
        bank: FilterBank,
    ) {
        val bytesPerFrame = channels * 4
        while (input.remaining() >= bytesPerFrame) {
            for (ch in 0 until channels) {
                val sample = input.float.toDouble()
                val processed = processSample(sample, ch, bank)
                output.putFloat(processed.toFloat())
            }
        }
        while (input.hasRemaining()) {
            output.put(input.get())
        }
    }

    private fun processSample(inputSample: Double, channel: Int, bank: FilterBank): Double {
        var x = inputSample * bank.preampLinear
        val chZ1 = z1[channel]
        val chZ2 = z2[channel]
        val n = bank.activeBandCount

        for (i in 0 until n) {
            val y = bank.b0[i] * x + chZ1[i]
            chZ1[i] = bank.b1[i] * x - bank.a1[i] * y + chZ2[i]
            chZ2[i] = bank.b2[i] * x - bank.a2[i] * y
            x = y
        }

        // Soft-knee headroom limiter with ceiling at -0.1 dBFS (~0.98855)
        return if (bank.limiterEnabled) {
            val ceiling = 0.98855
            val knee = 0.86
            val mag = abs(x)
            if (mag <= knee) {
                x
            } else {
                val headroom = ceiling - knee
                val excess = (mag - knee) / headroom
                val limited = knee + headroom * tanh(excess)
                if (x >= 0.0) limited else -limited
            }
        } else {
            x.coerceIn(-1.0, 1.0)
        }
    }
}
