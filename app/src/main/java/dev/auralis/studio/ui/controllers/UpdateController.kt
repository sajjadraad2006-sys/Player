package dev.auralis.studio.ui.controllers

import android.content.Context
import dev.auralis.studio.BuildConfig
import dev.auralis.studio.R
import dev.auralis.studio.core.NetworkMonitor
import dev.auralis.studio.core.RuntimeDiagnosticsLog
import dev.auralis.studio.core.datastore.SettingsRepository
import dev.auralis.studio.core.update.AppUpdateInfo
import dev.auralis.studio.core.update.GitHubUpdateChecker
import dev.auralis.studio.core.update.UpdateCheckResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Manages GitHub Release update checks, cooldowns, skipped versions, and status messages.
 */
class UpdateController(
    private val appContext: Context,
    private val settings: SettingsRepository,
    private val networkMonitor: NetworkMonitor,
    private val scope: CoroutineScope,
    private val checker: GitHubUpdateChecker = GitHubUpdateChecker(),
) {
    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _isCheckingForUpdate = MutableStateFlow(false)
    val isCheckingForUpdate: StateFlow<Boolean> = _isCheckingForUpdate.asStateFlow()

    private val _updateStatusMessage = MutableStateFlow<String?>(null)
    val updateStatusMessage: StateFlow<String?> = _updateStatusMessage.asStateFlow()

    val autoCheckUpdates: StateFlow<Boolean> = settings.autoCheckUpdates
        .stateIn(scope, SharingStarted.Eagerly, true)

    fun setAutoCheckUpdates(enabled: Boolean) {
        scope.launch { settings.setAutoCheckUpdates(enabled) }
    }

    fun dismissUpdate() {
        _availableUpdate.value = null
    }

    fun skipUpdateVersion(tagName: String) {
        _availableUpdate.value = null
        scope.launch { settings.setSkippedUpdateVersion(tagName) }
    }

    fun clearUpdateStatusMessage() {
        _updateStatusMessage.value = null
    }

    fun checkForUpdates(manual: Boolean = false) {
        if (_isCheckingForUpdate.value) return
        scope.launch {
            if (!manual) {
                val enabled = settings.autoCheckUpdates.first()
                if (!enabled) return@launch
                val lastCheck = settings.lastUpdateCheckMs.first()
                if (System.currentTimeMillis() - lastCheck < GitHubUpdateChecker.AUTO_CHECK_INTERVAL_MS) {
                    return@launch
                }
            }
            if (!networkMonitor.currentOnline) {
                if (manual) {
                    _updateStatusMessage.value = appContext.getString(R.string.update_check_failed, "Offline")
                }
                return@launch
            }
            _isCheckingForUpdate.value = true
            try {
                val result = checker.checkLatestRelease(BuildConfig.VERSION_NAME)
                settings.setLastUpdateCheckMs(System.currentTimeMillis())
                when (result) {
                    is UpdateCheckResult.UpdateAvailable -> {
                        val skipped = settings.skippedUpdateVersion.first()
                        if (manual || !skipped.equals(result.info.tagName, ignoreCase = true)) {
                            _availableUpdate.value = result.info
                            RuntimeDiagnosticsLog.info("Updater", "Update available: ${result.info.tagName}")
                        }
                    }
                    is UpdateCheckResult.UpToDate -> {
                        if (manual) {
                            _updateStatusMessage.value = appContext.getString(
                                R.string.update_up_to_date,
                                result.currentVersion,
                            )
                        }
                    }
                    is UpdateCheckResult.Error -> {
                        RuntimeDiagnosticsLog.warn("Updater", "Check failed: ${result.message}")
                        if (manual) {
                            _updateStatusMessage.value = appContext.getString(
                                R.string.update_check_failed,
                                result.message,
                            )
                        }
                    }
                }
            } finally {
                _isCheckingForUpdate.value = false
            }
        }
    }

    fun close() {
        checker.close()
    }
}
