package dev.auralis.studio.ui.experience.bitchord

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AppShortcut
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.auralis.studio.core.model.AppExperience
import dev.auralis.studio.core.model.AppearanceMode
import dev.auralis.studio.core.model.AudioDspState
import dev.auralis.studio.core.model.ExperienceUiPreferences
import dev.auralis.studio.core.model.ThemeSettings
import dev.auralis.studio.online.DownloadQuality
import dev.auralis.studio.settings.AppIconManager
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun BitChordSettingsSheet(
    currentExperience: AppExperience,
    themeSettings: ThemeSettings,
    uiPrefs: ExperienceUiPreferences,
    dspState: AudioDspState,
    appDisplayName: String,
    activeAppIconAlias: String,
    downloadQuality: DownloadQuality,
    minimumTrackDurationMs: Long,
    isScanning: Boolean,
    trackCount: Int,
    onDismiss: () -> Unit,
    onOpenExperiencePicker: () -> Unit,
    onUpdateTheme: (ThemeSettings) -> Unit,
    onUpdateUiPrefs: (ExperienceUiPreferences) -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onUpdateAppIcon: (String) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSignalPath: () -> Unit,
    onOpenDualDeck: () -> Unit,
    onToggleAutomix: (Boolean) -> Unit,
    onToggleSpatial: (Boolean) -> Unit,
    onSetDownloadQuality: (DownloadQuality) -> Unit,
    onSetMinDurationMs: (Long) -> Unit,
    onRefreshLibrary: () -> Unit,
    onOpenImportExport: () -> Unit,
    onExportFullBackup: suspend () -> String,
    onOpenDiagnostics: () -> Unit,
    onCheckForUpdates: () -> Unit = {},
    geminiApiKey: String = "",
    onSetGeminiApiKey: (String) -> Unit = {},
    onRestoreMissingCovers: () -> Unit = {},
    onExportPersonalBackup: () -> Unit = {},
    onImportPersonalBackup: () -> Unit = {},
    onOpenGitHubReleases: (() -> Unit)? = null,
    onOpenSnakeGame: () -> Unit,
    onOpenCustomization: () -> Unit = {},
    onOpenFeaturesHub: () -> Unit = {},
) {
    val colors = LocalBitChordColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchKeyword by remember { mutableStateOf("") }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showAppIconDialog by remember { mutableStateOf(false) }

    val query = searchKeyword.trim().lowercase()
    fun matches(vararg terms: String): Boolean {
        if (query.isBlank()) return true
        return terms.any { it.lowercase().contains(query) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BitChordDimens.PageGutter, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.displayLarge,
                    color = colors.onBackground,
                )
                FrostedCircleControl(
                    onClick = onDismiss,
                    contentDescription = "Close Settings",
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.onBackground)
                }
            }

            BitChordSearchField(
                value = searchKeyword,
                placeholder = "Search settings (EQ, Glass, Icon, Experience...)",
                onValueChange = { searchKeyword = it },
                onSearch = {},
                onVoiceClick = null,
                modifier = Modifier.padding(horizontal = BitChordDimens.PageGutter),
            )

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = BitChordDimens.PageGutter,
                    end = BitChordDimens.PageGutter,
                    top = 4.dp,
                    bottom = 36.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // 1. Experience Switcher & Unified Studio
                if (matches("experience", "theme", "switcher", "lyrune", "bitchord", "cubic", "lastwave", "custom", "hub", "features", "8d", "player", "seekbar", "shader")) {
                    item(key = "settings_experience") {
                        SettingsSectionGroup(title = "STUDIO & EXPERIENCE") {
                            SettingsActionRow(
                                icon = Icons.Rounded.Palette,
                                title = "Studio Customization",
                                subtitle = "Player shape, 9 seekbars, 8 shaders, lyrics & dynamic colors",
                                badge = "Customize",
                                onClick = onOpenCustomization,
                            )
                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)
                            SettingsActionRow(
                                icon = Icons.Rounded.DashboardCustomize,
                                title = "Unified Features Hub",
                                subtitle = "Dual-Deck DJ, 8D Spatial, Signal Path, Stats & Diagnostics",
                                badge = "Hub",
                                onClick = onOpenFeaturesHub,
                            )
                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)
                            SettingsActionRow(
                                icon = Icons.Rounded.SwapHoriz,
                                title = "App Experience Switcher",
                                subtitle = "Active: ${currentExperience.title} · ${currentExperience.tagline}",
                                badge = "Switch",
                                onClick = onOpenExperiencePicker,
                            )
                        }
                    }
                }

                // 2. Appearance & BitChord Visuals
                if (matches("appearance", "dark", "light", "amoled", "liquid", "glass", "mesh", "lyrics", "font", "name", "icon")) {
                    item(key = "settings_appearance") {
                        SettingsSectionGroup(title = "APPEARANCE & VISUALS") {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.DarkMode, null, tint = colors.accentRed, modifier = Modifier.size(20.dp))
                                    Text("Color Mode", style = MaterialTheme.typography.titleSmall, color = colors.onBackground)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    AppearanceMode.entries.forEach { mode ->
                                        val selected = themeSettings.appearance == mode
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onUpdateTheme(themeSettings.copy(appearance = mode)) },
                                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = colors.accentRed,
                                                selectedLabelColor = Color.White,
                                            ),
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)

                            SettingsSwitchRow(
                                icon = Icons.Rounded.AutoAwesome,
                                title = "Liquid Glass Navigation",
                                subtitle = "Translucent refractive pill bar & mini-player",
                                checked = uiPrefs.bitchordLiquidGlass,
                                onCheckedChange = { onUpdateUiPrefs(uiPrefs.copy(bitchordLiquidGlass = it)) },
                            )

                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)

                            SettingsSwitchRow(
                                icon = Icons.Rounded.Palette,
                                title = "6×6 Artwork Mesh Backdrop",
                                subtitle = "Dynamic color mesh behind Now Playing",
                                checked = uiPrefs.bitchordArtworkMesh,
                                onCheckedChange = { onUpdateUiPrefs(uiPrefs.copy(bitchordArtworkMesh = it)) },
                            )

                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)

                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Lyrics Text Scale", style = MaterialTheme.typography.titleSmall, color = colors.onBackground)
                                    Text(
                                        text = String.format(Locale.US, "%.2fx", uiPrefs.lyricsFontScale),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.accentRed,
                                    )
                                }
                                Slider(
                                    value = uiPrefs.lyricsFontScale,
                                    onValueChange = { onUpdateUiPrefs(uiPrefs.copy(lyricsFontScale = it).coerced()) },
                                    valueRange = 0.75f..1.6f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = colors.accentRed,
                                        activeTrackColor = colors.accentRed,
                                    ),
                                )
                            }

                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)

                            SettingsActionRow(
                                icon = Icons.Rounded.Edit,
                                title = "Display Brand Name",
                                subtitle = appDisplayName.ifBlank { "BitChord (Default)" },
                                onClick = { showRenameDialog = true },
                            )

                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)

                            SettingsActionRow(
                                icon = Icons.Rounded.AppShortcut,
                                title = "Launcher App Icon",
                                subtitle = AppIconManager.availableIcons.firstOrNull { it.id == activeAppIconAlias }?.defaultName
                                    ?: activeAppIconAlias,
                                onClick = { showAppIconDialog = true },
                            )
                        }
                    }
                }

                // 3. Audio Engine & DSP
                if (matches("audio", "eq", "equalizer", "tone", "pad", "dsp", "signal", "automix", "dual", "spatial")) {
                    item(key = "settings_audio_dsp") {
                        SettingsSectionGroup(title = "AUDIO ENGINE & DSP") {
                            SettingsActionRow(
                                icon = Icons.Rounded.Equalizer,
                                title = "Graphic EQ & 11×11 Tone Pad",
                                subtitle = if (dspState.eqEnabled) "Active · ${dspState.eqPresetName}" else "Bypassed (Pure Output)",
                                onClick = onOpenEqualizer,
                            )
                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)
                            SettingsActionRow(
                                icon = Icons.Rounded.GraphicEq,
                                title = "Signal Path & Fidelity Telemetry",
                                subtitle = "${dspState.outputRouteLabel} · ${dspState.bitDepth}-bit / ${dspState.sampleRateHz / 1000} kHz",
                                onClick = onOpenSignalPath,
                            )
                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)
                            SettingsActionRow(
                                icon = Icons.Rounded.Tune,
                                title = "Dual-Deck Automix Console",
                                subtitle = "Beatgrid crossfade & 3-band deck EQ",
                                onClick = onOpenDualDeck,
                            )
                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)
                            SettingsSwitchRow(
                                icon = Icons.Rounded.AutoAwesome,
                                title = "Smart Automix Transitions",
                                subtitle = "Blend intros and outros automatically",
                                checked = dspState.automixEnabled,
                                onCheckedChange = onToggleAutomix,
                            )
                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)
                            SettingsSwitchRow(
                                icon = Icons.Rounded.GraphicEq,
                                title = "Spatial Audio Widening",
                                subtitle = "32-bit float stereo soundstage expansion",
                                checked = dspState.spatialEnabled,
                                onCheckedChange = onToggleSpatial,
                            )
                        }
                    }
                }

                // 4. Downloads & Library
                if (matches("download", "quality", "library", "scan", "duration", "backup", "export", "import", "csv", "cshare")) {
                    item(key = "settings_library") {
                        SettingsSectionGroup(title = "LIBRARY, DOWNLOADS & BACKUP") {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.Download, null, tint = colors.accentRed, modifier = Modifier.size(20.dp))
                                    Text("Download Quality", style = MaterialTheme.typography.titleSmall, color = colors.onBackground)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    DownloadQuality.entries.forEach { q ->
                                        FilterChip(
                                            selected = downloadQuality == q,
                                            onClick = { onSetDownloadQuality(q) },
                                            label = {
                                                Text(
                                                    when (q) {
                                                        DownloadQuality.BEST_AVAILABLE -> "Best Available"
                                                        DownloadQuality.HIGH -> "High"
                                                        DownloadQuality.DATA_SAVER -> "Data Saver"
                                                    },
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = colors.accentRed,
                                                selectedLabelColor = Color.White,
                                            ),
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)

                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                Text("Ignore Tracks Shorter Than", style = MaterialTheme.typography.titleSmall, color = colors.onBackground)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0L to "All", 15_000L to "15s", 30_000L to "30s", 60_000L to "60s").forEach { (ms, label) ->
                                        FilterChip(
                                            selected = minimumTrackDurationMs == ms,
                                            onClick = { onSetMinDurationMs(ms) },
                                            label = { Text(label) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = colors.accentRed,
                                                selectedLabelColor = Color.White,
                                            ),
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)

                            SettingsActionRow(
                                icon = Icons.Rounded.Refresh,
                                title = if (isScanning) "Scanning Local Media..." else "Rescan Device Library",
                                subtitle = "$trackCount indexed tracks",
                                onClick = onRefreshLibrary,
                            )

                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)

                            SettingsActionRow(
                                icon = Icons.Rounded.Refresh,
                                title = "Restore Missing Covers",
                                subtitle = "Re-download & embed covers into .m4a/.mp3",
                                onClick = onRestoreMissingCovers,
                            )

                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)

                            SettingsActionRow(
                                icon = Icons.Rounded.Backup,
                                title = "Save Personal Backup",
                                subtitle = "Documents/Lyrune (favorites, playlists, translations)",
                                onClick = onExportPersonalBackup,
                            )

                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)

                            SettingsActionRow(
                                icon = Icons.Rounded.ImportExport,
                                title = "Restore Personal Backup",
                                subtitle = "Load saved backup from Documents/Lyrune",
                                onClick = onImportPersonalBackup,
                            )

                            var geminiDraft by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                OutlinedTextField(
                                    value = geminiDraft,
                                    onValueChange = { geminiDraft = it },
                                    label = { Text("Gemini API Key (Optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                TextButton(onClick = { onSetGeminiApiKey(geminiDraft.trim()) }) {
                                    Text("Save Gemini Key", color = colors.accentRed)
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)

                            SettingsActionRow(
                                icon = Icons.Rounded.ImportExport,
                                title = "Playlist CSV / M3U / CShare",
                                subtitle = "Import or export portable playlists",
                                onClick = onOpenImportExport,
                            )

                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)

                            SettingsActionRow(
                                icon = Icons.Rounded.Backup,
                                title = "Export Full JSON Backup",
                                subtitle = "Copy & share playlists + settings snapshot",
                                onClick = {
                                    scope.launch {
                                        val json = onExportFullBackup()
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("BitChord Backup", json))
                                        Toast.makeText(context, "Full backup copied to clipboard", Toast.LENGTH_SHORT).show()
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_TEXT, json)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Export BitChord Backup"))
                                    }
                                },
                            )
                        }
                    }
                }

                // 5. Diagnostics & Extras
                if (matches("diagnostic", "logs", "debug", "rescue", "snake", "game", "about", "version")) {
                    item(key = "settings_diagnostics") {
                        SettingsSectionGroup(title = "DIAGNOSTICS & EXTRAS") {
                            SettingsActionRow(
                                icon = Icons.Rounded.BugReport,
                                title = "Rescue Diagnostics & Logs",
                                subtitle = "Inspect device heap, audio session & JSON backup",
                                onClick = onOpenDiagnostics,
                            )
                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)
                            SettingsActionRow(
                                icon = Icons.Rounded.Gamepad,
                                title = "BitChord Arcade (Snake)",
                                subtitle = "Play while listening in the background",
                                onClick = onOpenSnakeGame,
                            )
                            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)
                            SettingsActionRow(
                                icon = Icons.Rounded.Info,
                                title = "Check for GitHub Updates",
                                subtitle = "Lyrune v${dev.auralis.studio.BuildConfig.VERSION_NAME} · Releases on GitHub",
                                onClick = onCheckForUpdates,
                            )
                        }
                    }
                }
            }
        }
    }

    // Rename App Display Name Dialog
    if (showRenameDialog) {
        var draft by remember(appDisplayName) { mutableStateOf(appDisplayName) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = colors.surfaceVariant,
            title = { Text("Display Brand Name", color = colors.onBackground) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Custom Home Header (blank = BitChord)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateDisplayName(draft.trim())
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentRed, contentColor = Color.White),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    // App Icon Selector Dialog
    if (showAppIconDialog) {
        AlertDialog(
            onDismissRequest = { showAppIconDialog = false },
            containerColor = colors.surfaceVariant,
            title = { Text("Select App Launcher Icon", color = colors.onBackground) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppIconManager.availableIcons.take(8).forEach { option ->
                        val selected = option.id == activeAppIconAlias
                        Surface(
                            onClick = {
                                onUpdateAppIcon(option.id)
                                showAppIconDialog = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) colors.accentRed.copy(alpha = 0.18f) else colors.surface,
                            border = if (selected) androidx.compose.foundation.BorderStroke(1.dp, colors.accentRed) else colors.rimBorder,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Image(
                                    painter = painterResource(option.iconRes),
                                    contentDescription = option.defaultName,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = option.defaultName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onBackground,
                                    modifier = Modifier.weight(1f),
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(colors.accentRed),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppIconDialog = false }) {
                    Text("Done", color = colors.accentRed)
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionGroup(
    title: String,
    content: @Composable () -> Unit,
) {
    val colors = LocalBitChordColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        Surface(
            shape = BitChordShapes.SettingsGroup,
            color = colors.surface,
            border = colors.rimBorder,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                content()
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String? = null,
    onClick: () -> Unit,
) {
    val colors = LocalBitChordColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accentRed,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!badge.isNullOrBlank()) {
            Surface(
                shape = BitChordShapes.Pill,
                color = colors.accentRed.copy(alpha = 0.16f),
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accentRed,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.width(4.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalBitChordColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accentRed,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onBackground,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.accentRed,
            ),
        )
    }
}
