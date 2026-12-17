package com.example.jeffrey.data.settings

import com.example.jeffrey.data.model.LibraryTab

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("Pure Black"),
}

enum class ColorSource(val label: String, val subtitle: String) {
    DYNAMIC_WALLPAPER("Material You", "Follow system wallpaper colors"),
    ALBUM_ART("Album Art", "Adapt palette to the current cover"),
    CUSTOM_SEED("Custom Seed", "Pick your own expressive accent"),
}

enum class ColorFidelity(val label: String, val subtitle: String) {
    TONAL_M3("Tonal M3", "Balanced Material 3 tonal palette"),
    TRUE_MATCH("True Match", "Exact dominant/vibrant hex from cover art"),
    MONOCHROME("Monochrome", "Subtle neutral tinting"),
}

enum class PlaybarStyle(val label: String) {
    WAVY("M3E Wavy"),
    SOLID_PILL("Solid Pill"),
    NEON_GLOW("Neon Glow"),
    GRADIENT_BEAM("Gradient Beam"),
    AUDIO_WAVEFORM("Waveform"),
    SEGMENTED_DASHES("Segmented"),
    DOUBLE_WAVE("Double Wave"),
    STEPPED_EQ("Stepped EQ"),
    DOTTED_BEADS("Dotted Beads"),
    MINIMAL_HAIRLINE("Hairline"),
}

enum class EqBandCount(val count: Int, val label: String) {
    BANDS_5(5, "5-Band"),
    BANDS_10(10, "10-Band"),
    BANDS_15(15, "15-Band"),
    BANDS_35(35, "35-Band"),
}

enum class ListDensity(val label: String) {
    COMPACT("Compact"),
    ROOMY("Roomy"),
}

enum class EqPreset(val label: String) {
    FLAT("Flat"),
    BASS_BOOST("Bass Boost"),
    VOCAL("Vocal"),
    TREBLE("Treble"),
    HIP_HOP("Hip-Hop"),
    ELECTRONIC("Electronic"),
    CUSTOM("Custom"),
}

enum class HapticIntensity(val label: String, val multiplier: Float) {
    OFF("Off", 0f),
    SUBTLE("Subtle", 0.55f),
    BALANCED("Balanced", 0.85f),
    CRISP("Crisp", 1.15f),
}

enum class MotionPreset(val label: String) {
    GENTLE("Gentle"),
    EXPRESSIVE("Expressive"),
    SNAPPY("Snappy"),
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorSource: ColorSource = ColorSource.DYNAMIC_WALLPAPER,
    val colorFidelity: ColorFidelity = ColorFidelity.TONAL_M3,
    val customSeedColor: Long = 0xFF6750A4L,
    val adaptationIntensity: Float = 0.65f,
    val albumArtGlowEnabled: Boolean = false,
    val nowPlayingFullScreen: Boolean = false,
    val playbarStyle: PlaybarStyle = PlaybarStyle.WAVY,
    val playbarThicknessDp: Float = 4.0f,
    val playbarGlowEnabled: Boolean = false,
    val visualizerSensitivity: Float = 1.0f,
    val visualizerDecaySpeed: Float = 1.0f,
    val visualizerPeakHoldCaps: Boolean = true,
    val wavySeekbarEnabled: Boolean = true,
    val waveAmplitude: Float = 1.0f,
    val waveSpeed: Float = 1.0f,
    val albumArtCornerRadiusDp: Int = 28,
    val circularSpinningArt: Boolean = false,
    val showAudioFormatBadge: Boolean = true,
    val visibleTabs: Set<LibraryTab> = LibraryTab.entries.toSet(),
    val listDensity: ListDensity = ListDensity.ROOMY,
    val fontScale: Float = 1.0f,
    // Audio Effects, Multi-Band EQ & Bit-Perfect
    val bitPerfectMode: Boolean = false,
    val eqEnabled: Boolean = false,
    val eqBandCount: EqBandCount = EqBandCount.BANDS_10,
    val eqPreset: EqPreset = EqPreset.FLAT,
    val eqBandLevelsDb: List<Float> = emptyList(),
    val eqPreampDb: Float = 0f,
    val eqAutoPreampLimiter: Boolean = true,
    val bassBoostStrength: Int = 0,
    val stereoWideningEnabled: Boolean = false,
    val stereoWidth: Float = 1.0f,
    // Haptics & Motion
    val animationsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val hapticIntensity: HapticIntensity = HapticIntensity.BALANCED,
    val motionPreset: MotionPreset = MotionPreset.EXPRESSIVE,
    // Favorites
    val favoriteSongIds: Set<Long> = emptySet(),
)

val ExpressiveSeedPresets: List<Pair<String, Long>> = listOf(
    "Iris" to 0xFF6750A4L,
    "Crimson" to 0xFFB3261EL,
    "Tangerine" to 0xFFD95B26L,
    "Amber" to 0xFFB57C00L,
    "Emerald" to 0xFF146C43L,
    "Teal" to 0xFF006A6AL,
    "Cobalt" to 0xFF1A56DBL,
    "Magenta" to 0xFFB5176EL,
)
