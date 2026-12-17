package com.example.jeffrey.ui.haptics

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.example.jeffrey.data.settings.HapticIntensity

/**
 * Layered Haptics System providing four distinct tactile strengths scaled by user preference,
 * with graceful fallback to View.performHapticFeedback when amplitude control is unavailable.
 */
class HapticsManager(
    private val context: Context,
    private val view: View?,
    var enabled: Boolean = true,
    var intensity: HapticIntensity = HapticIntensity.BALANCED,
) {
    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private var lastScrollTickMs: Long = 0L

    /** Very light ~10ms tick for list detents, tab switches, chips, lyric taps, search focus. */
    fun microTick() {
        performOneShot(
            durationMs = 10L,
            baseAmplitude = 42,
            fallbackConstant = HapticFeedbackConstants.CLOCK_TICK,
        )
    }

    /** Throttled microTick for fast list scrolling detents. */
    fun scrollDetentTick() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastScrollTickMs < 42L) return
        lastScrollTickMs = now
        microTick()
    }

    /** Light-medium ~18ms tap for mini-player, Shuffle/Repeat/Favorite toggles, settings rows. */
    fun softTap() {
        performOneShot(
            durationMs = 18L,
            baseAmplitude = 85,
            fallbackConstant = HapticFeedbackConstants.KEYBOARD_TAP,
        )
    }

    /** Crisp medium ~28ms click for Play/Pause morph, Next/Prev skip, mode switch, EQ 0 dB center. */
    fun firmClick() {
        performOneShot(
            durationMs = 28L,
            baseAmplitude = 148,
            fallbackConstant = HapticFeedbackConstants.CONTEXT_CLICK,
        )
    }

    /** Strong ~40ms thud for seekbar grab/release, long-press actions, and range limits. */
    fun heavyThud() {
        performOneShot(
            durationMs = 40L,
            baseAmplitude = 210,
            fallbackConstant = HapticFeedbackConstants.LONG_PRESS,
        )
    }

    /** Crisp double-pulse confirmation for Bit-Perfect Mode ON/OFF. */
    fun doublePulse() {
        if (!enabled) return
        val mult = intensity.multiplier
        if (mult <= 0f) return
        val vib = vibrator
        if (vib != null && vib.hasVibrator() && vib.hasAmplitudeControl()) {
            val firstAmp = (165 * mult).toInt().coerceIn(24, 255)
            val secondAmp = (225 * mult).toInt().coerceIn(32, 255)
            runCatching {
                vib.vibrate(
                    VibrationEffect.createWaveform(
                        longArrayOf(0L, 22L, 48L, 32L),
                        intArrayOf(0, firstAmp, 0, secondAmp),
                        -1,
                    ),
                )
            }
        } else {
            view?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }

    private fun performOneShot(
        durationMs: Long,
        baseAmplitude: Int,
        fallbackConstant: Int,
    ) {
        if (!enabled) return
        val mult = intensity.multiplier
        if (mult <= 0f) return

        val vib = vibrator
        if (vib != null && vib.hasVibrator() && vib.hasAmplitudeControl()) {
            val scaledAmp = (baseAmplitude * mult).toInt().coerceIn(18, 255)
            runCatching {
                vib.vibrate(VibrationEffect.createOneShot(durationMs, scaledAmp))
            }.onFailure {
                view?.performHapticFeedback(fallbackConstant)
            }
        } else {
            view?.performHapticFeedback(fallbackConstant)
        }
    }
}

val LocalHaptics = staticCompositionLocalOf<HapticsManager> {
    error("LocalHaptics not provided")
}

@Composable
fun rememberHapticsManager(
    enabled: Boolean,
    intensity: HapticIntensity,
): HapticsManager {
    val context = LocalContext.current
    val view = LocalView.current
    return remember(context, view) {
        HapticsManager(context = context, view = view, enabled = enabled, intensity = intensity)
    }.also {
        it.enabled = enabled
        it.intensity = intensity
    }
}
