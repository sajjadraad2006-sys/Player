package dev.auralis.studio.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Edit
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import dev.auralis.studio.BuildConfig
import dev.auralis.studio.R
import dev.auralis.studio.core.model.AppExperience
import dev.auralis.studio.core.model.AppearanceMode
import dev.auralis.studio.core.model.AppLanguage
import dev.auralis.studio.core.model.CornerStyle
import dev.auralis.studio.core.model.ThemeSettings
import dev.auralis.studio.core.model.ThemeStyle
import dev.auralis.studio.core.model.VisualQuality
import dev.auralis.studio.designsystem.AccentPalette
import dev.auralis.studio.designsystem.HexColorParser
import dev.auralis.studio.designsystem.AuralisFilterChip as FilterChip
import dev.auralis.studio.designsystem.AuralisSlider as Slider
import dev.auralis.studio.designsystem.AuralisSwitch as Switch
import dev.auralis.studio.designsystem.isColorDark
import dev.auralis.studio.online.DownloadQuality
import dev.auralis.studio.ui.components.GlassCard
import dev.auralis.studio.ui.components.SectionHeader
import dev.auralis.studio.ui.experience.shared.ExperiencePickerSheet
import kotlin.math.roundToInt

import androidx.activity.compose.BackHandler
import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Dashboard
import dev.auralis.studio.ui.components.ColorPickerDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.style.TextAlign
import android.widget.Toast
import dev.auralis.studio.settings.AppIconManager

// ─── Sub-screen navigation ────────────────────────────────────────────────────
private enum class SettingsSection { ROOT, APPEARANCE, HOME_LAYOUT, LANGUAGE, LIBRARY, PROVIDERS, PRIVACY, ABOUT }

@Composable
fun SettingsScreen(
    theme: ThemeSettings,
    folders: Set<String>,
    minimumDurationMs: Long,
    notificationPermissionGranted: Boolean,
    audioPermissionGranted: Boolean = true,
    downloadLocation: String,
    downloadQuality: DownloadQuality,
    onThemeChange: (ThemeSettings) -> Unit,
    onMinimumDuration: (Long) -> Unit,
    onChooseFolder: () -> Unit,
    onRemoveFolder: (String) -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestAudioPermission: () -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onChooseDownloadFolder: () -> Unit,
    onResetDownloadFolder: () -> Unit,
    onDownloadQualityChange: (DownloadQuality) -> Unit,
    brokenDownloads: List<dev.auralis.studio.library.DownloadRepairManager.BrokenDownload> = emptyList(),
    isScanningBrokenDownloads: Boolean = false,
    onScanBrokenDownloads: () -> Unit = {},
    onRemoveBrokenDownload: (dev.auralis.studio.library.DownloadRepairManager.BrokenDownload) -> Unit = {},
    onKeepSuspiciousFile: (Long) -> Unit = {},
    onRepairDownloadMetadata: () -> Unit = {},
    metadataRepairMessage: String? = null,
    isRestoringCovers: Boolean = false,
    coverRestoreMessage: String? = null,
    onRestoreMissingCovers: () -> Unit = {},
    onExportPersonalBackup: () -> Unit = {},
    onImportPersonalBackup: () -> Unit = {},
    homeLayout: dev.auralis.studio.core.model.HomeLayoutSettings = dev.auralis.studio.core.model.HomeLayoutSettings(),
    onHomeLayoutChange: (dev.auralis.studio.core.model.HomeLayoutSettings) -> Unit = {},
    appDisplayName: String = "",
    activeAppIconAlias: String = "default",
    customAppIconPath: String? = null,
    useCustomAppIcon: Boolean = false,
    onAppDisplayNameChange: (String) -> Unit = {},
    onAppIconChange: (String) -> Unit = {},
    onCustomAppIconSaved: (String) -> Unit = {},
    onSelectCustomIcon: () -> Unit = {},
    onRemoveCustomIcon: () -> Unit = {},
    youtubeLyricsTranslation: Boolean = false,
    onYoutubeLyricsTranslationChange: (Boolean) -> Unit = {},
    geminiApiKey: String = "",
    onGeminiApiKeyChange: (String) -> Unit = {},
    translationTargetLang: String = "ar",
    onTranslationTargetLangChange: (String) -> Unit = {},
    selectedExperience: AppExperience = AppExperience.LYRUNE,
    onSwitchExperience: (AppExperience) -> Unit = {},
    onOpenEqualizerAndSignal: () -> Unit = {},
    onOpenSignalPath: () -> Unit = {},
    onOpenRewindDeck: () -> Unit = {},
    onOpenRescueDiagnostics: () -> Unit = {},
    onOpenCustomization: () -> Unit = {},
    onOpenFeaturesHub: () -> Unit = {},
    onOpenDualDeck: () -> Unit = {},
    eightDActive: Boolean = false,
    deckBPlaying: Boolean = false,
    autoCheckUpdates: Boolean = true,
    isCheckingForUpdate: Boolean = false,
    onAutoCheckUpdatesChange: (Boolean) -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var sectionName by rememberSaveable { mutableStateOf(SettingsSection.ROOT.name) }
    val section = runCatching { SettingsSection.valueOf(sectionName) }.getOrDefault(SettingsSection.ROOT)
    var showExperiencePicker by rememberSaveable { mutableStateOf(false) }

    // Intercept system Back when inside a sub-screen
    BackHandler(enabled = section != SettingsSection.ROOT) {
        sectionName = SettingsSection.ROOT.name
    }

    if (showExperiencePicker) {
        ExperiencePickerSheet(
            currentExperienceId = selectedExperience.id,
            onApplyAndRestart = { selectedId ->
                showExperiencePicker = false
                onSwitchExperience(AppExperience.fromId(selectedId))
            },
            onDismiss = { showExperiencePicker = false },
        )
    }

    when (section) {
        SettingsSection.ROOT -> SettingsRoot(
            modifier = modifier,
            onNavigate = { sectionName = it.name },
            onBack = onNavigateHome,
            notificationNeeded = Build.VERSION.SDK_INT >= 33 && !notificationPermissionGranted,
            selectedExperience = selectedExperience,
            onOpenExperiencePicker = { showExperiencePicker = true },
            onOpenEqualizerAndSignal = onOpenEqualizerAndSignal,
            onOpenSignalPath = onOpenSignalPath,
            onOpenRewindDeck = onOpenRewindDeck,
            onOpenRescueDiagnostics = onOpenRescueDiagnostics,
            onOpenCustomization = onOpenCustomization,
            onOpenFeaturesHub = onOpenFeaturesHub,
            onOpenDualDeck = onOpenDualDeck,
            eightDActive = eightDActive,
            deckBPlaying = deckBPlaying,
        )
        SettingsSection.APPEARANCE -> AppearanceSection(
            theme = theme,
            onThemeChange = onThemeChange,
            appDisplayName = appDisplayName,
            activeAppIconAlias = activeAppIconAlias,
            customAppIconPath = customAppIconPath,
            useCustomAppIcon = useCustomAppIcon,
            onAppDisplayNameChange = onAppDisplayNameChange,
            onAppIconChange = onAppIconChange,
            onCustomAppIconSaved = onCustomAppIconSaved,
            onSelectCustomIcon = onSelectCustomIcon,
            onRemoveCustomIcon = onRemoveCustomIcon,
            youtubeLyricsTranslation = youtubeLyricsTranslation,
            onYoutubeLyricsTranslationChange = onYoutubeLyricsTranslationChange,
            geminiApiKey = geminiApiKey,
            onGeminiApiKeyChange = onGeminiApiKeyChange,
            translationTargetLang = translationTargetLang,
            onTranslationTargetLangChange = onTranslationTargetLangChange,
            selectedExperience = selectedExperience,
            onOpenExperiencePicker = { showExperiencePicker = true },
            onOpenCustomization = onOpenCustomization,
            onBack = { sectionName = SettingsSection.ROOT.name },
            modifier = modifier,
        )
        SettingsSection.HOME_LAYOUT -> HomeLayoutSection(
            homeLayout = homeLayout,
            onHomeLayoutChange = onHomeLayoutChange,
            onBack = { sectionName = SettingsSection.ROOT.name },
            modifier = modifier,
        )
        SettingsSection.LANGUAGE -> LanguageSection(
            onBack = { sectionName = SettingsSection.ROOT.name },
            modifier = modifier,
        )
        SettingsSection.LIBRARY -> LibrarySection(
            folders = folders,
            minimumDurationMs = minimumDurationMs,
            downloadLocation = downloadLocation,
            onMinimumDuration = onMinimumDuration,
            onChooseFolder = onChooseFolder,
            onRemoveFolder = onRemoveFolder,
            notificationPermissionGranted = notificationPermissionGranted,
            onRequestNotifications = onRequestNotifications,
            onChooseDownloadFolder = onChooseDownloadFolder,
            onResetDownloadFolder = onResetDownloadFolder,
            brokenDownloads = brokenDownloads,
            isScanningBroken = isScanningBrokenDownloads,
            onScanBrokenDownloads = onScanBrokenDownloads,
            onRemoveBrokenDownload = onRemoveBrokenDownload,
            onKeepSuspiciousFile = onKeepSuspiciousFile,
            onRepairMetadata = onRepairDownloadMetadata,
            metadataRepairMessage = metadataRepairMessage,
            isRestoringCovers = isRestoringCovers,
            coverRestoreMessage = coverRestoreMessage,
            onRestoreMissingCovers = onRestoreMissingCovers,
            onExportPersonalBackup = onExportPersonalBackup,
            onImportPersonalBackup = onImportPersonalBackup,
            onBack = { sectionName = SettingsSection.ROOT.name },
            modifier = modifier,
        )
        SettingsSection.PROVIDERS -> ProvidersSection(
            downloadQuality = downloadQuality,
            onDownloadQualityChange = onDownloadQualityChange,
            onBack = { sectionName = SettingsSection.ROOT.name },
            modifier = modifier,
        )
        SettingsSection.PRIVACY -> PrivacySection(
            audioPermissionGranted = audioPermissionGranted,
            notificationPermissionGranted = notificationPermissionGranted,
            onRequestAudioPermission = onRequestAudioPermission,
            onRequestNotifications = onRequestNotifications,
            onBack = { sectionName = SettingsSection.ROOT.name },
            modifier = modifier,
        )
        SettingsSection.ABOUT -> AboutSection(
            appDisplayName = appDisplayName,
            activeAppIconAlias = activeAppIconAlias,
            useCustomAppIcon = useCustomAppIcon,
            customAppIconPath = customAppIconPath,
            onOpenSignalPath = onOpenSignalPath,
            onOpenRescueDiagnostics = onOpenRescueDiagnostics,
            autoCheckUpdates = autoCheckUpdates,
            isCheckingForUpdate = isCheckingForUpdate,
            onAutoCheckUpdatesChange = onAutoCheckUpdatesChange,
            onCheckForUpdates = onCheckForUpdates,
            onBack = { sectionName = SettingsSection.ROOT.name },
            modifier = modifier,
        )
    }
}

// ─── Root page ────────────────────────────────────────────────────────────────
@Composable
private fun SettingsRoot(
    onNavigate: (SettingsSection) -> Unit,
    onBack: () -> Unit = {},
    notificationNeeded: Boolean,
    selectedExperience: AppExperience = AppExperience.LYRUNE,
    onOpenExperiencePicker: () -> Unit = {},
    onOpenEqualizerAndSignal: () -> Unit = {},
    onOpenSignalPath: () -> Unit = {},
    onOpenRewindDeck: () -> Unit = {},
    onOpenRescueDiagnostics: () -> Unit = {},
    onOpenCustomization: () -> Unit = {},
    onOpenFeaturesHub: () -> Unit = {},
    onOpenDualDeck: () -> Unit = {},
    eightDActive: Boolean = false,
    deckBPlaying: Boolean = false,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier, contentPadding = PaddingValues(16.dp, 20.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.settings),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
        item {
            ExperienceSelectorCard(
                selectedExperience = selectedExperience,
                onOpenPicker = onOpenExperiencePicker,
            )
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column {
                    NavRow(Icons.Default.Palette, stringResource(R.string.appearance), stringResource(R.string.appearance_summary)) { onNavigate(SettingsSection.APPEARANCE) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.42f))
                    NavRow(Icons.Default.Dashboard, stringResource(R.string.home_layout), stringResource(R.string.home_layout_desc)) { onNavigate(SettingsSection.HOME_LAYOUT) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.42f))
                    NavRow(Icons.Default.Language, stringResource(R.string.language), stringResource(R.string.language_summary)) { onNavigate(SettingsSection.LANGUAGE) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.42f))
                    NavRow(Icons.Default.Storage, stringResource(R.string.library_settings), stringResource(R.string.library_summary)) { onNavigate(SettingsSection.LIBRARY) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.42f))
                    NavRow(Icons.Default.Tune, stringResource(R.string.online_providers), stringResource(R.string.online_providers_summary)) { onNavigate(SettingsSection.PROVIDERS) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.42f))
                    NavRow(Icons.Default.PrivacyTip, stringResource(R.string.privacy), stringResource(R.string.privacy_summary)) { onNavigate(SettingsSection.PRIVACY) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.42f))
                    NavRow(Icons.Default.Info, stringResource(R.string.about), stringResource(R.string.about_summary)) { onNavigate(SettingsSection.ABOUT) }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column {
                    NavRow(
                        Icons.Rounded.DashboardCustomize,
                        "Studio Features Hub",
                        "Dual-Deck, 8D Audio, Signal Path, Stats, Playlists & More",
                        onOpenFeaturesHub,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.42f))
                    NavRow(
                        Icons.Rounded.Palette,
                        "Unified Customization",
                        "UI Shell, Player Shape, Seekbars, Lyrics, Shaders & Colors",
                        onOpenCustomization,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.42f))
                    NavRow(
                        Icons.Rounded.Equalizer,
                        "Dual-Deck DJ Mix",
                        if (deckBPlaying) "Deck B LIVE - Mix 2 songs with crossfader" else "Mix 2 songs simultaneously with live crossfader",
                        onOpenDualDeck,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.42f))
                    NavRow(
                        Icons.Rounded.Equalizer,
                        "8D Spatial & Equalizer",
                        if (eightDActive) "8D Spatial ON - 10-band DSP, reverb & pitch/speed" else "8D Spatial Studio, 10-band DSP, reverb & pitch/speed",
                        onOpenEqualizerAndSignal,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.42f))
                    NavRow(
                        Icons.Rounded.GraphicEq,
                        "Audio Signal Path",
                        "Bit-depth, sample rate & live output route",
                        onOpenSignalPath,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.42f))
                    NavRow(
                        Icons.Rounded.History,
                        "Rewind Story Deck",
                        "Interactive listening stats & top tracks story",
                        onOpenRewindDeck,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.42f))
                    NavRow(
                        Icons.Rounded.BugReport,
                        "Rescue & Diagnostics",
                        "Runtime health logs & full JSON backup",
                        onOpenRescueDiagnostics,
                    )
                }
            }
        }
        if (notificationNeeded) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.playback_notifications), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Text(stringResource(R.string.notification_permission_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(0.72f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageSection(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val selected = AppLanguage.fromLanguageTags(AppCompatDelegate.getApplicationLocales().toLanguageTags())
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
                Text(stringResource(R.string.language), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            }
        }
        item {
            SettingsCard(stringResource(R.string.app_language)) {
                Text(stringResource(R.string.language_change_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AppLanguage.entries.forEach { language ->
                    FilterChip(
                        selected = selected == language,
                        onClick = {
                            AppCompatDelegate.setApplicationLocales(
                                LocaleListCompat.forLanguageTags(language.languageTag),
                            )
                        },
                        label = { Text(stringResource(language.labelResource())) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

private fun AppLanguage.labelResource(): Int = when (this) {
    AppLanguage.SYSTEM -> R.string.system_default
    AppLanguage.ENGLISH -> R.string.english
    AppLanguage.ARABIC -> R.string.arabic
}

@Composable
private fun NavRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(0.5f), modifier = Modifier.size(18.dp))
    }
}

// ─── Appearance section ───────────────────────────────────────────────────────
@Composable
private fun AppearanceSection(
    theme: ThemeSettings,
    onThemeChange: (ThemeSettings) -> Unit,
    appDisplayName: String = "",
    activeAppIconAlias: String = "default",
    customAppIconPath: String? = null,
    useCustomAppIcon: Boolean = false,
    onAppDisplayNameChange: (String) -> Unit = {},
    onAppIconChange: (String) -> Unit = {},
    onCustomAppIconSaved: (String) -> Unit = {},
    onSelectCustomIcon: () -> Unit = {},
    onRemoveCustomIcon: () -> Unit = {},
    youtubeLyricsTranslation: Boolean = false,
    onYoutubeLyricsTranslationChange: (Boolean) -> Unit = {},
    geminiApiKey: String = "",
    onGeminiApiKeyChange: (String) -> Unit = {},
    translationTargetLang: String = "ar",
    onTranslationTargetLangChange: (String) -> Unit = {},
    selectedExperience: AppExperience = AppExperience.LYRUNE,
    onOpenExperiencePicker: () -> Unit = {},
    onOpenCustomization: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val defaultAppName = stringResource(R.string.app_name)
    LazyColumn(modifier, contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
                Text(stringResource(R.string.appearance), style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
            }
        }

        // ── App Experience Selector ────────────────────────────────────────────
        item {
            ExperienceSelectorCard(
                selectedExperience = selectedExperience,
                onOpenPicker = onOpenExperiencePicker,
            )
        }

        // ── Unified Customization Studio ───────────────────────────────────────
        item {
            GlassCard(Modifier.fillMaxWidth(), onClick = onOpenCustomization) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = colors.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Unified Customization Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                        )
                        Text(
                            text = "Player shape, seekbar style, lyrics animation, backdrop shader & colors",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                    )
                }
            }
        }

        // ── App Launcher Icon & Custom Display Name ─────────────────────────
        item {
            SettingsCard(stringResource(R.string.app_icon_and_name_customization)) {
                // App Name editor
                var isEditingName by rememberSaveable { mutableStateOf(false) }
                var tempName by rememberSaveable(appDisplayName) { mutableStateOf(appDisplayName) }
                val saveDisplayName = {
                    val trimmed = tempName.trim()
                    onAppDisplayNameChange(trimmed)
                    isEditingName = false
                    val message = if (trimmed.isBlank()) {
                        context.getString(R.string.app_name_reset)
                    } else {
                        context.getString(R.string.app_name_saved, trimmed)
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }

                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                tempName = appDisplayName
                                isEditingName = !isEditingName
                            }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.customize_app_name),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                            Text(
                                text = appDisplayName.ifBlank { defaultAppName },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.primary,
                            )
                        }
                        IconButton(
                            onClick = {
                                tempName = appDisplayName
                                isEditingName = !isEditingName
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = stringResource(R.string.edit),
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    if (isEditingName) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = tempName,
                            onValueChange = { tempName = it },
                            label = { Text(stringResource(R.string.customize_app_name)) },
                            placeholder = { Text(defaultAppName) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { saveDisplayName() }),
                            modifier = Modifier.fillMaxWidth(),
                            trailingIcon = {
                                IconButton(onClick = saveDisplayName) {
                                    Icon(Icons.Default.Check, contentDescription = stringResource(R.string.save), tint = colors.primary)
                                }
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        ) {
                            if (appDisplayName.isNotBlank() || tempName.isNotBlank()) {
                                TextButton(
                                    onClick = {
                                        tempName = ""
                                        onAppDisplayNameChange("")
                                        isEditingName = false
                                        Toast.makeText(context, context.getString(R.string.app_name_reset), Toast.LENGTH_SHORT).show()
                                    },
                                ) {
                                    Text(stringResource(R.string.reset_to_default_name))
                                }
                            }
                            Button(
                                onClick = saveDisplayName,
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(stringResource(R.string.save))
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = colors.outline.copy(alpha = 0.2f))

                // App Launcher Icon Picker
                Column {
                    Text(
                        text = stringResource(R.string.choose_app_icon),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.choose_app_icon_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurface.copy(alpha = 0.65f),
                    )
                    Spacer(Modifier.height(10.dp))

                    val customIconFile = remember(customAppIconPath) {
                        AppIconManager.resolveCustomIconFile(context, customAppIconPath)
                    }
                    val pickCustomIconLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.PickVisualMedia(),
                    ) { uri: Uri? ->
                        if (uri != null) {
                            coroutineScope.launch {
                                val savedFile = withContext(Dispatchers.IO) {
                                    AppIconManager.saveCustomIconFromUri(context.applicationContext, uri)
                                }
                                if (savedFile != null) {
                                    onCustomAppIconSaved(savedFile.absolutePath)
                                    Toast.makeText(context, context.getString(R.string.custom_icon_applied), Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, context.getString(R.string.custom_icon_load_failed), Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(vertical = 6.dp),
                    ) {
                        // 1. Add / Change Custom Photo Tile
                        item(key = "add_custom_icon") {
                            val addInteractionSource = remember { MutableInteractionSource() }
                            val isAddPressed by addInteractionSource.collectIsPressedAsState()
                            val addScaleX by animateFloatAsState(if (isAddPressed) 1.08f else 1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium))
                            val addScaleY by animateFloatAsState(if (isAddPressed) 0.92f else 1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium))

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .graphicsLayer { scaleX = addScaleX; scaleY = addScaleY }
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(interactionSource = addInteractionSource, indication = null) {
                                        pickCustomIconLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    }
                                    .padding(2.dp),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(colors.primary.copy(alpha = 0.12f))
                                        .border(
                                            width = 1.5.dp,
                                            color = colors.primary.copy(alpha = 0.6f),
                                            shape = RoundedCornerShape(16.dp),
                                        ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AddPhotoAlternate,
                                        contentDescription = stringResource(R.string.add_custom_icon),
                                        tint = colors.primary,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.add_custom_icon),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(68.dp),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }

                        // 2. Saved Custom Icon Tile (tapping selects it; does NOT reopen the picker)
                        customIconFile?.let { cFile ->
                            item(key = "custom_chosen_icon_${cFile.name}") {
                                val isCustomSelected = useCustomAppIcon
                                val customInteractionSource = remember { MutableInteractionSource() }
                                val isCustomPressed by customInteractionSource.collectIsPressedAsState()
                                val customScaleX by animateFloatAsState(if (isCustomPressed) 1.08f else 1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium))
                                val customScaleY by animateFloatAsState(if (isCustomPressed) 0.92f else 1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium))

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .graphicsLayer { scaleX = customScaleX; scaleY = customScaleY }
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable(interactionSource = customInteractionSource, indication = null) {
                                            if (!isCustomSelected) {
                                                onSelectCustomIcon()
                                                Toast.makeText(context, context.getString(R.string.custom_icon_applied), Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        .padding(2.dp),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (isCustomSelected) colors.primary.copy(alpha = 0.15f) else colors.surfaceVariant)
                                            .border(
                                                width = if (isCustomSelected) 2.5.dp else 1.dp,
                                                color = if (isCustomSelected) colors.primary else colors.outline.copy(alpha = 0.25f),
                                                shape = RoundedCornerShape(16.dp),
                                            ),
                                    ) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(cFile)
                                                .size(192)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = stringResource(R.string.custom_icon),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        if (isCustomSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(colors.primary.copy(alpha = 0.22f)),
                                                contentAlignment = Alignment.TopEnd,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(4.dp)
                                                        .size(20.dp)
                                                        .clip(CircleShape)
                                                        .background(colors.primary),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = colors.onPrimary,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.custom_icon),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isCustomSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isCustomSelected) colors.primary else colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(68.dp),
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }

                        // 3. Preset Adaptive Icons (Edge-to-edge, Zoomed in, Squash & Stretch UX motion)
                        items(AppIconManager.availableIcons, key = { it.id }) { iconOption ->
                            val isSelected = !useCustomAppIcon && iconOption.id == activeAppIconAlias
                            val itemInteractionSource = remember { MutableInteractionSource() }
                            val isPressed by itemInteractionSource.collectIsPressedAsState()
                            val scaleX by animateFloatAsState(if (isPressed) 1.08f else 1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium))
                            val scaleY by animateFloatAsState(if (isPressed) 0.92f else 1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium))

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .graphicsLayer { this.scaleX = scaleX; this.scaleY = scaleY }
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(interactionSource = itemInteractionSource, indication = null) {
                                        if (!isSelected) {
                                            onAppIconChange(iconOption.id)
                                        }
                                    }
                                    .padding(2.dp),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (isSelected) colors.primary.copy(alpha = 0.15f) else colors.surfaceVariant)
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) colors.primary else colors.outline.copy(alpha = 0.25f),
                                            shape = RoundedCornerShape(16.dp),
                                        ),
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(iconOption.iconRes)
                                            .size(192)
                                            .crossfade(false)
                                            .build(),
                                        contentDescription = stringResource(iconOption.titleRes),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(16.dp)),
                                    )
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(colors.primary.copy(alpha = 0.22f)),
                                            contentAlignment = Alignment.TopEnd,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(4.dp)
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.primary),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = colors.onPrimary,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = stringResource(iconOption.titleRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) colors.primary else colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(68.dp),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.app_branding_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurface.copy(alpha = 0.65f),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
                            FilledTonalButton(
                                onClick = {
                                    coroutineScope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            AppIconManager.pinAppShortcut(
                                                context = context.applicationContext,
                                                label = appDisplayName.ifBlank { defaultAppName },
                                                useCustomIcon = useCustomAppIcon,
                                                customIconPath = customIconFile?.absolutePath,
                                                activeAliasId = activeAppIconAlias,
                                            )
                                        }
                                        Toast.makeText(
                                            context,
                                            context.getString(
                                                if (ok) R.string.pin_shortcut_requested else R.string.pin_shortcut_unsupported,
                                            ),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.pin_shortcut_button),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (customIconFile != null) {
                            TextButton(onClick = onRemoveCustomIcon) {
                                Text(stringResource(R.string.remove_custom_icon), color = colors.error)
                            }
                        }
                    }
                }
            }
        }

        // Theme Style
        item {
            SettingsCard(stringResource(R.string.theme_style)) {
                Text(stringResource(R.string.theme_style_description), style = MaterialTheme.typography.bodySmall, color = colors.onSurface.copy(0.65f))
                Spacer(Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ThemeStyle.entries) { style ->
                        FilterChip(
                            selected = theme.style == style,
                            onClick  = { onThemeChange(theme.copy(style = style)) },
                            label    = { Text(themeLabel(style)) },
                        )
                    }
                }
            }
        }

        // Appearance Mode (separate from theme style)
        item {
            SettingsCard(stringResource(R.string.appearance_mode)) {
                Text(stringResource(R.string.appearance_mode_description), style = MaterialTheme.typography.bodySmall, color = colors.onSurface.copy(0.65f))
                Spacer(Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AppearanceMode.entries) { mode ->
                        FilterChip(
                            selected = theme.appearance == mode,
                            onClick  = { onThemeChange(theme.copy(appearance = mode)) },
                            label    = { Text(appearanceLabel(mode)) },
                        )
                    }
                }
            }
        }

        // Accent colours
        item {
            AccentColorSettingCard(theme = theme, onThemeChange = onThemeChange)
        }



        // Corner style
        item {
            SettingsCard(stringResource(R.string.corner_radius)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(dev.auralis.studio.core.model.CornerStyle.entries) { style ->
                        FilterChip(
                            selected = theme.cornerStyle == style,
                            onClick  = { onThemeChange(theme.copy(cornerStyle = style)) },
                            label    = { Text(cornerLabel(style)) },
                        )
                    }
                }
            }
        }

        // Transition Animation Style
        item {
            SettingsCard(stringResource(R.string.animation_style)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(dev.auralis.studio.core.model.AnimationStyle.entries.filter { it != dev.auralis.studio.core.model.AnimationStyle.EXPRESSIVE }) { anim ->
                        FilterChip(
                            selected = theme.animationStyle == anim,
                            onClick  = { onThemeChange(theme.copy(animationStyle = anim)) },
                            label    = { Text(animationLabel(anim)) },
                        )
                    }
                }
            }
        }

        // Visual quality
        item {
            SettingsCard(stringResource(R.string.visual_quality)) {
                Text(stringResource(R.string.visual_quality_description), style = MaterialTheme.typography.bodySmall, color = colors.onSurface.copy(0.65f))
                Spacer(Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VisualQuality.entries) { quality ->
                        FilterChip(
                            selected = theme.visualQuality == quality,
                            onClick  = { onThemeChange(theme.copy(visualQuality = quality)) },
                            label    = { Text(qualityLabel(quality)) },
                        )
                    }
                }
            }
        }

        // Background artwork toggle
        item {
            SettingsCard(stringResource(R.string.background_artwork)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.album_art_background), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                        Text(stringResource(R.string.album_art_background_description), style = MaterialTheme.typography.bodySmall, color = colors.onSurface.copy(0.6f))
                    }
                    Switch(
                        checked         = theme.backgroundArtwork,
                        onCheckedChange = { onThemeChange(theme.copy(backgroundArtwork = it)) },
                    )
                }
                if (theme.backgroundArtwork) {
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.background_dim_value, (theme.backgroundDim * 100).roundToInt()), style = MaterialTheme.typography.labelMedium, color = colors.onSurface.copy(0.7f))
                    Slider(theme.backgroundDim.coerceAtLeast(0.50f), { onThemeChange(theme.copy(backgroundDim = it)) }, valueRange = 0.50f..0.90f)
                }
            }
        }

        // Haptics
        item {
            SettingsCard(stringResource(R.string.haptic_feedback)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.haptic_feedback_description), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                    Switch(
                        checked         = theme.hapticFeedback,
                        onCheckedChange = { onThemeChange(theme.copy(hapticFeedback = it)) },
                    )
                }
            }
        }

        // YouTube Timed Captions & Arabic Translation
        item {
            SettingsCard(stringResource(R.string.youtube_timed_lyrics)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.lyrics_translation_title),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            stringResource(R.string.lyrics_translation_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurface.copy(0.65f),
                        )
                    }
                    Switch(
                        checked = youtubeLyricsTranslation,
                        onCheckedChange = onYoutubeLyricsTranslationChange,
                    )
                }
                Spacer(Modifier.height(10.dp))
                var geminiDraft by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
                OutlinedTextField(
                    value = geminiDraft,
                    onValueChange = { geminiDraft = it },
                    label = { Text(stringResource(R.string.gemini_api_key_label)) },
                    supportingText = { Text(stringResource(R.string.gemini_api_key_desc)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Button(onClick = { onGeminiApiKeyChange(geminiDraft.trim()) }) {
                    Text(stringResource(R.string.save))
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.translation_target_language),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                val targetLangOptions = listOf(
                    "ar" to "AR",
                    "en" to "EN",
                    "tr" to "TR",
                    "fr" to "FR",
                    "es" to "ES",
                    "de" to "DE",
                    "ku" to "KU",
                    "fa" to "FA",
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(targetLangOptions) { (code, label) ->
                        FilterChip(
                            selected = translationTargetLang.equals(code, true),
                            onClick = { onTranslationTargetLangChange(code) },
                            label = label,
                        )
                    }
                }
            }
        }
    }
}

// ─── Library section ──────────────────────────────────────────────────────────
@Composable
private fun LibrarySection(
    folders: Set<String>,
    minimumDurationMs: Long,
    downloadLocation: String,
    onMinimumDuration: (Long) -> Unit,
    onChooseFolder: () -> Unit,
    onRemoveFolder: (String) -> Unit,
    notificationPermissionGranted: Boolean,
    onRequestNotifications: () -> Unit,
    onChooseDownloadFolder: () -> Unit,
    onResetDownloadFolder: () -> Unit,
    brokenDownloads: List<dev.auralis.studio.library.DownloadRepairManager.BrokenDownload>,
    isScanningBroken: Boolean,
    onScanBrokenDownloads: () -> Unit,
    onRemoveBrokenDownload: (dev.auralis.studio.library.DownloadRepairManager.BrokenDownload) -> Unit,
    onKeepSuspiciousFile: (Long) -> Unit,
    onRepairMetadata: () -> Unit,
    metadataRepairMessage: String?,
    isRestoringCovers: Boolean = false,
    coverRestoreMessage: String? = null,
    onRestoreMissingCovers: () -> Unit = {},
    onExportPersonalBackup: () -> Unit = {},
    onImportPersonalBackup: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    LazyColumn(modifier, contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
                Text(stringResource(R.string.library_settings), style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
            }
        }

        // ── Download Folder Location Card ──
        item {
            SettingsCard(stringResource(R.string.download_location)) {
                Text(
                    stringResource(R.string.current_download_folder, downloadLocation),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onChooseDownloadFolder,
                        modifier = Modifier.weight(1.2f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(stringResource(R.string.change_folder))
                    }
                    androidx.compose.material3.FilledTonalButton(
                        onClick = onResetDownloadFolder,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(stringResource(R.string.use_default))
                    }
                }
            }
        }
        item {
            SettingsCard(stringResource(R.string.ignore_shorter_than)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(0, 15, 30, 60)) { seconds ->
                        FilterChip(
                            selected = minimumDurationMs == seconds * 1_000L,
                            onClick  = { onMinimumDuration(seconds * 1_000L) },
                            label    = { Text(pluralStringResource(R.plurals.seconds_value, seconds, seconds)) },
                        )
                    }
                }
            }
        }
        item {
            SettingsCard(stringResource(R.string.included_folders)) {
                Button(onClick = onChooseFolder, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.choose_folder)) }
                if (folders.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    folders.forEach { folder ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(folder.substringAfterLast('/').take(32), modifier = Modifier.weight(1f), maxLines = 1, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                            TextButton(onClick = { onRemoveFolder(folder) }) { Text(stringResource(R.string.remove_folder)) }
                        }
                    }
                } else {
                    Text(stringResource(R.string.no_extra_folders), style = MaterialTheme.typography.bodySmall, color = colors.onSurface.copy(0.55f))
                }
            }
        }
        if (Build.VERSION.SDK_INT >= 33 && !notificationPermissionGranted) {
            item {
                SettingsCard(stringResource(R.string.playback_notifications)) {
                    Text(stringResource(R.string.notification_permission_description), color = colors.onSurface.copy(0.72f))
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = onRequestNotifications, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.allow_notifications)) }
                }
            }
        }

        // ── Review broken downloads (Lyrune-owned preview pollution cleanup) ──
        item {
            SettingsCard(stringResource(R.string.review_broken_downloads)) {
                Text(stringResource(R.string.review_broken_downloads_summary), style = MaterialTheme.typography.bodySmall, color = colors.onSurface.copy(0.65f))
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onScanBrokenDownloads,
                    enabled = !isScanningBroken,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isScanningBroken) stringResource(R.string.scanning) else stringResource(R.string.scan_for_broken_downloads))
                }
                if (!isScanningBroken && brokenDownloads.isEmpty()) {
                    Text(stringResource(R.string.no_broken_downloads), style = MaterialTheme.typography.bodySmall, color = colors.onSurface.copy(0.55f))
                }
            }
        }
        items(brokenDownloads, key = { it.entity.id }) { broken ->
            BrokenDownloadCard(
                item = broken,
                onRemove = onRemoveBrokenDownload,
                onKeep = onKeepSuspiciousFile,
            )
        }

        // ── Repair download metadata ──
        item {
            SettingsCard(stringResource(R.string.repair_download_metadata)) {
                Text(stringResource(R.string.repair_download_metadata_summary), style = MaterialTheme.typography.bodySmall, color = colors.onSurface.copy(0.65f))
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(onClick = onRepairMetadata, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.repair_download_metadata))
                }
                metadataRepairMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = colors.primary)
                }
            }
        }

        // ── Restore missing cover art (re-downloads & embeds inside .m4a/.mp3) ──
        item {
            SettingsCard(stringResource(R.string.restore_missing_covers)) {
                Text(stringResource(R.string.restore_missing_covers_summary), style = MaterialTheme.typography.bodySmall, color = colors.onSurface.copy(0.65f))
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = onRestoreMissingCovers,
                    enabled = !isRestoringCovers,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isRestoringCovers) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.restoring_covers))
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.restore_missing_covers))
                    }
                }
                coverRestoreMessage?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = colors.primary)
                }
            }
        }

        // ── Personal Backup (Favorites, Playlists, Translations, Hidden Filters) ──
        item {
            SettingsCard("Backup & Restore") {
                Text(
                    "Saves favorites, playlists, saved offline lyric translations, and discovery preferences to Documents/Lyrune/lyrune-backup.json (API keys excluded).",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurface.copy(0.65f),
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onExportPersonalBackup, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.backup_export_btn))
                    }
                    FilledTonalButton(onClick = onImportPersonalBackup, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.backup_import_btn))
                    }
                }
            }
        }
    }
}

@Composable
private fun BrokenDownloadCard(
    item: dev.auralis.studio.library.DownloadRepairManager.BrokenDownload,
    onRemove: (dev.auralis.studio.library.DownloadRepairManager.BrokenDownload) -> Unit,
    onKeep: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var confirmRemove by remember { mutableStateOf(false) }

    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = colors.error, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(item.entity.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.expected_duration_label, formatDuration(item.expectedDurationMs)),
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.local_duration_label, formatDuration(item.actualDurationMs)),
                    style = MaterialTheme.typography.bodySmall, color = colors.error,
                )
                Text(item.reason, style = MaterialTheme.typography.labelSmall, color = colors.onSurface.copy(0.55f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { confirmRemove = true }, shape = RoundedCornerShape(12.dp)) {
                Text(stringResource(R.string.remove_broken_download))
            }
            androidx.compose.material3.FilledTonalButton(onClick = { onKeep(item.entity.id) }, shape = RoundedCornerShape(12.dp)) {
                Text(stringResource(R.string.keep_file))
            }
        }
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text(stringResource(R.string.remove_broken_download)) },
            text = { Text(stringResource(R.string.remove_download_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    onRemove(item)
                }) { Text(stringResource(R.string.remove_broken_download), color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemove = false }) { Text(stringResource(R.string.keep_file)) }
            },
        )
    }
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

// ─── Providers section ────────────────────────────────────────────────────────
@Composable
private fun ProvidersSection(
    downloadQuality: DownloadQuality,
    onDownloadQualityChange: (DownloadQuality) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val jamendoConfigured = dev.auralis.studio.BuildConfig.JAMENDO_CLIENT_ID.isNotBlank()
    val audiusKeyConfigured = dev.auralis.studio.BuildConfig.AUDIUS_API_KEY.isNotBlank()
    val youtubeKeyConfigured = dev.auralis.studio.BuildConfig.YOUTUBE_API_KEY.isNotBlank()
    LazyColumn(modifier, contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
                Text(stringResource(R.string.online_providers), style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
            }
        }
        item {
            SettingsCard(stringResource(R.string.provider_status)) {
                Text(stringResource(R.string.provider_status_description), style = MaterialTheme.typography.bodySmall, color = colors.onSurface.copy(0.65f))
                Spacer(Modifier.height(8.dp))
                ProviderRow("LRCLIB", stringResource(R.string.lyrics_provider), ready = true, note = stringResource(R.string.no_api_key_lrclib))
                HorizontalDivider(color = colors.outline.copy(0.42f), modifier = Modifier.padding(vertical = 4.dp))
                ProviderRow(
                    name = "Audius",
                    role = stringResource(R.string.online_music_role),
                    ready = true,
                    note = stringResource(if (audiusKeyConfigured) R.string.api_key_configured else R.string.audius_public_access),
                )
                HorizontalDivider(color = colors.outline.copy(0.42f), modifier = Modifier.padding(vertical = 4.dp))
                ProviderRow(
                    name  = "Jamendo",
                    role  = stringResource(R.string.online_music_role),
                    ready = jamendoConfigured,
                    note  = stringResource(if (jamendoConfigured) R.string.client_id_configured else R.string.client_id_not_configured),
                )
                HorizontalDivider(color = colors.outline.copy(0.42f), modifier = Modifier.padding(vertical = 4.dp))
                ProviderRow(
                    name = "Archive.org",
                    role = stringResource(R.string.online_music_role),
                    ready = true,
                    note = "Live Music Archive (Creative Commons & Public Domain)",
                )
                HorizontalDivider(color = colors.outline.copy(0.42f), modifier = Modifier.padding(vertical = 4.dp))
                ProviderRow(
                    name = "YouTube",
                    role = stringResource(R.string.online_music_role),
                    ready = true,
                    note = "InnerTube Discovery + yt-dlp Resolver Engine",
                )
                HorizontalDivider(color = colors.outline.copy(0.42f), modifier = Modifier.padding(vertical = 4.dp))
                ProviderRow("iTunes", stringResource(R.string.metadata_lookup), ready = true, note = stringResource(R.string.catalog_preview_only))
                HorizontalDivider(color = colors.outline.copy(0.42f), modifier = Modifier.padding(vertical = 4.dp))
                ProviderRow("Deezer", stringResource(R.string.metadata_lookup), ready = true, note = stringResource(R.string.catalog_preview_only))
            }
        }
        item {
            SettingsCard(stringResource(R.string.download_quality)) {
                DownloadQuality.entries.forEach { quality ->
                    val label = when (quality) {
                        DownloadQuality.BEST_AVAILABLE -> R.string.quality_best
                        DownloadQuality.HIGH -> R.string.quality_high
                        DownloadQuality.DATA_SAVER -> R.string.quality_data_saver
                    }
                    FilterChip(
                        selected = downloadQuality == quality,
                        onClick = { onDownloadQualityChange(quality) },
                        label = { Text(stringResource(label)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        item {
            SettingsCard(stringResource(R.string.resolver_runtime)) {
                Text(stringResource(R.string.resolver_runtime_description), style = MaterialTheme.typography.bodySmall, color = colors.onSurface.copy(0.65f))
                Spacer(Modifier.height(8.dp))
                ProviderRow(
                    name = stringResource(R.string.resolver_service_status),
                    role = "LrrResolverService",
                    ready = true,
                    note = stringResource(R.string.ready_isolated_process),
                )
                HorizontalDivider(color = colors.outline.copy(0.42f), modifier = Modifier.padding(vertical = 4.dp))
                ProviderRow(
                    name = stringResource(R.string.resolver_python_status),
                    role = "CPython / Chaquopy 17",
                    ready = true,
                    note = "3.14.7",
                )
                HorizontalDivider(color = colors.outline.copy(0.42f), modifier = Modifier.padding(vertical = 4.dp))
                ProviderRow(
                    name = stringResource(R.string.resolver_ytdlp_status),
                    role = "yt-dlp Python API",
                    ready = true,
                    note = "2026.08.19",
                )
                HorizontalDivider(color = colors.outline.copy(0.42f), modifier = Modifier.padding(vertical = 4.dp))
                ProviderRow(
                    name = stringResource(R.string.resolver_ejs_status),
                    role = "yt-dlp-ejs",
                    ready = true,
                    note = "0.8.0",
                )
                HorizontalDivider(color = colors.outline.copy(0.42f), modifier = Modifier.padding(vertical = 4.dp))
                ProviderRow(
                    name = stringResource(R.string.resolver_quickjs_status),
                    role = "QuickJS-NG",
                    ready = true,
                    note = "0.15.1",
                )
                HorizontalDivider(color = colors.outline.copy(0.42f), modifier = Modifier.padding(vertical = 4.dp))
                ProviderRow(
                    name = stringResource(R.string.resolver_ffmpeg_status),
                    role = "FFmpeg",
                    ready = false,
                    note = stringResource(R.string.optional_not_installed),
                )
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.enable_jamendo), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.enable_jamendo_steps),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurface.copy(0.70f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.client_id_safety), style = MaterialTheme.typography.labelSmall, color = colors.primary)
                }
            }
        }
    }
}

@Composable
private fun ProviderRow(name: String, role: String, ready: Boolean, note: String) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
            Text(role, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            Text(note, style = MaterialTheme.typography.labelSmall, color = if (ready) colors.primary else colors.error)
        }
        Box(
            Modifier.size(10.dp).clip(CircleShape).background(if (ready) Color(0xFF4CAF50) else colors.error),
        )
    }
}

// ─── Privacy section ──────────────────────────────────────────────────────────
@Composable
private fun PrivacySection(
    audioPermissionGranted: Boolean,
    notificationPermissionGranted: Boolean,
    onRequestAudioPermission: () -> Unit,
    onRequestNotifications: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val openAppSettings = {
        val intent = Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }

    LazyColumn(modifier, contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
                Text(stringResource(R.string.privacy), style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
            }
        }

        // Real Permission Status Card
        item {
            SettingsCard(stringResource(R.string.system_permissions)) {
                Text(
                    stringResource(R.string.permission_explanation),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurface.copy(alpha = 0.72f),
                )
                Spacer(Modifier.height(8.dp))

                // Music / Audio Permission Row
                PermissionStatusRow(
                    title = stringResource(R.string.music_permission_title),
                    description = stringResource(R.string.music_permission_desc),
                    isGranted = audioPermissionGranted,
                    onRequest = onRequestAudioPermission,
                )

                HorizontalDivider(color = colors.outline.copy(alpha = 0.25f), modifier = Modifier.padding(vertical = 8.dp))

                // Notifications Permission Row
                val notifNeeded = Build.VERSION.SDK_INT >= 33
                PermissionStatusRow(
                    title = stringResource(R.string.playback_notifications),
                    description = stringResource(R.string.notification_permission_description),
                    isGranted = !notifNeeded || notificationPermissionGranted,
                    onRequest = onRequestNotifications,
                )

                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = openAppSettings,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(stringResource(R.string.open_app_settings))
                }
            }
        }

        item {
            SettingsCard(stringResource(R.string.privacy_commitments)) {
                Text(stringResource(R.string.privacy_description), color = colors.onSurface.copy(0.72f))
                Spacer(Modifier.height(4.dp))
                listOf(
                    stringResource(R.string.privacy_no_account),
                    stringResource(R.string.privacy_no_analytics),
                    stringResource(R.string.privacy_no_cloud),
                    stringResource(R.string.privacy_offline_playback),
                    stringResource(R.string.privacy_lyrics_network),
                    stringResource(R.string.privacy_no_upload),
                ).forEach { point ->
                    Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 3.dp)) {
                        Text("·  ", color = colors.primary, style = MaterialTheme.typography.bodyMedium)
                        Text(point, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface.copy(0.80f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionStatusRow(
    title: String,
    description: String,
    isGranted: Boolean,
    onRequest: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface, fontWeight = FontWeight.SemiBold)
            Box(
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isGranted) Color(0xFF10B981).copy(alpha = 0.2f) else colors.error.copy(alpha = 0.2f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = stringResource(if (isGranted) R.string.permission_granted else R.string.permission_denied),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isGranted) Color(0xFF10B981) else colors.error,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurface.copy(alpha = 0.65f))
        if (!isGranted) {
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onRequest,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(stringResource(R.string.grant_permission))
            }
        }
    }
}

// ─── About section ────────────────────────────────────────────────────────────
@Composable
private fun AboutSection(
    appDisplayName: String = "",
    activeAppIconAlias: String = "default",
    useCustomAppIcon: Boolean = false,
    customAppIconPath: String? = null,
    onOpenSignalPath: () -> Unit = {},
    onOpenRescueDiagnostics: () -> Unit = {},
    autoCheckUpdates: Boolean = true,
    isCheckingForUpdate: Boolean = false,
    onAutoCheckUpdatesChange: (Boolean) -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val effectiveAppName = appDisplayName.ifBlank { stringResource(R.string.app_name) }
    val customIconFile = remember(customAppIconPath) {
        AppIconManager.resolveCustomIconFile(context, customAppIconPath)
    }
    val activeIconOption = remember(activeAppIconAlias) {
        AppIconManager.findById(activeAppIconAlias)
    }
    LazyColumn(modifier, contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
                Text(stringResource(R.string.about), style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
            }
        }
        item {
            SettingsCard(effectiveAppName) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(if (useCustomAppIcon && customIconFile != null) customIconFile else activeIconOption.iconRes)
                            .size(192)
                            .crossfade(true)
                            .build(),
                        contentDescription = effectiveAppName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, colors.outline.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(effectiveAppName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.onSurface)
                        Text(stringResource(R.string.version_value, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.package_name, BuildConfig.APPLICATION_ID), style = MaterialTheme.typography.bodySmall, color = colors.onSurface.copy(0.60f))
                Spacer(Modifier.height(2.dp))
                Text(stringResource(R.string.android_version, Build.VERSION.RELEASE, Build.VERSION.SDK_INT), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        item {
            SettingsCard(stringResource(R.string.updates_section_title)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.update_auto_check),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.update_auto_check_summary),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = autoCheckUpdates,
                        onCheckedChange = onAutoCheckUpdatesChange,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onCheckForUpdates,
                        enabled = !isCheckingForUpdate,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = if (isCheckingForUpdate) stringResource(R.string.update_checking)
                            else stringResource(R.string.update_check_now),
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/sajjadraad2006-sys/Player/releases"),
                                )
                                context.startActivity(intent)
                            }
                        },
                    ) {
                        Text("GitHub")
                    }
                }
            }
        }
        item {
            SettingsCard(stringResource(R.string.diagnostics)) {
                Text(stringResource(R.string.dsp_backend), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Text(stringResource(R.string.dsp_backend_value), style = MaterialTheme.typography.bodySmall, color = colors.onSurface.copy(0.70f))
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.audio_chain), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Text(stringResource(R.string.audio_chain_value), style = MaterialTheme.typography.bodySmall, color = colors.onSurface.copy(0.70f))
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = onOpenSignalPath,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Signal Path")
                    }
                    FilledTonalButton(
                        onClick = onOpenRescueDiagnostics,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Rescue Logs")
                    }
                }
            }
        }
        item {
            SettingsCard(stringResource(R.string.open_source_licenses)) {
                Text(stringResource(R.string.licenses_summary), color = colors.onSurface.copy(0.72f), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// ─── Shared composables ───────────────────────────────────────────────────────
@Composable
private fun ExperienceSelectorCard(
    selectedExperience: AppExperience,
    onOpenPicker: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val displayLabel = when (selectedExperience) {
        AppExperience.LYRUNE -> "Lyrune Studio"
        AppExperience.BITCHORD -> "BitChord Modern"
        AppExperience.CUBIC -> "Cubic Dynamic"
        AppExperience.LASTWAVE -> "LastWave Native"
    }
    SettingsCard(stringResource(R.string.app_experience)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )
                Text(
                    text = selectedExperience.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Button(
            onClick = onOpenPicker,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Switch Experience")
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(title)
            Spacer(Modifier.height(2.dp))
            content()
        }
    }
}

@Composable
private fun themeLabel(style: ThemeStyle): String = stringResource(
    when (style) {
        ThemeStyle.GLASS        -> R.string.glass
        ThemeStyle.NEON         -> R.string.neon
        ThemeStyle.MINIMAL      -> R.string.minimal
        ThemeStyle.AURORA       -> R.string.aurora
        ThemeStyle.SKY_BREEZE   -> R.string.sky_breeze
        ThemeStyle.RETRO_SYNTH  -> R.string.retro_synth
        ThemeStyle.DYNAMIC_ART  -> R.string.dynamic_art
        ThemeStyle.MATERIAL     -> R.string.material
    },
)

@Composable
private fun animationLabel(style: dev.auralis.studio.core.model.AnimationStyle): String = stringResource(
    when (style) {
        dev.auralis.studio.core.model.AnimationStyle.SMOOTH     -> R.string.anim_smooth
        dev.auralis.studio.core.model.AnimationStyle.SPRING     -> R.string.anim_spring
        dev.auralis.studio.core.model.AnimationStyle.FADE_ZOOM  -> R.string.anim_fade_zoom
        dev.auralis.studio.core.model.AnimationStyle.FAST       -> R.string.anim_fast
        dev.auralis.studio.core.model.AnimationStyle.EXPRESSIVE -> R.string.anim_spring
        dev.auralis.studio.core.model.AnimationStyle.REDUCED    -> R.string.anim_reduced
    },
)

@Composable
private fun appearanceLabel(mode: AppearanceMode): String = stringResource(
    when (mode) {
        AppearanceMode.SYSTEM -> R.string.system
        AppearanceMode.LIGHT  -> R.string.light
        AppearanceMode.DARK   -> R.string.dark
        AppearanceMode.AMOLED -> R.string.amoled
    },
)

@Composable
private fun qualityLabel(quality: VisualQuality): String = stringResource(
    when (quality) {
        VisualQuality.FULL     -> R.string.full
        VisualQuality.BALANCED -> R.string.balanced
        VisualQuality.REDUCED  -> R.string.reduced
    },
)

@Composable
private fun cornerLabel(style: CornerStyle): String = stringResource(
    when (style) {
        CornerStyle.COMPACT -> R.string.compact
        CornerStyle.BALANCED -> R.string.balanced
        CornerStyle.ROUND -> R.string.round
    },
)

@Composable
private fun AccentColorSettingCard(
    theme: ThemeSettings,
    onThemeChange: (ThemeSettings) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val accents = AccentPalette.PRESETS
    var showColorPicker by remember { mutableStateOf(false) }

    val primaryColor = remember(theme.accentArgb) { Color(theme.accentArgb.toInt()) }
    val secondaryColor = remember(theme.secondaryArgb) { Color(theme.secondaryArgb.toInt()) }

    if (showColorPicker) {
        ColorPickerDialog(
            initialPrimaryArgb = theme.accentArgb,
            initialSecondaryArgb = theme.secondaryArgb,
            onApply = { newPrimary, newSecondary ->
                onThemeChange(theme.copy(accentArgb = newPrimary, secondaryArgb = newSecondary))
                showColorPicker = false
            },
            onDismiss = { showColorPicker = false },
        )
    }

    SettingsCard(stringResource(R.string.accent_color)) {
        // Quick Presets Row
        Text(
            stringResource(R.string.primary_accent),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(accents) { color ->
                val colorArgb = HexColorParser.fromComposeColor(color)
                val isSelected = (theme.accentArgb and 0xFFFFFFFFL) == colorArgb
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(color)
                        .then(
                            if (isSelected) Modifier.border(2.5.dp, colors.onSurface, CircleShape)
                            else Modifier,
                        )
                        .clickable {
                            onThemeChange(theme.copy(accentArgb = colorArgb))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = if (isColorDark(color)) Color.White else Color(0xFF111111),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = colors.outline.copy(alpha = 0.25f))
        Spacer(Modifier.height(8.dp))

        // Dual-Color Preview & Customizer Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceVariant.copy(alpha = 0.4f))
                .clickable { showColorPicker = true }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Gradient preview disc or rounded rect
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(primaryColor, secondaryColor)))
                    .border(1.5.dp, colors.outline.copy(alpha = 0.3f), RoundedCornerShape(10.dp)),
            )

            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.dual_color_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                Text(
                    stringResource(
                        R.string.dual_color_subtitle,
                        HexColorParser.formatToHex(theme.accentArgb),
                        HexColorParser.formatToHex(theme.secondaryArgb),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }

            FilledTonalButton(
                onClick = { showColorPicker = true },
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(stringResource(R.string.customize_color))
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = {
                    onThemeChange(
                        theme.copy(
                            accentArgb = AccentPalette.DEFAULT_ARGB,
                            secondaryArgb = 0xFF38BDF8L,
                        ),
                    )
                },
            ) {
                Text(stringResource(R.string.reset_default))
            }
        }
    }
}

@Composable
private fun HomeLayoutSection(
    homeLayout: dev.auralis.studio.core.model.HomeLayoutSettings,
    onHomeLayoutChange: (dev.auralis.studio.core.model.HomeLayoutSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = colors.onBackground,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.home_layout),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onBackground,
                )
            }
        }

        // Layout Style Picker
        item {
            SettingsCard(stringResource(R.string.home_layout)) {
                Text(
                    stringResource(R.string.home_layout_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurface.copy(0.65f),
                )
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = homeLayout.style == dev.auralis.studio.core.model.HomeLayoutStyle.STUDIO_HUB,
                        onClick = { onHomeLayoutChange(homeLayout.copy(style = dev.auralis.studio.core.model.HomeLayoutStyle.STUDIO_HUB)) },
                        label = { Text(stringResource(R.string.layout_studio_hub)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FilterChip(
                        selected = homeLayout.style == dev.auralis.studio.core.model.HomeLayoutStyle.GRID_CARDS,
                        onClick = { onHomeLayoutChange(homeLayout.copy(style = dev.auralis.studio.core.model.HomeLayoutStyle.GRID_CARDS)) },
                        label = { Text(stringResource(R.string.layout_grid_cards)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FilterChip(
                        selected = homeLayout.style == dev.auralis.studio.core.model.HomeLayoutStyle.MINIMAL_STREAM,
                        onClick = { onHomeLayoutChange(homeLayout.copy(style = dev.auralis.studio.core.model.HomeLayoutStyle.MINIMAL_STREAM)) },
                        label = { Text(stringResource(R.string.layout_minimal_stream)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FilterChip(
                        selected = homeLayout.style == dev.auralis.studio.core.model.HomeLayoutStyle.VINYL_TURNTABLE,
                        onClick = { onHomeLayoutChange(homeLayout.copy(style = dev.auralis.studio.core.model.HomeLayoutStyle.VINYL_TURNTABLE)) },
                        label = { Text(stringResource(R.string.layout_vinyl_turntable)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FilterChip(
                        selected = homeLayout.style == dev.auralis.studio.core.model.HomeLayoutStyle.IMMERSIVE_CAROUSEL,
                        onClick = { onHomeLayoutChange(homeLayout.copy(style = dev.auralis.studio.core.model.HomeLayoutStyle.IMMERSIVE_CAROUSEL)) },
                        label = { Text(stringResource(R.string.layout_immersive_carousel)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Visible Sections Toggles
        item {
            SettingsCard(stringResource(R.string.customize_home)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.show_quick_categories), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                        Switch(
                            checked = homeLayout.showQuickCategories,
                            onCheckedChange = { onHomeLayoutChange(homeLayout.copy(showQuickCategories = it)) },
                        )
                    }
                    HorizontalDivider(color = colors.outline.copy(0.25f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.show_playlists), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                        Switch(
                            checked = homeLayout.showPlaylists,
                            onCheckedChange = { onHomeLayoutChange(homeLayout.copy(showPlaylists = it)) },
                        )
                    }
                    HorizontalDivider(color = colors.outline.copy(0.25f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.show_recently_played), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                        Switch(
                            checked = homeLayout.showRecentlyPlayed,
                            onCheckedChange = { onHomeLayoutChange(homeLayout.copy(showRecentlyPlayed = it)) },
                        )
                    }
                    HorizontalDivider(color = colors.outline.copy(0.25f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.show_recent_tracks), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                        Switch(
                            checked = homeLayout.showRecentTracks,
                            onCheckedChange = { onHomeLayoutChange(homeLayout.copy(showRecentTracks = it)) },
                        )
                    }
                    HorizontalDivider(color = colors.outline.copy(0.25f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.show_floating_shuffle), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                        Switch(
                            checked = homeLayout.showFloatingShuffle,
                            onCheckedChange = { onHomeLayoutChange(homeLayout.copy(showFloatingShuffle = it)) },
                        )
                    }
                    HorizontalDivider(color = colors.outline.copy(0.25f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.show_filter_chips), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                        Switch(
                            checked = homeLayout.showFilterChips,
                            onCheckedChange = { onHomeLayoutChange(homeLayout.copy(showFilterChips = it)) },
                        )
                    }
                    HorizontalDivider(color = colors.outline.copy(0.25f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.show_recommendations), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                        Switch(
                            checked = homeLayout.showRecommendations,
                            onCheckedChange = { onHomeLayoutChange(homeLayout.copy(showRecommendations = it)) },
                        )
                    }
                    HorizontalDivider(color = colors.outline.copy(0.25f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.show_greeting_header), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                        Switch(
                            checked = homeLayout.showGreetingHeader,
                            onCheckedChange = { onHomeLayoutChange(homeLayout.copy(showGreetingHeader = it)) },
                        )
                    }
                }
            }
        }
    }
}
