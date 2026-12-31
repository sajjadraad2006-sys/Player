package dev.auralis.studio.ui.experience.cubic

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.auralis.studio.core.model.AppExperience
import dev.auralis.studio.core.model.CubicAnimatedShader
import dev.auralis.studio.core.model.CubicPlayerSurface
import dev.auralis.studio.core.model.CubicSeekbarType
import dev.auralis.studio.core.model.ExperienceUiPreferences
import dev.auralis.studio.online.DownloadQuality
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class CubicSettingsCategory(val label: String) {
    GENERAL("General"),
    APPEARANCE("Appearance"),
    UI_NAV("UI & Nav"),
    PLAYER_PRESETS("Player Presets"),
    RECOMMENDATIONS("Recommendations"),
    DATA_BACKUP("Data & Backup"),
    NETWORK("Network"),
    OTHER("Other"),
    ABOUT_RESCUE("About & Rescue"),
}

@Composable
fun CubicSettingsScreen(
    selectedExperience: AppExperience,
    themeMode: CubicThemeMode,
    dockPlacement: CubicDockPlacement,
    uiPrefs: ExperienceUiPreferences,
    appDisplayName: String,
    activeAppIconAlias: String,
    autoplayEnabled: Boolean,
    minimumTrackDurationMs: Long,
    downloadQuality: DownloadQuality,
    downloadFolderLocation: String,
    youtubeApiKey: String,
    geminiApiKey: String = "",
    youtubeLyricsTranslation: Boolean,
    musicFolders: Set<String>,
    brokenDownloadsCount: Int,
    isScanningBrokenDownloads: Boolean,
    metadataRepairMessage: String?,
    onThemeModeChange: (CubicThemeMode) -> Unit,
    onDockPlacementChange: (CubicDockPlacement) -> Unit,
    onUpdateUiPrefs: ((ExperienceUiPreferences) -> ExperienceUiPreferences) -> Unit,
    onSetDisplayName: (String) -> Unit,
    onSetAppIconAlias: (String) -> Unit,
    onSetAutoplayEnabled: (Boolean) -> Unit,
    onSetMinDurationMs: (Long) -> Unit,
    onSetDownloadQuality: (DownloadQuality) -> Unit,
    onResetDownloadLocation: () -> Unit,
    onSetYoutubeApiKey: (String) -> Unit,
    onSetGeminiApiKey: (String) -> Unit = {},
    onSetYoutubeLyricsTranslation: (Boolean) -> Unit,
    onAddMusicFolder: (String) -> Unit,
    onRemoveMusicFolder: (String) -> Unit,
    onRefreshLibrary: () -> Unit,
    onRefreshStats: () -> Unit,
    onClearRecentSearches: () -> Unit,
    onScanBrokenDownloads: () -> Unit,
    onRepairPlaceholderMetadata: () -> Unit,
    onExportFullBackupJson: suspend () -> String,
    onOpenExperiencePicker: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenRescueDiagnostics: () -> Unit,
    onCheckForUpdates: () -> Unit = {},
    onOpenSnakeGame: () -> Unit,
    onOpenRewind: () -> Unit,
    onOpenCustomization: (() -> Unit)? = null,
    onOpenFeaturesHub: (() -> Unit)? = null,
    onOpenDualDeck: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCubicPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeCategory by remember { mutableStateOf(CubicSettingsCategory.GENERAL) }

    var nameDraft by remember(appDisplayName) { mutableStateOf(appDisplayName) }
    var ytKeyDraft by remember(youtubeApiKey) { mutableStateOf(youtubeApiKey) }
    var geminiKeyDraft by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
    var newFolderDraft by remember { mutableStateOf("") }
    var backupStatus by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        // 9-category horizontal tab bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CubicSettingsCategory.entries.forEach { cat ->
                FilterChip(
                    selected = activeCategory == cat,
                    onClick = { activeCategory = cat },
                    label = { Text(cat.label, fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent,
                        containerColor = palette.background2,
                        labelColor = palette.textSecondary,
                    ),
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (activeCategory) {
                CubicSettingsCategory.GENERAL -> {
                    item {
                        CubicSettingsSectionCard(title = "App Experience Switcher") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Active: ${selectedExperience.title}", style = MaterialTheme.typography.titleMedium, color = palette.text)
                                    Text(selectedExperience.tagline, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                }
                                Button(
                                    onClick = onOpenExperiencePicker,
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                                ) {
                                    Icon(Icons.Rounded.SwapHoriz, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Switch", fontWeight = FontWeight.Bold)
                                }
                            }
                            if (onOpenFeaturesHub != null) {
                                OutlinedButton(
                                    onClick = onOpenFeaturesHub,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.DashboardCustomize, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Open Unified Studio Features Hub", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    item {
                        CubicSettingsSectionCard(title = "Header Brand Identity") {
                            OutlinedTextField(
                                value = nameDraft,
                                onValueChange = { nameDraft = it },
                                label = { Text("Custom App Title (blank = Cubic Music)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = { onSetDisplayName(nameDraft.trim()) },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                            ) {
                                Text("Save Title", fontWeight = FontWeight.Bold)
                            }
                            Text("App Launcher Icon Alias", style = MaterialTheme.typography.labelLarge, color = palette.text)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("default", "cubic", "vinyl", "minimal").forEach { alias ->
                                    FilterChip(
                                        selected = activeAppIconAlias.equals(alias, true),
                                        onClick = { onSetAppIconAlias(alias) },
                                        label = { Text(alias.replaceFirstChar { it.uppercase() }) },
                                    )
                                }
                            }
                        }
                    }
                }

                CubicSettingsCategory.APPEARANCE -> {
                    if (onOpenCustomization != null) {
                        item {
                            CubicSettingsSectionCard(title = "Unified Studio Customization") {
                                Text(
                                    text = "Customize theme appearance, dynamic album art colors, accent color, player shape, seekbar, lyrics style, and animated shaders.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                )
                                Button(
                                    onClick = onOpenCustomization,
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.Palette, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Open Studio Customization", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    item {
                        CubicSettingsSectionCard(title = "Cubic Theme Palettes") {
                            CubicThemeMode.entries.forEach { mode ->
                                val selected = mode == themeMode
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) palette.accent.copy(alpha = 0.16f) else palette.background2.copy(alpha = 0.45f))
                                        .border(
                                            width = if (selected) 1.dp else 0.5.dp,
                                            color = if (selected) palette.accent else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .clickable { onThemeModeChange(mode) }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Rounded.Palette, null, tint = if (selected) palette.accent else palette.textSecondary)
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(mode.label, style = MaterialTheme.typography.titleSmall, color = palette.text)
                                            Text(mode.subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                        }
                                    }
                                    if (selected) {
                                        Icon(Icons.Rounded.CheckCircle, null, tint = palette.accent)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        CubicSettingsSectionCard(title = "Typography & Lyrics Scale") {
                            Text(
                                text = "Lyrics Font Scale: ${(uiPrefs.lyricsFontScale * 100).roundToInt()}%",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.text,
                            )
                            Slider(
                                value = uiPrefs.lyricsFontScale,
                                onValueChange = { scale ->
                                    onUpdateUiPrefs { it.copy(lyricsFontScale = scale) }
                                },
                                valueRange = 0.75f..1.6f,
                            )
                        }
                    }
                }

                CubicSettingsCategory.UI_NAV -> {
                    item {
                        CubicSettingsSectionCard(title = "Navigation Bar Position") {
                            Text(
                                text = "Place Cubic tabs on the Bottom, Top, Left rail, or Right rail.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CubicDockPlacement.entries.forEach { place ->
                                    FilterChip(
                                        selected = dockPlacement == place,
                                        onClick = { onDockPlacementChange(place) },
                                        label = { Text(place.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = palette.accent,
                                            selectedLabelColor = palette.onAccent,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }

                CubicSettingsCategory.PLAYER_PRESETS -> {
                    item {
                        CubicSettingsSectionCard(title = "Player Surface (5 Styles)") {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CubicPlayerSurface.entries.forEach { surf ->
                                    FilterChip(
                                        selected = uiPrefs.cubicPlayerSurface == surf,
                                        onClick = { onUpdateUiPrefs { it.copy(cubicPlayerSurface = surf) } },
                                        label = { Text(surf.name.replace('_', ' ')) },
                                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.accent, selectedLabelColor = palette.onAccent),
                                    )
                                }
                            }
                        }
                    }
                    item {
                        CubicSettingsSectionCard(title = "Seekbar Style (8 Types)") {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CubicSeekbarType.entries.forEach { sb ->
                                    FilterChip(
                                        selected = uiPrefs.cubicSeekbarType == sb,
                                        onClick = { onUpdateUiPrefs { it.copy(cubicSeekbarType = sb) } },
                                        label = { Text(sb.name.replace('_', ' ')) },
                                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.accent, selectedLabelColor = palette.onAccent),
                                    )
                                }
                            }
                        }
                    }
                    item {
                        CubicSettingsSectionCard(title = "Animated Shader Background") {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CubicAnimatedShader.entries.forEach { sh ->
                                    FilterChip(
                                        selected = uiPrefs.cubicAnimatedShader == sh,
                                        onClick = { onUpdateUiPrefs { it.copy(cubicAnimatedShader = sh) } },
                                        label = { Text(sh.name.replace('_', ' ')) },
                                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.accent, selectedLabelColor = palette.onAccent),
                                    )
                                }
                            }
                        }
                    }
                    item {
                        CubicSettingsSectionCard(title = "DSP, 8D Audio, Dual-Deck & Equalizer") {
                            Button(
                                onClick = onOpenEqualizer,
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.Equalizer, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Open Equalizer & 8D Spatial Studio", fontWeight = FontWeight.Bold)
                            }
                            if (onOpenDualDeck != null) {
                                OutlinedButton(
                                    onClick = onOpenDualDeck,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.Equalizer, null, tint = palette.accent)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Open Dual-Deck DJ Mix Console", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                CubicSettingsCategory.RECOMMENDATIONS -> {
                    item {
                        CubicSettingsSectionCard(title = "Smart Radio & Library Filtering") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Infinite Smart Autoplay", style = MaterialTheme.typography.titleSmall, color = palette.text)
                                    Text("Automatically queue related tracks when the queue ends", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                }
                                Switch(checked = autoplayEnabled, onCheckedChange = onSetAutoplayEnabled)
                            }

                            Text(
                                text = "Minimum Local Track Duration: ${minimumTrackDurationMs / 1000L}s",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.text,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0L, 15_000L, 30_000L, 60_000L).forEach { ms ->
                                    FilterChip(
                                        selected = minimumTrackDurationMs == ms,
                                        onClick = { onSetMinDurationMs(ms) },
                                        label = { Text(if (ms == 0L) "All" else "${ms / 1000L}s") },
                                    )
                                }
                            }
                            OutlinedButton(onClick = onRefreshStats, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Refresh Smart Playlists & Stats")
                            }
                        }
                    }
                }

                CubicSettingsCategory.DATA_BACKUP -> {
                    item {
                        CubicSettingsSectionCard(title = "Backup, History & Download Repair") {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val json = onExportFullBackupJson()
                                        copyToClipboard(context, "Cubic Full Backup JSON", json)
                                        backupStatus = "Exported full backup JSON (${json.length} bytes) & copied to clipboard."
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Export Full Backup JSON", fontWeight = FontWeight.Bold)
                            }
                            backupStatus?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = palette.accent)
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onScanBrokenDownloads,
                                    enabled = !isScanningBrokenDownloads,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(if (isScanningBrokenDownloads) "Scanning..." else "Scan Broken ($brokenDownloadsCount)")
                                }
                                OutlinedButton(
                                    onClick = onRepairPlaceholderMetadata,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Repair Metadata")
                                }
                            }
                            metadataRepairMessage?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = palette.accent)
                            }
                            OutlinedButton(onClick = onClearRecentSearches, modifier = Modifier.fillMaxWidth()) {
                                Text("Clear Recent Search History", color = palette.red)
                            }
                        }
                    }
                }

                CubicSettingsCategory.NETWORK -> {
                    item {
                        CubicSettingsSectionCard(title = "Streaming & Download Quality") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DownloadQuality.entries.forEach { q ->
                                    FilterChip(
                                        selected = downloadQuality == q,
                                        onClick = { onSetDownloadQuality(q) },
                                        label = { Text(q.name.replace('_', ' ')) },
                                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.accent, selectedLabelColor = palette.onAccent),
                                    )
                                }
                            }
                            Text("Download Folder: $downloadFolderLocation", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            OutlinedButton(onClick = onResetDownloadLocation) {
                                Text("Reset Default Download Folder")
                            }
                        }
                    }
                    item {
                        CubicSettingsSectionCard(title = "YouTube & Lyrics API") {
                            OutlinedTextField(
                                value = ytKeyDraft,
                                onValueChange = { ytKeyDraft = it },
                                label = { Text("YouTube Data API Key (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = { onSetYoutubeApiKey(ytKeyDraft.trim()) },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                            ) {
                                Text("Apply Key")
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Manual Lyrics Translation Opt-In", style = MaterialTheme.typography.titleSmall, color = palette.text)
                                Switch(checked = youtubeLyricsTranslation, onCheckedChange = onSetYoutubeLyricsTranslation)
                            }
                            OutlinedTextField(
                                value = geminiKeyDraft,
                                onValueChange = { geminiKeyDraft = it },
                                label = { Text("Gemini API Key (optional, AI translation)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = { onSetGeminiApiKey(geminiKeyDraft.trim()) },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                            ) {
                                Text("Save Gemini Key")
                            }
                        }
                    }
                }

                CubicSettingsCategory.OTHER -> {
                    item {
                        CubicSettingsSectionCard(title = "On-Device Music Folders") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newFolderDraft,
                                    onValueChange = { newFolderDraft = it },
                                    label = { Text("Folder URI / path") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        if (newFolderDraft.isNotBlank()) {
                                            onAddMusicFolder(newFolderDraft.trim())
                                            newFolderDraft = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                                ) {
                                    Text("Add")
                                }
                            }
                            if (musicFolders.isEmpty()) {
                                Text("Scanning default MediaStore music directories.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            } else {
                                musicFolders.forEach { folder ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Rounded.Folder, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(folder, style = MaterialTheme.typography.bodySmall, color = palette.text)
                                        }
                                        IconButton(onClick = { onRemoveMusicFolder(folder) }) {
                                            Icon(Icons.Rounded.Delete, "Remove", tint = palette.red)
                                        }
                                    }
                                }
                            }
                            OutlinedButton(onClick = onRefreshLibrary, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Rescan Device Library")
                            }
                        }
                    }
                }

                CubicSettingsCategory.ABOUT_RESCUE -> {
                    item {
                        CubicSettingsSectionCard(title = "Cubic Music · Auralis Edition") {
                            Text(
                                text = "Authentic Cubic-Music design system powered by Lyrune's unified audio DSP, offline library, lyrics engine, and online search.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )
                            Button(
                                onClick = onOpenRescueDiagnostics,
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.BugReport, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Open Rescue & Diagnostics Center", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = onOpenRewind, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = palette.accent)
                                Spacer(Modifier.width(8.dp))
                                Text("Launch Cubic Rewind Story Deck")
                            }
                            OutlinedButton(onClick = onOpenSnakeGame, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.VideogameAsset, null, tint = palette.accent)
                                Spacer(Modifier.width(8.dp))
                                Text("Play Snake Mini-Game (Easter Egg)")
                            }
                            OutlinedButton(onClick = onCheckForUpdates, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.Refresh, null, tint = palette.accent)
                                Spacer(Modifier.width(8.dp))
                                Text("Check for GitHub Updates (v${dev.auralis.studio.BuildConfig.VERSION_NAME})")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CubicSettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val palette = LocalCubicPalette.current
    val shape = RoundedCornerShape(12.dp)
    val bg = if (palette.isPitchBlack) Color(0xFF1A1A1A) else palette.background1
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, shape)
            .clip(shape)
            .background(bg)
            .border(0.7.dp, Color.White.copy(alpha = if (palette.isDark) 0.08f else 0.18f), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = palette.accent, fontWeight = FontWeight.Bold)
        content()
    }
}
