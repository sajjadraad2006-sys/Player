package dev.auralis.studio.ui.experience.cubic

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.auralis.studio.core.model.AppearanceMode
import dev.auralis.studio.core.model.CubicAnimatedShader
import dev.auralis.studio.core.model.CubicSeekbarType
import dev.auralis.studio.core.model.ThemeSettings
import dev.auralis.studio.core.model.ThemeStyle
import dev.auralis.studio.ui.experience.shared.BackdropShaderStyle
import dev.auralis.studio.ui.experience.shared.SeekbarStyle
import dev.auralis.studio.ui.experience.shared.rememberArtworkVisualPalette
import java.util.Locale

enum class CubicThemeMode(val label: String, val subtitle: String) {
    SLATE_DARK("Slate Dark", "Signature #16171D slate & #FF8A00 amber"),
    LIGHT("Light", "Crisp #FDFDFE daylight palette"),
    PURE_BLACK("Pure Black", "True OLED #000000 with crisp white"),
    MODERN_BLACK("Modern Black", "OLED #000000 paired with #FF8A00 amber"),
    DYNAMIC_ART("Dynamic Artwork HSL", "Adaptive HSL palette sampled from cover art"),
}

enum class CubicDockPlacement(val label: String) {
    BOTTOM("Bottom Bar"),
    TOP("Top Bar"),
    LEFT_RAIL("Left Rail"),
    RIGHT_RAIL("Right Rail"),
}

@Immutable
data class CubicPalette(
    val background0: Color,
    val background1: Color,
    val background2: Color,
    val background3: Color,
    val background4: Color,
    val text: Color,
    val textSecondary: Color,
    val textDisabled: Color,
    val iconButtonPlayer: Color,
    val accent: Color,
    val onAccent: Color,
    val red: Color = Color(0xFFBF4040),
    val blue: Color = Color(0xFF4472CF),
    val primaryButton: Color = Color(0xFF272727),
    val isDark: Boolean = true,
    val isPitchBlack: Boolean = false,
) {
    companion object {
        val SlateDark = CubicPalette(
            background0 = Color(0xFF16171D),
            background1 = Color(0xFF1F2029),
            background2 = Color(0xFF2B2D3B),
            background3 = Color(0xFF495057),
            background4 = Color(0xFF333333),
            text = Color(0xFFE1E1E2),
            textSecondary = Color(0xFFA3A4A6),
            textDisabled = Color(0xFF6F6F73),
            iconButtonPlayer = Color(0xFFE1E1E2),
            accent = Color(0xFFFF8A00),
            onAccent = Color(0xFFFFFFFF),
            primaryButton = Color(0xFF2B2D3B),
            isDark = true,
        )

        val Light = CubicPalette(
            background0 = Color(0xFFFDFDFE),
            background1 = Color(0xFFF8F8FC),
            background2 = Color(0xFFEAEAF5),
            background3 = Color(0xFFEAEAFD),
            background4 = Color(0xFFEAEAFD),
            text = Color(0xFF212121),
            textSecondary = Color(0xFF656566),
            textDisabled = Color(0xFF9D9D9D),
            iconButtonPlayer = Color(0xFF212121),
            accent = Color(0xFFFF8A00),
            onAccent = Color(0xFFFFFFFF),
            primaryButton = Color(0xFFEAEAF5),
            isDark = false,
        )

        val PureBlack = CubicPalette(
            background0 = Color(0xFF000000),
            background1 = Color(0xFF08080A),
            background2 = Color(0xFF141418),
            background3 = Color(0xFF272727),
            background4 = Color(0xFF1F1F1F),
            text = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFA3A4A6),
            textDisabled = Color(0xFF6F6F73),
            iconButtonPlayer = Color(0xFFFFFFFF),
            accent = Color(0xFFFFFFFF),
            onAccent = Color(0xFF181818),
            primaryButton = Color(0xFF272727),
            isDark = true,
            isPitchBlack = true,
        )

        val ModernBlack = CubicPalette(
            background0 = Color(0xFF000000),
            background1 = Color(0xFF0B0B0E),
            background2 = Color(0xFF17181E),
            background3 = Color(0xFFFF8A00),
            background4 = Color(0xFF222228),
            text = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFA3A4A6),
            textDisabled = Color(0xFF6F6F73),
            iconButtonPlayer = Color(0xFFE1E1E2),
            accent = Color(0xFFFF8A00),
            onAccent = Color(0xFFFFFFFF),
            primaryButton = Color(0xFF272727),
            isDark = true,
            isPitchBlack = true,
        )
    }
}

val LocalCubicPalette = staticCompositionLocalOf { CubicPalette.SlateDark }

val CubicRainbowColors = listOf(
    Color(0xFF7C3AED),
    Color(0xFFEC4899),
    Color(0xFF22D3EE),
    Color(0xFF34D399),
    Color(0xFF7C3AED),
)

val CubicMiniPlayerGlowColors = listOf(
    Color(0xFF123B31),
    Color(0xFF2EE59D),
    Color(0xFF5B2FD9),
    Color(0xFFF472B6),
    Color(0xFFFB7185),
    Color(0xFF381A33),
)

private fun buildCubicTypography(text: Color, textSecondary: Color): Typography {
    val family = FontFamily.SansSerif
    return Typography(
        displaySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Black,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            color = text,
        ),
        headlineMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            color = text,
        ),
        headlineSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            color = text,
        ),
        titleLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            color = text,
        ),
        titleMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            color = text,
        ),
        titleSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = text,
        ),
        bodyLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            color = text,
        ),
        bodyMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = text,
        ),
        bodySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = textSecondary,
        ),
        labelLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = text,
        ),
        labelMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = textSecondary,
        ),
        labelSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            color = textSecondary,
        ),
    )
}

@Composable
fun CubicTheme(
    mode: CubicThemeMode,
    artworkUri: String?,
    themeSettings: ThemeSettings? = null,
    content: @Composable () -> Unit,
) {
    val dynamicArtworkPalette = rememberArtworkVisualPalette(artworkUri)
    val systemDark = isSystemInDarkTheme()
    val useDynamicColors = themeSettings?.style == ThemeStyle.DYNAMIC_ART || mode == CubicThemeMode.DYNAMIC_ART
    val basePalette = if (themeSettings != null) {
        val isDarkAppearance = when (themeSettings.appearance) {
            AppearanceMode.SYSTEM -> systemDark
            AppearanceMode.LIGHT -> false
            AppearanceMode.DARK, AppearanceMode.AMOLED -> true
        }
        when {
            themeSettings.appearance == AppearanceMode.AMOLED -> {
                if (mode == CubicThemeMode.PURE_BLACK) CubicPalette.PureBlack else CubicPalette.ModernBlack
            }
            !isDarkAppearance -> CubicPalette.Light
            else -> CubicPalette.SlateDark
        }
    } else {
        when (mode) {
            CubicThemeMode.SLATE_DARK -> CubicPalette.SlateDark
            CubicThemeMode.LIGHT -> CubicPalette.Light
            CubicThemeMode.PURE_BLACK -> CubicPalette.PureBlack
            CubicThemeMode.MODERN_BLACK -> CubicPalette.ModernBlack
            CubicThemeMode.DYNAMIC_ART -> CubicPalette.SlateDark
        }
    }

    val palette = when {
        useDynamicColors && basePalette.isDark -> basePalette.copy(
            background0 = if (basePalette.isPitchBlack) Color.Black else dynamicArtworkPalette.darkBackdrop,
            background1 = if (basePalette.isPitchBlack) Color(0xFF0A0A0D) else dynamicArtworkPalette.muted.copy(alpha = 0.34f).compositeOverSafe(Color(0xFF16171D)),
            background2 = dynamicArtworkPalette.dominant.copy(alpha = 0.28f).compositeOverSafe(if (basePalette.isPitchBlack) Color(0xFF141418) else Color(0xFF222430)),
            accent = dynamicArtworkPalette.vibrant,
            onAccent = dynamicArtworkPalette.onVibrant,
        )
        useDynamicColors && !basePalette.isDark -> basePalette.copy(
            background1 = dynamicArtworkPalette.vibrant.copy(alpha = 0.06f).compositeOverSafe(basePalette.background1),
            background2 = dynamicArtworkPalette.dominant.copy(alpha = 0.12f).compositeOverSafe(basePalette.background2),
            accent = dynamicArtworkPalette.vibrant,
            onAccent = dynamicArtworkPalette.onVibrant,
        )
        themeSettings != null && themeSettings.accentArgb != 0L -> {
            val customAccent = Color(themeSettings.accentArgb)
            val customOnAccent = if (customAccent.luminance() > 0.52f) Color(0xFF121318) else Color.White
            basePalette.copy(
                accent = customAccent,
                onAccent = customOnAccent,
            )
        }
        else -> basePalette
    }

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.background2,
            onPrimaryContainer = palette.text,
            secondary = palette.blue,
            onSecondary = Color.White,
            background = palette.background0,
            onBackground = palette.text,
            surface = palette.background1,
            onSurface = palette.text,
            surfaceVariant = palette.background2,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerHigh = palette.background2,
            surfaceContainer = palette.background1,
            surfaceContainerLow = palette.background0,
            outline = palette.background3,
            outlineVariant = palette.textDisabled,
            error = palette.red,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.background2,
            onPrimaryContainer = palette.text,
            secondary = palette.blue,
            onSecondary = Color.White,
            background = palette.background0,
            onBackground = palette.text,
            surface = palette.background1,
            onSurface = palette.text,
            surfaceVariant = palette.background2,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerHigh = palette.background2,
            surfaceContainer = palette.background1,
            surfaceContainerLow = palette.background0,
            outline = palette.background3,
            outlineVariant = palette.textDisabled,
            error = palette.red,
        )
    }

    CompositionLocalProvider(LocalCubicPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildCubicTypography(palette.text, palette.textSecondary),
            content = content,
        )
    }
}

private fun Color.compositeOverSafe(backdrop: Color): Color {
    val a = alpha.coerceIn(0f, 1f)
    return Color(
        red = red * a + backdrop.red * (1f - a),
        green = green * a + backdrop.green * (1f - a),
        blue = blue * a + backdrop.blue * (1f - a),
        alpha = 1f,
    )
}

fun Modifier.cubicFrostedCard(cornerRadius: Dp = 12.dp): Modifier = composed {
    val palette = LocalCubicPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = if (palette.isDark) {
        Brush.verticalGradient(
            listOf(
                palette.background2.copy(alpha = 0.78f),
                palette.background1.copy(alpha = 0.68f),
            ),
        )
    } else {
        Brush.verticalGradient(
            listOf(
                palette.background1.copy(alpha = 0.96f),
                palette.background2.copy(alpha = 0.90f),
            ),
        )
    }
    val borderBrush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (palette.isDark) 0.18f else 0.7f),
            Color.White.copy(alpha = if (palette.isDark) 0.04f else 0.2f),
        ),
    )
    this
        .clip(shape)
        .background(bgBrush)
        .border(0.8.dp, borderBrush, shape)
}

fun Modifier.cubicSectionCard(cornerRadius: Dp = 20.dp): Modifier = composed {
    val palette = LocalCubicPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val fill = if (palette.isPitchBlack) Color(0xFF131316) else palette.background1
    val border = if (palette.isDark) {
        Color.White.copy(alpha = 0.09f)
    } else {
        palette.background3.copy(alpha = 0.55f)
    }
    this
        .clip(shape)
        .background(fill)
        .border(0.7.dp, border, shape)
}

@Composable
fun CubicThumbnail(
    artworkUri: String?,
    contentDescription: String?,
    size: Dp,
    cornerRadius: Dp = 16.dp,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCubicPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(palette.background2),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = palette.accent.copy(alpha = 0.55f),
            modifier = Modifier.size(size * 0.44f),
        )
        if (!artworkUri.isNullOrBlank()) {
            AsyncImage(
                model = artworkUri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

enum class CubicNetworkKind { WIFI, CELLULAR, OFFLINE }

fun detectCubicNetworkKind(context: Context): CubicNetworkKind {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return CubicNetworkKind.OFFLINE
    val network = cm.activeNetwork ?: return CubicNetworkKind.OFFLINE
    val caps = cm.getNetworkCapabilities(network) ?: return CubicNetworkKind.OFFLINE
    return when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> CubicNetworkKind.WIFI
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> CubicNetworkKind.CELLULAR
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> CubicNetworkKind.WIFI
        else -> CubicNetworkKind.OFFLINE
    }
}

fun CubicSeekbarType.toSharedSeekbarStyle(): SeekbarStyle = when (this) {
    CubicSeekbarType.DEFAULT -> SeekbarStyle.ThinCapsule
    CubicSeekbarType.WAVY -> SeekbarStyle.WavyRolling
    CubicSeekbarType.PIN_BAR -> SeekbarStyle.PinBar
    CubicSeekbarType.BODIED_BAR -> SeekbarStyle.BodiedBar
    CubicSeekbarType.AUDIO_BARS -> SeekbarStyle.AudioBars
    CubicSeekbarType.THIN_BAR -> SeekbarStyle.ThinCapsule
    CubicSeekbarType.COLORED_BAR -> SeekbarStyle.ColoredBar
    CubicSeekbarType.OCEAN -> SeekbarStyle.Ocean
}

fun CubicAnimatedShader.toBackdropStyle(): BackdropShaderStyle? = when (this) {
    CubicAnimatedShader.NONE -> null
    CubicAnimatedShader.ARTWORK_MESH -> BackdropShaderStyle.ArtworkMesh
    CubicAnimatedShader.FLUID_WAVE -> BackdropShaderStyle.FluidWave
    CubicAnimatedShader.MESMERIZING_LENS -> BackdropShaderStyle.MesmerizingLens
    CubicAnimatedShader.PURPLE_LIQUID -> BackdropShaderStyle.PurpleLiquid
    CubicAnimatedShader.OIL_FLOW -> BackdropShaderStyle.OilFlow
    CubicAnimatedShader.GOLDEN_MAGMA -> BackdropShaderStyle.GoldenMagma
    CubicAnimatedShader.BLACK_CHERRY_COSMOS -> BackdropShaderStyle.BlackCherryCosmos
    CubicAnimatedShader.BLURRED_COVER -> BackdropShaderStyle.BlurredCover
}

fun formatDurationMs(durationMs: Long): String {
    if (durationMs <= 0L) return "0:00"
    val totalSeconds = durationMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
