package com.example.jeffrey.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.jeffrey.playback.AudioSignalChainInfo
import com.example.jeffrey.ui.haptics.LocalHaptics
import com.example.jeffrey.ui.motion.pressScale

@Composable
fun AudioInfoDialog(
    info: AudioSignalChainInfo,
    onDismiss: () -> Unit,
    onNavigateToEqualizer: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val dialogBg = Color(0xFF13141A)
    val cardBg = Color(0xFF1C1E26)
    val primaryAccent = MaterialTheme.colorScheme.primary
    val textPrimary = Color(0xFFF3F4F8)
    val textSecondary = Color(0xFFA7ABB8)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp),
            shape = RoundedCornerShape(32.dp),
            color = dialogBg,
            tonalElevation = 12.dp,
            shadowElevation = 18.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                // Header: Info icon + "Audio Info" + close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = primaryAccent.copy(alpha = 0.2f),
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = primaryAccent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Audio Info",
                                style = MaterialTheme.typography.titleLarge,
                                color = textPrimary,
                            )
                            Text(
                                text = "Live Signal Chain Diagnostics",
                                style = MaterialTheme.typography.labelSmall,
                                color = textSecondary,
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            haptics.softTap()
                            onDismiss()
                        },
                        modifier = Modifier.pressScale(0.92f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Audio Info",
                            tint = textSecondary,
                        )
                    }
                }

                // Active Mode Banner (Bit-Perfect / Hi-Res)
                if (info.bitPerfectMode || info.isHiRes) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (info.bitPerfectMode) {
                            primaryAccent.copy(alpha = 0.18f)
                        } else {
                            Color(0xFF232634)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HighQuality,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = when {
                                    info.bitPerfectMode && info.bitPerfectMixerAvailable ->
                                        "Bit-Perfect Active • Direct USB DAC Mixer"
                                    info.bitPerfectMode ->
                                        "Bit-Perfect Active • All Software DSP Bypassed"
                                    else ->
                                        "Hi-Res Lossless Source • ${info.bitDepth}-bit / ${info.sampleRateKhzLabel}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = textPrimary,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Stage 1: Track
                SignalChainNode(
                    icon = Icons.Rounded.MusicNote,
                    title = "Track",
                    accent = primaryAccent,
                    cardColor = cardBg,
                    showDownArrow = true,
                ) {
                    val bitrateText = if (info.bitrateKbps > 0) "${info.bitrateKbps} kbps" else "Lossless"
                    SignalInfoRow("Format", "${info.codec} • ${info.channelLabel}", textSecondary, textPrimary)
                    SignalInfoRow("Quality", "${info.sampleRateKhzLabel} / ${info.bitDepth}-bit • $bitrateText", textSecondary, textPrimary)
                    SignalInfoRow("Gapless", if (info.gaplessEnabled) "Enabled (Media3)" else "Off", textSecondary, textPrimary)
                }

                // Stage 2: Decoder
                SignalChainNode(
                    icon = Icons.Rounded.Memory,
                    title = "Decoder",
                    accent = primaryAccent,
                    cardColor = cardBg,
                    showDownArrow = true,
                ) {
                    SignalInfoRow("Engine", info.decoderName, textSecondary, textPrimary)
                }

                // Stage 3: DSP
                SignalChainNode(
                    icon = Icons.Rounded.Equalizer,
                    title = "DSP",
                    accent = primaryAccent,
                    cardColor = cardBg,
                    showDownArrow = true,
                ) {
                    SignalInfoRow("Pipeline", info.processingFormat, textSecondary, textPrimary)
                    SignalInfoRow(
                        label = "Equalizer",
                        value = if (info.bitPerfectMode) {
                            "Locked (Bit-Perfect)"
                        } else if (info.eqEnabled) {
                            "On • ${info.eqPresetLabel} (${info.eqBandCount} bands)"
                        } else {
                            "Off"
                        },
                        labelColor = textSecondary,
                        valueColor = primaryAccent,
                        onClick = {
                            haptics.softTap()
                            onDismiss()
                            onNavigateToEqualizer()
                        },
                    )
                    SignalInfoRow(
                        label = "Stereo Width",
                        value = if (info.bitPerfectMode) {
                            "Bypassed (100%)"
                        } else if (info.stereoWideningEnabled) {
                            "${info.stereoWidthPercent}%"
                        } else {
                            "Off (100%)"
                        },
                        labelColor = textSecondary,
                        valueColor = primaryAccent,
                        onClick = {
                            haptics.softTap()
                            onDismiss()
                            onNavigateToEqualizer()
                        },
                    )
                    SignalInfoRow("Balance / Latency", "${info.balanceLabel} • ~${info.estimatedLatencyMs} ms", textSecondary, textPrimary)
                }

                // Stage 4: Resampler / Output Route
                SignalChainNode(
                    icon = Icons.Rounded.Headphones,
                    title = "Resampler / Output Route",
                    accent = primaryAccent,
                    cardColor = cardBg,
                    showDownArrow = false,
                ) {
                    SignalInfoRow("Output", info.outputDeviceName, textSecondary, textPrimary)
                    SignalInfoRow(
                        label = "Sample Rate",
                        value = "${info.sampleRateKhzLabel} → ${info.outputSampleRateKhzLabel}",
                        labelColor = textSecondary,
                        valueColor = textPrimary,
                    )
                    SignalInfoRow(
                        label = "Bit-Perfect",
                        value = when {
                            info.bitPerfectMode && info.bitPerfectMixerAvailable -> "Active (Hardware Mixer)"
                            info.bitPerfectMode -> "Active (Software Bypass)"
                            else -> "Off (Tap to configure)"
                        },
                        labelColor = textSecondary,
                        valueColor = primaryAccent,
                        onClick = {
                            haptics.softTap()
                            onDismiss()
                            onNavigateToEqualizer()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SignalChainNode(
    icon: ImageVector,
    title: String,
    accent: Color,
    cardColor: Color,
    showDownArrow: Boolean,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        // Left timeline rail with node circle + downward arrow
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(34.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.22f),
                modifier = Modifier.size(30.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            if (showDownArrow) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(28.dp)
                        .background(accent.copy(alpha = 0.35f)),
                )
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = null,
                    tint = accent.copy(alpha = 0.75f),
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Right stage card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = cardColor,
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (showDownArrow) 10.dp else 0.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = accent,
                )
                content()
            }
        }
    }
}

@Composable
private fun SignalInfoRow(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onClick)
                        .padding(vertical = 2.dp)
                } else {
                    Modifier
                },
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = labelColor,
            modifier = Modifier.padding(end = 8.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                textDecoration = if (onClick != null) TextDecoration.Underline else TextDecoration.None,
            ),
            color = valueColor,
        )
    }
}
