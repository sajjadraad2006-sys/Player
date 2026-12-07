package dev.auralis.studio.settings

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import dev.auralis.studio.MainActivity
import dev.auralis.studio.core.model.AppExperience
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Persistence boundary for durable experience selection. */
interface ExperiencePreferenceStore {
    suspend fun setSelectedExperience(experience: AppExperience)
}

/**
 * Coordinates durable full-app experience switching (Lyrune / BitChord / Cubic / LastWave)
 * and clean task restarts without wiping user library, playlists, favorites, downloads,
 * custom app display name, or launcher icon configuration.
 */
class ExperienceSwitchController(
    private val settingsStore: ExperiencePreferenceStore,
    private val onResetTransientSessionFlags: (() -> Unit)? = null,
) {
    /**
     * Persists [target] durably to DataStore and resets only transient UI/session flags.
     * Awaits DataStore commit completion under [NonCancellable] so an immediate app restart
     * never loses the newly chosen experience.
     */
    suspend fun switchExperience(target: AppExperience): AppExperience {
        withContext(NonCancellable) {
            settingsStore.setSelectedExperience(target)
        }
        onResetTransientSessionFlags?.invoke()
        return target
    }

    /**
     * Switches durably to [target] and restarts the task cleanly into the new experience.
     */
    suspend fun switchAndRestart(
        target: AppExperience,
        activity: Activity,
    ) {
        switchExperience(target)
        restartAppForExperience(activity)
    }

    /**
     * Builds a clean task-restart [Intent] targeting the app's launcher entry point
     * (falling back to [MainActivity]) with task-clearing flags.
     */
    fun buildRestartIntent(context: Context): Intent {
        val launchComponent = context.packageManager
            .getLaunchIntentForPackage(context.packageName)
            ?.component
            ?: ComponentName(context, MainActivity::class.java)

        return Intent.makeRestartActivityTask(launchComponent).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            putExtra(EXTRA_EXPERIENCE_RESTART, true)
        }
    }

    /**
     * Restarts the app task cleanly so the Activity/Compose root reboots fresh
     * into the persisted [AppExperience].
     */
    fun restartAppForExperience(activity: Activity) {
        val restartIntent = buildRestartIntent(activity)
        activity.startActivity(restartIntent)
        runCatching {
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        }
        runCatching {
            activity.finishAndRemoveTask()
        }.onFailure {
            runCatching { activity.finishAffinity() }.onFailure { activity.finish() }
        }
    }

    companion object {
        const val EXTRA_EXPERIENCE_RESTART = "dev.auralis.studio.extra.EXPERIENCE_RESTART"
    }
}
