package com.example.jeffrey.ui.theme

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.jeffrey.data.SongArtRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ln

data class AlbumArtPalette(
    val primarySeed: Color,
    val secondarySeed: Color,
    val tertiarySeed: Color,
    val neutralSeed: Color,
)

/**
 * Extracts a perceptual multi-role palette from a track's full-res embedded artwork
 * (falling back to MediaStore album art URI if absent) using AndroidX Palette
 * with chroma + population + hue-diversity scoring.
 */
suspend fun extractAlbumArtPalette(
    context: Context,
    contentUri: String?,
    fallbackArtUri: String?,
): AlbumArtPalette? {
    if (contentUri.isNullOrBlank() && fallbackArtUri.isNullOrBlank()) return null
    return withContext(Dispatchers.IO) {
        runCatching {
            val loader = context.imageLoader
            val request = ImageRequest.Builder(context)
                .data(SongArtRequest(contentUri = contentUri, fallbackAlbumArtUri = fallbackArtUri))
                .size(180)
                .allowHardware(false)
                .build()
            val result = loader.execute(request) as? SuccessResult ?: return@withContext null
            val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@withContext null

            val palette = Palette.from(bitmap)
                .maximumColorCount(24)
                .clearFilters()
                .generate()

            val swatches = palette.swatches
            if (swatches.isEmpty()) return@withContext null

            val maxPop = swatches.maxOf { it.population }.coerceAtLeast(1).toFloat()

            // Score swatches for expressive accent suitability (balanced chroma, usable lightness, real coverage)
            val scored = swatches.map { swatch ->
                val hsl = swatch.hsl // [0..360, 0..1, 0..1]
                val sat = hsl[1]
                val light = hsl[2]
                val popScore = (ln(swatch.population.toDouble() + 1.0) / ln(maxPop.toDouble() + 1.0)).toFloat()
                // Penalize near-black, near-white, and muddy low-saturation tones
                val lightnessUsability = 1f - (abs(light - 0.50f) * 1.65f).coerceIn(0f, 1f)
                val chromaScore = sat.coerceIn(0f, 1f)
                val score = (chromaScore * 0.52f) + (popScore * 0.28f) + (lightnessUsability * 0.20f)
                Triple(swatch, hsl, score)
            }.sortedByDescending { it.third }

            val primaryEntry = scored.firstOrNull { it.second[1] >= 0.16f && it.second[2] in 0.14f..0.86f }
                ?: scored.first()
            val primaryHue = primaryEntry.second[0]

            // Pick a secondary swatch with meaningful hue separation or muted character
            val secondaryEntry = scored.firstOrNull { entry ->
                val hueDist = hueDistance(entry.second[0], primaryHue)
                hueDist >= 22f && entry.second[2] in 0.15f..0.85f
            } ?: palette.mutedSwatch?.let { Triple(it, it.hsl, 0f) } ?: primaryEntry

            // Pick a distinct tertiary accent swatch if present in the artwork
            val tertiaryEntry = scored.firstOrNull { entry ->
                val hueDistPrimary = hueDistance(entry.second[0], primaryHue)
                val hueDistSecondary = hueDistance(entry.second[0], secondaryEntry.second[0])
                hueDistPrimary >= 45f && hueDistSecondary >= 25f && entry.second[1] >= 0.20f
            } ?: secondaryEntry

            // Neutral seed favors the most dominant/muted swatch for harmonious surface tinting
            val neutralSwatch = palette.darkMutedSwatch
                ?: palette.mutedSwatch
                ?: palette.dominantSwatch
                ?: primaryEntry.first

            AlbumArtPalette(
                primarySeed = Color(primaryEntry.first.rgb),
                secondarySeed = Color(secondaryEntry.first.rgb),
                tertiarySeed = Color(tertiaryEntry.first.rgb),
                neutralSeed = Color(neutralSwatch.rgb),
            )
        }.getOrNull()
    }
}

private fun hueDistance(a: Float, b: Float): Float {
    val diff = abs(a - b) % 360f
    return if (diff > 180f) 360f - diff else diff
}

/**
 * Ensures at least [minContrast] (default WCAG AA 4.5:1) between [foreground] and [background]
 * by adjusting lightness along the same hue, falling back to pure black/white if needed.
 */
internal fun ensureWcagContrast(
    foreground: Color,
    background: Color,
    minContrast: Double = 4.5,
): Color {
    val bgArgb = background.toArgbInt()
    val fgArgb = foreground.toArgbInt()
    if (ColorUtils.calculateContrast(fgArgb, bgArgb) >= minContrast) return foreground

    val bgLum = ColorUtils.calculateLuminance(bgArgb)
    val lighten = bgLum < 0.42
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(fgArgb, hsl)

    var bestColor = foreground
    var bestContrast = ColorUtils.calculateContrast(fgArgb, bgArgb)

    for (step in 1..16) {
        val delta = step * 0.055f
        val candidateL = if (lighten) {
            (hsl[2] + delta).coerceAtMost(0.98f)
        } else {
            (hsl[2] - delta).coerceAtLeast(0.04f)
        }
        val candidateArgb = ColorUtils.HSLToColor(floatArrayOf(hsl[0], hsl[1], candidateL))
        val contrast = ColorUtils.calculateContrast(candidateArgb, bgArgb)
        if (contrast > bestContrast) {
            bestContrast = contrast
            bestColor = Color(candidateArgb)
        }
        if (contrast >= minContrast) return bestColor
    }

    val whiteContrast = ColorUtils.calculateContrast(android.graphics.Color.WHITE, bgArgb)
    val blackContrast = ColorUtils.calculateContrast(android.graphics.Color.BLACK, bgArgb)
    return if (whiteContrast >= blackContrast) Color.White else Color.Black
}

private fun Color.toArgbInt(): Int = android.graphics.Color.argb(
    (alpha * 255f).toInt().coerceIn(0, 255),
    (red * 255f).toInt().coerceIn(0, 255),
    (green * 255f).toInt().coerceIn(0, 255),
    (blue * 255f).toInt().coerceIn(0, 255),
)
