package com.example.jeffrey.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.jeffrey.BuildConfig
import com.example.jeffrey.data.model.LibraryTab
import com.example.jeffrey.data.settings.ColorFidelity
import com.example.jeffrey.data.settings.ColorSource
import com.example.jeffrey.data.settings.ExpressiveSeedPresets
import com.example.jeffrey.data.settings.HapticIntensity
import com.example.jeffrey.data.settings.ListDensity
import com.example.jeffrey.data.settings.MotionPreset
import com.example.jeffrey.data.settings.PlaybarStyle
import com.example.jeffrey.data.settings.ThemeMode
import com.example.jeffrey.data.settings.UserSettings
import com.example.jeffrey.ui.components.ExpressivePlaybar
import com.example.jeffrey.ui.haptics.LocalHaptics
import com.example.jeffrey.ui.motion.pressScale
import kotlin.math.roundToInt

private const val DEV_INSTAGRAM_URL = "https://www.instagram.com/suhasmadeit"
private const val DEV_SPOTIFY_URL =
    "https://open.spotify.com/artist/2jlHroSyGif2UZEBgtMy4p?si=hHiCaKGZTUinO4VlWbvROA&utm_source=copy-link&sci=spotify%3Acard-config%3A3RoSJpqei5HJcjfEH8LEjS"
private const val DEV_APPLE_MUSIC_URL = "https://music.apple.com/in/artist/project-5/6817220178?ls"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    totalSongs: Int,
    onBack: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onToggleBitPerfect: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onColorSourceChange: (ColorSource) -> Unit,
    onColorFidelityChange: (ColorFidelity) -> Unit,
    onSeedColorChange: (Long) -> Unit,
    onAdaptationIntensityChange: (Float) -> Unit,
    onAlbumArtGlowToggle: (Boolean) -> Unit,
    onPlaybarStyleChange: (PlaybarStyle) -> Unit,
    onPlaybarThicknessChange: (Float) -> Unit,
    onPlaybarGlowToggle: (Boolean) -> Unit,
    onVisualizerSensitivityChange: (Float) -> Unit,
    onVisualizerDecaySpeedChange: (Float) -> Unit,
    onVisualizerPeakHoldCapsToggle: (Boolean) -> Unit,
    onWavySeekbarToggle: (Boolean) -> Unit,
    onWaveAmplitudeChange: (Float) -> Unit,
    onWaveSpeedChange: (Float) -> Unit,
    onAlbumArtRadiusChange: (Int) -> Unit,
    onCircularSpinningToggle: (Boolean) -> Unit,
    onShowFormatBadgeToggle: (Boolean) -> Unit,
    onToggleTabVisibility: (LibraryTab) -> Unit,
    onListDensityChange: (ListDensity) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onAnimationsEnabledToggle: (Boolean) -> Unit,
    onHapticsEnabledToggle: (Boolean) -> Unit,
    onHapticIntensityChange: (HapticIntensity) -> Unit,
    onMotionPresetChange: (MotionPreset) -> Unit,
    onRescanLibrary: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    var showLicensesDialog by remember { mutableStateOf(false) }

    fun openExternalUri(uriString: String) {
        haptics.softTap()
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString))
            context.startActivity(intent)
        }
    }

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
            // Header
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
                Column {
                    Text(
                        text = "Customization",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Material 3 Expressive Settings",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 0. Audio Effects, EQ & Bit-Perfect Card
                item {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .pressScale(0.97f)
                                    .clickable {
                                        haptics.softTap()
                                        onOpenEqualizer()
                                    }
                                    .padding(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Equalizer,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Equalizer & Stereo Widening",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    val status = if (settings.bitPerfectMode) {
                                        "Bit-Perfect Active — EQ & DSP Disabled"
                                    } else {
                                        val eqStatus = if (settings.eqEnabled) "EQ: ${settings.eqPreset.label}" else "EQ: Off"
                                        val stereoStatus = if (settings.stereoWideningEnabled) {
                                            "Stereo: ${(settings.stereoWidth * 100).roundToInt()}%"
                                        } else {
                                            "Stereo: Off"
                                        }
                                        "$eqStatus • $stereoStatus"
                                    }
                                    Text(
                                        text = status,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f),
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.HighQuality,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Bit-Perfect Mode",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        Text(
                                            text = "Untouched PCM pass-through",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                        )
                                    }
                                }
                                Switch(
                                    checked = settings.bitPerfectMode,
                                    onCheckedChange = { enabled ->
                                        haptics.doublePulse()
                                        onToggleBitPerfect(enabled)
                                    },
                                )
                            }
                        }
                    }
                }

                // 1. Theme & Colors
                item {
                    SettingsSectionCard(
                        title = "Theme & Colors",
                        icon = Icons.Rounded.ColorLens,
                    ) {
                        Text(
                            text = "Theme Mode",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = {
                                        haptics.microTick()
                                        onThemeModeChange(mode)
                                    },
                                    label = { Text(mode.label) },
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.pressScale(0.95f),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Color Source",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ColorSource.entries.forEach { source ->
                                val selected = settings.colorSource == source
                                Surface(
                                    onClick = {
                                        haptics.softTap()
                                        onColorSourceChange(source)
                                    },
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pressScale(0.97f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = source.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                            )
                                            Text(
                                                text = source.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                            )
                                        }
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (settings.colorSource != ColorSource.DYNAMIC_WALLPAPER) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Color Fidelity",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ColorFidelity.entries.forEach { fidelity ->
                                    FilterChip(
                                        selected = settings.colorFidelity == fidelity,
                                        onClick = {
                                            haptics.microTick()
                                            onColorFidelityChange(fidelity)
                                        },
                                        label = { Text(fidelity.label) },
                                        shape = RoundedCornerShape(20.dp),
                                        modifier = Modifier.pressScale(0.95f),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            val intensityLabel = when {
                                settings.adaptationIntensity < 0.34f -> "Subtle"
                                settings.adaptationIntensity < 0.72f -> "Balanced"
                                else -> "Vivid"
                            }
                            SettingsSliderRow(
                                label = "Vividness / Saturation",
                                valueText = intensityLabel,
                                value = settings.adaptationIntensity,
                                valueRange = 0f..1f,
                                onValueChange = onAdaptationIntensityChange,
                            )
                        }

                        if (settings.colorSource == ColorSource.CUSTOM_SEED) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Custom Seed Color",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ExpressiveSeedPresets.forEach { (label, argb) ->
                                    val selected = settings.customSeedColor == argb
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .pressScale(0.90f)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .then(
                                                if (selected) {
                                                    Modifier.border(
                                                        width = 3.dp,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        shape = CircleShape,
                                                    )
                                                } else {
                                                    Modifier
                                                },
                                            )
                                            .clickable {
                                                haptics.microTick()
                                                onSeedColorChange(argb)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = label,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Now Playing Style
                item {
                    SettingsSectionCard(
                        title = "Now Playing Style",
                        icon = Icons.Rounded.MusicNote,
                    ) {
                        Text(
                            text = "Playbar Style (10 Styles)",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        // Live preview of the selected Playbar style
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                ExpressivePlaybar(
                                    progress = 0.62f,
                                    isPlaying = true,
                                    style = settings.playbarStyle,
                                    wavyEnabled = settings.wavySeekbarEnabled,
                                    thicknessDp = settings.playbarThicknessDp,
                                    amplitudeScale = settings.waveAmplitude,
                                    speedScale = settings.waveSpeed,
                                    glowEnabled = settings.playbarGlowEnabled,
                                    onSeek = {},
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PlaybarStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = settings.playbarStyle == style,
                                    onClick = {
                                        haptics.microTick()
                                        onPlaybarStyleChange(style)
                                    },
                                    label = { Text(style.label) },
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.pressScale(0.95f),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        SettingsSliderRow(
                            label = "Playbar Thickness",
                            valueText = "%.1f dp".format(java.util.Locale.US, settings.playbarThicknessDp),
                            value = settings.playbarThicknessDp,
                            valueRange = 2.0f..8.0f,
                            onValueChange = onPlaybarThicknessChange,
                        )

                        SettingsSwitchRow(
                            title = "Playbar Outer Glow",
                            subtitle = "Soft neon accent halo along played track",
                            checked = settings.playbarGlowEnabled,
                            onCheckedChange = {
                                haptics.softTap()
                                onPlaybarGlowToggle(it)
                            },
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        SettingsSliderRow(
                            label = "Visualizer Sensitivity / Punchiness",
                            valueText = "${(settings.visualizerSensitivity * 100).roundToInt()}%",
                            value = settings.visualizerSensitivity,
                            valueRange = 0.5f..2.0f,
                            onValueChange = onVisualizerSensitivityChange,
                        )
                        SettingsSliderRow(
                            label = "Visualizer Decay Speed",
                            valueText = "${(settings.visualizerDecaySpeed * 100).roundToInt()}%",
                            value = settings.visualizerDecaySpeed,
                            valueRange = 0.4f..2.0f,
                            onValueChange = onVisualizerDecaySpeedChange,
                        )
                        SettingsSwitchRow(
                            title = "Peak-Hold Caps",
                            subtitle = "Catch drum transients & drop smoothly with gravity",
                            checked = settings.visualizerPeakHoldCaps,
                            onCheckedChange = {
                                haptics.softTap()
                                onVisualizerPeakHoldCapsToggle(it)
                            },
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        SettingsSwitchRow(
                            title = "Wave Motion on Playbar",
                            subtitle = "Animate wave styles while playing",
                            checked = settings.wavySeekbarEnabled,
                            onCheckedChange = {
                                haptics.softTap()
                                onWavySeekbarToggle(it)
                            },
                        )

                        if (settings.wavySeekbarEnabled) {
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingsSliderRow(
                                label = "Wave Amplitude",
                                valueText = "${(settings.waveAmplitude * 100).roundToInt()}%",
                                value = settings.waveAmplitude,
                                valueRange = 0.4f..2.0f,
                                onValueChange = onWaveAmplitudeChange,
                            )
                            SettingsSliderRow(
                                label = "Wave Speed",
                                valueText = "${(settings.waveSpeed * 100).roundToInt()}%",
                                value = settings.waveSpeed,
                                valueRange = 0.4f..2.2f,
                                onValueChange = onWaveSpeedChange,
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        SettingsSwitchRow(
                            title = "Album Art Drop Shadow / Glow",
                            subtitle = "Off by default for a crisp flat M3E look",
                            checked = settings.albumArtGlowEnabled,
                            onCheckedChange = {
                                haptics.softTap()
                                onAlbumArtGlowToggle(it)
                            },
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        SettingsSwitchRow(
                            title = "Circular Spinning Art",
                            subtitle = "Vinyl-style rotating cover while playing",
                            checked = settings.circularSpinningArt,
                            onCheckedChange = {
                                haptics.softTap()
                                onCircularSpinningToggle(it)
                            },
                        )

                        if (!settings.circularSpinningArt) {
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingsSliderRow(
                                label = "Album Art Corner Radius",
                                valueText = "${settings.albumArtCornerRadiusDp} dp",
                                value = settings.albumArtCornerRadiusDp.toFloat(),
                                valueRange = 0f..36f,
                                onValueChange = { onAlbumArtRadiusChange(it.roundToInt()) },
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        SettingsSwitchRow(
                            title = "Audio Format & Bitrate Badge",
                            subtitle = "Show codec & kbps pill (e.g. FLAC, 320 kbps)",
                            checked = settings.showAudioFormatBadge,
                            onCheckedChange = {
                                haptics.softTap()
                                onShowFormatBadgeToggle(it)
                            },
                        )
                    }
                }

                // 3. Haptics & Motion
                item {
                    SettingsSectionCard(
                        title = "Haptics & Motion",
                        icon = Icons.Rounded.Vibration,
                    ) {
                        SettingsSwitchRow(
                            title = "Expressive Animations",
                            subtitle = "Turn off for instant transitions & maximum battery savings",
                            checked = settings.animationsEnabled,
                            onCheckedChange = { enabled ->
                                haptics.softTap()
                                onAnimationsEnabledToggle(enabled)
                            },
                        )

                        if (settings.animationsEnabled) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Animation,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Motion Physics Preset",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MotionPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = settings.motionPreset == preset,
                                        onClick = {
                                            haptics.microTick()
                                            onMotionPresetChange(preset)
                                        },
                                        label = { Text(preset.label) },
                                        shape = RoundedCornerShape(20.dp),
                                        modifier = Modifier.pressScale(0.95f),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        Spacer(modifier = Modifier.height(14.dp))

                        SettingsSwitchRow(
                            title = "Tactile Haptics",
                            subtitle = "Layered feedback across taps, clicks, detents & seek",
                            checked = settings.hapticsEnabled,
                            onCheckedChange = { enabled ->
                                haptics.enabled = enabled
                                if (enabled) haptics.firmClick()
                                onHapticsEnabledToggle(enabled)
                            },
                        )

                        if (settings.hapticsEnabled) {
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HapticIntensity.entries.forEach { level ->
                                    FilterChip(
                                        selected = settings.hapticIntensity == level,
                                        onClick = {
                                            onHapticIntensityChange(level)
                                            haptics.intensity = level
                                            if (level != HapticIntensity.OFF) haptics.firmClick()
                                        },
                                        label = { Text(level.label) },
                                        shape = RoundedCornerShape(20.dp),
                                        modifier = Modifier.pressScale(0.95f),
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Layout Controls
                item {
                    SettingsSectionCard(
                        title = "Layout & Typography",
                        icon = Icons.Rounded.ViewAgenda,
                    ) {
                        Text(
                            text = "Visible Library Tabs",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Keep at least one tab enabled",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LibraryTab.entries.forEach { tab ->
                                val isVisible = tab in settings.visibleTabs
                                FilterChip(
                                    selected = isVisible,
                                    onClick = {
                                        haptics.microTick()
                                        onToggleTabVisibility(tab)
                                    },
                                    label = { Text(tab.label) },
                                    leadingIcon = if (isVisible) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.pressScale(0.95f),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Song List Density",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ListDensity.entries.forEach { density ->
                                FilterChip(
                                    selected = settings.listDensity == density,
                                    onClick = {
                                        haptics.microTick()
                                        onListDensityChange(density)
                                    },
                                    label = { Text(density.label) },
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.pressScale(0.95f),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        SettingsSliderRow(
                            label = "App Font Scale",
                            valueText = "${(settings.fontScale * 100).roundToInt()}%",
                            value = settings.fontScale,
                            valueRange = 0.85f..1.30f,
                            onValueChange = onFontScaleChange,
                        )
                    }
                }

                // 5. Local Library
                item {
                    SettingsSectionCard(
                        title = "Local Library",
                        icon = Icons.Rounded.Tune,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "$totalSongs cached tracks",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "Stored locally via Room",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    haptics.softTap()
                                    onRescanLibrary()
                                },
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.pressScale(0.95f),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Rescan")
                            }
                        }
                    }
                }

                // 6. About the Developer
                item {
                    SettingsSectionCard(
                        title = "About the Developer",
                        icon = Icons.Rounded.Person,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier.size(54.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "5M",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Suhas Reddy (5MADEIT)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Jeffrey v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Independent music producer & developer based in Bengaluru crafting an offline-first audiophile player with Material 3 Expressive craft.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AssistChip(
                                onClick = { openExternalUri(DEV_INSTAGRAM_URL) },
                                label = { Text("@suhasmadeit") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Public,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.pressScale(0.95f),
                            )
                            AssistChip(
                                onClick = { openExternalUri(DEV_SPOTIFY_URL) },
                                label = { Text("Spotify") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.LibraryMusic,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.pressScale(0.95f),
                            )
                            AssistChip(
                                onClick = { openExternalUri(DEV_APPLE_MUSIC_URL) },
                                label = { Text("Apple Music") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.pressScale(0.95f),
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .pressScale(0.97f)
                                .clickable {
                                    haptics.softTap()
                                    showLicensesDialog = true
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "Open Source Libraries",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Media3, Jetpack Compose, Coil, Room & Palette",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    if (showLicensesDialog) {
        OpenSourceLibrariesDialog(onDismiss = { showLicensesDialog = false })
    }
}

@Composable
private fun OpenSourceLibrariesDialog(onDismiss: () -> Unit) {
    val libraries = listOf(
        "AndroidX Media3 (ExoPlayer & MediaSession)" to "Apache License 2.0 — Offline audio playback & PCM DSP pipeline",
        "Jetpack Compose & Material 3" to "Apache License 2.0 — Declarative UI & Material 3 Expressive components",
        "Coil Compose" to "Apache License 2.0 — Full-res embedded album art loading & caching",
        "AndroidX Room" to "Apache License 2.0 — Local SQLite library & playlist persistence",
        "AndroidX Palette & DataStore" to "Apache License 2.0 — Album cover color extraction & preferences storage",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Open Source Libraries",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                libraries.forEach { (name, desc) ->
                    Column {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun SettingsSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
        )
    }
}
