package com.example.jeffrey.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.jeffrey.data.settings.PlaybarStyle
import com.example.jeffrey.playback.VisualizerFrame
import com.example.jeffrey.ui.haptics.LocalHaptics
import com.example.jeffrey.ui.motion.LocalMotionTokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Unified Expressive Playbar / Seekbar supporting 10 animated Compose Canvas styles,
 * full tap-to-seek and drag-to-seek, customizable thickness/amplitude/speed/glow, and layered haptics.
 */
@Composable
fun ExpressivePlaybar(
    progress: Float,
    isPlaying: Boolean,
    style: PlaybarStyle = PlaybarStyle.WAVY,
    wavyEnabled: Boolean = true,
    thicknessDp: Float = 4.0f,
    amplitudeScale: Float = 1f,
    speedScale: Float = 1f,
    glowEnabled: Boolean = false,
    visualizerFrame: VisualizerFrame? = null,
    peakHoldCaps: Boolean = true,
    onSeek: (Float) -> Unit,
    onSeekFinished: (Float) -> Unit = onSeek,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    secondaryAccentColor: Color = MaterialTheme.colorScheme.tertiary,
    inactiveColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    thumbColor: Color = MaterialTheme.colorScheme.primary,
) {
    val haptics = LocalHaptics.current
    val motion = LocalMotionTokens.current

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }

    val latestOnSeek by rememberUpdatedState(onSeek)
    val latestOnSeekFinished by rememberUpdatedState(onSeekFinished)
    val latestHaptics by rememberUpdatedState(haptics)

    val displayedProgress = if (isDragging) dragFraction else progress.coerceIn(0f, 1f)
    val effectiveStyle = if (!wavyEnabled && (style == PlaybarStyle.WAVY || style == PlaybarStyle.DOUBLE_WAVE)) {
        PlaybarStyle.SOLID_PILL
    } else {
        style
    }

    val needsWaveMotion = effectiveStyle in setOf(
        PlaybarStyle.WAVY,
        PlaybarStyle.DOUBLE_WAVE,
        PlaybarStyle.AUDIO_WAVEFORM,
        PlaybarStyle.STEPPED_EQ,
        PlaybarStyle.GRADIENT_BEAM,
    )

    val targetAmplitude = if (isPlaying && wavyEnabled && motion.animationsEnabled) {
        (4.5f * amplitudeScale.coerceIn(0.4f, 2.0f))
    } else {
        0f
    }
    val animatedAmplitudeDp by animateFloatAsState(
        targetValue = targetAmplitude,
        animationSpec = motion.standardSpring(),
        label = "playbarAmplitude",
    )

    val thumbHeight by animateDpAsState(
        targetValue = if (isDragging) 30.dp else 22.dp,
        animationSpec = motion.bouncySpring(),
        label = "thumbHeight",
    )

    val thumbWidth by animateDpAsState(
        targetValue = if (isDragging) 6.5.dp else 4.5.dp,
        animationSpec = motion.bouncySpring(),
        label = "thumbWidth",
    )

    var phase by remember { mutableFloatStateOf(0f) }
    var breathePhase by remember { mutableFloatStateOf(0f) }
    val shouldAnimatePhase = motion.animationsEnabled && (
        (isPlaying && needsWaveMotion) ||
            ((effectiveStyle == PlaybarStyle.WAVY || effectiveStyle == PlaybarStyle.DOUBLE_WAVE) && animatedAmplitudeDp > 0.05f)
        )

    LaunchedEffect(shouldAnimatePhase, speedScale) {
        if (!shouldAnimatePhase) return@LaunchedEffect
        var lastFrameNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dtSec = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastFrameNanos = now
            phase = (phase + dtSec * 4.2f * speedScale.coerceIn(0.4f, 2.2f)) % (2f * PI.toFloat())
            breathePhase = (breathePhase + dtSec * 1.4f) % (2f * PI.toFloat())
        }
    }

    val wavePath1 = remember { Path() }
    val wavePath2 = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val horizontalPadding = 8.dp.toPx()
                    val usableWidth = (size.width - horizontalPadding * 2f).coerceAtLeast(1f)
                    val fraction = ((offset.x - horizontalPadding) / usableWidth).coerceIn(0f, 1f)
                    latestHaptics.softTap()
                    latestOnSeek(fraction)
                    latestOnSeekFinished(fraction)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        latestHaptics.heavyThud()
                        val horizontalPadding = 8.dp.toPx()
                        val usableWidth = (size.width - horizontalPadding * 2f).coerceAtLeast(1f)
                        dragFraction = ((offset.x - horizontalPadding) / usableWidth).coerceIn(0f, 1f)
                        latestOnSeek(dragFraction)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val horizontalPadding = 8.dp.toPx()
                        val usableWidth = (size.width - horizontalPadding * 2f).coerceAtLeast(1f)
                        val next = ((change.position.x - horizontalPadding) / usableWidth).coerceIn(0f, 1f)
                        if ((next <= 0.001f && dragFraction > 0.001f) || (next >= 0.999f && dragFraction < 0.999f)) {
                            latestHaptics.heavyThud()
                        }
                        dragFraction = next
                        latestOnSeek(dragFraction)
                    },
                    onDragEnd = {
                        isDragging = false
                        latestHaptics.heavyThud()
                        latestOnSeekFinished(dragFraction)
                    },
                    onDragCancel = { isDragging = false },
                )
            },
    ) {
        val pad = 8.dp.toPx()
        val trackStart = pad
        val trackEnd = size.width - pad
        val trackWidth = (trackEnd - trackStart).coerceAtLeast(1f)
        val centerY = size.height / 2f
        val strokePx = thicknessDp.coerceIn(2f, 8f).dp.toPx()
        val thumbGap = 8.dp.toPx()
        val thumbX = trackStart + trackWidth * displayedProgress
        val tWidth = thumbWidth.toPx()
        val tHeight = thumbHeight.toPx()
        val showGlow = glowEnabled || effectiveStyle == PlaybarStyle.NEON_GLOW

        when (effectiveStyle) {
            PlaybarStyle.WAVY -> {
                drawInactiveLine(inactiveColor, thumbX + thumbGap, trackEnd, centerY, strokePx)
                val activeEnd = (thumbX - thumbGap).coerceAtLeast(trackStart)
                val ampPx = animatedAmplitudeDp.dp.toPx() * (1f + 0.12f * sin(breathePhase))
                drawSineSegment(
                    path = wavePath1,
                    startX = trackStart,
                    endX = activeEnd,
                    centerY = centerY,
                    amplitudePx = ampPx,
                    phase = phase,
                    color = activeColor,
                    strokePx = strokePx,
                    glow = showGlow,
                )
                drawPillThumb(thumbColor, thumbX, centerY, tWidth, tHeight)
            }

            PlaybarStyle.SOLID_PILL -> {
                drawInactiveLine(inactiveColor, thumbX + thumbGap, trackEnd, centerY, strokePx)
                val activeEnd = (thumbX - thumbGap).coerceAtLeast(trackStart)
                if (activeEnd > trackStart) {
                    if (showGlow) {
                        drawLine(activeColor.copy(alpha = 0.28f), Offset(trackStart, centerY), Offset(activeEnd, centerY), strokePx * 2.5f, StrokeCap.Round)
                    }
                    drawLine(activeColor, Offset(trackStart, centerY), Offset(activeEnd, centerY), strokePx * 1.15f, StrokeCap.Round)
                }
                drawPillThumb(thumbColor, thumbX, centerY, tWidth, tHeight)
            }

            PlaybarStyle.NEON_GLOW -> {
                drawInactiveLine(inactiveColor, thumbX + thumbGap, trackEnd, centerY, strokePx * 0.85f)
                val activeEnd = (thumbX - thumbGap).coerceAtLeast(trackStart)
                if (activeEnd > trackStart) {
                    drawLine(activeColor.copy(alpha = 0.16f), Offset(trackStart, centerY), Offset(activeEnd, centerY), strokePx * 4.0f, StrokeCap.Round)
                    drawLine(activeColor.copy(alpha = 0.34f), Offset(trackStart, centerY), Offset(activeEnd, centerY), strokePx * 2.2f, StrokeCap.Round)
                    drawLine(activeColor, Offset(trackStart, centerY), Offset(activeEnd, centerY), strokePx, StrokeCap.Round)
                }
                drawCircle(activeColor.copy(alpha = 0.30f), radius = tHeight * 0.55f, center = Offset(thumbX, centerY))
                drawPillThumb(thumbColor, thumbX, centerY, tWidth, tHeight * 0.9f)
            }

            PlaybarStyle.GRADIENT_BEAM -> {
                drawInactiveLine(inactiveColor, thumbX + thumbGap, trackEnd, centerY, strokePx)
                val activeEnd = (thumbX - thumbGap).coerceAtLeast(trackStart)
                if (activeEnd > trackStart) {
                    val shift = (sin(phase * 0.5f) * 0.25f)
                    val brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to activeColor,
                            (0.5f + shift).coerceIn(0.15f, 0.85f) to secondaryAccentColor,
                            1.0f to activeColor,
                        ),
                        startX = trackStart,
                        endX = trackEnd,
                    )
                    if (showGlow) {
                        drawLine(brush, Offset(trackStart, centerY), Offset(activeEnd, centerY), strokePx * 2.6f, StrokeCap.Round, alpha = 0.26f)
                    }
                    drawLine(brush, Offset(trackStart, centerY), Offset(activeEnd, centerY), strokePx * 1.3f, StrokeCap.Round)
                }
                drawPillThumb(thumbColor, thumbX, centerY, tWidth, tHeight)
            }

            PlaybarStyle.AUDIO_WAVEFORM -> {
                val barCount = 36
                val step = trackWidth / barCount
                val barW = (step * 0.56f).coerceIn(2.dp.toPx(), 6.dp.toPx())
                val maxH = 28.dp.toPx() * amplitudeScale.coerceIn(0.5f, 1.4f)
                val liveBands = visualizerFrame?.bands
                val beatBoost = 1f + (visualizerFrame?.beatImpulse ?: 0f) * 0.22f
                for (i in 0 until barCount) {
                    val frac = i.toFloat() / (barCount - 1).coerceAtLeast(1)
                    val x = trackStart + i * step + step * 0.5f
                    val isLit = frac <= displayedProgress
                    val energy = if (liveBands != null && liveBands.isNotEmpty() && motion.animationsEnabled) {
                        val mappedPos = frac * (liveBands.size - 1)
                        val idx0 = mappedPos.toInt().coerceIn(0, liveBands.lastIndex)
                        val idx1 = (idx0 + 1).coerceAtMost(liveBands.lastIndex)
                        val t = mappedPos - idx0
                        val interp = liveBands[idx0] * (1f - t) + liveBands[idx1] * t
                        (0.14f + interp * 0.86f * if (isLit) beatBoost else 0.72f).coerceIn(0.14f, 1f)
                    } else {
                        0.28f + 0.72f * abs(sin(i * 0.78f + 0.6f) * sin(i * 0.31f + 1.1f))
                    }
                    val h = (maxH * energy).coerceIn(4.dp.toPx(), size.height * 0.88f)
                    val color = if (isLit) activeColor else inactiveColor
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x - barW / 2f, centerY - h / 2f),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                    )
                }
            }

            PlaybarStyle.SEGMENTED_DASHES -> {
                val segCount = 24
                val step = trackWidth / segCount
                val segW = (step * 0.68f).coerceAtLeast(3.dp.toPx())
                val segH = (strokePx * 1.35f).coerceIn(4.dp.toPx(), 10.dp.toPx())
                for (i in 0 until segCount) {
                    val frac = i.toFloat() / (segCount - 1).coerceAtLeast(1)
                    val x = trackStart + i * step + (step - segW) / 2f
                    val isLit = frac <= displayedProgress
                    val color = if (isLit) activeColor else inactiveColor
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, centerY - segH / 2f),
                        size = Size(segW, segH),
                        cornerRadius = CornerRadius(segH / 2f, segH / 2f),
                    )
                }
                drawPillThumb(thumbColor, thumbX, centerY, tWidth, tHeight * 0.9f)
            }

            PlaybarStyle.DOUBLE_WAVE -> {
                drawInactiveLine(inactiveColor, thumbX + thumbGap, trackEnd, centerY, strokePx * 0.9f)
                val activeEnd = (thumbX - thumbGap).coerceAtLeast(trackStart)
                val ampPx = animatedAmplitudeDp.dp.toPx() * (1f + 0.1f * sin(breathePhase))
                drawSineSegment(
                    path = wavePath2,
                    startX = trackStart,
                    endX = activeEnd,
                    centerY = centerY,
                    amplitudePx = ampPx * 0.85f,
                    phase = phase + PI.toFloat() * 0.65f,
                    color = secondaryAccentColor.copy(alpha = 0.55f),
                    strokePx = strokePx * 0.85f,
                    glow = false,
                )
                drawSineSegment(
                    path = wavePath1,
                    startX = trackStart,
                    endX = activeEnd,
                    centerY = centerY,
                    amplitudePx = ampPx,
                    phase = phase,
                    color = activeColor,
                    strokePx = strokePx,
                    glow = showGlow,
                )
                drawPillThumb(thumbColor, thumbX, centerY, tWidth, tHeight)
            }

            PlaybarStyle.STEPPED_EQ -> {
                val liveBands = visualizerFrame?.bands
                val livePeaks = visualizerFrame?.peaks
                val cols = liveBands?.size ?: VisualizerFrame.BAR_COUNT
                val step = trackWidth / cols
                val blockW = (step * 0.70f).coerceAtLeast(3.dp.toPx())
                val blockH = 3.2.dp.toPx()
                val gapY = 2.dp.toPx()
                val maxStack = 6
                val baseY = centerY + 13.dp.toPx()

                for (i in 0 until cols) {
                    val frac = i.toFloat() / (cols - 1).coerceAtLeast(1)
                    val isLit = frac <= displayedProgress
                    val x = trackStart + i * step + (step - blockW) / 2f

                    val barLevel = if (liveBands != null && motion.animationsEnabled) {
                        liveBands[i].coerceIn(0f, 1f)
                    } else if (isLit && isPlaying && motion.animationsEnabled) {
                        ((sin(phase * 1.8f + i * 0.7f) + 1f) * 0.4f).coerceIn(0f, 1f)
                    } else {
                        0f
                    }

                    val activeBlocks = if (barLevel > 0.02f) {
                        (1 + (barLevel * (maxStack - 1)).roundToInt()).coerceIn(1, maxStack)
                    } else {
                        1
                    }

                    for (b in 0 until activeBlocks) {
                        val y = baseY - b * (blockH + gapY)
                        val color = when {
                            isLit && b >= 4 -> secondaryAccentColor
                            isLit -> activeColor
                            b == 0 -> inactiveColor
                            else -> inactiveColor.copy(alpha = 0.55f)
                        }
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(x, y - blockH),
                            size = Size(blockW, blockH),
                            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                        )
                    }

                    // Peak-hold cap floating above decaying bar
                    if (peakHoldCaps && livePeaks != null && motion.animationsEnabled) {
                        val peakLevel = livePeaks[i].coerceIn(0f, 1f)
                        val peakBlock = (peakLevel * (maxStack - 1)).roundToInt().coerceIn(0, maxStack - 1)
                        if (peakLevel > 0.08f && peakBlock >= activeBlocks) {
                            val capY = baseY - peakBlock * (blockH + gapY)
                            drawRoundRect(
                                color = if (isLit) thumbColor else inactiveColor.copy(alpha = 0.85f),
                                topLeft = Offset(x, capY - blockH),
                                size = Size(blockW, blockH * 0.78f),
                                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                            )
                        }
                    }
                }
            }

            PlaybarStyle.DOTTED_BEADS -> {
                val dotCount = 24
                val step = trackWidth / (dotCount - 1).coerceAtLeast(1)
                for (i in 0 until dotCount) {
                    val frac = i.toFloat() / (dotCount - 1).coerceAtLeast(1)
                    val x = trackStart + i * step
                    val dist = abs(frac - displayedProgress)
                    val proximityBoost = (1f - (dist * 8f).coerceIn(0f, 1f))
                    val radius = (if (frac <= displayedProgress) 3.4f else 2.2f).dp.toPx() +
                        proximityBoost * (if (isDragging) 4.dp.toPx() else 2.2.dp.toPx())
                    val color = if (frac <= displayedProgress) activeColor else inactiveColor
                    drawCircle(color = color, radius = radius, center = Offset(x, centerY))
                }
            }

            PlaybarStyle.MINIMAL_HAIRLINE -> {
                val thinStroke = (strokePx * 0.45f).coerceIn(1.5.dp.toPx(), 3.dp.toPx())
                drawLine(inactiveColor, Offset(trackStart, centerY), Offset(trackEnd, centerY), thinStroke, StrokeCap.Round)
                if (thumbX > trackStart) {
                    if (showGlow) {
                        drawLine(activeColor.copy(alpha = 0.25f), Offset(trackStart, centerY), Offset(thumbX, centerY), thinStroke * 3f, StrokeCap.Round)
                    }
                    drawLine(activeColor, Offset(trackStart, centerY), Offset(thumbX, centerY), thinStroke * 1.4f, StrokeCap.Round)
                }
                // Expanding floating pill thumb on drag
                val pillW = if (isDragging) 18.dp.toPx() else 9.dp.toPx()
                val pillH = if (isDragging) 18.dp.toPx() else 9.dp.toPx()
                drawRoundRect(
                    color = thumbColor,
                    topLeft = Offset(thumbX - pillW / 2f, centerY - pillH / 2f),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
                )
            }
        }
    }
}

private fun DrawScope.drawInactiveLine(
    color: Color,
    startX: Float,
    endX: Float,
    centerY: Float,
    strokePx: Float,
) {
    val clampedStart = startX.coerceAtMost(endX)
    if (clampedStart < endX) {
        drawLine(
            color = color,
            start = Offset(clampedStart, centerY),
            end = Offset(endX, centerY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawPillThumb(
    color: Color,
    thumbX: Float,
    centerY: Float,
    width: Float,
    height: Float,
) {
    drawRoundRect(
        color = color,
        topLeft = Offset(thumbX - width / 2f, centerY - height / 2f),
        size = Size(width, height),
        cornerRadius = CornerRadius(width / 2f, width / 2f),
    )
}

private fun DrawScope.drawSineSegment(
    path: Path,
    startX: Float,
    endX: Float,
    centerY: Float,
    amplitudePx: Float,
    phase: Float,
    color: Color,
    strokePx: Float,
    glow: Boolean,
) {
    val activeLength = endX - startX
    if (activeLength <= 1f) return
    if (amplitudePx < 0.25f) {
        if (glow) {
            drawLine(color.copy(alpha = 0.25f), Offset(startX, centerY), Offset(endX, centerY), strokePx * 2.5f, StrokeCap.Round)
        }
        drawLine(color, Offset(startX, centerY), Offset(endX, centerY), strokePx, StrokeCap.Round)
        return
    }

    path.reset()
    val wavelengthPx = 28.dp.toPx()
    val stepPx = 2.5f
    val edgeTaperPx = 14.dp.toPx()

    var x = 0f
    var first = true
    while (x <= activeLength) {
        val taper = (minOf(x, activeLength - x) / edgeTaperPx).coerceIn(0f, 1f)
        val radians = (x / wavelengthPx) * (2f * PI.toFloat()) - phase
        val y = centerY + sin(radians) * amplitudePx * taper
        if (first) {
            path.moveTo(startX + x, y)
            first = false
        } else {
            path.lineTo(startX + x, y)
        }
        x += stepPx
    }
    path.lineTo(endX, centerY)

    if (glow) {
        drawPath(
            path = path,
            color = color.copy(alpha = 0.24f),
            style = Stroke(width = strokePx * 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

/** Backwards-compatible wrapper forwarding to [ExpressivePlaybar]. */
@Composable
fun WavySeekbar(
    progress: Float,
    isPlaying: Boolean,
    wavyEnabled: Boolean,
    amplitudeScale: Float = 1f,
    speedScale: Float = 1f,
    onSeek: (Float) -> Unit,
    onSeekFinished: (Float) -> Unit = onSeek,
    modifier: Modifier = Modifier,
    style: PlaybarStyle = PlaybarStyle.WAVY,
    thicknessDp: Float = 4.0f,
    glowEnabled: Boolean = false,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    thumbColor: Color = MaterialTheme.colorScheme.primary,
) {
    ExpressivePlaybar(
        progress = progress,
        isPlaying = isPlaying,
        style = style,
        wavyEnabled = wavyEnabled,
        thicknessDp = thicknessDp,
        amplitudeScale = amplitudeScale,
        speedScale = speedScale,
        glowEnabled = glowEnabled,
        onSeek = onSeek,
        onSeekFinished = onSeekFinished,
        modifier = modifier,
        activeColor = activeColor,
        inactiveColor = inactiveColor,
        thumbColor = thumbColor,
    )
}
