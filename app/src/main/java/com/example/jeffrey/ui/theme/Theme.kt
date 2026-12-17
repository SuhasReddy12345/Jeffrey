package com.example.jeffrey.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import com.example.jeffrey.data.settings.ColorFidelity
import com.example.jeffrey.data.settings.ColorSource
import com.example.jeffrey.data.settings.ThemeMode
import com.example.jeffrey.data.settings.UserSettings

val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun JeffreyTheme(
    settings: UserSettings,
    albumArtPalette: AlbumArtPalette? = null,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val isAmoled = settings.themeMode == ThemeMode.AMOLED
    val context = LocalContext.current

    val targetBaseScheme = when (settings.colorSource) {
        ColorSource.DYNAMIC_WALLPAPER -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                buildAdaptiveColorScheme(
                    primarySeed = Color(settings.customSeedColor),
                    secondarySeed = null,
                    tertiarySeed = null,
                    neutralSeed = null,
                    dark = useDark,
                    intensity = settings.adaptationIntensity,
                    fidelity = settings.colorFidelity,
                )
            }
        }
        ColorSource.ALBUM_ART -> {
            if (albumArtPalette != null) {
                buildAdaptiveColorScheme(
                    primarySeed = albumArtPalette.primarySeed,
                    secondarySeed = albumArtPalette.secondarySeed,
                    tertiarySeed = albumArtPalette.tertiarySeed,
                    neutralSeed = albumArtPalette.neutralSeed,
                    dark = useDark,
                    intensity = settings.adaptationIntensity,
                    fidelity = settings.colorFidelity,
                )
            } else {
                buildAdaptiveColorScheme(
                    primarySeed = Color(settings.customSeedColor),
                    secondarySeed = null,
                    tertiarySeed = null,
                    neutralSeed = null,
                    dark = useDark,
                    intensity = settings.adaptationIntensity,
                    fidelity = settings.colorFidelity,
                )
            }
        }
        ColorSource.CUSTOM_SEED -> {
            buildAdaptiveColorScheme(
                primarySeed = Color(settings.customSeedColor),
                secondarySeed = null,
                tertiarySeed = null,
                neutralSeed = null,
                dark = useDark,
                intensity = settings.adaptationIntensity,
                fidelity = settings.colorFidelity,
            )
        }
    }

    // Pure Black (AMOLED) keeps identical primary/secondary/tertiary hue & chroma while setting true #000000 surfaces
    val targetScheme = if (isAmoled) {
        val neutralTint = (albumArtPalette?.neutralSeed ?: Color(settings.customSeedColor))
        val tintStrength = when (settings.colorFidelity) {
            ColorFidelity.MONOCHROME -> 0.02f
            ColorFidelity.TONAL_M3 -> (0.04f + 0.06f * settings.adaptationIntensity)
            ColorFidelity.TRUE_MATCH -> (0.06f + 0.09f * settings.adaptationIntensity)
        }.coerceIn(0.02f, 0.16f)

        targetBaseScheme.copy(
            background = Color.Black,
            onBackground = Color(0xFFF3F3F7),
            surface = Color.Black,
            onSurface = Color(0xFFF3F3F7),
            surfaceDim = Color.Black,
            surfaceBright = blend(Color(0xFF1A1A20), neutralTint, tintStrength),
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = blend(Color(0xFF0A0A0E), neutralTint, tintStrength * 0.7f),
            surfaceContainer = blend(Color(0xFF121217), neutralTint, tintStrength),
            surfaceContainerHigh = blend(Color(0xFF1A1A22), neutralTint, tintStrength * 1.15f),
            surfaceContainerHighest = blend(Color(0xFF23232D), neutralTint, tintStrength * 1.3f),
        )
    } else {
        targetBaseScheme
    }

    val animatedScheme = if (settings.animationsEnabled) {
        animateColorScheme(targetScheme)
    } else {
        targetScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !useDark
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = (currentDensity.fontScale * settings.fontScale).coerceIn(0.75f, 1.5f),
    )

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = ExpressiveTypography,
            shapes = ExpressiveShapes,
            content = content,
        )
    }
}

@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    val spec = tween<Color>(durationMillis = 520)
    val primary by animateColorAsState(target.primary, spec, label = "primary")
    val onPrimary by animateColorAsState(target.onPrimary, spec, label = "onPrimary")
    val primaryContainer by animateColorAsState(target.primaryContainer, spec, label = "primaryContainer")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, spec, label = "onPrimaryContainer")
    val secondary by animateColorAsState(target.secondary, spec, label = "secondary")
    val onSecondary by animateColorAsState(target.onSecondary, spec, label = "onSecondary")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, spec, label = "secondaryContainer")
    val onSecondaryContainer by animateColorAsState(target.onSecondaryContainer, spec, label = "onSecondaryContainer")
    val tertiary by animateColorAsState(target.tertiary, spec, label = "tertiary")
    val onTertiary by animateColorAsState(target.onTertiary, spec, label = "onTertiary")
    val tertiaryContainer by animateColorAsState(target.tertiaryContainer, spec, label = "tertiaryContainer")
    val onTertiaryContainer by animateColorAsState(target.onTertiaryContainer, spec, label = "onTertiaryContainer")
    val background by animateColorAsState(target.background, spec, label = "background")
    val onBackground by animateColorAsState(target.onBackground, spec, label = "onBackground")
    val surface by animateColorAsState(target.surface, spec, label = "surface")
    val onSurface by animateColorAsState(target.onSurface, spec, label = "onSurface")
    val surfaceVariant by animateColorAsState(target.surfaceVariant, spec, label = "surfaceVariant")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, spec, label = "onSurfaceVariant")
    val surfaceContainerLowest by animateColorAsState(target.surfaceContainerLowest, spec, label = "surfaceLowest")
    val surfaceContainerLow by animateColorAsState(target.surfaceContainerLow, spec, label = "surfaceLow")
    val surfaceContainer by animateColorAsState(target.surfaceContainer, spec, label = "surfaceContainer")
    val surfaceContainerHigh by animateColorAsState(target.surfaceContainerHigh, spec, label = "surfaceHigh")
    val surfaceContainerHighest by animateColorAsState(target.surfaceContainerHighest, spec, label = "surfaceHighest")
    val outline by animateColorAsState(target.outline, spec, label = "outline")
    val outlineVariant by animateColorAsState(target.outlineVariant, spec, label = "outlineVariant")

    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        outline = outline,
        outlineVariant = outlineVariant,
    )
}

/**
 * Generates a WCAG-safe Material 3 ColorScheme with unified hue & chroma across Dark, AMOLED, and Light modes.
 * Supports Tonal M3, True Match (Exact cover hex fidelity), and Monochrome Tint.
 */
private fun buildAdaptiveColorScheme(
    primarySeed: Color,
    secondarySeed: Color?,
    tertiarySeed: Color?,
    neutralSeed: Color?,
    dark: Boolean,
    intensity: Float,
    fidelity: ColorFidelity,
): ColorScheme {
    val clampedIntensity = intensity.coerceIn(0f, 1f)

    val pHsl = FloatArray(3).also { ColorUtils.colorToHSL(primarySeed.toArgb(), it) }
    val sHsl = secondarySeed?.let { s -> FloatArray(3).also { ColorUtils.colorToHSL(s.toArgb(), it) } }
    val tHsl = tertiarySeed?.let { t -> FloatArray(3).also { ColorUtils.colorToHSL(t.toArgb(), it) } }
    val nHsl = neutralSeed?.let { n -> FloatArray(3).also { ColorUtils.colorToHSL(n.toArgb(), it) } }

    // Identical hue & saturation derivation across Dark, AMOLED, and Light so vividness never drifts
    val pHue = pHsl[0]
    val sHue = sHsl?.get(0) ?: ((pHue + 22f) % 360f)
    val tHue = tHsl?.get(0) ?: ((pHue + 60f) % 360f)
    val nHue = nHsl?.get(0) ?: pHue

    val chromaScale = 0.60f + clampedIntensity * 0.60f // 0.60x..1.20x
    val (pSat, sSat, tSat, surfaceChroma) = when (fidelity) {
        ColorFidelity.MONOCHROME -> Quad(
            0.08f + clampedIntensity * 0.08f,
            0.06f + clampedIntensity * 0.06f,
            0.08f + clampedIntensity * 0.08f,
            0.03f,
        )
        ColorFidelity.TRUE_MATCH -> Quad(
            // Preserve the exact sampled cover saturation with minimal drift
            (pHsl[1] * chromaScale).coerceIn(0.18f, 1.0f),
            ((sHsl?.get(1) ?: (pHsl[1] * 0.72f)) * chromaScale).coerceIn(0.14f, 0.92f),
            ((tHsl?.get(1) ?: (pHsl[1] * 0.85f)) * chromaScale).coerceIn(0.16f, 0.96f),
            0.08f + clampedIntensity * 0.14f,
        )
        ColorFidelity.TONAL_M3 -> Quad(
            (pHsl[1].coerceIn(0.28f, 0.84f) * chromaScale).coerceIn(0.24f, 0.90f),
            ((sHsl?.get(1) ?: (pHsl[1] * 0.55f)).coerceIn(0.20f, 0.68f) * chromaScale).coerceIn(0.18f, 0.74f),
            ((tHsl?.get(1) ?: (pHsl[1] * 0.72f)).coerceIn(0.24f, 0.78f) * chromaScale).coerceIn(0.22f, 0.84f),
            0.06f + clampedIntensity * 0.12f,
        )
    }

    fun tone(h: Float, s: Float, l: Float): Color {
        return Color(ColorUtils.HSLToColor(floatArrayOf(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))))
    }

    // In True Match mode, anchor primary lightness close to the cover's real hex lightness within safe readable bounds
    val darkPrimaryL = if (fidelity == ColorFidelity.TRUE_MATCH) pHsl[2].coerceIn(0.50f, 0.74f) else 0.72f
    val lightPrimaryL = if (fidelity == ColorFidelity.TRUE_MATCH) pHsl[2].coerceIn(0.32f, 0.50f) else 0.40f

    return if (dark) {
        val primary = tone(pHue, pSat, darkPrimaryL)
        val primaryContainer = tone(pHue, pSat * 0.86f, 0.27f)
        val secondary = tone(sHue, sSat, 0.70f)
        val secondaryContainer = tone(sHue, sSat * 0.75f, 0.24f)
        val tertiary = tone(tHue, tSat, 0.72f)
        val tertiaryContainer = tone(tHue, tSat * 0.78f, 0.26f)
        val surface = tone(nHue, surfaceChroma, 0.075f)
        val onSurface = ensureWcagContrast(tone(nHue, 0.08f, 0.93f), surface, 7.0)
        val onSurfaceVariant = ensureWcagContrast(tone(nHue, 0.10f, 0.76f), surface, 4.5)

        darkColorScheme(
            primary = primary,
            onPrimary = ensureWcagContrast(tone(pHue, pSat * 0.8f, 0.12f), primary, 4.5),
            primaryContainer = primaryContainer,
            onPrimaryContainer = ensureWcagContrast(tone(pHue, pSat * 0.8f, 0.93f), primaryContainer, 4.5),
            secondary = secondary,
            onSecondary = ensureWcagContrast(tone(sHue, sSat * 0.8f, 0.12f), secondary, 4.5),
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = ensureWcagContrast(tone(sHue, sSat * 0.8f, 0.92f), secondaryContainer, 4.5),
            tertiary = tertiary,
            onTertiary = ensureWcagContrast(tone(tHue, tSat * 0.8f, 0.12f), tertiary, 4.5),
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = ensureWcagContrast(tone(tHue, tSat * 0.8f, 0.93f), tertiaryContainer, 4.5),
            background = surface,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = tone(nHue, surfaceChroma * 1.15f, 0.22f),
            onSurfaceVariant = onSurfaceVariant,
            surfaceContainerLowest = tone(nHue, surfaceChroma * 0.9f, 0.05f),
            surfaceContainerLow = tone(nHue, surfaceChroma, 0.10f),
            surfaceContainer = tone(nHue, surfaceChroma * 1.05f, 0.135f),
            surfaceContainerHigh = tone(nHue, surfaceChroma * 1.15f, 0.175f),
            surfaceContainerHighest = tone(nHue, surfaceChroma * 1.25f, 0.22f),
            outline = tone(nHue, surfaceChroma * 1.1f, 0.48f),
            outlineVariant = tone(nHue, surfaceChroma * 1.1f, 0.26f),
        )
    } else {
        val primary = tone(pHue, pSat, lightPrimaryL)
        val primaryContainer = tone(pHue, pSat * 0.88f, 0.89f)
        val secondary = tone(sHue, sSat, 0.42f)
        val secondaryContainer = tone(sHue, sSat * 0.78f, 0.90f)
        val tertiary = tone(tHue, tSat, 0.42f)
        val tertiaryContainer = tone(tHue, tSat * 0.82f, 0.90f)
        val surface = tone(nHue, surfaceChroma * 1.05f, 0.975f)
        val onSurface = ensureWcagContrast(tone(nHue, 0.12f, 0.11f), surface, 7.0)
        val onSurfaceVariant = ensureWcagContrast(tone(nHue, 0.12f, 0.32f), surface, 4.5)

        lightColorScheme(
            primary = primary,
            onPrimary = ensureWcagContrast(Color.White, primary, 4.5),
            primaryContainer = primaryContainer,
            onPrimaryContainer = ensureWcagContrast(tone(pHue, pSat * 0.9f, 0.15f), primaryContainer, 4.5),
            secondary = secondary,
            onSecondary = ensureWcagContrast(Color.White, secondary, 4.5),
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = ensureWcagContrast(tone(sHue, sSat * 0.85f, 0.16f), secondaryContainer, 4.5),
            tertiary = tertiary,
            onTertiary = ensureWcagContrast(Color.White, tertiary, 4.5),
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = ensureWcagContrast(tone(tHue, tSat * 0.85f, 0.16f), tertiaryContainer, 4.5),
            background = surface,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = tone(nHue, surfaceChroma * 1.2f, 0.88f),
            onSurfaceVariant = onSurfaceVariant,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = tone(nHue, surfaceChroma * 1.1f, 0.955f),
            surfaceContainer = tone(nHue, surfaceChroma * 1.2f, 0.925f),
            surfaceContainerHigh = tone(nHue, surfaceChroma * 1.3f, 0.895f),
            surfaceContainerHighest = tone(nHue, surfaceChroma * 1.4f, 0.865f),
            outline = tone(nHue, surfaceChroma * 1.1f, 0.46f),
            outlineVariant = tone(nHue, surfaceChroma * 1.15f, 0.80f),
        )
    }
}

private data class Quad(val a: Float, val b: Float, val c: Float, val d: Float)

private fun blend(base: Color, tint: Color, ratio: Float): Color {
    val blended = ColorUtils.blendARGB(base.toArgb(), tint.toArgb(), ratio.coerceIn(0f, 1f))
    return Color(blended)
}
