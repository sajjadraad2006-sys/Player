package dev.auralis.studio.core.datastore

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRepositoryPreferencesTest {

    @Test
    fun emptyPreferences_defaultsTranslationOffAndOnboardingPending() {
        val prefs = SettingsRepository.toAppShellPreferences(emptyPreferences())

        assertEquals("", prefs.appDisplayName)
        assertEquals("default", prefs.activeAppIconAlias)
        assertNull(prefs.customAppIconPath)
        assertFalse(prefs.useCustomAppIcon)
        assertFalse(prefs.hasCompletedOnboarding)
        assertFalse(prefs.youtubeLyricsTranslation)
        assertTrue(prefs.musicFolderUris.isEmpty())
    }

    @Test
    fun existingUserWithFoldersOrCustomName_skipsOnboardingPrompt() {
        val prefsWithFolder = SettingsRepository.toAppShellPreferences(
            preferencesOf(
                stringSetPreferencesKey("music_folders") to setOf("content://tree/primary%3AMusic"),
            ),
        )
        assertTrue(prefsWithFolder.hasCompletedOnboarding)

        val prefsWithName = SettingsRepository.toAppShellPreferences(
            preferencesOf(
                stringPreferencesKey("app_display_name") to "My Player",
            ),
        )
        assertEquals("My Player", prefsWithName.appDisplayName)
        assertTrue(prefsWithName.hasCompletedOnboarding)
    }

    @Test
    fun useCustomAppIcon_requiresValidNonBlankPath() {
        val missingPath = SettingsRepository.toAppShellPreferences(
            preferencesOf(
                booleanPreferencesKey("use_custom_app_icon") to true,
            ),
        )
        assertFalse(missingPath.useCustomAppIcon)

        val withPath = SettingsRepository.toAppShellPreferences(
            preferencesOf(
                stringPreferencesKey("custom_app_icon_path") to "/data/user/0/dev.auralis.studio/files/custom_app_icon_1.png",
                booleanPreferencesKey("use_custom_app_icon") to true,
            ),
        )
        assertTrue(withPath.useCustomAppIcon)
        assertEquals(
            "/data/user/0/dev.auralis.studio/files/custom_app_icon_1.png",
            withPath.customAppIconPath,
        )
    }

    @Test
    fun youtubeLyricsTranslation_respectsExplicitOptIn() {
        val enabled = SettingsRepository.toAppShellPreferences(
            preferencesOf(
                booleanPreferencesKey("youtube_lyrics_translation") to true,
            ),
        )
        assertTrue(enabled.youtubeLyricsTranslation)
    }
}
