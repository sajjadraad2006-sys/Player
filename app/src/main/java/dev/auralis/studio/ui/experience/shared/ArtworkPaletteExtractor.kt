package dev.auralis.studio.ui.experience.shared

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.Coil
import coil.request.ImageRequest
import dev.auralis.studio.designsystem.ColorTonalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Contrast-verified visual palette extracted from album artwork for shared player surfaces,
 * dynamic shaders, seekbars, and lyric cards.
 */
@Immutable
data class ArtworkVisualPalette(
    val dominant: Color,
    val vibrant: Color,
    val muted: Color,
    val darkBackdrop: Color,
    val onVibrant: Color,
    val topScrim: Color,
) {
    companion object {
        val Default = ArtworkVisualPalette(
            dominant = Color(0xFF4F46E5),
            vibrant = Color(0xFF8B5CF6),
            muted = Color(0xFF312E81),
            darkBackdrop = Color(0xFF0E101F),
            onVibrant = Color.White,
            topScrim = Color.Black.copy(alpha = 0.56f),
        )
    }
}

private object ArtworkVisualPaletteCache {
    val palettes = LruCache<String, ArtworkVisualPalette>(48)
    val grids = LruCache<String, List<Color>>(24)
}

/**
 * Loads artwork off the main thread via Coil, extracts an [ArtworkVisualPalette] using
 * AndroidX Palette + quantized pixel fallback + WCAG contrast checks, and smoothly crossfades
 * every swatch with [animateColorAsState].
 */
@Composable
fun rememberArtworkVisualPalette(
    artworkUri: String?,
    fallback: ArtworkVisualPalette = ArtworkVisualPalette.Default,
    fadeDurationMs: Int = 550,
): ArtworkVisualPalette {
    val context = LocalContext.current
    val initial = artworkUri?.takeIf { it.isNotBlank() }?.let(ArtworkVisualPaletteCache.palettes::get) ?: fallback

    val target by produceState(initialValue = initial, key1 = artworkUri, key2 = fallback) {
        if (artworkUri.isNullOrBlank()) {
            value = fallback
            return@produceState
        }
        val cached = ArtworkVisualPaletteCache.palettes.get(artworkUri)
        if (cached != null) {
            value = cached
            return@produceState
        }
        val extracted = withContext(Dispatchers.IO) {
            loadArtworkBitmap(context.applicationContext, artworkUri, targetSizePx = 128)?.let { bitmap ->
                extractArtworkVisualPalette(bitmap, fallback).also {
                    ArtworkVisualPaletteCache.palettes.put(artworkUri, it)
                }
            }
        }
        value = extracted ?: fallback
    }

    val spec = tween<Color>(durationMillis = fadeDurationMs)
    val dominant by animateColorAsState(target.dominant, spec, label = "visualPaletteDominant")
    val vibrant by animateColorAsState(target.vibrant, spec, label = "visualPaletteVibrant")
    val muted by animateColorAsState(target.muted, spec, label = "visualPaletteMuted")
    val darkBackdrop by animateColorAsState(target.darkBackdrop, spec, label = "visualPaletteDarkBackdrop")
    val onVibrant by animateColorAsState(target.onVibrant, spec, label = "visualPaletteOnVibrant")
    val topScrim by animateColorAsState(target.topScrim, spec, label = "visualPaletteTopScrim")

    return ArtworkVisualPalette(
        dominant = dominant,
        vibrant = vibrant,
        muted = muted,
        darkBackdrop = darkBackdrop,
        onVibrant = onVibrant,
        topScrim = topScrim,
    )
}

/**
 * Extracts a 6x6 (or custom) grid of averaged sleeve colors from [artworkUri] for BitChord-style
 * mesh backdrops. Cached in memory by URI and grid dimensions.
 */
@Composable
fun rememberArtworkMeshGrid(
    artworkUri: String?,
    rows: Int = 6,
    cols: Int = 6,
    fallbackColors: List<Color> = listOf(
        Color(0xFF3A1C71),
        Color(0xFFD76D77),
        Color(0xFF2B5876),
        Color(0xFF7C3AED),
    ),
): List<Color> {
    val context = LocalContext.current
    val cacheKey = "${artworkUri.orEmpty()}_${rows}x$cols"
    val initial = artworkUri?.takeIf { it.isNotBlank() }?.let(ArtworkVisualPaletteCache.grids::get) ?: fallbackColors

    val grid by produceState(initialValue = initial, key1 = cacheKey) {
        if (artworkUri.isNullOrBlank()) {
            value = fallbackColors
            return@produceState
        }
        val cached = ArtworkVisualPaletteCache.grids.get(cacheKey)
        if (cached != null) {
            value = cached
            return@produceState
        }
        val sampled = withContext(Dispatchers.IO) {
            loadArtworkBitmap(context.applicationContext, artworkUri, targetSizePx = 72)?.let { bmp ->
                sampleBitmapGridColors(bmp, rows, cols).also {
                    ArtworkVisualPaletteCache.grids.put(cacheKey, it)
                }
            }
        }
        value = sampled ?: fallbackColors
    }
    return grid
}

/**
 * Pure Kotlin/Android bitmap palette extractor with Palette API + quantized histogram fallback
 * and guaranteed contrast ratios.
 */
fun extractArtworkVisualPalette(
    bitmap: Bitmap,
    fallback: ArtworkVisualPalette = ArtworkVisualPalette.Default,
): ArtworkVisualPalette {
    val palette = runCatching {
        Palette.from(bitmap).maximumColorCount(24).generate()
    }.getOrNull()

    val quantizedFallback = quantizeDominantColors(bitmap)
    val rawDominant = palette?.dominantSwatch?.rgb?.let(::Color)
        ?: quantizedFallback.firstOrNull()
        ?: fallback.dominant
    val rawVibrant = palette?.vibrantSwatch?.rgb?.let(::Color)
        ?: palette?.lightVibrantSwatch?.rgb?.let(::Color)
        ?: quantizedFallback.maxByOrNull { saturationOf(it) }
        ?: rawDominant
    val rawMuted = palette?.mutedSwatch?.rgb?.let(::Color)
        ?: palette?.darkMutedSwatch?.rgb?.let(::Color)
        ?: lerp(rawDominant, Color(0xFF1F2338), 0.35f)
    val rawDark = palette?.darkMutedSwatch?.rgb?.let(::Color)
        ?: palette?.darkVibrantSwatch?.rgb?.let(::Color)
        ?: lerp(rawDominant, Color.Black, 0.72f)

    val vibrant = ensureSaturatedForDarkUi(rawVibrant)
    val dominant = ensureLuminousAccent(rawDominant, minBrightness = 0.28f)
    val darkBackdrop = buildDarkBackdrop(rawDark, dominant)
    val onVibrant = pickReadableOnColor(vibrant)
    val topLuminance = sampleTopBandLuminance(bitmap)
    val scrimAlpha = when {
        topLuminance > 0.65f -> 0.72f
        topLuminance > 0.40f -> 0.56f
        else -> 0.42f
    }
    val topScrim = Color.Black.copy(alpha = scrimAlpha)

    return ArtworkVisualPalette(
        dominant = dominant,
        vibrant = vibrant,
        muted = rawMuted,
        darkBackdrop = darkBackdrop,
        onVibrant = onVibrant,
        topScrim = topScrim,
    )
}

internal suspend fun loadArtworkBitmap(
    context: Context,
    artworkUri: String,
    targetSizePx: Int,
): Bitmap? = runCatching {
    val model: Any = if (
        artworkUri.startsWith("/") &&
        !artworkUri.startsWith("content://") &&
        !artworkUri.startsWith("file://")
    ) {
        File(artworkUri)
    } else {
        artworkUri
    }
    val request = ImageRequest.Builder(context)
        .data(model)
        .size(targetSizePx, targetSizePx)
        .allowHardware(false)
        .build()
    val drawable = Coil.imageLoader(context).execute(request).drawable ?: return@runCatching null
    drawable.toBitmap(
        width = drawable.intrinsicWidth.coerceIn(16, targetSizePx),
        height = drawable.intrinsicHeight.coerceIn(16, targetSizePx),
        config = Bitmap.Config.ARGB_8888,
    )
}.getOrNull()

internal fun sampleBitmapGridColors(
    bitmap: Bitmap,
    rows: Int,
    cols: Int,
): List<Color> {
    val w = bitmap.width.coerceAtLeast(1)
    val h = bitmap.height.coerceAtLeast(1)
    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

    val result = ArrayList<Color>(rows * cols)
    for (r in 0 until rows) {
        val yStart = (r * h) / rows
        val yEnd = max(yStart + 1, ((r + 1) * h) / rows)
        for (c in 0 until cols) {
            val xStart = (c * w) / cols
            val xEnd = max(xStart + 1, ((c + 1) * w) / cols)
            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var count = 0L
            for (y in yStart until yEnd) {
                val rowOffset = y * w
                for (x in xStart until xEnd) {
                    val px = pixels[rowOffset + x]
                    rSum += AndroidColor.red(px)
                    gSum += AndroidColor.green(px)
                    bSum += AndroidColor.blue(px)
                    count++
                }
            }
            if (count > 0L) {
                result += Color(
                    red = (rSum / count).toInt() / 255f,
                    green = (gSum / count).toInt() / 255f,
                    blue = (bSum / count).toInt() / 255f,
                )
            } else {
                result += Color(0xFF2B2E4A)
            }
        }
    }
    return result
}

private fun quantizeDominantColors(bitmap: Bitmap): List<Color> {
    val w = bitmap.width.coerceAtLeast(1)
    val h = bitmap.height.coerceAtLeast(1)
    val stepX = max(1, w / 24)
    val stepY = max(1, h / 24)
    val buckets = HashMap<Int, IntArray>()

    for (y in 0 until h step stepY) {
        for (x in 0 until w step stepX) {
            val px = bitmap.getPixel(x, y)
            if (AndroidColor.alpha(px) < 128) continue
            val r = AndroidColor.red(px)
            val g = AndroidColor.green(px)
            val b = AndroidColor.blue(px)
            val key = ((r shr 5) shl 6) or ((g shr 5) shl 3) or (b shr 5)
            val acc = buckets.getOrPut(key) { IntArray(4) }
            acc[0] += r
            acc[1] += g
            acc[2] += b
            acc[3] += 1
        }
    }
    return buckets.values
        .sortedByDescending { it[3] }
        .take(5)
        .map { acc ->
            val count = acc[3].coerceAtLeast(1)
            Color(
                red = (acc[0] / count) / 255f,
                green = (acc[1] / count) / 255f,
                blue = (acc[2] / count) / 255f,
            )
        }
}

private fun sampleTopBandLuminance(bitmap: Bitmap): Float {
    val w = bitmap.width.coerceAtLeast(1)
    val h = bitmap.height.coerceAtLeast(1)
    val topRows = max(1, (h * 0.22f).toInt())
    val stepX = max(1, w / 16)
    val stepY = max(1, topRows / 6)
    var sum = 0f
    var count = 0
    for (y in 0 until topRows step stepY) {
        for (x in 0 until w step stepX) {
            val px = bitmap.getPixel(x, y)
            sum += ColorTonalPalette.relativeLuminance(Color(px))
            count++
        }
    }
    return if (count > 0) sum / count else 0.25f
}

private fun saturationOf(color: Color): Float {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(color.toArgb(), hsv)
    return hsv[1]
}

private fun ensureSaturatedForDarkUi(color: Color): Color {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(color.toArgb(), hsv)
    if (hsv[1] > 0.08f) {
        hsv[1] = hsv[1].coerceIn(0.42f, 0.92f)
    }
    hsv[2] = hsv[2].coerceIn(0.55f, 0.94f)
    return Color(AndroidColor.HSVToColor(hsv))
}

private fun ensureLuminousAccent(color: Color, minBrightness: Float): Color {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(color.toArgb(), hsv)
    hsv[2] = max(hsv[2], minBrightness).coerceAtMost(0.92f)
    return Color(AndroidColor.HSVToColor(hsv))
}

private fun buildDarkBackdrop(darkCandidate: Color, dominant: Color): Color {
    val tinted = lerp(darkCandidate, dominant, 0.18f)
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(tinted.toArgb(), hsv)
    hsv[1] = min(hsv[1], 0.58f)
    hsv[2] = hsv[2].coerceIn(0.06f, 0.16f)
    return Color(AndroidColor.HSVToColor(hsv))
}

private fun pickReadableOnColor(background: Color): Color {
    val whiteContrast = ColorTonalPalette.contrastRatio(Color.White, background)
    val blackContrast = ColorTonalPalette.contrastRatio(Color(0xFF0B0B10), background)
    return if (whiteContrast >= blackContrast && whiteContrast >= 4.5f) {
        Color.White
    } else if (blackContrast >= 4.5f) {
        Color(0xFF0B0B10)
    } else if (whiteContrast >= blackContrast) {
        Color.White
    } else {
        Color(0xFF0B0B10)
    }
}
