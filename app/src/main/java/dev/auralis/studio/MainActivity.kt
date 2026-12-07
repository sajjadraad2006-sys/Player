package dev.auralis.studio

import android.app.ActivityManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import dev.auralis.studio.core.model.AppExperience
import dev.auralis.studio.settings.AppIconManager
import dev.auralis.studio.ui.AuralisApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AuralisApp() }
    }

    fun updateTaskBranding(
        displayName: String,
        activeAliasId: String,
        useCustomIcon: Boolean,
        customIconPath: String?,
        selectedExperience: AppExperience = AppExperience.LYRUNE,
    ) {
        val trimmed = displayName.trim()
        val defaultAppName = getString(R.string.app_name)
        val effectiveLabel = if (
            trimmed.isBlank() ||
            trimmed.equals(defaultAppName, ignoreCase = true) ||
            trimmed.equals("Lyrune", ignoreCase = true)
        ) {
            selectedExperience.title
        } else {
            trimmed
        }
        title = effectiveLabel

        lifecycleScope.launch {
            val customBitmap = if (useCustomIcon && !customIconPath.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    AppIconManager.loadCustomIconBitmap(customIconPath, 256)
                }
            } else {
                null
            }

            if (customBitmap != null) {
                @Suppress("DEPRECATION")
                setTaskDescription(ActivityManager.TaskDescription(effectiveLabel, customBitmap))
                return@launch
            }

            val iconOption = AppIconManager.findById(activeAliasId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                setTaskDescription(
                    ActivityManager.TaskDescription.Builder()
                        .setLabel(effectiveLabel)
                        .setIcon(iconOption.iconRes)
                        .build(),
                )
            } else {
                val bitmap = withContext(Dispatchers.IO) {
                    AppIconManager.renderDrawableToBitmap(this@MainActivity, iconOption.iconRes, 192)
                }
                @Suppress("DEPRECATION")
                setTaskDescription(
                    if (bitmap != null) ActivityManager.TaskDescription(effectiveLabel, bitmap)
                    else ActivityManager.TaskDescription(effectiveLabel),
                )
            }
        }
    }
}
