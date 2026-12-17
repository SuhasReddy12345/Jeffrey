package com.example.jeffrey.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.jeffrey.data.model.LibraryTab
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "jeffrey_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_SOURCE = stringPreferencesKey("color_source")
        val COLOR_FIDELITY = stringPreferencesKey("color_fidelity")
        val CUSTOM_SEED_COLOR = longPreferencesKey("custom_seed_color")
        val ADAPTATION_INTENSITY = floatPreferencesKey("adaptation_intensity")
        val ALBUM_ART_GLOW = booleanPreferencesKey("album_art_glow")
        val NOW_PLAYING_FULLSCREEN = booleanPreferencesKey("now_playing_fullscreen")
        val PLAYBAR_STYLE = stringPreferencesKey("playbar_style")
        val PLAYBAR_THICKNESS = floatPreferencesKey("playbar_thickness")
        val PLAYBAR_GLOW = booleanPreferencesKey("playbar_glow")
        val VISUALIZER_SENSITIVITY = floatPreferencesKey("visualizer_sensitivity")
        val VISUALIZER_DECAY_SPEED = floatPreferencesKey("visualizer_decay_speed")
        val VISUALIZER_PEAK_HOLD_CAPS = booleanPreferencesKey("visualizer_peak_hold_caps")
        val WAVY_SEEKBAR = booleanPreferencesKey("wavy_seekbar")
        val WAVE_AMPLITUDE = floatPreferencesKey("wave_amplitude")
        val WAVE_SPEED = floatPreferencesKey("wave_speed")
        val ART_CORNER_RADIUS = intPreferencesKey("art_corner_radius")
        val CIRCULAR_SPINNING_ART = booleanPreferencesKey("circular_spinning_art")
        val SHOW_FORMAT_BADGE = booleanPreferencesKey("show_format_badge")
        val VISIBLE_TABS = stringSetPreferencesKey("visible_tabs")
        val LIST_DENSITY = stringPreferencesKey("list_density")
        val FONT_SCALE = floatPreferencesKey("font_scale")

        // EQ, Multi-Band, Preamp, Limiter, Stereo & Bit-Perfect
        val BIT_PERFECT_MODE = booleanPreferencesKey("bit_perfect_mode")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_BAND_COUNT = stringPreferencesKey("eq_band_count")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BAND_LEVELS_DB = stringPreferencesKey("eq_band_levels_db")
        val EQ_PREAMP_DB = floatPreferencesKey("eq_preamp_db")
        val EQ_AUTO_PREAMP_LIMITER = booleanPreferencesKey("eq_auto_preamp_limiter")
        val BASS_BOOST_STRENGTH = intPreferencesKey("bass_boost_strength")
        val STEREO_WIDENING_ENABLED = booleanPreferencesKey("stereo_widening_enabled")
        val STEREO_WIDTH = floatPreferencesKey("stereo_width")

        // Haptics, Motion & Favorites
        val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val HAPTIC_INTENSITY = stringPreferencesKey("haptic_intensity")
        val MOTION_PRESET = stringPreferencesKey("motion_preset")
        val FAVORITE_SONG_IDS = stringSetPreferencesKey("favorite_song_ids")
    }

    val settings: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        val themeMode = prefs[Keys.THEME_MODE]
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM

        val colorSource = prefs[Keys.COLOR_SOURCE]
            ?.let { runCatching { ColorSource.valueOf(it) }.getOrNull() }
            ?: ColorSource.DYNAMIC_WALLPAPER

        val colorFidelity = prefs[Keys.COLOR_FIDELITY]
            ?.let { runCatching { ColorFidelity.valueOf(it) }.getOrNull() }
            ?: ColorFidelity.TONAL_M3

        val playbarStyle = prefs[Keys.PLAYBAR_STYLE]
            ?.let { runCatching { PlaybarStyle.valueOf(it) }.getOrNull() }
            ?: PlaybarStyle.WAVY

        val eqBandCount = prefs[Keys.EQ_BAND_COUNT]
            ?.let { runCatching { EqBandCount.valueOf(it) }.getOrNull() }
            ?: EqBandCount.BANDS_10

        val listDensity = prefs[Keys.LIST_DENSITY]
            ?.let { runCatching { ListDensity.valueOf(it) }.getOrNull() }
            ?: ListDensity.ROOMY

        val storedTabs = prefs[Keys.VISIBLE_TABS]
            ?.mapNotNull { runCatching { LibraryTab.valueOf(it) }.getOrNull() }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: LibraryTab.entries.toSet()

        val eqPreset = prefs[Keys.EQ_PRESET]
            ?.let { runCatching { EqPreset.valueOf(it) }.getOrNull() }
            ?: EqPreset.FLAT

        val eqBands = prefs[Keys.EQ_BAND_LEVELS_DB]
            ?.takeIf { it.isNotBlank() }
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?: emptyList()

        val hapticIntensity = prefs[Keys.HAPTIC_INTENSITY]
            ?.let { runCatching { HapticIntensity.valueOf(it) }.getOrNull() }
            ?: HapticIntensity.BALANCED

        val motionPreset = prefs[Keys.MOTION_PRESET]
            ?.let { runCatching { MotionPreset.valueOf(it) }.getOrNull() }
            ?: MotionPreset.EXPRESSIVE

        val favoriteIds = prefs[Keys.FAVORITE_SONG_IDS]
            ?.mapNotNull { it.toLongOrNull() }
            ?.toSet()
            ?: emptySet()

        UserSettings(
            themeMode = themeMode,
            colorSource = colorSource,
            colorFidelity = colorFidelity,
            customSeedColor = prefs[Keys.CUSTOM_SEED_COLOR] ?: 0xFF6750A4L,
            adaptationIntensity = (prefs[Keys.ADAPTATION_INTENSITY] ?: 0.65f).coerceIn(0f, 1f),
            albumArtGlowEnabled = prefs[Keys.ALBUM_ART_GLOW] ?: false,
            nowPlayingFullScreen = prefs[Keys.NOW_PLAYING_FULLSCREEN] ?: false,
            playbarStyle = playbarStyle,
            playbarThicknessDp = (prefs[Keys.PLAYBAR_THICKNESS] ?: 4.0f).coerceIn(2.0f, 8.0f),
            playbarGlowEnabled = prefs[Keys.PLAYBAR_GLOW] ?: false,
            visualizerSensitivity = (prefs[Keys.VISUALIZER_SENSITIVITY] ?: 1.0f).coerceIn(0.5f, 2.0f),
            visualizerDecaySpeed = (prefs[Keys.VISUALIZER_DECAY_SPEED] ?: 1.0f).coerceIn(0.4f, 2.0f),
            visualizerPeakHoldCaps = prefs[Keys.VISUALIZER_PEAK_HOLD_CAPS] ?: true,
            wavySeekbarEnabled = prefs[Keys.WAVY_SEEKBAR] ?: true,
            waveAmplitude = (prefs[Keys.WAVE_AMPLITUDE] ?: 1.0f).coerceIn(0.4f, 2.0f),
            waveSpeed = (prefs[Keys.WAVE_SPEED] ?: 1.0f).coerceIn(0.4f, 2.2f),
            albumArtCornerRadiusDp = (prefs[Keys.ART_CORNER_RADIUS] ?: 28).coerceIn(0, 36),
            circularSpinningArt = prefs[Keys.CIRCULAR_SPINNING_ART] ?: false,
            showAudioFormatBadge = prefs[Keys.SHOW_FORMAT_BADGE] ?: true,
            visibleTabs = storedTabs,
            listDensity = listDensity,
            fontScale = (prefs[Keys.FONT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.30f),
            bitPerfectMode = prefs[Keys.BIT_PERFECT_MODE] ?: false,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            eqBandCount = eqBandCount,
            eqPreset = eqPreset,
            eqBandLevelsDb = eqBands,
            eqPreampDb = (prefs[Keys.EQ_PREAMP_DB] ?: 0f).coerceIn(-12f, 12f),
            eqAutoPreampLimiter = prefs[Keys.EQ_AUTO_PREAMP_LIMITER] ?: true,
            bassBoostStrength = (prefs[Keys.BASS_BOOST_STRENGTH] ?: 0).coerceIn(0, 1000),
            stereoWideningEnabled = prefs[Keys.STEREO_WIDENING_ENABLED] ?: false,
            stereoWidth = (prefs[Keys.STEREO_WIDTH] ?: 1.0f).coerceIn(0f, 2f),
            animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            hapticIntensity = hapticIntensity,
            motionPreset = motionPreset,
            favoriteSongIds = favoriteIds,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setColorSource(source: ColorSource) {
        context.settingsDataStore.edit { it[Keys.COLOR_SOURCE] = source.name }
    }

    suspend fun setColorFidelity(fidelity: ColorFidelity) {
        context.settingsDataStore.edit { it[Keys.COLOR_FIDELITY] = fidelity.name }
    }

    suspend fun setCustomSeedColor(argb: Long) {
        context.settingsDataStore.edit { it[Keys.CUSTOM_SEED_COLOR] = argb }
    }

    suspend fun setAdaptationIntensity(intensity: Float) {
        context.settingsDataStore.edit { it[Keys.ADAPTATION_INTENSITY] = intensity.coerceIn(0f, 1f) }
    }

    suspend fun setAlbumArtGlowEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.ALBUM_ART_GLOW] = enabled }
    }

    suspend fun setNowPlayingFullScreen(fullScreen: Boolean) {
        context.settingsDataStore.edit { it[Keys.NOW_PLAYING_FULLSCREEN] = fullScreen }
    }

    suspend fun setPlaybarStyle(style: PlaybarStyle) {
        context.settingsDataStore.edit { it[Keys.PLAYBAR_STYLE] = style.name }
    }

    suspend fun setPlaybarThickness(thicknessDp: Float) {
        context.settingsDataStore.edit { it[Keys.PLAYBAR_THICKNESS] = thicknessDp.coerceIn(2.0f, 8.0f) }
    }

    suspend fun setPlaybarGlowEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.PLAYBAR_GLOW] = enabled }
    }

    suspend fun setVisualizerSensitivity(sensitivity: Float) {
        context.settingsDataStore.edit { it[Keys.VISUALIZER_SENSITIVITY] = sensitivity.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setVisualizerDecaySpeed(decaySpeed: Float) {
        context.settingsDataStore.edit { it[Keys.VISUALIZER_DECAY_SPEED] = decaySpeed.coerceIn(0.4f, 2.0f) }
    }

    suspend fun setVisualizerPeakHoldCaps(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.VISUALIZER_PEAK_HOLD_CAPS] = enabled }
    }

    suspend fun setWavySeekbarEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.WAVY_SEEKBAR] = enabled }
    }

    suspend fun setWaveAmplitude(amplitude: Float) {
        context.settingsDataStore.edit { it[Keys.WAVE_AMPLITUDE] = amplitude.coerceIn(0.4f, 2.0f) }
    }

    suspend fun setWaveSpeed(speed: Float) {
        context.settingsDataStore.edit { it[Keys.WAVE_SPEED] = speed.coerceIn(0.4f, 2.2f) }
    }

    suspend fun setAlbumArtCornerRadius(radiusDp: Int) {
        context.settingsDataStore.edit { it[Keys.ART_CORNER_RADIUS] = radiusDp.coerceIn(0, 36) }
    }

    suspend fun setCircularSpinningArt(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.CIRCULAR_SPINNING_ART] = enabled }
    }

    suspend fun setShowAudioFormatBadge(show: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_FORMAT_BADGE] = show }
    }

    suspend fun toggleTabVisibility(tab: LibraryTab) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.VISIBLE_TABS]
                ?.mapNotNull { runCatching { LibraryTab.valueOf(it) }.getOrNull() }
                ?.toMutableSet()
                ?: LibraryTab.entries.toMutableSet()

            if (tab in current) {
                if (current.size > 1) {
                    current.remove(tab)
                }
            } else {
                current.add(tab)
            }
            prefs[Keys.VISIBLE_TABS] = current.map { it.name }.toSet()
        }
    }

    suspend fun setListDensity(density: ListDensity) {
        context.settingsDataStore.edit { it[Keys.LIST_DENSITY] = density.name }
    }

    suspend fun setFontScale(scale: Float) {
        context.settingsDataStore.edit { it[Keys.FONT_SCALE] = scale.coerceIn(0.85f, 1.30f) }
    }

    suspend fun setBitPerfectMode(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.BIT_PERFECT_MODE] = enabled }
    }

    suspend fun setEqEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.EQ_ENABLED] = enabled }
    }

    suspend fun setEqBandCount(bandCount: EqBandCount, resetBandsDb: List<Float>) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.EQ_BAND_COUNT] = bandCount.name
            prefs[Keys.EQ_BAND_LEVELS_DB] = resetBandsDb.joinToString(",") { "%.2f".format(Locale.US, it) }
        }
    }

    suspend fun setEqPresetAndBands(preset: EqPreset, bandsDb: List<Float>) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.EQ_PRESET] = preset.name
            prefs[Keys.EQ_BAND_LEVELS_DB] = bandsDb.joinToString(",") { "%.2f".format(Locale.US, it) }
        }
    }

    suspend fun setEqPreampDb(preampDb: Float) {
        context.settingsDataStore.edit { it[Keys.EQ_PREAMP_DB] = preampDb.coerceIn(-12f, 12f) }
    }

    suspend fun setEqAutoPreampLimiter(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.EQ_AUTO_PREAMP_LIMITER] = enabled }
    }

    suspend fun setBassBoostStrength(strength: Int) {
        context.settingsDataStore.edit { it[Keys.BASS_BOOST_STRENGTH] = strength.coerceIn(0, 1000) }
    }

    suspend fun setStereoWideningEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.STEREO_WIDENING_ENABLED] = enabled }
    }

    suspend fun setStereoWidth(width: Float) {
        context.settingsDataStore.edit { it[Keys.STEREO_WIDTH] = width.coerceIn(0f, 2f) }
    }

    suspend fun setAnimationsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.ANIMATIONS_ENABLED] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setHapticIntensity(intensity: HapticIntensity) {
        context.settingsDataStore.edit { it[Keys.HAPTIC_INTENSITY] = intensity.name }
    }

    suspend fun setMotionPreset(preset: MotionPreset) {
        context.settingsDataStore.edit { it[Keys.MOTION_PRESET] = preset.name }
    }

    suspend fun toggleFavoriteSong(songId: Long) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_SONG_IDS]?.toMutableSet() ?: mutableSetOf()
            val key = songId.toString()
            if (key in current) current.remove(key) else current.add(key)
            prefs[Keys.FAVORITE_SONG_IDS] = current
        }
    }
}
