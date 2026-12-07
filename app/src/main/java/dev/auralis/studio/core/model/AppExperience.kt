package dev.auralis.studio.core.model

import androidx.compose.runtime.Immutable

/**
 * Full-app UI experiences supported by Lyrune.
 * All four experiences share the same audio, library, stats, DSP, and lyrics engines.
 */
@Immutable
enum class AppExperience(
    val id: String,
    val title: String,
    val arabicTitle: String,
    val tagline: String,
    val accentHex: String,
    val defaultDarkHex: String,
    val brandLogoText: String,
) {
    LYRUNE(
        id = "lyrune",
        title = "Lyrune",
        arabicTitle = "لايرون",
        tagline = "Original studio clarity, glass surfaces, 8D & stems",
        accentHex = "#A78BFA",
        defaultDarkHex = "#0B0D14",
        brandLogoText = "LYRUNE",
    ),
    BITCHORD(
        id = "bitchord",
        title = "BitChord",
        arabicTitle = "بت كورد",
        tagline = "Minimalist frosted glass, artwork mesh & audiophile precision",
        accentHex = "#FA2D48",
        defaultDarkHex = "#000000",
        brandLogoText = "BitChord",
    ),
    CUBIC(
        id = "cubic",
        title = "Cubic",
        arabicTitle = "كيوبيك",
        tagline = "Dynamic shaders, cassette & vinyl surfaces, expressive player",
        accentHex = "#FF8A00",
        defaultDarkHex = "#16171D",
        brandLogoText = "Cubic",
    ),
    LASTWAVE(
        id = "lastwave",
        title = "LastWave",
        arabicTitle = "لاست ويف",
        tagline = "Volt-lime liquid waveform, live stats & fluid chrome",
        accentHex = "#C9FB00",
        defaultDarkHex = "#01181B",
        brandLogoText = "LastWave",
    );

    companion object {
        fun fromId(raw: String?): AppExperience {
            val cleaned = raw?.trim()?.lowercase().orEmpty()
            if (cleaned.isBlank()) return LYRUNE
            return entries.firstOrNull {
                it.id.equals(cleaned, ignoreCase = true) ||
                    it.name.equals(cleaned, ignoreCase = true)
            } ?: LYRUNE
        }
    }
}
