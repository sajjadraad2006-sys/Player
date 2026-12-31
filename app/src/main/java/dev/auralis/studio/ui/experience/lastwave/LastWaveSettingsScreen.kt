package dev.auralis.studio.ui.experience.lastwave

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.auralis.studio.core.model.AppExperience
import dev.auralis.studio.core.model.AppearanceMode
import dev.auralis.studio.core.model.AudioDspState
import dev.auralis.studio.core.model.ExperienceUiPreferences
import dev.auralis.studio.core.model.HomeLayoutSettings
import dev.auralis.studio.core.model.LastWaveLyricsStyle
import dev.auralis.studio.core.model.LastWaveNavMode
import dev.auralis.studio.core.model.LastWaveSeekbarStyle
import dev.auralis.studio.core.model.PlayerSurfaceMode
import dev.auralis.studio.core.model.ThemeSettings
import dev.auralis.studio.core.model.ThemeStyle
import dev.auralis.studio.online.DownloadQuality
import dev.auralis.studio.ui.experience.shared.BackdropShaderStyle
import dev.auralis.studio.ui.experience.shared.ExperiencePickerSheet
import dev.auralis.studio.ui.experience.shared.RescueDiagnosticsDialog
import dev.auralis.studio.ui.experience.shared.SeekbarStyle
import dev.auralis.studio.ui.experience.shared.SnakeMiniGameDialog
import dev.auralis.studio.ui.experience.shared.UnifiedCustomizationSheet
import dev.auralis.studio.ui.experience.shared.UnifiedCustomizationState
import dev.auralis.studio.ui.experience.shared.UnifiedFeaturesHubDialog
import dev.auralis.studio.ui.experience.shared.UnifiedLyricsStyle
import dev.auralis.studio.ui.experience.shared.UnifiedPlayerShape
import kotlinx.coroutines.launch
import java.util.Locale

private enum class SettingsCategory(val title: String, val keywords: String) {
    EXPERIENCE("1. Experience & Brand", "experience switcher app name lastwave bitchord cubic lyrune"),
    APPEARANCE("2. Appearance & Accents", "theme obsidian signature dark light amoled crimson violet ocean sage amber dynamic monochrome accent"),
    NAVIGATION("3. Navigation & Orb", "nav bar mode liquid pill collapsed dock compact m3 floating orb greeting chips"),
    PLAYER("4. Player & Lyrics", "seekbar wavy waveform shader backdrop lyrics flow halo font scale translation"),
    AUDIO("5. Audio & DSP Engine", "equalizer eq bass reverb automix spatial 8d loudness crossfade skip silence reset"),
    LIBRARY("6. Library & Folders", "folders saf rescan duration filter music"),
    DOWNLOADS("7. Downloads & Portability", "download quality folder location repair metadata m3u csv json cshare"),
    DIAGNOSTICS("8. Backup, Diagnostics & Extras", "backup restore json export diagnostics logs snake game about"),
}

@Composable
fun LastWaveSettingsScreen(
    selectedExperience: AppExperience,
    appDisplayName: String,
    themeSettings: ThemeSettings,
    uiPrefs: ExperienceUiPreferences,
    homeLayout: HomeLayoutSettings,
    accentPreset: LastWaveAccentPreset,
    shaderStyle: BackdropShaderStyle,
    dspState: AudioDspState,
    musicFolders: Set<String>,
    minimumTrackDurationMs: Long,
    downloadQuality: DownloadQuality,
    downloadFolderLocation: String,
    youtubeLyricsTranslation: Boolean,
    onBack: () -> Unit,
    onSetDisplayName: (String) -> Unit,
    onSwitchExperience: (AppExperience) -> Unit,
    onUpdateTheme: (ThemeSettings) -> Unit,
    onSelectAccentPreset: (LastWaveAccentPreset) -> Unit,
    onUpdateUiPrefs: ((ExperienceUiPreferences) -> ExperienceUiPreferences) -> Unit,
    onUpdateHomeLayout: (HomeLayoutSettings) -> Unit,
    onChangeShaderStyle: (BackdropShaderStyle) -> Unit,
    onUpdateDspState: (AudioDspState) -> Unit,
    onResetAllDsp: () -> Unit,
    onAddMusicFolder: (String) -> Unit,
    onRemoveMusicFolder: (String) -> Unit,
    onSetMinimumDuration: (Long) -> Unit,
    onRefreshLibrary: () -> Unit,
    onSetDownloadQuality: (DownloadQuality) -> Unit,
    onResetDownloadLocation: () -> Unit,
    onRepairMetadata: () -> Unit,
    onSetYoutubeLyricsTranslation: (Boolean) -> Unit,
    geminiApiKey: String = "",
    onSetGeminiApiKey: (String) -> Unit = {},
    onRestoreMissingCovers: () -> Unit = {},
    onExportPersonalBackup: () -> Unit = {},
    onImportPersonalBackup: () -> Unit = {},
    runtimeLogs: List<String> = emptyList(),
    onClearRuntimeLogs: () -> Unit = {},
    onExportFullBackup: suspend () -> String,
    onRestoreBackupJson: suspend (String) -> Result<*>,
    onOpenPortability: () -> Unit,
    onOpenDualDeck: (() -> Unit)? = null,
    onOpenEqualizerAnd8D: (() -> Unit)? = null,
    onOpenSignalPath: (() -> Unit)? = null,
    onOpenStatsAndRewind: (() -> Unit)? = null,
    onCheckForUpdates: () -> Unit = {},
    deckBPlaying: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var showExperiencePicker by remember { mutableStateOf(false) }
    var showCustomizationSheet by remember { mutableStateOf(false) }
    var showFeaturesHub by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }
    var showSnake by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var backupPreviewJson by remember { mutableStateOf("") }
    var nameDraft by remember(appDisplayName) { mutableStateOf(appDisplayName) }
    var diagnosticLogs by remember {
        mutableStateOf(
            listOf(
                "[INFO] LastWave-Native Experience initialized",
                "[DSP] Audio route: ${dspState.outputRouteLabel} @ ${dspState.sampleRateHz}Hz/${dspState.bitDepth}-bit",
                "[THEME] Signature=${uiPrefs.lastwaveSignatureTheme}, Preset=${accentPreset.label}, Mode=${themeSettings.appearance}",
                "[NAV] Mode=${uiPrefs.lastwaveNavMode}, FloatingOrb=${uiPrefs.lastwaveFloatingOrb}",
            ),
        )
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            onAddMusicFolder(it.toString())
        }
    }

    fun matchesSearch(cat: SettingsCategory): Boolean {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) return true
        return cat.title.lowercase().contains(q) || cat.keywords.contains(q)
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onBack) { Text("Back", fontWeight = FontWeight.Bold) }
                Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
            }
            Surface(
                onClick = { showExperiencePicker = true },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Style, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                    Text(selectedExperience.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }

        // Live Fuzzy Settings Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search settings (e.g. seekbar, obsidian, backup, eq)...") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) { Icon(Icons.Rounded.Close, contentDescription = "Clear") }
                }
            },
            singleLine = true,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 180.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Experience & Brand
            if (matchesSearch(SettingsCategory.EXPERIENCE)) {
                item {
                    ExpressiveGroup(
                        title = SettingsCategory.EXPERIENCE.title,
                        icon = Icons.Rounded.Style,
                    ) {
                        SettingsActionRow(
                            title = "Unified Customization Studio",
                            subtitle = "Player shapes (Vinyl/Cassette/Ring/Arc), 9 seekbars, shaders, lyrics & dynamic colors",
                            onClick = { showCustomizationSheet = true },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        SettingsActionRow(
                            title = "Unified Features Hub",
                            subtitle = "Dual-Deck DJ Mix, 8D Spatial Studio, Signal Path, Rewind & Diagnostics",
                            onClick = { showFeaturesHub = true },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        SettingsActionRow(
                            title = "Switch App Experience",
                            subtitle = "Current: ${selectedExperience.title} · Switch to Lyrune, BitChord, or Cubic",
                            onClick = { showExperiencePicker = true },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Header Display Name", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = nameDraft,
                                    onValueChange = { nameDraft = it },
                                    placeholder = { Text("LastWave") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(onClick = {
                                    onSetDisplayName(nameDraft.trim())
                                    Toast.makeText(context, "Brand name updated", Toast.LENGTH_SHORT).show()
                                }) { Text("Save") }
                            }
                        }
                    }
                }
            }

            // 2. Appearance & Accents
            if (matchesSearch(SettingsCategory.APPEARANCE)) {
                item {
                    ExpressiveGroup(
                        title = SettingsCategory.APPEARANCE.title,
                        icon = Icons.Rounded.Palette,
                    ) {
                        SettingsToggleRow(
                            title = "Dynamic Album Art Colors",
                            subtitle = "Extract vibrant accent palette from current track artwork",
                            checked = themeSettings.style == ThemeStyle.DYNAMIC_ART,
                            onCheckedChange = { enabled ->
                                onUpdateTheme(
                                    themeSettings.copy(
                                        style = if (enabled) ThemeStyle.DYNAMIC_ART else ThemeStyle.GLASS,
                                    ),
                                )
                                if (enabled) {
                                    onSelectAccentPreset(LastWaveAccentPreset.DYNAMIC)
                                }
                            },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        SettingsToggleRow(
                            title = "LastWave Signature Palette",
                            subtitle = "Deep teal #01181B + Volt Lime #C9FB00 (off = Obsidian #0C0C0E)",
                            checked = uiPrefs.lastwaveSignatureTheme,
                            onCheckedChange = { sig ->
                                onUpdateUiPrefs { it.copy(lastwaveSignatureTheme = sig) }
                                if (sig && accentPreset != LastWaveAccentPreset.SIGNATURE) {
                                    onSelectAccentPreset(LastWaveAccentPreset.SIGNATURE)
                                }
                            },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        Text("Brightness / Surface Mode", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppearanceMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = themeSettings.appearance == mode,
                                    onClick = { onUpdateTheme(themeSettings.copy(appearance = mode)) },
                                    label = { Text(mode.name) },
                                )
                            }
                        }
                        Text("Accent Preset (600ms crossfade)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LastWaveAccentPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = accentPreset == preset,
                                    onClick = {
                                        onSelectAccentPreset(preset)
                                        if (preset != LastWaveAccentPreset.DYNAMIC && preset != LastWaveAccentPreset.MONOCHROME) {
                                            onUpdateTheme(
                                                themeSettings.copy(
                                                    accentArgb = preset.darkPrimary.toArgb().toLong() and 0xFFFFFFFFL,
                                                ),
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(preset.darkPrimary),
                                        )
                                    },
                                    label = { Text(preset.label) },
                                )
                            }
                        }
                        SettingsToggleRow(
                            title = "Tactile Haptic Feedback",
                            subtitle = "Silent haptic wrapper disables vibrations when off",
                            checked = themeSettings.hapticFeedback,
                            onCheckedChange = { onUpdateTheme(themeSettings.copy(hapticFeedback = it)) },
                        )
                    }
                }
            }

            // 3. Navigation & Orb
            if (matchesSearch(SettingsCategory.NAVIGATION)) {
                item {
                    ExpressiveGroup(
                        title = SettingsCategory.NAVIGATION.title,
                        icon = Icons.Rounded.Navigation,
                    ) {
                        Text("Bottom Navigation Style", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val labels = mapOf(
                                LastWaveNavMode.LIQUID_PILL to "Liquid Pill",
                                LastWaveNavMode.CLASSIC_BAR to "Compact M3",
                                LastWaveNavMode.FLOATING_DOCK to "Collapsed Dock",
                            )
                            LastWaveNavMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = uiPrefs.lastwaveNavMode == mode,
                                    onClick = { onUpdateUiPrefs { it.copy(lastwaveNavMode = mode) } },
                                    label = { Text(labels[mode] ?: mode.name) },
                                )
                            }
                        }
                        SettingsToggleRow(
                            title = "64dp Floating Now-Playing Orb",
                            subtitle = "Draggable circular artwork orb with live progress ring",
                            checked = uiPrefs.lastwaveFloatingOrb,
                            onCheckedChange = { onUpdateUiPrefs { p -> p.copy(lastwaveFloatingOrb = it) } },
                        )
                        SettingsToggleRow(
                            title = "Show Filter Chips on Feed",
                            subtitle = "Discover, Moods, Genres, New Releases, Smart Mixes",
                            checked = homeLayout.showFilterChips,
                            onCheckedChange = { onUpdateHomeLayout(homeLayout.copy(showFilterChips = it)) },
                        )
                        SettingsToggleRow(
                            title = "Show Quick Tiles & Picks",
                            subtitle = "2-column quick tiles and 3-row snap picks",
                            checked = homeLayout.showQuickCategories,
                            onCheckedChange = { onUpdateHomeLayout(homeLayout.copy(showQuickCategories = it)) },
                        )
                    }
                }
            }

            // 4. Player & Lyrics
            if (matchesSearch(SettingsCategory.PLAYER)) {
                item {
                    ExpressiveGroup(
                        title = SettingsCategory.PLAYER.title,
                        icon = Icons.Rounded.GraphicEq,
                    ) {
                        Text("Seekbar Style", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LastWaveSeekbarStyle.entries.forEach { st ->
                                FilterChip(
                                    selected = uiPrefs.lastwaveSeekbarStyle == st,
                                    onClick = {
                                        val mappedName = when (st) {
                                            LastWaveSeekbarStyle.DEFAULT -> SeekbarStyle.ThinCapsule.name
                                            LastWaveSeekbarStyle.WAVY -> SeekbarStyle.WavyRolling.name
                                            LastWaveSeekbarStyle.WAVEFORM -> SeekbarStyle.LiquidWaveform.name
                                        }
                                        onUpdateUiPrefs { it.withUnifiedSeekbar(mappedName).copy(lastwaveSeekbarStyle = st) }
                                    },
                                    label = { Text(st.name) },
                                )
                            }
                        }
                        Text("Player Shader Backdrop", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BackdropShaderStyle.entries.forEach { st ->
                                FilterChip(
                                    selected = shaderStyle == st,
                                    onClick = {
                                        onChangeShaderStyle(st)
                                        onUpdateUiPrefs { it.withUnifiedBackdrop(st.name) }
                                    },
                                    label = { Text(st.label) },
                                )
                            }
                        }
                        Text("Lyrics Style", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LastWaveLyricsStyle.entries.forEach { st ->
                                FilterChip(
                                    selected = uiPrefs.lastwaveLyricsStyle == st,
                                    onClick = { onUpdateUiPrefs { it.withUnifiedLyrics(st) } },
                                    label = { Text(st.name) },
                                )
                            }
                        }
                        Text("Lyrics Font Scale: ${String.format(Locale.US, "%.2fx", uiPrefs.lyricsFontScale)}", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = uiPrefs.lyricsFontScale,
                            onValueChange = { v -> onUpdateUiPrefs { it.copy(lyricsFontScale = v) } },
                            valueRange = 0.75f..1.6f,
                        )
                        SettingsToggleRow(
                            title = "YouTube Lyrics Translation",
                            subtitle = "Request translated sub-lines when available",
                            checked = youtubeLyricsTranslation,
                            onCheckedChange = onSetYoutubeLyricsTranslation,
                        )
                        var geminiDraft by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
                        OutlinedTextField(
                            value = geminiDraft,
                            onValueChange = { geminiDraft = it },
                            label = { Text("Gemini API Key (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton(onClick = { onSetGeminiApiKey(geminiDraft.trim()) }) {
                                Text("Save Key")
                            }
                            TextButton(onClick = onRestoreMissingCovers) {
                                Text("Restore Covers")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton(onClick = onExportPersonalBackup) {
                                Text("Save Backup")
                            }
                            TextButton(onClick = onImportPersonalBackup) {
                                Text("Restore Backup")
                            }
                        }
                    }
                }
            }

            // 5. Audio & DSP Engine
            if (matchesSearch(SettingsCategory.AUDIO)) {
                item {
                    ExpressiveGroup(
                        title = SettingsCategory.AUDIO.title,
                        icon = Icons.Rounded.Equalizer,
                    ) {
                        SettingsToggleRow(
                            title = "10-Band Equalizer & Tone Pad",
                            subtitle = "Preset: ${dspState.eqPresetName}",
                            checked = dspState.eqEnabled,
                            onCheckedChange = { onUpdateDspState(dspState.copy(eqEnabled = it)) },
                        )
                        SettingsToggleRow(
                            title = "AutoMix Harmonic Transitions",
                            subtitle = "Smooth beat-aware transitions between queued tracks",
                            checked = dspState.automixEnabled,
                            onCheckedChange = { onUpdateDspState(dspState.copy(automixEnabled = it)) },
                        )
                        SettingsToggleRow(
                            title = "Loudness Normalization",
                            subtitle = "Consistent perceived volume across albums",
                            checked = dspState.loudnessNormalized,
                            onCheckedChange = { onUpdateDspState(dspState.copy(loudnessNormalized = it)) },
                        )
                        SettingsToggleRow(
                            title = "Skip Silence",
                            subtitle = "Trim silent intros & outros automatically",
                            checked = dspState.skipSilenceEnabled,
                            onCheckedChange = { onUpdateDspState(dspState.copy(skipSilenceEnabled = it)) },
                        )
                        OutlinedButton(
                            onClick = {
                                onResetAllDsp()
                                Toast.makeText(context, "DSP reset to pure flat output", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Reset All DSP & Effects")
                        }
                    }
                }
            }

            // 6. Library & Folders
            if (matchesSearch(SettingsCategory.LIBRARY)) {
                item {
                    ExpressiveGroup(
                        title = SettingsCategory.LIBRARY.title,
                        icon = Icons.Rounded.LibraryMusic,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { folderPicker.launch(null) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.CreateNewFolder, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Folder")
                            }
                            OutlinedButton(onClick = onRefreshLibrary, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Rescan")
                            }
                        }
                        musicFolders.forEach { uriStr ->
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(Uri.parse(uriStr).lastPathSegment ?: uriStr, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                IconButton(onClick = { onRemoveMusicFolder(uriStr) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        Text("Minimum Track Duration: ${minimumTrackDurationMs / 1000L}s", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5_000L, 15_000L, 30_000L, 60_000L).forEach { ms ->
                                FilterChip(
                                    selected = minimumTrackDurationMs == ms,
                                    onClick = { onSetMinimumDuration(ms) },
                                    label = { Text("${ms / 1000L}s") },
                                )
                            }
                        }
                    }
                }
            }

            // 7. Downloads & Portability
            if (matchesSearch(SettingsCategory.DOWNLOADS)) {
                item {
                    ExpressiveGroup(
                        title = SettingsCategory.DOWNLOADS.title,
                        icon = Icons.Rounded.Tune,
                    ) {
                        Text("Location: $downloadFolderLocation", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DownloadQuality.entries.forEach { q ->
                                FilterChip(
                                    selected = downloadQuality == q,
                                    onClick = { onSetDownloadQuality(q) },
                                    label = { Text(q.name.replace('_', ' ')) },
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onResetDownloadLocation, modifier = Modifier.weight(1f)) { Text("Reset Folder") }
                            OutlinedButton(onClick = onRepairMetadata, modifier = Modifier.weight(1f)) { Text("Repair Tags") }
                        }
                        Button(onClick = onOpenPortability, modifier = Modifier.fillMaxWidth()) {
                            Text("Open M3U / CSV / JSON / CShare Hub")
                        }
                    }
                }
            }

            // 8. Backup, Diagnostics & Extras
            if (matchesSearch(SettingsCategory.DIAGNOSTICS)) {
                item {
                    ExpressiveGroup(
                        title = SettingsCategory.DIAGNOSTICS.title,
                        icon = Icons.Rounded.Backup,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val json = onExportFullBackup()
                                        backupPreviewJson = json
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("LastWave Backup JSON", json))
                                        Toast.makeText(context, "Full JSON Backup copied (${json.length} chars)", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Backup, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export JSON")
                            }
                            OutlinedButton(
                                onClick = { showRestoreDialog = true },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Restore JSON")
                            }
                        }
                        SettingsActionRow(
                            title = "Rescue Diagnostics & Logs",
                            subtitle = "Inspect runtime audio route, preferences & backup payload",
                            onClick = {
                                scope.launch {
                                    if (backupPreviewJson.isBlank()) backupPreviewJson = onExportFullBackup()
                                    showDiagnostics = true
                                }
                            },
                        )
                        SettingsActionRow(
                            title = "Check for GitHub Updates",
                            subtitle = "Current version: v${dev.auralis.studio.BuildConfig.VERSION_NAME}",
                            onClick = onCheckForUpdates,
                        )
                        SettingsActionRow(
                            title = "LastWave Snake Mini-Game",
                            subtitle = "Play the classic neon arcade easter egg",
                            onClick = { showSnake = true },
                        )
                    }
                }
            }
        }
    }

    // App Experience Switcher (ExperiencePickerSheet)
    if (showExperiencePicker) {
        ExperiencePickerSheet(
            currentExperienceId = selectedExperience.name,
            onApplyAndRestart = { selectedId ->
                showExperiencePicker = false
                onSwitchExperience(AppExperience.fromId(selectedId))
            },
            onDismiss = { showExperiencePicker = false },
        )
    }

    if (showCustomizationSheet) {
        val customState = UnifiedCustomizationState(
            activeExperienceId = selectedExperience.name,
            playerShape = UnifiedPlayerShape.entries.firstOrNull { it.id == uiPrefs.playerSurfaceMode.name }
                ?: UnifiedPlayerShape.STANDARD,
            seekbarStyle = SeekbarStyle.entries.firstOrNull { it.name.equals(uiPrefs.seekbarStyle, ignoreCase = true) }
                ?: SeekbarStyle.WavyRolling,
            lyricsStyle = UnifiedLyricsStyle.entries.firstOrNull { it.id == uiPrefs.lyricsStyle.name }
                ?: UnifiedLyricsStyle.FLOW,
            lyricsFontScale = uiPrefs.lyricsFontScale,
            backdropShader = BackdropShaderStyle.entries.firstOrNull { it.name.equals(uiPrefs.backdropStyle, ignoreCase = true) }
                ?: shaderStyle,
            appearanceMode = themeSettings.appearance,
            dynamicAlbumArtColors = themeSettings.style == ThemeStyle.DYNAMIC_ART,
            accentColorArgb = themeSettings.accentArgb,
            cornerStyle = themeSettings.cornerStyle,
        )
        UnifiedCustomizationSheet(
            state = customState,
            onStateChange = { updated ->
                val nextSurface = PlayerSurfaceMode.entries.firstOrNull { it.name == updated.playerShape.id }
                    ?: PlayerSurfaceMode.STANDARD
                val nextLyrics = LastWaveLyricsStyle.entries.firstOrNull { it.name == updated.lyricsStyle.id }
                    ?: LastWaveLyricsStyle.FLOW
                onUpdateUiPrefs { prefs ->
                    prefs.withUnifiedSurface(nextSurface)
                        .withUnifiedSeekbar(updated.seekbarStyle.name)
                        .withUnifiedLyrics(nextLyrics)
                        .withUnifiedBackdrop(updated.backdropShader.name)
                        .copy(lyricsFontScale = updated.lyricsFontScale)
                }
                if (updated.backdropShader != shaderStyle) {
                    onChangeShaderStyle(updated.backdropShader)
                }
                val nextPreset = if (updated.dynamicAlbumArtColors) {
                    LastWaveAccentPreset.DYNAMIC
                } else {
                    LastWaveAccentPreset.fromAccentArgb(updated.accentColorArgb, isSignature = false)
                }
                onSelectAccentPreset(nextPreset)
                onUpdateTheme(
                    themeSettings.copy(
                        appearance = updated.appearanceMode,
                        style = if (updated.dynamicAlbumArtColors) ThemeStyle.DYNAMIC_ART else ThemeStyle.GLASS,
                        accentArgb = updated.accentColorArgb,
                        cornerStyle = updated.cornerStyle,
                    ),
                )
            },
            onApplyExperienceRestart = { selectedId ->
                showCustomizationSheet = false
                onSwitchExperience(AppExperience.fromId(selectedId))
            },
            onOpenExperiencePicker = {
                showCustomizationSheet = false
                showExperiencePicker = true
            },
            onDismiss = { showCustomizationSheet = false },
        )
    }

    if (showFeaturesHub) {
        UnifiedFeaturesHubDialog(
            onOpenDualDeck = onOpenDualDeck?.let { cb -> { showFeaturesHub = false; cb() } },
            onOpenEqualizerAnd8D = onOpenEqualizerAnd8D?.let { cb -> { showFeaturesHub = false; cb() } },
            onOpenSignalPath = onOpenSignalPath?.let { cb -> { showFeaturesHub = false; cb() } },
            onOpenStatsAndRewind = onOpenStatsAndRewind?.let { cb -> { showFeaturesHub = false; cb() } },
            onOpenPlaylistPortability = { showFeaturesHub = false; onOpenPortability() },
            onOpenSnakeMiniGame = { showFeaturesHub = false; showSnake = true },
            onOpenRescueDiagnostics = { showFeaturesHub = false; showDiagnostics = true },
            onOpenCustomization = { showFeaturesHub = false; showCustomizationSheet = true },
            activeExperienceTitle = selectedExperience.title,
            eightDActive = dspState.eightDEnabled,
            deckBPlaying = deckBPlaying,
            onDismiss = { showFeaturesHub = false },
        )
    }

    if (showDiagnostics) {
        RescueDiagnosticsDialog(
            logs = runtimeLogs + diagnosticLogs,
            backupJson = backupPreviewJson,
            onDismiss = { showDiagnostics = false },
            onClearLogs = {
                diagnosticLogs = emptyList()
                onClearRuntimeLogs()
            },
        )
    }

    if (showSnake) {
        SnakeMiniGameDialog(onDismiss = { showSnake = false })
    }

    if (showRestoreDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("Restore Backup JSON", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = { jsonInput = it },
                    placeholder = { Text("Paste exported JSON backup...") },
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val res = onRestoreBackupJson(jsonInput)
                            Toast.makeText(
                                context,
                                if (res.isSuccess) "Backup restored!" else "Restore failed: ${res.exceptionOrNull()?.message}",
                                Toast.LENGTH_SHORT,
                            ).show()
                            if (res.isSuccess) showRestoreDialog = false
                        }
                    },
                    enabled = jsonInput.isNotBlank(),
                ) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { showRestoreDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun ExpressiveGroup(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = LocalLastWaveTokens.current
    Surface(
        shape = LastWaveShapes.ListContainer,
        color = tokens.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, tokens.borderSubtle, LastWaveShapes.ListContainer),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
            }
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = LastWaveShapes.TrackRow,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
