package com.example.jeffrey.ui.motion

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.jeffrey.data.settings.MotionPreset
import kotlin.math.PI
import kotlin.math.sin

@Stable
data class MotionTokens(
    val preset: MotionPreset,
    val animationsEnabled: Boolean = true,
) {
    fun <T> bouncySpring(): FiniteAnimationSpec<T> {
        if (!animationsEnabled) return snap()
        return when (preset) {
            MotionPreset.GENTLE -> spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow,
            )
            MotionPreset.EXPRESSIVE -> spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            )
            MotionPreset.SNAPPY -> spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMedium,
            )
        }
    }

    fun <T> standardSpring(): FiniteAnimationSpec<T> {
        if (!animationsEnabled) return snap()
        return when (preset) {
            MotionPreset.GENTLE -> spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessLow,
            )
            MotionPreset.EXPRESSIVE -> spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            )
            MotionPreset.SNAPPY -> spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessHigh,
            )
        }
    }

    fun <T> pressSpring(): FiniteAnimationSpec<T> {
        if (!animationsEnabled) return snap()
        return when (preset) {
            MotionPreset.GENTLE -> spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow,
            )
            MotionPreset.EXPRESSIVE -> spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            )
            MotionPreset.SNAPPY -> spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessHigh,
            )
        }
    }

    fun durationMs(defaultMs: Int): Int = if (animationsEnabled) defaultMs else 0
}

val LocalMotionTokens = staticCompositionLocalOf {
    MotionTokens(MotionPreset.EXPRESSIVE, animationsEnabled = true)
}

/**
 * Interactive press bounce modifier using GPU-accelerated graphicsLayer scaling.
 * Automatically becomes a zero-cost no-op when global Animations are disabled.
 */
fun Modifier.pressScale(
    pressedScale: Float = 0.96f,
    enabled: Boolean = true,
): Modifier = composed {
    val motion = LocalMotionTokens.current
    if (!enabled || !motion.animationsEnabled) return@composed this
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = motion.pressSpring(),
        label = "pressScale",
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enabled) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                isPressed = true
                waitForUpOrCancellation()
                isPressed = false
            }
        }
}

/**
 * Three expressive dancing equalizer bars shown inside the currently playing song row.
 */
@Composable
fun AnimatedEqualizerBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    barColor: Color = MaterialTheme.colorScheme.primary,
) {
    val motion = LocalMotionTokens.current
    val shouldAnimate = isPlaying && motion.animationsEnabled
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(shouldAnimate) {
        if (!shouldAnimate) return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNanos = now
            phase = (phase + dt * 7.5f) % (2f * PI.toFloat())
        }
    }

    val activeMultiplier by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.25f,
        animationSpec = motion.bouncySpring(),
        label = "eqBarsActive",
    )

    Canvas(modifier = modifier.size(size)) {
        val barCount = 3
        val gap = this.size.width * 0.16f
        val barWidth = (this.size.width - gap * (barCount - 1)) / barCount
        val maxH = this.size.height

        for (i in 0 until barCount) {
            val offsetPhase = if (motion.animationsEnabled) phase + i * 1.45f else i * 1.1f
            val wave = (0.35f + 0.65f * ((sin(offsetPhase) + 1f) * 0.5f))
            val heightFrac = (0.22f + wave * 0.78f * activeMultiplier).coerceIn(0.20f, 1f)
            val barH = maxH * heightFrac
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, maxH - barH),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}
