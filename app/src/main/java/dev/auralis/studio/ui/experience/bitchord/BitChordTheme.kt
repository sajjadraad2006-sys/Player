package dev.auralis.studio.ui.experience.bitchord

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.auralis.studio.core.model.AppearanceMode
import dev.auralis.studio.core.model.ThemeModeResolver
import dev.auralis.studio.ui.experience.shared.ArtworkVisualPalette
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

object BitChordPaletteTokens {
    val AccentRed = Color(0xFFFA2D48)
    val AccentRedSoft = Color(0xFFFF6B81)

    // Dark (Pure OLED Black)
    val DarkBackground = Color(0xFF000000)
    val DarkSurface = Color(0xFF0D0D0F)
    val DarkSurfaceVariant = Color(0xFF1C1C1E)
    val DarkSurfaceElevated = Color(0xFF242426)
    val DarkOnSurfaceVariant = Color(0xFF8E8E93)
    val DarkOutline = Color(0xFF2C2C2E)
    val DarkMenuFill = Color(0xCC1C1C1E)
    val DarkRim = Color.White.copy(alpha = 0.10f)

    // Light (Pure White)
    val LightBackground = Color(0xFFFFFFFF)
    val LightSurface = Color(0xFFF7F7F9)
    val LightSurfaceVariant = Color(0xFFF2F2F7)
    val LightSurfaceElevated = Color(0xFFFFFFFF)
    val LightOnSurfaceVariant = Color(0xFF6E6E73)
    val LightOutline = Color(0xFFE5E5EA)
    val LightMenuFill = Color(0xB8F6F6F7)
    val LightRim = Color.Black.copy(alpha = 0.08f)

    // Player Chrome Fallbacks
    val PlayerFallbackBackdrop = Color(0xFF121212)
    val LegacyMeshColors = listOf(
        Color(0xFF3A1C71),
        Color(0xFFD76D77),
        Color(0xFF2B5876),
        Color(0xFFFFAF7B),
    )

    val MoodStripeFallbackColors = listOf(
        Color(0xFFFA2D48),
        Color(0xFF38BDF8),
        Color(0xFFA78BFA),
        Color(0xFFFF8A00),
        Color(0xFF34D399),
        Color(0xFFF472B6),
        Color(0xFF60A5FA),
        Color(0xFFC9FB00),
    )
}

@Immutable
data class BitChordExtraColors(
    val isDark: Boolean,
    val accentRed: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceElevated: Color,
    val onBackground: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val glassFill: Color,
    val glassRim: Color,
    val menuFill: Color,
    val divider: Color,
) {
    val rimBorder: BorderStroke get() = BorderStroke(0.5.dp, glassRim)

    companion object {
        val Dark = BitChordExtraColors(
            isDark = true,
            accentRed = BitChordPaletteTokens.AccentRed,
            background = BitChordPaletteTokens.DarkBackground,
            surface = BitChordPaletteTokens.DarkSurface,
            surfaceVariant = BitChordPaletteTokens.DarkSurfaceVariant,
            surfaceElevated = BitChordPaletteTokens.DarkSurfaceElevated,
            onBackground = Color.White,
            onSurfaceVariant = BitChordPaletteTokens.DarkOnSurfaceVariant,
            outline = BitChordPaletteTokens.DarkOutline,
            glassFill = Color(0xD9161618),
            glassRim = BitChordPaletteTokens.DarkRim,
            menuFill = BitChordPaletteTokens.DarkMenuFill,
            divider = Color.White.copy(alpha = 0.08f),
        )

        val Light = BitChordExtraColors(
            isDark = false,
            accentRed = BitChordPaletteTokens.AccentRed,
            background = BitChordPaletteTokens.LightBackground,
            surface = BitChordPaletteTokens.LightSurface,
            surfaceVariant = BitChordPaletteTokens.LightSurfaceVariant,
            surfaceElevated = BitChordPaletteTokens.LightSurfaceElevated,
            onBackground = Color.Black,
            onSurfaceVariant = BitChordPaletteTokens.LightOnSurfaceVariant,
            outline = BitChordPaletteTokens.LightOutline,
            glassFill = Color(0xE0F7F7F9),
            glassRim = BitChordPaletteTokens.LightRim,
            menuFill = BitChordPaletteTokens.LightMenuFill,
            divider = Color.Black.copy(alpha = 0.07f),
        )
    }
}

val LocalBitChordColors = staticCompositionLocalOf { BitChordExtraColors.Dark }

/**
 * Superellipse pill shape matching BitChord's continuous-corner Apple-inspired capsules.
 */
class SquirclePillShape(
    private val exponent: Float = 2.1f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        val radius = min(w, h) / 2f
        val path = Path()
        if (w <= h * 1.15f) {
            val steps = 48
            val rx = w / 2f
            val ry = h / 2f
            val expInv = 2f / exponent
            for (i in 0..steps) {
                val theta = (i.toFloat() / steps) * (2f * Math.PI.toFloat())
                val cosT = cos(theta)
                val sinT = sin(theta)
                val x = rx + rx * kotlin.math.sign(cosT) * abs(cosT).pow(expInv)
                val y = ry + ry * kotlin.math.sign(sinT) * abs(sinT).pow(expInv)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        } else {
            val r = radius
            path.addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = 0f,
                    top = 0f,
                    right = w,
                    bottom = h,
                    radiusX = r,
                    radiusY = r,
                )
            )
        }
        return Outline.Generic(path)
    }
}

object BitChordShapes {
    val Pill = RoundedCornerShape(50)
    val SquirclePill = SquirclePillShape(exponent = 2.1f)
    val SettingsGroup = RoundedCornerShape(14.dp)
    val MoodCard = RoundedCornerShape(18.dp)
    val SearchField = RoundedCornerShape(11.dp)
    val Sleeve = RoundedCornerShape(12.dp)
    val MiniArt = RoundedCornerShape(8.dp)
    val TopPick = RoundedCornerShape(18.dp)
    val Banner = RoundedCornerShape(22.dp)
    val Drawer = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    val ActiveTile = RoundedCornerShape(7.dp)
}

object BitChordDimens {
    val PageGutter = 16.dp
    val BarGutter = 16.dp
    val NavBarGutter = 19.dp
    val ShelfCardWidth = 150.dp
    val FloatingBarMaxWidth = 440.dp
    val TopControlSize = 44.dp
    val MiniPlayerHeight = 56.dp
    val MiniArtSize = 40.dp
}

private val BitChordFontFamily = FontFamily.SansSerif

val BitChordTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = BitChordFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = BitChordFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = BitChordFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.25).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = BitChordFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = BitChordFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.05.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = BitChordFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = BitChordFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.2.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = BitChordFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.3.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = BitChordFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = BitChordFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = BitChordFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = BitChordFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp,
    ),
)

private val BitChordDarkColorScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    primaryContainer = BitChordPaletteTokens.AccentRed,
    onPrimaryContainer = Color.White,
    secondary = BitChordPaletteTokens.AccentRed,
    onSecondary = Color.White,
    secondaryContainer = BitChordPaletteTokens.DarkSurfaceVariant,
    onSecondaryContainer = Color.White,
    tertiary = BitChordPaletteTokens.AccentRedSoft,
    background = BitChordPaletteTokens.DarkBackground,
    onBackground = Color.White,
    surface = BitChordPaletteTokens.DarkSurface,
    onSurface = Color.White,
    surfaceVariant = BitChordPaletteTokens.DarkSurfaceVariant,
    onSurfaceVariant = BitChordPaletteTokens.DarkOnSurfaceVariant,
    surfaceContainerLowest = BitChordPaletteTokens.DarkBackground,
    surfaceContainerLow = BitChordPaletteTokens.DarkSurface,
    surfaceContainer = BitChordPaletteTokens.DarkSurfaceVariant,
    surfaceContainerHigh = BitChordPaletteTokens.DarkSurfaceElevated,
    surfaceContainerHighest = Color(0xFF2C2C2E),
    outline = BitChordPaletteTokens.DarkOutline,
    outlineVariant = BitChordPaletteTokens.DarkOutline,
)

private val BitChordLightColorScheme = lightColorScheme(
    primary = Color.Black,
    onPrimary = Color.White,
    primaryContainer = BitChordPaletteTokens.AccentRed,
    onPrimaryContainer = Color.White,
    secondary = BitChordPaletteTokens.AccentRed,
    onSecondary = Color.White,
    secondaryContainer = BitChordPaletteTokens.LightSurfaceVariant,
    onSecondaryContainer = Color.Black,
    tertiary = BitChordPaletteTokens.AccentRedSoft,
    background = BitChordPaletteTokens.LightBackground,
    onBackground = Color.Black,
    surface = BitChordPaletteTokens.LightSurface,
    onSurface = Color.Black,
    surfaceVariant = BitChordPaletteTokens.LightSurfaceVariant,
    onSurfaceVariant = BitChordPaletteTokens.LightOnSurfaceVariant,
    surfaceContainerLowest = BitChordPaletteTokens.LightBackground,
    surfaceContainerLow = BitChordPaletteTokens.LightSurface,
    surfaceContainer = BitChordPaletteTokens.LightSurfaceVariant,
    surfaceContainerHigh = BitChordPaletteTokens.LightSurfaceElevated,
    surfaceContainerHighest = Color(0xFFE5E5EA),
    outline = BitChordPaletteTokens.LightOutline,
    outlineVariant = BitChordPaletteTokens.LightOutline,
)

@Composable
fun BitChordTheme(
    appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    dynamicColorsEnabled: Boolean = false,
    dynamicPalette: ArtworkVisualPalette? = null,
    customAccentArgb: Long? = null,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = ThemeModeResolver.isDark(appearanceMode, systemDark)
    val isAmoled = ThemeModeResolver.isAmoled(appearanceMode)
    val resolvedAccent = when {
        dynamicColorsEnabled && dynamicPalette != null -> dynamicPalette.vibrant
        customAccentArgb != null && customAccentArgb != 0L -> Color(customAccentArgb)
        else -> BitChordPaletteTokens.AccentRed
    }
    val baseExtra = if (isDark) BitChordExtraColors.Dark else BitChordExtraColors.Light
    val extraColors = baseExtra.copy(
        accentRed = resolvedAccent,
        background = when {
            !isDark -> baseExtra.background
            isAmoled -> Color.Black
            else -> Color(0xFF0A0A0D)
        },
        surface = when {
            !isDark -> baseExtra.surface
            isAmoled -> Color(0xFF070709)
            else -> baseExtra.surface
        },
    )
    val baseScheme = if (isDark) BitChordDarkColorScheme else BitChordLightColorScheme
    val colorScheme = baseScheme.copy(
        primaryContainer = resolvedAccent,
        secondary = resolvedAccent,
        tertiary = resolvedAccent.copy(alpha = 0.78f),
        background = extraColors.background,
        surface = extraColors.surface,
        surfaceContainerLowest = extraColors.background,
    )

    CompositionLocalProvider(LocalBitChordColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BitChordTypography,
            content = content,
        )
    }
}
