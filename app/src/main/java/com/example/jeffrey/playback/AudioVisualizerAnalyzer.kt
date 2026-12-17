package com.example.jeffrey.playback

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class VisualizerFrame(
    val bands: FloatArray = FloatArray(BAR_COUNT),
    val peaks: FloatArray = FloatArray(BAR_COUNT),
    val rms: Float = 0f,
    val beatImpulse: Float = 0f,
    val frameCounter: Long = 0L,
) {
    companion object {
        const val BAR_COUNT = 28
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VisualizerFrame) return false
        return frameCounter == other.frameCounter && rms == other.rms && beatImpulse == other.beatImpulse
    }

    override fun hashCode(): Int {
        var result = frameCounter.hashCode()
        result = 31 * result + rms.hashCode()
        result = 31 * result + beatImpulse.hashCode()
        return result
    }
}

/**
 * Lightweight 1024-point Radix-2 Cooley-Tukey FFT + logarithmic frequency band mapper +
 * sub-bass (40–140 Hz) beat/transient onset detector with fast-attack / exponential-decay ballistics
 * and peak-hold caps.
 *
 * Pre-allocates all FFT & scratch arrays so frame updates generate minimal GC pressure at 60/120 fps.
 */
class AudioVisualizerAnalyzer(
    private val processor: AudioVisualizerProcessor,
    private val barCount: Int = VisualizerFrame.BAR_COUNT,
) {
    companion object {
        private const val FFT_SIZE = 1024
        private const val HALF_FFT = FFT_SIZE / 2
    }

    private val rawSamples = FloatArray(FFT_SIZE)
    private val hannWindow = FloatArray(FFT_SIZE) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
    }
    private val fftReal = FloatArray(FFT_SIZE)
    private val fftImag = FloatArray(FFT_SIZE)
    private val magnitudes = FloatArray(HALF_FFT)

    private val bitReverse = IntArray(FFT_SIZE)
    private val cosTable = FloatArray(HALF_FFT)
    private val sinTable = FloatArray(HALF_FFT)

    // Ballistics state
    private val currentBands = FloatArray(barCount)
    private val peakCaps = FloatArray(barCount)
    private val peakHoldTimers = FloatArray(barCount)

    // Beat / transient detection state (40–140 Hz sub-bass energy)
    private var rollingLowEnergy = 0.01f
    private var prevLowEnergy = 0f
    private var currentBeatImpulse = 0f
    private var currentRms = 0f
    private var frameCounter = 0L

    init {
        val bits = Integer.numberOfTrailingZeros(FFT_SIZE)
        for (i in 0 until FFT_SIZE) {
            bitReverse[i] = Integer.reverse(i) ushr (32 - bits)
        }
        for (i in 0 until HALF_FFT) {
            val angle = -2.0 * PI * i / FFT_SIZE
            cosTable[i] = cos(angle).toFloat()
            sinTable[i] = sin(angle).toFloat()
        }
    }

    fun stepFrame(
        isPlaying: Boolean,
        dtSec: Float,
        sensitivity: Float,
        decaySpeed: Float,
    ): VisualizerFrame {
        val safeDt = dtSec.coerceIn(0.004f, 0.05f)
        val sens = sensitivity.coerceIn(0.5f, 2.0f)
        val decay = decaySpeed.coerceIn(0.4f, 2.0f)
        val decayFactor = exp(-8.5f * decay * safeDt)
        val peakGravity = 1.45f * decay * safeDt

        if (!isPlaying) {
            var anyNonZero = false
            for (i in 0 until barCount) {
                currentBands[i] *= decayFactor
                if (currentBands[i] < 0.004f) currentBands[i] = 0f else anyNonZero = true
                peakCaps[i] = max(currentBands[i], peakCaps[i] - peakGravity)
                if (peakCaps[i] < 0.004f) peakCaps[i] = 0f else anyNonZero = true
            }
            currentRms *= decayFactor
            currentBeatImpulse *= exp(-12f * safeDt)
            if (currentRms < 0.003f) currentRms = 0f
            if (currentBeatImpulse < 0.003f) currentBeatImpulse = 0f
            if (anyNonZero || currentRms > 0f || currentBeatImpulse > 0f) {
                frameCounter++
            }
            return VisualizerFrame(
                bands = currentBands.copyOf(),
                peaks = peakCaps.copyOf(),
                rms = currentRms,
                beatImpulse = currentBeatImpulse,
                frameCounter = frameCounter,
            )
        }

        // 1. Copy latest mono PCM samples from lock-free ring buffer
        val sampleRate = processor.copyLatestSamples(rawSamples).coerceAtLeast(8000)

        // 2. Compute overall RMS + apply Hann window into bit-reversed FFT buffer
        var sumSq = 0f
        for (i in 0 until FFT_SIZE) {
            val s = rawSamples[i]
            sumSq += s * s
            val rev = bitReverse[i]
            fftReal[rev] = s * hannWindow[i]
            fftImag[rev] = 0f
        }
        val rawRms = sqrt(sumSq / FFT_SIZE)
        currentRms = max(rawRms, currentRms * exp(-10f * safeDt)).coerceIn(0f, 1f)

        // 3. In-place Radix-2 Cooley-Tukey FFT
        var size = 2
        while (size <= FFT_SIZE) {
            val half = size shr 1
            val tableStep = FFT_SIZE / size
            var i = 0
            while (i < FFT_SIZE) {
                var k = 0
                for (j in i until i + half) {
                    val cosW = cosTable[k]
                    val sinW = sinTable[k]
                    val r2 = fftReal[j + half]
                    val i2 = fftImag[j + half]
                    val tReal = r2 * cosW - i2 * sinW
                    val tImag = r2 * sinW + i2 * cosW
                    fftReal[j + half] = fftReal[j] - tReal
                    fftImag[j + half] = fftImag[j] - tImag
                    fftReal[j] += tReal
                    fftImag[j] += tImag
                    k += tableStep
                }
                i += size
            }
            size = size shl 1
        }

        // 4. Magnitude spectrum
        val invN = 2.0f / FFT_SIZE
        for (i in 0 until HALF_FFT) {
            val re = fftReal[i]
            val im = fftImag[i]
            magnitudes[i] = sqrt(re * re + im * im) * invN
        }

        // 5. Sub-bass (40–140 Hz) beat / transient onset detection
        val binHz = sampleRate.toFloat() / FFT_SIZE
        val lowBinStart = (40f / binHz).toInt().coerceIn(1, HALF_FFT - 2)
        val lowBinEnd = (140f / binHz).toInt().coerceIn(lowBinStart + 1, HALF_FFT - 1)
        var lowEnergy = 0f
        for (b in lowBinStart..lowBinEnd) {
            lowEnergy += magnitudes[b] * magnitudes[b]
        }
        lowEnergy = sqrt(lowEnergy / (lowBinEnd - lowBinStart + 1))

        rollingLowEnergy = rollingLowEnergy * 0.92f + lowEnergy * 0.08f
        val flux = (lowEnergy - prevLowEnergy).coerceAtLeast(0f)
        prevLowEnergy = lowEnergy

        val beatRatio = lowEnergy / (rollingLowEnergy + 0.002f)
        if (beatRatio > 1.24f && flux > 0.006f) {
            val impulse = ((beatRatio - 1.15f) * 1.15f * sens).coerceIn(0f, 1f)
            if (impulse > currentBeatImpulse) {
                currentBeatImpulse = impulse
            }
        } else {
            currentBeatImpulse *= exp(-11.5f * decay * safeDt)
            if (currentBeatImpulse < 0.01f) currentBeatImpulse = 0f
        }

        // 6. Map FFT bins logarithmically (40 Hz -> 16,000 Hz) to [barCount] bars with tight ballistics
        val minFreq = 40.0
        val maxFreq = minOf(16000.0, sampleRate * 0.46)
        val logMin = ln(minFreq)
        val logRange = ln(maxFreq) - logMin

        for (i in 0 until barCount) {
            val f0 = exp(logMin + (i.toDouble() / barCount) * logRange)
            val f1 = exp(logMin + ((i + 1).toDouble() / barCount) * logRange)
            val b0 = (f0 / binHz).toInt().coerceIn(1, HALF_FFT - 1)
            val b1 = (f1 / binHz).toInt().coerceIn(b0, HALF_FFT - 1)

            var peakMag = 0f
            for (b in b0..b1) {
                if (magnitudes[b] > peakMag) peakMag = magnitudes[b]
            }

            // Perceptual loudness shaping (gentle high-frequency tilt + dB compression)
            val tilt = 1.0f + (i.toFloat() / barCount) * 1.65f
            val dbNorm = ((20f * kotlin.math.log10((peakMag * tilt * sens * 3.8f) + 1e-5f) + 52f) / 52f)
                .coerceIn(0f, 1f)
            val shaped = dbNorm.pow(1.25f)

            // Ultra-tight fast attack, controlled exponential decay
            val prev = currentBands[i]
            val next = if (shaped >= prev) {
                prev + (shaped - prev) * 0.82f // Snaps almost instantly on drum transients
            } else {
                max(shaped, prev * decayFactor)
            }
            currentBands[i] = next.coerceIn(0f, 1f)

            // Peak-hold cap with brief hang + smooth gravity fall
            if (next >= peakCaps[i]) {
                peakCaps[i] = next
                peakHoldTimers[i] = 0.20f // 200ms peak hold
            } else if (peakHoldTimers[i] > 0f) {
                peakHoldTimers[i] = (peakHoldTimers[i] - safeDt).coerceAtLeast(0f)
            } else {
                peakCaps[i] = max(next, peakCaps[i] - peakGravity)
            }
        }

        frameCounter++
        return VisualizerFrame(
            bands = currentBands.copyOf(),
            peaks = peakCaps.copyOf(),
            rms = currentRms,
            beatImpulse = currentBeatImpulse,
            frameCounter = frameCounter,
        )
    }
}
