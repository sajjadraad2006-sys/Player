package dev.auralis.studio.core.model

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.auralis.studio.core.datastore.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppExperienceAndModelsTest {

    @Test
    fun appExperience_hasAllFourFullUiModesWithMetadata() {
        val all = AppExperience.entries
        assertEquals(4, all.size)
        assertEquals(
            listOf(AppExperience.LYRUNE, AppExperience.BITCHORD, AppExperience.CUBIC, AppExperience.LASTWAVE),
            all,
        )
        for (exp in all) {
            assertTrue(exp.id.isNotBlank())
            assertTrue(exp.title.isNotBlank())
            assertTrue(exp.arabicTitle.isNotBlank())
            assertTrue(exp.tagline.isNotBlank())
            assertTrue(exp.accentHex.startsWith("#"))
            assertTrue(exp.defaultDarkHex.startsWith("#"))
            assertTrue(exp.brandLogoText.isNotBlank())
        }
        assertEquals(AppExperience.BITCHORD, AppExperience.fromId("bitchord"))
        assertEquals(AppExperience.CUBIC, AppExperience.fromId("CUBIC"))
        assertEquals(AppExperience.LASTWAVE, AppExperience.fromId("LastWave"))
        assertEquals(AppExperience.LYRUNE, AppExperience.fromId("unknown_id"))
        assertEquals(AppExperience.LYRUNE, AppExperience.fromId(null))
    }

    @Test
    fun audioDspState_coercesRangesAndSupportsSevenOrTenBands() {
        val raw = AudioDspState(
            eqEnabled = true,
            bandLevelsDb = listOf(-25f, 18f, 0f, 3f, -5f, 12f, 2f),
            tonePadX = 3f,
            tonePadY = -4f,
            bassBoostStrength = 1400,
            reverbPreset = 99,
            loudnessGainMb = 5000,
            crossfadeSeconds = 30,
            speed = 5.0f,
            pitch = 0.1f,
            balanceLR = -3.0f,
            sleepTimerRemainingMs = -500L,
            sampleRateHz = 100,
            bitDepth = 64,
        )
        val coerced = raw.coerced()
        assertEquals(7, coerced.bandLevelsDb.size)
        assertEquals(-12f, coerced.bandLevelsDb[0], 0.001f)
        assertEquals(12f, coerced.bandLevelsDb[1], 0.001f)
        assertEquals(1f, coerced.tonePadX, 0.001f)
        assertEquals(-1f, coerced.tonePadY, 0.001f)
        assertEquals(1000, coerced.bassBoostStrength)
        assertEquals(6, coerced.reverbPreset)
        assertEquals(1500, coerced.loudnessGainMb)
        assertEquals(15, coerced.crossfadeSeconds)
        assertEquals(3.0f, coerced.speed, 0.001f)
        assertEquals(0.5f, coerced.pitch, 0.001f)
        assertEquals(-1f, coerced.balanceLR, 0.001f)
        assertEquals(0L, coerced.sleepTimerRemainingMs)
        assertEquals(8000, coerced.sampleRateHz)
        assertEquals(32, coerced.bitDepth)
    }

    @Test
    fun experienceUiPreferences_defaultsAndClampsFontScale() {
        val defaults = ExperienceUiPreferences()
        assertTrue(defaults.bitchordLiquidGlass)
        assertTrue(defaults.bitchordArtworkMesh)
        assertEquals(CubicPlayerSurface.STANDARD, defaults.cubicPlayerSurface)
        assertEquals(CubicSeekbarType.WAVY, defaults.cubicSeekbarType)
        assertEquals(8, CubicSeekbarType.entries.size)
        assertEquals(5, CubicPlayerSurface.entries.size)
        assertEquals(LastWaveSeekbarStyle.WAVEFORM, defaults.lastwaveSeekbarStyle)
        assertEquals(LastWaveLyricsStyle.FLOW, defaults.lastwaveLyricsStyle)
        assertTrue(defaults.lastwaveFloatingOrb)

        val tooSmall = defaults.copy(lyricsFontScale = 0.2f).coerced()
        val tooBig = defaults.copy(lyricsFontScale = 4.0f).coerced()
        assertEquals(0.75f, tooSmall.lyricsFontScale, 0.001f)
        assertEquals(1.6f, tooBig.lyricsFontScale, 0.001f)
    }

    @Test
    fun settingsRepository_parsesExperienceAndUiPreferencesFromDataStore() {
        val empty = emptyPreferences()
        assertEquals(AppExperience.LYRUNE, SettingsRepository.parseSelectedExperience(empty))
        assertEquals(ExperienceUiPreferences(), SettingsRepository.parseExperienceUiPreferences(empty))

        val stored = preferencesOf(
            stringPreferencesKey("selected_experience") to "cubic",
            stringPreferencesKey("experience_ui_prefs_json") to """{"bitchordLiquidGlass":false,"cubicPlayerSurface":"CASSETTE","cubicSeekbarType":"OCEAN","lastwaveLyricsStyle":"HALO","lyricsFontScale":1.25}""",
        )
        assertEquals(AppExperience.CUBIC, SettingsRepository.parseSelectedExperience(stored))
        val parsedUi = SettingsRepository.parseExperienceUiPreferences(stored)
        assertFalse(parsedUi.bitchordLiquidGlass)
        assertEquals(CubicPlayerSurface.CASSETTE, parsedUi.cubicPlayerSurface)
        assertEquals(CubicSeekbarType.OCEAN, parsedUi.cubicSeekbarType)
        assertEquals(LastWaveLyricsStyle.HALO, parsedUi.lastwaveLyricsStyle)
        assertEquals(1.25f, parsedUi.lyricsFontScale, 0.001f)

        val shell = SettingsRepository.toAppShellPreferences(stored)
        assertEquals(AppExperience.CUBIC, shell.selectedExperience)
    }
}
