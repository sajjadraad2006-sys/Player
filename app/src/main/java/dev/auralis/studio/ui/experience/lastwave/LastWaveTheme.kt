package dev.auralis.studio.ui.experience.lastwave

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.auralis.studio.core.model.AppearanceMode
import dev.auralis.studio.core.model.ThemeSettings
import dev.auralis.studio.core.model.ThemeStyle
import dev.auralis.studio.ui.experience.shared.ArtworkVisualPalette

// ── Obsidian Dark Palette ────────────────────────────────────────────────────

object LastWavePalette {
    // Obsidian Dark surfaces
    val ObsidianBg = Color(0xFF0C0C0E)
    val ObsidianSurfaceLowest = Color(0xFF070709)
    val ObsidianSurfaceLow = Color(0xFF111113)
    val ObsidianSurfaceContainer = Color(0xFF161619)
    val ObsidianSurfaceHigh = Color(0xFF1C1C20)
    val ObsidianSurfaceHighest = Color(0xFF232328)
    val ObsidianSurfaceVariant = Color(0xFF1E1E23)
    val ObsidianSurfaceBright = Color(0xFF2A2A30)

    // AMOLED Dark surfaces
    val AmoledBlack = Color(0xFF000000)
    val AmoledLow = Color(0xFF070707)
    val AmoledContainer = Color(0xFF0D0D0D)
    val AmoledHigh = Color(0xFF141414)
    val AmoledHighest = Color(0xFF1A1A1A)
    val AmoledBright = Color(0xFF222222)

    // LastWave Signature Dark
    val SigDarkPrimary = Color(0xFFC9FB00)
    val SigDarkOnPrimary = Color(0xFF012226)
    val SigDarkPrimaryContainer = Color(0xFF063E45)
    val SigDarkOnPrimaryContainer = Color(0xFFD6FF38)
    val SigDarkSecondary = Color(0xFF38E5B7)
    val SigDarkOnSecondary = Color(0xFF002428)
    val SigDarkSecondaryContainer = Color(0xFF06474F)
    val SigDarkOnSecondaryContainer = Color(0xFF67F8D8)
    val SigDarkTertiary = Color(0xFFA6FF38)
    val SigDarkOnTertiary = Color(0xFF1B3800)
    val SigDarkTertiaryContainer = Color(0xFF0C464C)
    val SigDarkOnTertiaryContainer = Color(0xFFCFFFB0)
    val SigDarkBg = Color(0xFF01181B)
    val SigDarkOnBg = Color(0xFFE4F8F8)
    val SigDarkSurface = Color(0xFF012226)
    val SigDarkSurfaceLowest = Color(0xFF001214)
    val SigDarkSurfaceLow = Color(0xFF011E22)
    val SigDarkSurfaceContainer = Color(0xFF02272C)
    val SigDarkSurfaceHigh = Color(0xFF04333A)
    val SigDarkSurfaceHighest = Color(0xFF073F47)
    val SigDarkSurfaceVariant = Color(0xFF063B42)
    val SigDarkOnSurfaceVariant = Color(0xFFA1CACE)
    val SigDarkOutline = Color(0xFF23656E)
    val SigDarkOutlineVariant = Color(0xFF0A444C)
    val SigDarkInversePrimary = Color(0xFF486300)

    // LastWave Signature Light
    val SigLightPrimary = Color(0xFF486300)
    val SigLightOnPrimary = Color(0xFFFFFFFF)
    val SigLightPrimaryContainer = Color(0xFFE0FE5B)
    val SigLightOnPrimaryContainer = Color(0xFF151F00)
    val SigLightSecondary = Color(0xFF014D56)
    val SigLightOnSecondary = Color(0xFFFFFFFF)
    val SigLightSecondaryContainer = Color(0xFF9FF2E2)
    val SigLightOnSecondaryContainer = Color(0xFF002024)
    val SigLightTertiary = Color(0xFF2C6855)
    val SigLightTertiaryContainer = Color(0xFFB8F9A5)
    val SigLightOnTertiaryContainer = Color(0xFF0E3800)
    val SigLightBg = Color(0xFFF2FBF7)
    val SigLightSurfaceLow = Color(0xFFEAF6F2)
    val SigLightSurfaceContainer = Color(0xFFE0F1EC)
    val SigLightSurfaceHigh = Color(0xFFD6EAE5)
    val SigLightSurfaceHighest = Color(0xFFCCE4DE)
    val SigLightSurfaceVariant = Color(0xFFD6ECE8)
    val SigLightOnSurfaceVariant = Color(0xFF1E464B)
    val SigLightOutline = Color(0xFF5A8E89)
    val SigLightOutlineVariant = Color(0xFFB0D5D0)
}

enum class LastWaveAccentPreset(
    val id: String,
    val label: String,
    val darkPrimary: Color,
    val lightPrimary: Color,
    val secondaryTint: Color,
) {
    SIGNATURE("signature", "Signature Volt", Color(0xFFC9FB00), Color(0xFF486300), Color(0xFF38E5B7)),
    CRIMSON("crimson", "Crimson", Color(0xFFE03030), Color(0xFFD32F2F), Color(0xFFFF6B6B)),
    VIOLET("violet", "Violet", Color(0xFF7C4DFF), Color(0xFF5E35B1), Color(0xFFB388FF)),
    OCEAN("ocean", "Ocean", Color(0xFF2196C6), Color(0xFF0277BD), Color(0xFF4DD0E1)),
    SAGE("sage", "Sage", Color(0xFF6B9E6B), Color(0xFF388E3C), Color(0xFF9CCC65)),
    AMBER("amber", "Amber", Color(0xFFE0A030), Color(0xFFB7791F), Color(0xFFFFCA28)),
    ROSE("rose", "Rose", Color(0xFFE0507A), Color(0xFFC2185B), Color(0xFFFF80AB)),
    DYNAMIC("dynamic", "Dynamic Art", Color(0xFFC9FB00), Color(0xFF486300), Color(0xFF38E5B7)),
    MONOCHROME("monochrome", "Monochrome", Color(0xFFD4D4D8), Color(0xFF3F3F46), Color(0xFFA1A1AA)),
    CUSTOM("custom", "Custom Accent", Color(0xFFA78BFA), Color(0xFF6D28D9), Color(0xFF38BDF8));

    companion object {
        fun fromAccentArgb(argb: Long, isSignature: Boolean): LastWaveAccentPreset {
            val c = Color(argb.toInt())
            entries.firstOrNull {
                it != DYNAMIC && it != MONOCHROME && it != CUSTOM &&
                    (it.darkPrimary.toArgb() == c.toArgb() || it.lightPrimary.toArgb() == c.toArgb())
            }?.let { return it }
            return if (isSignature) SIGNATURE else CUSTOM
        }
    }
}

// ── Expressive Shapes ────────────────────────────────────────────────────────

object LastWaveShapes {
    val Hero: Shape = RoundedCornerShape(32.dp)
    val Inner: Shape = RoundedCornerShape(24.dp)
    val ListContainer: Shape = RoundedCornerShape(28.dp)
    val NowPlayingCard: Shape = RoundedCornerShape(18.dp)
    val TrackRow: Shape = RoundedCornerShape(16.dp)
    val StatPill: Shape = RoundedCornerShape(16.dp)
    val Artwork: Shape = RoundedCornerShape(12.dp)
    val Pill: Shape = CircleShape
    val HeaderBottom: Shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
    val GroupTop: Shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    val GroupMiddle: Shape = RoundedCornerShape(8.dp)
    val GroupBottom: Shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    val GroupSingle: Shape = RoundedCornerShape(24.dp)

    val MaterialShapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(32.dp),
    )
}

// ── Expressive Typography ────────────────────────────────────────────────────

val LastWaveTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Black, fontSize = 57.sp, lineHeight = 64.sp, letterSpacing = (-0.5).sp),
    displayMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold, fontSize = 45.sp, lineHeight = 52.sp, letterSpacing = (-0.25).sp),
    displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 44.sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 40.sp, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 36.sp, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp),
)

// ── CompositionLocal Tokens ──────────────────────────────────────────────────

@Immutable
data class LastWaveTokens(
    val isDark: Boolean = true,
    val isAmoled: Boolean = false,
    val isSignature: Boolean = true,
    val accentPreset: LastWaveAccentPreset = LastWaveAccentPreset.SIGNATURE,
    val artworkPalette: ArtworkVisualPalette = ArtworkVisualPalette.Default,
    val surfaceLowest: Color = LastWavePalette.SigDarkSurfaceLowest,
    val surfaceLow: Color = LastWavePalette.SigDarkSurfaceLow,
    val surfaceContainer: Color = LastWavePalette.SigDarkSurfaceContainer,
    val surfaceHigh: Color = LastWavePalette.SigDarkSurfaceHigh,
    val surfaceHighest: Color = LastWavePalette.SigDarkSurfaceHighest,
    val glassWash: Color = LastWavePalette.SigDarkSurfaceLow.copy(alpha = 0.88f),
    val borderSubtle: Color = Color.White.copy(alpha = 0.08f),
)

val LocalLastWaveTokens = staticCompositionLocalOf { LastWaveTokens() }

private object SilentHapticFeedback : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

// ── Scheme Builder + 600ms Crossfade ─────────────────────────────────────────

private fun buildLastWaveScheme(
    isDark: Boolean,
    isAmoled: Boolean,
    isSignature: Boolean,
    preset: LastWaveAccentPreset,
    artworkPalette: ArtworkVisualPalette,
    customAccentArgb: Long,
): Pair<ColorScheme, LastWaveTokens> {
    val customColor = Color(customAccentArgb.toInt())
    if (!isDark) {
        // Light mode (LastWave Signature Light #F2FBF7 or tinted light)
        val primary = when (preset) {
            LastWaveAccentPreset.DYNAMIC -> artworkPalette.dominant
            LastWaveAccentPreset.SIGNATURE -> LastWavePalette.SigLightPrimary
            LastWaveAccentPreset.CUSTOM -> if (customColor.luminance() > 0.72f) lerp(customColor, Color.Black, 0.35f) else customColor
            else -> preset.lightPrimary
        }
        val secondary = when (preset) {
            LastWaveAccentPreset.DYNAMIC -> artworkPalette.vibrant
            LastWaveAccentPreset.SIGNATURE -> LastWavePalette.SigLightSecondary
            LastWaveAccentPreset.CUSTOM -> lerp(primary, Color(0xFF38BDF8), 0.35f)
            else -> preset.secondaryTint
        }
        val onPrimary = if (primary.luminance() > 0.55f) Color(0xFF0A1400) else Color.White
        val primaryContainer = if (preset == LastWaveAccentPreset.SIGNATURE) {
            LastWavePalette.SigLightPrimaryContainer
        } else {
            lerp(primary, Color.White, 0.82f)
        }
        val onPrimaryContainer = if (preset == LastWaveAccentPreset.SIGNATURE) {
            LastWavePalette.SigLightOnPrimaryContainer
        } else {
            lerp(primary, Color.Black, 0.7f)
        }
        val scheme = lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = LastWavePalette.SigLightSecondaryContainer,
            onSecondaryContainer = LastWavePalette.SigLightOnSecondaryContainer,
            tertiary = LastWavePalette.SigLightTertiary,
            tertiaryContainer = LastWavePalette.SigLightTertiaryContainer,
            onTertiaryContainer = LastWavePalette.SigLightOnTertiaryContainer,
            error = Color(0xFFBA1A1A),
            errorContainer = Color(0xFFFFDAD6),
            onErrorContainer = Color(0xFF410002),
            background = LastWavePalette.SigLightBg,
            onBackground = Color(0xFF0A1E21),
            surface = LastWavePalette.SigLightBg,
            onSurface = Color(0xFF0A1E21),
            surfaceVariant = LastWavePalette.SigLightSurfaceVariant,
            onSurfaceVariant = LastWavePalette.SigLightOnSurfaceVariant,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = LastWavePalette.SigLightSurfaceLow,
            surfaceContainer = LastWavePalette.SigLightSurfaceContainer,
            surfaceContainerHigh = LastWavePalette.SigLightSurfaceHigh,
            surfaceContainerHighest = LastWavePalette.SigLightSurfaceHighest,
            outline = LastWavePalette.SigLightOutline,
            outlineVariant = LastWavePalette.SigLightOutlineVariant,
        )
        val tokens = LastWaveTokens(
            isDark = false,
            isAmoled = false,
            isSignature = isSignature,
            accentPreset = preset,
            artworkPalette = artworkPalette,
            surfaceLowest = Color.White,
            surfaceLow = LastWavePalette.SigLightSurfaceLow,
            surfaceContainer = LastWavePalette.SigLightSurfaceContainer,
            surfaceHigh = LastWavePalette.SigLightSurfaceHigh,
            surfaceHighest = LastWavePalette.SigLightSurfaceHighest,
            glassWash = LastWavePalette.SigLightSurfaceLow.copy(alpha = 0.90f),
            borderSubtle = Color.Black.copy(alpha = 0.08f),
        )
        return scheme to tokens
    }

    // Dark Mode: Signature Dark vs Obsidian Dark vs AMOLED
    val useSigPalette = isSignature && preset != LastWaveAccentPreset.MONOCHROME
    val primary = when (preset) {
        LastWaveAccentPreset.DYNAMIC -> {
            val v = artworkPalette.vibrant
            if (v.luminance() < 0.25f) lerp(v, Color.White, 0.35f) else v
        }
        LastWaveAccentPreset.SIGNATURE -> LastWavePalette.SigDarkPrimary
        LastWaveAccentPreset.CUSTOM -> {
            if (customColor.luminance() < 0.22f) lerp(customColor, Color.White, 0.32f) else customColor
        }
        else -> preset.darkPrimary
    }
    val secondary = when (preset) {
        LastWaveAccentPreset.DYNAMIC -> artworkPalette.dominant
        LastWaveAccentPreset.SIGNATURE -> LastWavePalette.SigDarkSecondary
        LastWaveAccentPreset.MONOCHROME -> Color(0xFF9CA3AF)
        LastWaveAccentPreset.CUSTOM -> lerp(primary, Color(0xFF38E5B7), 0.38f)
        else -> preset.secondaryTint
    }

    val bg = when {
        isAmoled -> LastWavePalette.AmoledBlack
        useSigPalette -> LastWavePalette.SigDarkBg
        else -> LastWavePalette.ObsidianBg
    }
    val surface = when {
        isAmoled -> LastWavePalette.AmoledBlack
        useSigPalette -> LastWavePalette.SigDarkSurface
        else -> LastWavePalette.ObsidianBg
    }
    val lowest = when {
        isAmoled -> LastWavePalette.AmoledBlack
        useSigPalette -> LastWavePalette.SigDarkSurfaceLowest
        else -> LastWavePalette.ObsidianSurfaceLowest
    }
    val low = when {
        isAmoled -> LastWavePalette.AmoledLow
        useSigPalette -> LastWavePalette.SigDarkSurfaceLow
        else -> LastWavePalette.ObsidianSurfaceLow
    }
    val container = when {
        isAmoled -> LastWavePalette.AmoledContainer
        useSigPalette -> LastWavePalette.SigDarkSurfaceContainer
        else -> LastWavePalette.ObsidianSurfaceContainer
    }
    val high = when {
        isAmoled -> LastWavePalette.AmoledHigh
        useSigPalette -> LastWavePalette.SigDarkSurfaceHigh
        else -> LastWavePalette.ObsidianSurfaceHigh
    }
    val highest = when {
        isAmoled -> LastWavePalette.AmoledHighest
        useSigPalette -> LastWavePalette.SigDarkSurfaceHighest
        else -> LastWavePalette.ObsidianSurfaceHighest
    }
    val surfaceVariant = when {
        isAmoled -> LastWavePalette.AmoledHigh
        useSigPalette -> LastWavePalette.SigDarkSurfaceVariant
        else -> LastWavePalette.ObsidianSurfaceVariant
    }

    val onPrimary = if (primary.luminance() > 0.45f) Color(0xFF012226) else Color.White
    val primaryContainer = if (preset == LastWaveAccentPreset.SIGNATURE && useSigPalette) {
        LastWavePalette.SigDarkPrimaryContainer
    } else {
        lerp(primary, bg, 0.72f)
    }
    val onPrimaryContainer = if (preset == LastWaveAccentPreset.SIGNATURE && useSigPalette) {
        LastWavePalette.SigDarkOnPrimaryContainer
    } else {
        lerp(primary, Color.White, 0.70f)
    }

    val onBg = if (useSigPalette) LastWavePalette.SigDarkOnBg else Color(0xFFF4F4F6)
    val onSurfaceVar = if (useSigPalette) LastWavePalette.SigDarkOnSurfaceVariant else Color(0xFFA1A1AA)
    val outline = if (useSigPalette) LastWavePalette.SigDarkOutline else Color(0xFF3F3F46)
    val outlineVariant = if (useSigPalette) LastWavePalette.SigDarkOutlineVariant else Color(0xFF27272A)

    val scheme = darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = if (secondary.luminance() > 0.45f) Color(0xFF002428) else Color.White,
        secondaryContainer = if (useSigPalette) LastWavePalette.SigDarkSecondaryContainer else lerp(secondary, bg, 0.72f),
        onSecondaryContainer = if (useSigPalette) LastWavePalette.SigDarkOnSecondaryContainer else lerp(secondary, Color.White, 0.75f),
        tertiary = if (useSigPalette) LastWavePalette.SigDarkTertiary else lerp(primary, secondary, 0.5f),
        onTertiary = LastWavePalette.SigDarkOnTertiary,
        tertiaryContainer = if (useSigPalette) LastWavePalette.SigDarkTertiaryContainer else high,
        onTertiaryContainer = LastWavePalette.SigDarkOnTertiaryContainer,
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        background = bg,
        onBackground = onBg,
        surface = surface,
        onSurface = onBg,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVar,
        surfaceContainerLowest = lowest,
        surfaceContainerLow = low,
        surfaceContainer = container,
        surfaceContainerHigh = high,
        surfaceContainerHighest = highest,
        outline = outline,
        outlineVariant = outlineVariant,
        inversePrimary = LastWavePalette.SigDarkInversePrimary,
    )
    val tokens = LastWaveTokens(
        isDark = true,
        isAmoled = isAmoled,
        isSignature = useSigPalette,
        accentPreset = preset,
        artworkPalette = artworkPalette,
        surfaceLowest = lowest,
        surfaceLow = low,
        surfaceContainer = container,
        surfaceHigh = high,
        surfaceHighest = highest,
        glassWash = low.copy(alpha = 0.88f),
        borderSubtle = if (useSigPalette) LastWavePalette.SigDarkOutline.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.08f),
    )
    return scheme to tokens
}

@Composable
private fun ColorScheme.animateCrossfade(durationMs: Int = 600): ColorScheme {
    val spec = tween<Color>(durationMillis = durationMs)
    val primary by animateColorAsState(primary, spec, label = "lw_primary")
    val onPrimary by animateColorAsState(onPrimary, spec, label = "lw_onPrimary")
    val primaryContainer by animateColorAsState(primaryContainer, spec, label = "lw_primaryContainer")
    val onPrimaryContainer by animateColorAsState(onPrimaryContainer, spec, label = "lw_onPrimaryContainer")
    val secondary by animateColorAsState(secondary, spec, label = "lw_secondary")
    val onSecondary by animateColorAsState(onSecondary, spec, label = "lw_onSecondary")
    val secondaryContainer by animateColorAsState(secondaryContainer, spec, label = "lw_secondaryContainer")
    val onSecondaryContainer by animateColorAsState(onSecondaryContainer, spec, label = "lw_onSecondaryContainer")
    val tertiary by animateColorAsState(tertiary, spec, label = "lw_tertiary")
    val background by animateColorAsState(background, spec, label = "lw_background")
    val onBackground by animateColorAsState(onBackground, spec, label = "lw_onBackground")
    val surface by animateColorAsState(surface, spec, label = "lw_surface")
    val onSurface by animateColorAsState(onSurface, spec, label = "lw_onSurface")
    val surfaceVariant by animateColorAsState(surfaceVariant, spec, label = "lw_surfaceVariant")
    val onSurfaceVariant by animateColorAsState(onSurfaceVariant, spec, label = "lw_onSurfaceVariant")
    val surfaceContainerLowest by animateColorAsState(surfaceContainerLowest, spec, label = "lw_lowest")
    val surfaceContainerLow by animateColorAsState(surfaceContainerLow, spec, label = "lw_low")
    val surfaceContainer by animateColorAsState(surfaceContainer, spec, label = "lw_container")
    val surfaceContainerHigh by animateColorAsState(surfaceContainerHigh, spec, label = "lw_high")
    val surfaceContainerHighest by animateColorAsState(surfaceContainerHighest, spec, label = "lw_highest")
    val outline by animateColorAsState(outline, spec, label = "lw_outline")
    val outlineVariant by animateColorAsState(outlineVariant, spec, label = "lw_outlineVariant")

    return copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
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

@Composable
fun LastWaveExpressiveTheme(
    themeSettings: ThemeSettings,
    isSignatureTheme: Boolean,
    accentPreset: LastWaveAccentPreset,
    artworkPalette: ArtworkVisualPalette,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeSettings.appearance) {
        AppearanceMode.SYSTEM -> systemDark
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK, AppearanceMode.AMOLED -> true
    }
    val isAmoled = themeSettings.appearance == AppearanceMode.AMOLED

    val effectivePreset = when {
        themeSettings.style == ThemeStyle.DYNAMIC_ART -> LastWaveAccentPreset.DYNAMIC
        else -> accentPreset
    }

    val (rawScheme, rawTokens) = remember(isDark, isAmoled, isSignatureTheme, effectivePreset, artworkPalette, themeSettings.accentArgb) {
        buildLastWaveScheme(
            isDark = isDark,
            isAmoled = isAmoled,
            isSignature = isSignatureTheme,
            preset = effectivePreset,
            artworkPalette = artworkPalette,
            customAccentArgb = themeSettings.accentArgb,
        )
    }

    val animatedScheme = rawScheme.animateCrossfade(durationMs = 600)

    val currentDensity = LocalDensity.current
    val cappedDensity = remember(currentDensity) {
        Density(
            density = currentDensity.density,
            fontScale = currentDensity.fontScale.coerceAtMost(1.3f),
        )
    }
    val realHaptic = LocalHapticFeedback.current
    val effectiveHaptic = if (themeSettings.hapticFeedback) realHaptic else SilentHapticFeedback

    CompositionLocalProvider(
        LocalLastWaveTokens provides rawTokens,
        LocalDensity provides cappedDensity,
        LocalHapticFeedback provides effectiveHaptic,
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = LastWaveTypography,
            shapes = LastWaveShapes.MaterialShapes,
            content = content,
        )
    }
}
