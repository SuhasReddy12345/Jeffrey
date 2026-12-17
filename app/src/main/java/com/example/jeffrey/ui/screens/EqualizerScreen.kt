package com.example.jeffrey.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.jeffrey.data.settings.EqBandCount
import com.example.jeffrey.data.settings.EqPreset
import com.example.jeffrey.data.settings.UserSettings
import com.example.jeffrey.playback.AudioEffectsCapabilities
import com.example.jeffrey.ui.haptics.LocalHaptics
import com.example.jeffrey.ui.motion.LocalMotionTokens
import com.example.jeffrey.ui.motion.pressScale
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun EqualizerScreen(
    settings: UserSettings,
    capabilities: AudioEffectsCapabilities,
    resolvedBandLevelsDb: List<Float>,
    onBack: () -> Unit,
    onToggleBitPerfect: (Boolean) -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onSelectBandCount: (EqBandCount) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandLevelChange: (Int, Float) -> Unit,
    onPreampChange: (Float) -> Unit,
    onToggleAutoLimiter: (Boolean) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onToggleStereoWidening: (Boolean) -> Unit,
    onStereoWidthChange: (Float) -> Unit,
) {
    val haptics = LocalHaptics.current
    val bitPerfect = settings.bitPerfectMode
    val dspInteractive = !bitPerfect
    val eqInteractive = dspInteractive && settings.eqEnabled
    val stereoInteractive = dspInteractive && settings.stereoWideningEnabled

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(
                    onClick = {
                        haptics.softTap()
                        onBack()
                    },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.pressScale(0.92f),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Audio Effects",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = when {
                            bitPerfect -> "Bit-Perfect Direct PCM Pass-Through"
                            else -> "${settings.eqBandCount.count}-Band Biquad Graphic EQ & Spatial DSP"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 0. Bit-Perfect Mode Card
                item {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = if (bitPerfect) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (bitPerfect) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        },
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.HighQuality,
                                                contentDescription = null,
                                                tint = if (bitPerfect) {
                                                    MaterialTheme.colorScheme.onTertiary
                                                } else {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                },
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Bit-Perfect Mode",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = if (bitPerfect) {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                        Text(
                                            text = if (capabilities.bitPerfectHardwareAvailable) {
                                                "Untouched PCM + USB DAC Bit-Perfect mixer"
                                            } else {
                                                "Bypass all EQ, BassBoost & Stereo DSP"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (bitPerfect) {
                                                MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.82f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                                Switch(
                                    checked = bitPerfect,
                                    onCheckedChange = { enabled ->
                                        haptics.doublePulse()
                                        onToggleBitPerfect(enabled)
                                    },
                                )
                            }

                            AnimatedVisibility(visible = bitPerfect) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 14.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "Bit-Perfect Active — EQ & DSP Disabled",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 1. Master Equalizer Card (visually locked & disabled when Bit-Perfect is ON)
                item {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (dspInteractive) 1f else 0.45f),
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Equalizer,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Equalizer",
                                            style = MaterialTheme.typography.titleLarge,
                                        )
                                        Text(
                                            text = when {
                                                bitPerfect -> "Locked by Bit-Perfect Mode"
                                                settings.eqEnabled -> settings.eqPreset.label
                                                else -> "Bypassed"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = settings.eqEnabled && dspInteractive,
                                    enabled = dspInteractive,
                                    onCheckedChange = { enabled ->
                                        haptics.softTap()
                                        onToggleEq(enabled)
                                    },
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Band Count Selector (5 / 10 / 15 / 35 ISO Bands)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                EqBandCount.entries.forEach { bc ->
                                    FilterChip(
                                        selected = settings.eqBandCount == bc,
                                        onClick = {
                                            haptics.microTick()
                                            onSelectBandCount(bc)
                                        },
                                        enabled = dspInteractive,
                                        label = { Text(bc.label) },
                                        shape = RoundedCornerShape(20.dp),
                                        modifier = Modifier.pressScale(0.95f, enabled = dspInteractive),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Preset Chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                EqPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = settings.eqPreset == preset,
                                        onClick = {
                                            haptics.microTick()
                                            onSelectPreset(preset)
                                        },
                                        enabled = eqInteractive,
                                        label = { Text(preset.label) },
                                        shape = RoundedCornerShape(20.dp),
                                        modifier = Modifier.pressScale(0.95f, enabled = eqInteractive),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Vertical Band Sliders (horizontally scrollable for 10/15/35 bands)
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                                    alpha = if (eqInteractive) 1f else 0.5f,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                val useScroll = capabilities.bands.size > 5
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(if (useScroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                                        .padding(horizontal = 10.dp, vertical = 16.dp),
                                    horizontalArrangement = if (useScroll) Arrangement.spacedBy(4.dp) else Arrangement.SpaceEvenly,
                                ) {
                                    capabilities.bands.forEachIndexed { idx, band ->
                                        val levelDb = resolvedBandLevelsDb.getOrElse(idx) { 0f }
                                        VerticalEqBandSlider(
                                            label = band.label,
                                            valueDb = levelDb,
                                            minDb = capabilities.minLevelDb,
                                            maxDb = capabilities.maxLevelDb,
                                            enabled = eqInteractive,
                                            onValueChange = { newDb -> onBandLevelChange(idx, newDb) },
                                            modifier = if (useScroll) Modifier.width(52.dp) else Modifier.weight(1f),
                                        )
                                    }
                                }
                            }

                            // Preamp Gain (-12 dB to +12 dB) + Auto-Preamp / Headroom Limiter (-0.1 dBFS)
                            Spacer(modifier = Modifier.height(18.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Preamp Gain",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "%+.1f dB".format(Locale.US, settings.eqPreampDb),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Slider(
                                value = settings.eqPreampDb,
                                onValueChange = onPreampChange,
                                valueRange = -12f..12f,
                                enabled = eqInteractive,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "Auto-Preamp & Headroom Limiter",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = "Soft-knee ceiling at -0.1 dBFS to prevent clipping",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = settings.eqAutoPreampLimiter && dspInteractive,
                                    enabled = eqInteractive,
                                    onCheckedChange = { enabled ->
                                        haptics.softTap()
                                        onToggleAutoLimiter(enabled)
                                    },
                                )
                            }

                            // Bass Boost Slider (when supported)
                            if (capabilities.bassBoostSupported) {
                                Spacer(modifier = Modifier.height(18.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Bass Boost",
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                    }
                                    Text(
                                        text = "${(settings.bassBoostStrength / 10f).roundToInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Slider(
                                    value = settings.bassBoostStrength.toFloat(),
                                    onValueChange = { onBassBoostChange(it.roundToInt()) },
                                    valueRange = 0f..1000f,
                                    enabled = eqInteractive,
                                )
                            }
                        }
                    }
                }

                // 2. Stereo Widening (Spatial Width) Card
                item {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (dspInteractive) 1f else 0.45f),
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.SpatialAudio,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Stereo Widening",
                                            style = MaterialTheme.typography.titleLarge,
                                        )
                                        Text(
                                            text = if (bitPerfect) {
                                                "Locked by Bit-Perfect Mode"
                                            } else {
                                                "Mid/Side PCM Spatial Processor"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = settings.stereoWideningEnabled && dspInteractive,
                                    enabled = dspInteractive,
                                    onCheckedChange = { enabled ->
                                        haptics.softTap()
                                        onToggleStereoWidening(enabled)
                                    },
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            StereoWidthVisualizer(
                                widthFactor = if (stereoInteractive) settings.stereoWidth else 1.0f,
                                enabled = stereoInteractive,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp),
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            val widthPercent = (settings.stereoWidth * 100f).roundToInt()
                            val widthDescriptor = when {
                                bitPerfect -> "Bypassed (Bit-Perfect)"
                                !settings.stereoWideningEnabled -> "Off (100% Normal)"
                                widthPercent <= 10 -> "$widthPercent% • Mono"
                                widthPercent < 85 -> "$widthPercent% • Narrow"
                                widthPercent in 85..115 -> "$widthPercent% • Normal"
                                widthPercent <= 155 -> "$widthPercent% • Wide"
                                else -> "$widthPercent% • Extra Wide"
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = widthDescriptor,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (stereoInteractive && widthPercent != 100) {
                                    TextButton(
                                        onClick = {
                                            haptics.firmClick()
                                            onStereoWidthChange(1.0f)
                                        },
                                    ) {
                                        Text("Reset 100%")
                                    }
                                }
                            }

                            Slider(
                                value = settings.stereoWidth,
                                onValueChange = onStereoWidthChange,
                                valueRange = 0f..2.0f,
                                enabled = stereoInteractive,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "0% Mono",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "100% Normal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "200% Wide",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun VerticalEqBandSlider(
    label: String,
    valueDb: Float,
    minDb: Float,
    maxDb: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHaptics.current
    val motion = LocalMotionTokens.current
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestHaptics by rememberUpdatedState(haptics)
    var lastReportedDb by remember { mutableFloatStateOf(valueDb) }

    val range = (maxDb - minDb).coerceAtLeast(1f)
    val normalizedTarget = ((valueDb - minDb) / range).coerceIn(0f, 1f)
    val animatedNormalized by animateFloatAsState(
        targetValue = normalizedTarget,
        animationSpec = motion.bouncySpring(),
        label = "eqBandAnim",
    )

    val activeColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val thumbColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val dbText = if (valueDb >= 0f) {
            "+%.1f".format(Locale.US, valueDb)
        } else {
            "%.1f".format(Locale.US, valueDb)
        }
        Text(
            text = dbText,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(8.dp))

        Canvas(
            modifier = Modifier
                .width(44.dp)
                .height(172.dp)
                .pointerInput(enabled, minDb, maxDb) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        val pad = 12.dp.toPx()
                        val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                        val frac = (1f - (offset.y - pad) / usable).coerceIn(0f, 1f)
                        var newDb = minDb + frac * (maxDb - minDb)
                        if (abs(newDb) < 0.6f) {
                            newDb = 0f
                            latestHaptics.firmClick()
                        } else {
                            latestHaptics.microTick()
                        }
                        lastReportedDb = newDb
                        latestOnChange(newDb)
                    }
                }
                .pointerInput(enabled, minDb, maxDb) {
                    if (!enabled) return@pointerInput
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val pad = 12.dp.toPx()
                        val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                        val frac = (1f - (change.position.y - pad) / usable).coerceIn(0f, 1f)
                        var newDb = minDb + frac * (maxDb - minDb)

                        // Center 0 dB detent haptic
                        if ((lastReportedDb < 0f && newDb >= 0f) || (lastReportedDb > 0f && newDb <= 0f)) {
                            latestHaptics.firmClick()
                        }
                        if (abs(newDb) < 0.35f) {
                            newDb = 0f
                        }
                        // Limit haptic
                        if ((newDb <= minDb + 0.05f && lastReportedDb > minDb + 0.05f) ||
                            (newDb >= maxDb - 0.05f && lastReportedDb < maxDb - 0.05f)
                        ) {
                            latestHaptics.heavyThud()
                        }

                        lastReportedDb = newDb
                        latestOnChange(newDb)
                    }
                },
        ) {
            val pad = 12.dp.toPx()
            val trackTop = pad
            val trackBottom = size.height - pad
            val trackHeight = (trackBottom - trackTop).coerceAtLeast(1f)
            val centerX = size.width / 2f
            val trackWidth = 8.dp.toPx()

            drawRoundRect(
                color = trackColor,
                topLeft = Offset(centerX - trackWidth / 2f, trackTop),
                size = Size(trackWidth, trackHeight),
                cornerRadius = CornerRadius(trackWidth / 2f, trackWidth / 2f),
            )

            val zeroFraction = ((0f - minDb) / range).coerceIn(0f, 1f)
            val zeroY = trackBottom - trackHeight * zeroFraction
            drawLine(
                color = trackColor.copy(alpha = 0.9f),
                start = Offset(centerX - 12.dp.toPx(), zeroY),
                end = Offset(centerX + 12.dp.toPx(), zeroY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )

            val thumbY = trackBottom - trackHeight * animatedNormalized
            val fillTop = minOf(zeroY, thumbY)
            val fillHeight = abs(zeroY - thumbY).coerceAtLeast(2f)
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(centerX - trackWidth / 2f, fillTop),
                size = Size(trackWidth, fillHeight),
                cornerRadius = CornerRadius(trackWidth / 2f, trackWidth / 2f),
            )

            val thumbW = 24.dp.toPx()
            val thumbH = 12.dp.toPx()
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(centerX - thumbW / 2f, thumbY - thumbH / 2f),
                size = Size(thumbW, thumbH),
                cornerRadius = CornerRadius(thumbH / 2f, thumbH / 2f),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun StereoWidthVisualizer(
    widthFactor: Float,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionTokens.current
    val animatedWidth by animateFloatAsState(
        targetValue = widthFactor.coerceIn(0f, 2f),
        animationSpec = motion.bouncySpring(),
        label = "stereoVisualWidth",
    )

    val primary = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val tertiary = if (enabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
    val container = MaterialTheme.colorScheme.surfaceContainerHigh

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = container,
        modifier = modifier,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.78f
            val maxRadius = minOf(size.width * 0.44f, size.height * 0.70f)

            drawArc(
                color = primary.copy(alpha = 0.14f),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(cx - maxRadius, cy - maxRadius),
                size = Size(maxRadius * 2f, maxRadius * 2f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )

            val sweep = (10f + (animatedWidth / 2f) * 160f).coerceIn(8f, 174f)
            val startAngle = 270f - sweep / 2f

            listOf(0.45f, 0.72f, 1.0f).forEachIndexed { idx, scale ->
                val r = maxRadius * scale
                val alpha = if (enabled) (0.35f + idx * 0.28f) else 0.25f
                drawArc(
                    color = if (idx == 2) primary.copy(alpha = alpha) else tertiary.copy(alpha = alpha),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = (3.5f + idx).dp.toPx(), cap = StrokeCap.Round),
                )
            }

            drawCircle(
                color = primary,
                radius = 5.dp.toPx(),
                center = Offset(cx, cy),
            )
        }
    }
}
