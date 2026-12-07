package dev.auralis.studio.settings

import dev.auralis.studio.core.model.AppExperience
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExperienceSwitchControllerTest {

    private class InMemoryExperienceStore : ExperiencePreferenceStore {
        var persistedExperience: AppExperience = AppExperience.LYRUNE
        var writeCount: Int = 0
        var libraryIntact: Boolean = true
        var customIconIntact: Boolean = true
        var appNameIntact: Boolean = true

        override suspend fun setSelectedExperience(experience: AppExperience) {
            persistedExperience = experience
            writeCount++
        }
    }

    @Test
    fun switchExperience_persistsDurablyAndResetsOnlyTransientFlags() = runTest {
        val store = InMemoryExperienceStore()
        var transientResetCount = 0
        val controller = ExperienceSwitchController(store) {
            transientResetCount++
        }

        val result = controller.switchExperience(AppExperience.LASTWAVE)

        assertEquals(AppExperience.LASTWAVE, result)
        assertEquals(AppExperience.LASTWAVE, store.persistedExperience)
        assertEquals(1, store.writeCount)
        assertEquals(1, transientResetCount)
        assertTrue(store.libraryIntact)
        assertTrue(store.customIconIntact)
        assertTrue(store.appNameIntact)

        // Switching again to BitChord updates cleanly
        controller.switchExperience(AppExperience.BITCHORD)
        assertEquals(AppExperience.BITCHORD, store.persistedExperience)
        assertEquals(2, store.writeCount)
        assertEquals(2, transientResetCount)
    }
}
