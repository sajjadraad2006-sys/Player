package dev.auralis.studio.ui.experience.cubic

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.auralis.studio.core.model.AppExperience
import dev.auralis.studio.core.model.AppearanceMode
import dev.auralis.studio.core.model.AudioDspState
import dev.auralis.studio.core.model.AudioSignalPathStage
import dev.auralis.studio.core.model.CubicNavPosition
import dev.auralis.studio.core.model.LastWaveLyricsStyle
import dev.auralis.studio.core.model.PitchMath
import dev.auralis.studio.core.model.PlayerSurfaceMode
import dev.auralis.studio.core.model.ThemeStyle
import dev.auralis.studio.ui.MainViewModel
import dev.auralis.studio.ui.experience.shared.BackdropShaderStyle
import dev.auralis.studio.ui.experience.shared.DjDeckState
import dev.auralis.studio.ui.experience.shared.DualDeckMixSheet
import dev.auralis.studio.ui.experience.shared.DualDeckMixState
import dev.auralis.studio.ui.experience.shared.EpisodeTranscriptReaderDialog
import dev.auralis.studio.ui.experience.shared.EqualizerAndSignalDialog
import dev.auralis.studio.ui.experience.shared.EqualizerControlState
import dev.auralis.studio.ui.experience.shared.ExperiencePickerSheet
import dev.auralis.studio.ui.experience.shared.PodcastsAndAudiobooksHub
import dev.auralis.studio.ui.experience.shared.SpotifyDiscoverySection
import dev.auralis.studio.ui.experience.shared.RescueDiagnosticsDialog
import dev.auralis.studio.ui.experience.shared.ReverbPresetOption
import dev.auralis.studio.ui.experience.shared.RewindStoryDeckDialog
import dev.auralis.studio.ui.experience.shared.SeekbarStyle
import dev.auralis.studio.ui.experience.shared.SignalPathDialog
import dev.auralis.studio.ui.experience.shared.SignalPathSnapshot
import dev.auralis.studio.ui.experience.shared.SignalVerdict
import dev.auralis.studio.ui.experience.shared.SnakeMiniGameDialog
import dev.auralis.studio.ui.experience.shared.UnifiedCustomizationSheet
import dev.auralis.studio.ui.experience.shared.UnifiedCustomizationState
import dev.auralis.studio.ui.experience.shared.UnifiedFeaturesHubDialog
import dev.auralis.studio.ui.experience.shared.UnifiedLyricsStyle
import dev.auralis.studio.ui.experience.shared.UnifiedPlayerShape
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val CUBIC_PREFS_NAME = "cubic_experience_local_prefs"
private const val KEY_THEME_MODE = "cubic_theme_mode"
private const val KEY_DOCK_PLACEMENT = "cubic_dock_placement"

@Composable
fun CubicExperienceRoot(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val localPrefs = remember(context) {
        context.getSharedPreferences(CUBIC_PREFS_NAME, Context.MODE_PRIVATE)
    }
    val scope = rememberCoroutineScope()

    // Core ViewModel StateFlows
    val tracks by viewModel.tracks.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val historyUris by viewModel.historyUris.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val currentTrack by viewModel.currentPlayingTrack.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val uiPrefs by viewModel.experienceUiPrefs.collectAsStateWithLifecycle()
    val selectedExperience by viewModel.selectedExperience.collectAsStateWithLifecycle()
    val dspState by viewModel.audioDspState.collectAsStateWithLifecycle()
    val signalPathStages by viewModel.audioSignalPath.collectAsStateWithLifecycle()
    val sleepTimerRemainingMs by viewModel.sleepTimerRemainingMs.collectAsStateWithLifecycle()
    val listeningStats by viewModel.listeningStats.collectAsStateWithLifecycle()
    val rewindSlides by viewModel.rewindSlides.collectAsStateWithLifecycle()
    val smartPlaylists by viewModel.smartPlaylistPresets.collectAsStateWithLifecycle()
    val offlineRecommendations by viewModel.offlineRecommendations.collectAsStateWithLifecycle()
    val onlineRecommendations by viewModel.onlineRecommendations.collectAsStateWithLifecycle()
    val isLoadingRecommendations by viewModel.isLoadingRecommendations.collectAsStateWithLifecycle()
    val themeSettings by viewModel.themeSettings.collectAsStateWithLifecycle()
    val dualDeckState by viewModel.dualDeckState.collectAsStateWithLifecycle()
    val localQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val localSearchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val onlineQuery by viewModel.onlineSearchQuery.collectAsStateWithLifecycle()
    val onlineResults by viewModel.onlineResults.collectAsStateWithLifecycle()
    val onlinePlaylists by viewModel.onlinePlaylistResults.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val isSearchingOnline by viewModel.isSearchingOnline.collectAsStateWithLifecycle()
    val isSearchingOnlineMore by viewModel.isSearchingOnlineMore.collectAsStateWithLifecycle()
    val hasMoreOnline by viewModel.hasMoreOnline.collectAsStateWithLifecycle()
    val sharedUrlResolution by viewModel.sharedUrlResolution.collectAsStateWithLifecycle()
    val isResolvingSharedUrl by viewModel.isResolvingSharedUrl.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val lyricsCandidates by viewModel.lyricsCandidates.collectAsStateWithLifecycle()
    val isSearchingLyricsCandidates by viewModel.isSearchingLyricsCandidates.collectAsStateWithLifecycle()
    val videoComments by viewModel.videoComments.collectAsStateWithLifecycle()
    val isLoadingVideoComments by viewModel.isLoadingVideoComments.collectAsStateWithLifecycle()
    val onlineUpNext by viewModel.onlineUpNextQueue.collectAsStateWithLifecycle()
    val autoplayEnabled by viewModel.autoplayEnabled.collectAsStateWithLifecycle()
    val appDisplayName by viewModel.appDisplayName.collectAsStateWithLifecycle()
    val activeAppIconAlias by viewModel.activeAppIconAlias.collectAsStateWithLifecycle()
    val downloadQuality by viewModel.downloadQuality.collectAsStateWithLifecycle()
    val downloadFolderLocation by viewModel.downloadFolderLocation.collectAsStateWithLifecycle()
    val youtubeApiKey by viewModel.youtubeApiKey.collectAsStateWithLifecycle()
    val geminiApiKey by viewModel.geminiApiKey.collectAsStateWithLifecycle()
    val youtubeLyricsTranslation by viewModel.youtubeLyricsTranslation.collectAsStateWithLifecycle()
    val musicFolders by viewModel.musicFolders.collectAsStateWithLifecycle()
    val minimumTrackDuration by viewModel.minimumTrackDuration.collectAsStateWithLifecycle()
    val brokenDownloads by viewModel.brokenDownloads.collectAsStateWithLifecycle()
    val isScanningBrokenDownloads by viewModel.isScanningBrokenDownloads.collectAsStateWithLifecycle()
    val metadataRepairMessage by viewModel.metadataRepairMessage.collectAsStateWithLifecycle()
    val selectedPodcastCategory by viewModel.selectedPodcastCategory.collectAsStateWithLifecycle()
    val podcastEpisodes by viewModel.podcastEpisodes.collectAsStateWithLifecycle()
    val isLoadingPodcasts by viewModel.isLoadingPodcasts.collectAsStateWithLifecycle()
    val podcastSearchQuery by viewModel.podcastSearchQuery.collectAsStateWithLifecycle()
    val activePodcastEpisode by viewModel.activePodcastEpisode.collectAsStateWithLifecycle()
    val podcastPlaybackMode by viewModel.podcastPlaybackMode.collectAsStateWithLifecycle()
    val activeEpisodeTranscript by viewModel.activeEpisodeTranscript.collectAsStateWithLifecycle()
    val isDownloadingTranscript by viewModel.isDownloadingTranscript.collectAsStateWithLifecycle()
    val autoSavePodcastTranscripts by viewModel.autoSavePodcastTranscripts.collectAsStateWithLifecycle()
    val podcastResumePositions by viewModel.podcastResumePositions.collectAsStateWithLifecycle()
    val discoveryFeed by viewModel.discoveryFeed.collectAsStateWithLifecycle()
    val isLoadingDiscovery by viewModel.isLoadingDiscovery.collectAsStateWithLifecycle()
    var cubicPodcastMode by remember { mutableStateOf(false) }
    var transcriptDialogEpisodeTitle by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(cubicPodcastMode) {
        if (cubicPodcastMode && podcastEpisodes.isEmpty()) {
            viewModel.loadPersonalizedPodcasts()
        }
    }
    LaunchedEffect(tracks.size) {
        if (tracks.isNotEmpty() && discoveryFeed.dailyMixes.isEmpty()) {
            viewModel.refreshDiscoveryFeed()
        }
    }

    // Cubic UI State
    var themeMode by remember {
        mutableStateOf(
            CubicThemeMode.entries.firstOrNull {
                it.name == localPrefs.getString(KEY_THEME_MODE, CubicThemeMode.SLATE_DARK.name)
            } ?: CubicThemeMode.SLATE_DARK,
        )
    }
    var dockPlacement by remember {
        mutableStateOf(
            CubicDockPlacement.entries.firstOrNull {
                it.name == localPrefs.getString(KEY_DOCK_PLACEMENT, null)
            } ?: if (uiPrefs.cubicNavPosition == CubicNavPosition.SIDE_RAIL) {
                CubicDockPlacement.LEFT_RAIL
            } else {
                CubicDockPlacement.BOTTOM
            },
        )
    }

    var selectedTab by remember { mutableStateOf(CubicTab.QUICK_PICKS) }
    var overlayRoute by remember { mutableStateOf(CubicOverlayRoute.NONE) }
    var searchStartWithMic by remember { mutableStateOf(false) }
    var isDrawerOpen by remember { mutableStateOf(false) }
    var isPlayerExpanded by remember { mutableStateOf(false) }

    var showExperiencePicker by remember { mutableStateOf(false) }
    var showSnakeDialog by remember { mutableStateOf(false) }
    var showRescueDialog by remember { mutableStateOf(false) }
    var showRewindDialog by remember { mutableStateOf(false) }
    var showEqDialog by remember { mutableStateOf(false) }
    var showSignalPathDialog by remember { mutableStateOf(false) }
    var showDualDeckSheet by remember { mutableStateOf(false) }
    var showCustomizationSheet by remember { mutableStateOf(false) }
    var showFeaturesHubDialog by remember { mutableStateOf(false) }
    var showQueueFromMini by remember { mutableStateOf(false) }
    var rescueBackupJson by remember { mutableStateOf("") }
    val diagnosticLogs = remember {
        mutableStateListOf(
            "[INFO] CubicExperienceRoot initialized",
            "[AUDIO] Output route: ${dspState.outputRouteLabel}",
        )
    }

    LaunchedEffect(playback.error) {
        playback.error?.let { err ->
            diagnosticLogs.add(0, "[ERROR] Playback: $err")
        }
    }

    LaunchedEffect(showRescueDialog) {
        if (showRescueDialog) {
            rescueBackupJson = runCatching { viewModel.exportFullBackupJson() }.getOrDefault("{}")
        }
    }

    BackHandler(
        enabled = isPlayerExpanded || isDrawerOpen || overlayRoute != CubicOverlayRoute.NONE,
    ) {
        when {
            isDrawerOpen -> isDrawerOpen = false
            isPlayerExpanded -> isPlayerExpanded = false
            overlayRoute != CubicOverlayRoute.NONE -> overlayRoute = CubicOverlayRoute.NONE
        }
    }

    CubicTheme(
        mode = themeMode,
        artworkUri = currentTrack?.artworkUri,
        themeSettings = themeSettings,
    ) {
        val palette = LocalCubicPalette.current
        val progress = remember(playback.positionMs, playback.durationMs) {
            if (playback.durationMs > 0L) {
                (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(palette.background0),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                CubicAppHeader(
                    displayName = appDisplayName,
                    overlayRoute = overlayRoute,
                    onBackFromOverlay = { overlayRoute = CubicOverlayRoute.NONE },
                    onOpenSearch = {
                        searchStartWithMic = false
                        overlayRoute = CubicOverlayRoute.SEARCH
                    },
                    onOpenDrawer = { isDrawerOpen = true },
                    onTriggerSnakeGame = {
                        diagnosticLogs.add(0, "[EASTER_EGG] Snake mini-game unlocked via 10 logo taps")
                        showSnakeDialog = true
                    },
                    onOpenRescueDiagnostics = { showRescueDialog = true },
                    onOpenFeaturesHub = { showFeaturesHubDialog = true },
                )

                if (overlayRoute == CubicOverlayRoute.NONE && dockPlacement == CubicDockPlacement.TOP) {
                    CubicNavigationBarHorizontal(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it },
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (overlayRoute == CubicOverlayRoute.NONE && dockPlacement == CubicDockPlacement.LEFT_RAIL) {
                            CubicNavigationRailVertical(
                                selectedTab = selectedTab,
                                onSelectTab = { selectedTab = it },
                            )
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            when (overlayRoute) {
                                CubicOverlayRoute.SEARCH -> {
                                    CubicSearchScreen(
                                        localQuery = localQuery,
                                        onlineQuery = onlineQuery,
                                        localResults = localSearchResults,
                                        onlineResults = onlineResults,
                                        onlinePlaylists = onlinePlaylists,
                                        recentSearches = recentSearches,
                                        downloads = downloads,
                                        favorites = favorites,
                                        isSearchingOnline = isSearchingOnline,
                                        isSearchingOnlineMore = isSearchingOnlineMore,
                                        hasMoreOnline = hasMoreOnline,
                                        sharedUrlResolution = sharedUrlResolution,
                                        isResolvingSharedUrl = isResolvingSharedUrl,
                                        initialOpenMicFinder = searchStartWithMic,
                                        onLocalQueryChange = { viewModel.searchQuery.value = it },
                                        onOnlineQueryChange = { viewModel.searchOnline(it) },
                                        onSearchPlaylists = { viewModel.searchOnlinePlaylists(it) },
                                        onCommitSearch = { viewModel.commitSearch(it) },
                                        onRemoveRecentSearch = { viewModel.removeRecentSearch(it) },
                                        onClearRecentSearches = { viewModel.clearRecentSearches() },
                                        onLoadMoreOnline = { viewModel.loadMoreOnlineResults() },
                                        onPlayLocalTrack = { t, list -> viewModel.playback.play(t, list) },
                                        onPlayOnlineTrack = { viewModel.playOnlineTrack(it) },
                                        onPlayOnlinePlaylist = { viewModel.playOnlinePlaylist(it) },
                                        onDownloadOnlineTrack = { viewModel.downloadOnlineTrack(it) },
                                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                                        onResolveSharedUrl = { url, auto -> viewModel.resolveSharedUrl(url, auto) },
                                        onOpenCommentsForId = { id ->
                                            viewModel.fetchVideoComments(id)
                                            isPlayerExpanded = true
                                        },
                                    )
                                }

                                CubicOverlayRoute.HISTORY -> {
                                    CubicHistoryScreen(
                                        historyUris = historyUris,
                                        tracks = tracks,
                                        stats = listeningStats,
                                        onPlayTrack = { t, list -> viewModel.playback.play(t, list) },
                                    )
                                }

                                CubicOverlayRoute.STATISTICS -> {
                                    CubicStatisticsScreen(
                                        stats = listeningStats,
                                        tracks = tracks,
                                        onRefreshStats = { viewModel.refreshStatsAndSmartPlaylists() },
                                        onOpenRewind = { showRewindDialog = true },
                                        onPlayTrack = { t, list -> viewModel.playback.play(t, list) },
                                    )
                                }

                                CubicOverlayRoute.SETTINGS -> {
                                    CubicSettingsScreen(
                                        selectedExperience = selectedExperience,
                                        themeMode = themeMode,
                                        dockPlacement = dockPlacement,
                                        uiPrefs = uiPrefs,
                                        appDisplayName = appDisplayName,
                                        activeAppIconAlias = activeAppIconAlias,
                                        autoplayEnabled = autoplayEnabled,
                                        minimumTrackDurationMs = minimumTrackDuration,
                                        downloadQuality = downloadQuality,
                                        downloadFolderLocation = downloadFolderLocation,
                                        youtubeApiKey = youtubeApiKey,
                                        geminiApiKey = geminiApiKey,
                                        youtubeLyricsTranslation = youtubeLyricsTranslation,
                                        musicFolders = musicFolders,
                                        brokenDownloadsCount = brokenDownloads.size,
                                        isScanningBrokenDownloads = isScanningBrokenDownloads,
                                        metadataRepairMessage = metadataRepairMessage,
                                        onThemeModeChange = { next ->
                                            themeMode = next
                                            localPrefs.edit().putString(KEY_THEME_MODE, next.name).apply()
                                            viewModel.updateThemeSettings { curr ->
                                                when (next) {
                                                    CubicThemeMode.SLATE_DARK -> curr.copy(appearance = AppearanceMode.DARK, style = ThemeStyle.GLASS, accentArgb = 0xFFFF8A00)
                                                    CubicThemeMode.LIGHT -> curr.copy(appearance = AppearanceMode.LIGHT, style = ThemeStyle.MINIMAL, accentArgb = 0xFFFF8A00)
                                                    CubicThemeMode.PURE_BLACK -> curr.copy(appearance = AppearanceMode.AMOLED, style = ThemeStyle.MINIMAL, accentArgb = 0xFFFFFFFF)
                                                    CubicThemeMode.MODERN_BLACK -> curr.copy(appearance = AppearanceMode.AMOLED, style = ThemeStyle.GLASS, accentArgb = 0xFFFF8A00)
                                                    CubicThemeMode.DYNAMIC_ART -> curr.copy(appearance = AppearanceMode.DARK, style = ThemeStyle.DYNAMIC_ART)
                                                }
                                            }
                                        },
                                        onDockPlacementChange = { next ->
                                            dockPlacement = next
                                            localPrefs.edit().putString(KEY_DOCK_PLACEMENT, next.name).apply()
                                            val navPos = if (next == CubicDockPlacement.LEFT_RAIL || next == CubicDockPlacement.RIGHT_RAIL) {
                                                CubicNavPosition.SIDE_RAIL
                                            } else {
                                                CubicNavPosition.BOTTOM
                                            }
                                            viewModel.updateExperienceUiPrefs { it.copy(cubicNavPosition = navPos) }
                                        },
                                        onUpdateUiPrefs = { transform -> viewModel.updateExperienceUiPrefs(transform) },
                                        onSetDisplayName = { viewModel.setAppDisplayName(it) },
                                        onSetAppIconAlias = { viewModel.setActiveAppIconAlias(it) },
                                        onSetAutoplayEnabled = { viewModel.setAutoplayEnabled(it) },
                                        onSetMinDurationMs = { viewModel.setMinimumTrackDuration(it) },
                                        onSetDownloadQuality = { viewModel.setDownloadQuality(it) },
                                        onResetDownloadLocation = { viewModel.resetDownloadLocation() },
                                        onSetYoutubeApiKey = { viewModel.setYoutubeApiKey(it) },
                                        onSetGeminiApiKey = { viewModel.setGeminiApiKey(it) },
                                        onSetYoutubeLyricsTranslation = { viewModel.setYoutubeLyricsTranslation(it) },
                                        onAddMusicFolder = { viewModel.addMusicFolder(it) },
                                        onRemoveMusicFolder = { viewModel.removeMusicFolder(it) },
                                        onRefreshLibrary = { viewModel.refreshLibrary() },
                                        onRefreshStats = { viewModel.refreshStatsAndSmartPlaylists() },
                                        onClearRecentSearches = { viewModel.clearRecentSearches() },
                                        onScanBrokenDownloads = { viewModel.scanForBrokenDownloads() },
                                        onRepairPlaceholderMetadata = { viewModel.repairPlaceholderMetadata() },
                                        onExportFullBackupJson = { viewModel.exportFullBackupJson() },
                                        onOpenExperiencePicker = { showExperiencePicker = true },
                                        onOpenEqualizer = { showEqDialog = true },
                                        onOpenRescueDiagnostics = { showRescueDialog = true },
                                        onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
                                        onOpenSnakeGame = { showSnakeDialog = true },
                                        onOpenRewind = { showRewindDialog = true },
                                        onOpenCustomization = { showCustomizationSheet = true },
                                        onOpenFeaturesHub = { showFeaturesHubDialog = true },
                                        onOpenDualDeck = { showDualDeckSheet = true },
                                    )
                                }

                                CubicOverlayRoute.NONE -> {
                                    when (selectedTab) {
                                        CubicTab.QUICK_PICKS -> {
                                            CubicHomeQuickPicksScreen(
                                                displayName = appDisplayName,
                                                tracks = tracks,
                                                favorites = favorites,
                                                historyUris = historyUris,
                                                playlists = playlists,
                                                listeningStats = listeningStats,
                                                smartPlaylists = smartPlaylists,
                                                moodGenreCards = viewModel.moodGenreCards,
                                                offlineRecommendations = offlineRecommendations,
                                                onlineRecommendations = onlineRecommendations,
                                                isLoadingRecommendations = isLoadingRecommendations,
                                                currentTrack = currentTrack,
                                                onPlayTrack = { t, list -> viewModel.playback.play(t, list) },
                                                onPlayOnlineTrack = { viewModel.playOnlineTrack(it) },
                                                onRefreshOnlineRecommendations = { viewModel.refreshOnlineRecommendations() },
                                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                                onPlaySmartPlaylist = { preset, shuffle ->
                                                    viewModel.generateAndPlaySmartPlaylist(preset, shuffle)
                                                },
                                                onSelectMoodCard = { card ->
                                                    viewModel.searchOnline(card.query)
                                                    searchStartWithMic = false
                                                    overlayRoute = CubicOverlayRoute.SEARCH
                                                },
                                                onOpenRewind = { showRewindDialog = true },
                                                onOpenSongFinder = {
                                                    searchStartWithMic = true
                                                    overlayRoute = CubicOverlayRoute.SEARCH
                                                },
                                                onOpenExportifyTab = { selectedTab = CubicTab.EXPORTIFY },
                                                onExportPlaylist = { id, fmt -> viewModel.exportPlaylist(id, fmt) },
                                                onImportPlaylist = { raw, name, fmt -> viewModel.importPlaylist(raw, name, fmt) },
                                                isPodcastMode = cubicPodcastMode,
                                                onSelectPodcastMode = { cubicPodcastMode = it },
                                                podcastContent = {
                                                    val cPalette = LocalCubicPalette.current
                                                    PodcastsAndAudiobooksHub(
                                                        selectedCategory = selectedPodcastCategory,
                                                        episodes = podcastEpisodes,
                                                        isLoading = isLoadingPodcasts,
                                                        searchQuery = podcastSearchQuery,
                                                        activeEpisode = activePodcastEpisode,
                                                        playbackMode = podcastPlaybackMode,
                                                        activeTranscript = activeEpisodeTranscript,
                                                        isDownloadingTranscript = isDownloadingTranscript,
                                                        autoSaveTranscripts = autoSavePodcastTranscripts,
                                                        resumePositions = podcastResumePositions,
                                                        onSelectCategory = viewModel::selectPodcastCategory,
                                                        onSearch = { q -> viewModel.searchPodcasts(q) },
                                                        onLoadPersonalized = viewModel::loadPersonalizedPodcasts,
                                                        onSetPlaybackMode = viewModel::setPodcastPlaybackMode,
                                                        onSetAutoSaveTranscripts = viewModel::setAutoSavePodcastTranscripts,
                                                        onPlayEpisode = { ep -> viewModel.playPodcastEpisode(ep) },
                                                        onDownloadEpisode = viewModel::downloadPodcastEpisode,
                                                        onDownloadTranscriptAndTranslation = { ep ->
                                                            viewModel.downloadEpisodeTranscriptAndTranslation(ep, translateToLang = "ar")
                                                        },
                                                        onOpenTranscriptReader = { ep ->
                                                            viewModel.loadEpisodeTranscript(ep.id)
                                                            transcriptDialogEpisodeTitle = ep.title
                                                        },
                                                        accentColor = cPalette.accent,
                                                        cardColor = cPalette.background2.copy(alpha = 0.72f),
                                                        textColor = cPalette.text,
                                                        secondaryTextColor = cPalette.textSecondary,
                                                    )
                                                },
                                                discoveryContent = {
                                                    val cPalette = LocalCubicPalette.current
                                                    SpotifyDiscoverySection(
                                                        feed = discoveryFeed,
                                                        isLoading = isLoadingDiscovery,
                                                        onRefresh = { viewModel.refreshDiscoveryFeed() },
                                                        onPlayMix = { mix, idx -> viewModel.playDiscoveryMix(mix, startIndex = idx) },
                                                        onSaveMixAsPlaylist = { mix -> viewModel.saveMixAsPlaylist(mix) },
                                                        onStartSmartRadio = { viewModel.startSmartRadio(seedTrack = currentTrack) },
                                                        onPlayNextLocal = viewModel::playNext,
                                                        onPlayNextOnline = viewModel::playNext,
                                                        onHideItem = viewModel::hideDiscoveryItem,
                                                        onHideArtist = viewModel::hideDiscoveryArtist,
                                                        onDownloadMix = viewModel::downloadDiscoveryMix,
                                                        hiddenCount = viewModel.hiddenDiscoveryCount.collectAsStateWithLifecycle().value,
                                                        onClearHidden = viewModel::clearHiddenDiscovery,
                                                        accentColor = cPalette.accent,
                                                        cardColor = cPalette.background2.copy(alpha = 0.72f),
                                                        textColor = cPalette.text,
                                                        secondaryTextColor = cPalette.textSecondary,
                                                    )
                                                },
                                            )
                                        }

                                        CubicTab.SONGS -> {
                                            CubicSongsTab(
                                                tracks = tracks,
                                                favorites = favorites,
                                                downloads = downloads,
                                                listeningStats = listeningStats,
                                                playlists = playlists,
                                                currentTrack = currentTrack,
                                                onPlayTrack = { t, list -> viewModel.playback.play(t, list) },
                                                onPlayNext = { viewModel.playNext(it) },
                                                onAddToQueue = { viewModel.addToQueue(it) },
                                                onAddToPlaylist = { pid, uri -> viewModel.addToPlaylist(pid, uri) },
                                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                                onDeleteDownloaded = { viewModel.deleteDownloadedTrack(it) },
                                                onShuffleAll = { viewModel.shuffleAll(it) },
                                            )
                                        }

                                        CubicTab.ARTISTS -> {
                                            CubicArtistsTab(
                                                tracks = tracks,
                                                favorites = favorites,
                                                onPlayTrack = { t, list -> viewModel.playback.play(t, list) },
                                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                            )
                                        }

                                        CubicTab.ALBUMS -> {
                                            CubicAlbumsTab(
                                                tracks = tracks,
                                                onPlayTrack = { t, list -> viewModel.playback.play(t, list) },
                                            )
                                        }

                                        CubicTab.PLAYLISTS -> {
                                            val savedOnlineTracks by viewModel.savedOnlinePlaylistTracks.collectAsStateWithLifecycle()
                                            CubicPlaylistsTab(
                                                playlists = playlists,
                                                smartPlaylists = smartPlaylists,
                                                tracks = tracks,
                                                playlistTracksProvider = { viewModel.playlistTrackUris(it) },
                                                savedOnlineTracks = savedOnlineTracks,
                                                onCreatePlaylist = { viewModel.createPlaylist(it) },
                                                onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                                onRemovePlaylistTrack = { pid, uri -> viewModel.removePlaylistTrack(pid, uri) },
                                                onPlayTrack = { t, list -> viewModel.playTrack(t, list) },
                                                onPlaySmartPlaylist = { preset, shuffle ->
                                                    viewModel.generateAndPlaySmartPlaylist(preset, shuffle)
                                                },
                                                onExportPlaylist = { id, fmt -> viewModel.exportPlaylist(id, fmt) },
                                                onImportPlaylist = { raw, name, fmt -> viewModel.importPlaylist(raw, name, fmt) },
                                            )
                                        }

                                        CubicTab.EXPORTIFY -> {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
                                            ) {
                                                CubicExportifyPanel(
                                                    playlists = playlists,
                                                    onExportPlaylist = { id, fmt -> viewModel.exportPlaylist(id, fmt) },
                                                    onImportPlaylist = { raw, name, fmt -> viewModel.importPlaylist(raw, name, fmt) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (overlayRoute == CubicOverlayRoute.NONE && dockPlacement == CubicDockPlacement.RIGHT_RAIL) {
                            CubicNavigationRailVertical(
                                selectedTab = selectedTab,
                                onSelectTab = { selectedTab = it },
                            )
                        }
                    }

                    // Floating MiniPlayer above Bottom Bar (or bottom of screen)
                    if (currentTrack != null && !isPlayerExpanded) {
                        CubicMiniPlayer(
                            track = currentTrack,
                            isPlaying = playback.isPlaying,
                            isFavorite = currentTrack?.uri in favorites,
                            progress = progress,
                            onTogglePlay = { viewModel.playback.playPause() },
                            onToggleFavorite = { currentTrack?.uri?.let(viewModel::toggleFavorite) },
                            onPrevious = { viewModel.skipPrevious() },
                            onNext = { viewModel.skipNext() },
                            onExpand = { isPlayerExpanded = true },
                            onOpenQueue = { showQueueFromMini = true },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .let { if (dockPlacement != CubicDockPlacement.BOTTOM || overlayRoute != CubicOverlayRoute.NONE) it.navigationBarsPadding() else it },
                        )
                    }
                }

                if (overlayRoute == CubicOverlayRoute.NONE && dockPlacement == CubicDockPlacement.BOTTOM) {
                    CubicNavigationBarHorizontal(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it },
                        modifier = Modifier.navigationBarsPadding(),
                    )
                }
            }

            // Full-screen Cubic Player
            AnimatedVisibility(
                visible = isPlayerExpanded,
                enter = slideInVertically(tween(300)) { it } + fadeIn(tween(240)),
                exit = slideOutVertically(tween(260)) { it } + fadeOut(tween(200)),
            ) {
                CubicPlayerScreen(
                    track = currentTrack,
                    isPlaying = playback.isPlaying,
                    positionMs = playback.positionMs,
                    durationMs = playback.durationMs,
                    shuffleEnabled = playback.shuffleEnabled,
                    repeatMode = playback.repeatMode,
                    isFavorite = currentTrack?.uri in favorites,
                    uiPrefs = uiPrefs,
                    dspState = dspState,
                    sleepTimerRemainingMs = sleepTimerRemainingMs,
                    lyricsState = lyricsState,
                    lyricsClock = viewModel.lyricsClock,
                    lyricsCandidates = lyricsCandidates,
                    isSearchingLyricsCandidates = isSearchingLyricsCandidates,
                    videoComments = videoComments,
                    isLoadingVideoComments = isLoadingVideoComments,
                    queueItems = playback.queue,
                    currentQueueIndex = playback.currentIndex,
                    onlineUpNext = onlineUpNext,
                    autoplayEnabled = autoplayEnabled,
                    onCollapse = { isPlayerExpanded = false },
                    onPlayPause = { viewModel.playback.playPause() },
                    onPrevious = { viewModel.skipPrevious() },
                    onNext = { viewModel.skipNext() },
                    onSeekTo = { viewModel.seekTo(it) },
                    onToggleShuffle = { viewModel.playback.toggleShuffle() },
                    onCycleRepeat = { viewModel.playback.cycleRepeat() },
                    onToggleFavorite = { currentTrack?.uri?.let(viewModel::toggleFavorite) },
                    onSurfaceChange = { surf -> viewModel.updateExperienceUiPrefs { it.copy(cubicPlayerSurface = surf) } },
                    onUnifiedSurfaceChange = { mode -> viewModel.updateUnifiedPlayerSurface(mode) },
                    onSeekbarChange = { sb -> viewModel.updateExperienceUiPrefs { it.copy(cubicSeekbarType = sb) } },
                    onShaderChange = { sh -> viewModel.updateExperienceUiPrefs { it.copy(cubicAnimatedShader = sh) } },
                    onOpenEqualizer = { showEqDialog = true },
                    onOpenSignalPath = {
                        viewModel.refreshAudioRoute()
                        showSignalPathDialog = true
                    },
                    onOpenDualDeck = { showDualDeckSheet = true },
                    onOpenCustomization = { showCustomizationSheet = true },
                    onOpenFeaturesHub = { showFeaturesHubDialog = true },
                    deckBPlaying = dualDeckState.deckBPlaying,
                    onTranslateLyrics = { viewModel.requestLyricsTranslation() },
                    onUpdateLyricsOffset = { viewModel.updateLyricsOffset(it) },
                    onRetryLyrics = { viewModel.retryLyrics() },
                    onEditLyricsLines = { viewModel.editLyricsLines(it) },
                    onLoadLyricsCandidates = { viewModel.loadLyricsCandidates() },
                    onSelectLyricsCandidate = { viewModel.selectLyricsCandidate(it) },
                    onSearchLyricsManually = { viewModel.searchLyricsManually(it) },
                    onFetchComments = { viewModel.fetchVideoComments() },
                    onPlayQueueIndex = { viewModel.playback.playQueueIndex(it) },
                    onMoveQueueItem = { from, to -> viewModel.moveQueueItem(from, to) },
                    onRemoveQueueItem = { viewModel.playback.removeQueueItem(it) },
                    onClearQueue = { viewModel.playback.clearQueue() },
                    onToggleAutoplay = { viewModel.toggleAutoplay() },
                )
            }

            // Hamburger Menu Drawer Overlay (260.dp)
            CubicHamburgerDrawer(
                visible = isDrawerOpen,
                displayName = appDisplayName,
                activeThemeMode = themeMode,
                totalTracksCount = tracks.size,
                onDismiss = { isDrawerOpen = false },
                onNavigateHome = {
                    overlayRoute = CubicOverlayRoute.NONE
                    selectedTab = CubicTab.QUICK_PICKS
                },
                onOpenHistory = { overlayRoute = CubicOverlayRoute.HISTORY },
                onOpenStatistics = { overlayRoute = CubicOverlayRoute.STATISTICS },
                onOpenRewind = { showRewindDialog = true },
                onOpenRescueDiagnostics = { showRescueDialog = true },
                onOpenExperienceSwitcher = { showExperiencePicker = true },
                onOpenSettings = { overlayRoute = CubicOverlayRoute.SETTINGS },
                onOpenFeaturesHub = { showFeaturesHubDialog = true },
                onOpenCustomization = { showCustomizationSheet = true },
                onOpenDualDeck = { showDualDeckSheet = true },
                onOpenEqualizer = { showEqDialog = true },
                eightDActive = dspState.eightDEnabled,
                deckBPlaying = dualDeckState.deckBPlaying,
            )
        }

        // Shared Dialogs & Sheets
        if (showQueueFromMini) {
            CubicQueueDialog(
                queueItems = playback.queue,
                currentIndex = playback.currentIndex,
                onlineUpNext = onlineUpNext,
                autoplayEnabled = autoplayEnabled,
                onPlayIndex = { viewModel.playback.playQueueIndex(it) },
                onMoveItem = { f, t -> viewModel.moveQueueItem(f, t) },
                onRemoveItem = { viewModel.playback.removeQueueItem(it) },
                onClearQueue = { viewModel.playback.clearQueue() },
                onToggleAutoplay = { viewModel.toggleAutoplay() },
                onDismiss = { showQueueFromMini = false },
            )
        }

        if (showSnakeDialog) {
            SnakeMiniGameDialog(onDismiss = { showSnakeDialog = false })
        }

        if (showRescueDialog) {
            val runtimeLogs by viewModel.diagnosticsLogs.collectAsStateWithLifecycle()
            RescueDiagnosticsDialog(
                logs = runtimeLogs + diagnosticLogs.toList(),
                backupJson = rescueBackupJson,
                onDismiss = { showRescueDialog = false },
                onClearLogs = {
                    diagnosticLogs.clear()
                    viewModel.clearDiagnosticsLogs()
                },
            )
        }

        if (showRewindDialog) {
            val sharedSlides = remember(rewindSlides, listeningStats) {
                rewindSlides.toSharedRewindSlides(listeningStats)
            }
            RewindStoryDeckDialog(
                slides = sharedSlides,
                onDismiss = { showRewindDialog = false },
                onShareSummary = { slide ->
                    copyToClipboard(context, "Cubic Rewind", "${slide.headline}: ${slide.metricValue} — ${slide.caption}")
                },
            )
        }

        if (showExperiencePicker) {
            ExperiencePickerSheet(
                currentExperienceId = selectedExperience.name,
                onApplyAndRestart = { id ->
                    showExperiencePicker = false
                    val nextExp = AppExperience.fromId(id)
                    viewModel.switchExperience(nextExp, activity = activity, restartImmediately = true)
                },
                onDismiss = { showExperiencePicker = false },
            )
        }

        if (showEqDialog) {
            val eqState = remember(dspState, sleepTimerRemainingMs) {
                dspState.toSharedEqState(sleepTimerRemainingMs)
            }
            EqualizerAndSignalDialog(
                state = eqState,
                onStateChange = { updated ->
                    applySharedEqStateToViewModel(viewModel, eqState, updated)
                },
                onOpenSignalPath = {
                    showEqDialog = false
                    viewModel.refreshAudioRoute()
                    showSignalPathDialog = true
                },
                onOpenDualDeck = {
                    showEqDialog = false
                    showDualDeckSheet = true
                },
                onDismiss = { showEqDialog = false },
            )
        }

        if (showDualDeckSheet) {
            CubicDualDeckHost(
                viewModel = viewModel,
                dualDeckState = dualDeckState,
                currentTrack = currentTrack,
                isDeckAPlayingFallback = playback.isPlaying,
                durationMsFallback = playback.durationMs,
                progressFallback = progress,
                tracks = tracks,
                onlineResults = onlineResults,
                onlineRecommendations = onlineRecommendations,
                onDismiss = { showDualDeckSheet = false },
            )
        }

        if (showCustomizationSheet) {
            CubicCustomizationHost(
                viewModel = viewModel,
                selectedExperience = selectedExperience,
                uiPrefs = uiPrefs,
                themeSettings = themeSettings,
                activity = activity,
                onOpenExperiencePicker = {
                    showCustomizationSheet = false
                    showExperiencePicker = true
                },
                onDismiss = { showCustomizationSheet = false },
            )
        }

        transcriptDialogEpisodeTitle?.let { epTitle ->
            EpisodeTranscriptReaderDialog(
                episodeTitle = epTitle,
                transcript = activeEpisodeTranscript,
                isDownloading = isDownloadingTranscript,
                onDownloadTranscript = {
                    activePodcastEpisode?.let { ep ->
                        viewModel.downloadEpisodeTranscriptAndTranslation(ep, translateToLang = "ar")
                    }
                },
                onDismiss = { transcriptDialogEpisodeTitle = null },
            )
        }

        if (showFeaturesHubDialog) {
            UnifiedFeaturesHubDialog(
                onOpenDualDeck = {
                    showFeaturesHubDialog = false
                    showDualDeckSheet = true
                },
                onOpenEqualizerAnd8D = {
                    showFeaturesHubDialog = false
                    showEqDialog = true
                },
                onOpenSignalPath = {
                    showFeaturesHubDialog = false
                    viewModel.refreshAudioRoute()
                    showSignalPathDialog = true
                },
                onOpenStatsAndRewind = {
                    showFeaturesHubDialog = false
                    showRewindDialog = true
                },
                onOpenSmartPlaylists = {
                    showFeaturesHubDialog = false
                    overlayRoute = CubicOverlayRoute.NONE
                    selectedTab = CubicTab.PLAYLISTS
                },
                onOpenPlaylistPortability = {
                    showFeaturesHubDialog = false
                    overlayRoute = CubicOverlayRoute.NONE
                    selectedTab = CubicTab.EXPORTIFY
                },
                onOpenLyricsEditorAndShare = {
                    showFeaturesHubDialog = false
                    isPlayerExpanded = true
                },
                onOpenSnakeMiniGame = {
                    showFeaturesHubDialog = false
                    showSnakeDialog = true
                },
                onOpenRescueDiagnostics = {
                    showFeaturesHubDialog = false
                    showRescueDialog = true
                },
                onOpenCustomization = {
                    showFeaturesHubDialog = false
                    showCustomizationSheet = true
                },
                activeExperienceTitle = selectedExperience.title,
                eightDActive = dspState.eightDEnabled,
                deckBPlaying = dualDeckState.deckBPlaying,
                onDismiss = { showFeaturesHubDialog = false },
            )
        }

        if (showSignalPathDialog) {
            val snapshot = remember(dspState, signalPathStages, currentTrack) {
                buildSignalPathSnapshot(dspState, signalPathStages, currentTrack?.mimeType)
            }
            SignalPathDialog(
                snapshot = snapshot,
                onDismiss = { showSignalPathDialog = false },
            )
        }
    }
}

@Composable
private fun CubicDualDeckHost(
    viewModel: MainViewModel,
    dualDeckState: dev.auralis.studio.audio.DualDeckRuntimeState,
    currentTrack: dev.auralis.studio.core.model.Track?,
    isDeckAPlayingFallback: Boolean,
    durationMsFallback: Long,
    progressFallback: Float,
    tracks: List<dev.auralis.studio.core.model.Track>,
    onlineResults: List<dev.auralis.studio.online.CanonicalRecording>,
    onlineRecommendations: List<dev.auralis.studio.online.CanonicalRecording>,
    onDismiss: () -> Unit,
) {
    val deckAProgress = if (dualDeckState.deckADurationMs > 0L) {
        (dualDeckState.deckAPositionMs.toFloat() / dualDeckState.deckADurationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        progressFallback
    }
    val deckBProgress = if (dualDeckState.deckBDurationMs > 0L) {
        (dualDeckState.deckBPositionMs.toFloat() / dualDeckState.deckBDurationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val dualMixState = DualDeckMixState(
        deckA = DjDeckState(
            label = "DECK A",
            title = dualDeckState.deckATitle.ifBlank { currentTrack?.title.orEmpty() },
            artist = dualDeckState.deckAArtist.ifBlank { currentTrack?.artist.orEmpty() },
            artworkUri = dualDeckState.deckAArtworkUri ?: currentTrack?.artworkUri,
            progress = deckAProgress,
            isPlaying = dualDeckState.deckAPlaying || isDeckAPlayingFallback,
            volume = dualDeckState.deckAVolume,
            positionMs = dualDeckState.deckAPositionMs,
            durationMs = dualDeckState.deckADurationMs,
        ),
        deckB = DjDeckState(
            label = "DECK B",
            title = dualDeckState.deckBTitle.ifBlank { "Tap to load Deck B" },
            artist = dualDeckState.deckBArtist,
            artworkUri = dualDeckState.deckBArtworkUri,
            progress = deckBProgress,
            isPlaying = dualDeckState.deckBPlaying,
            volume = dualDeckState.deckBVolume,
            positionMs = dualDeckState.deckBPositionMs,
            durationMs = dualDeckState.deckBDurationMs,
        ),
        crossfader = dualDeckState.crossfader,
        deckBLoading = dualDeckState.deckBLoading,
        deckBError = dualDeckState.deckBError,
        deckAVolume = dualDeckState.deckAVolume,
        deckBVolume = dualDeckState.deckBVolume,
    )
    DualDeckMixSheet(
        state = dualMixState,
        onStateChange = { updated ->
            if (updated.crossfader != dualDeckState.crossfader) {
                viewModel.setDualDeckCrossfader(updated.crossfader)
            }
            if (updated.deckAVolume != dualDeckState.deckAVolume || updated.deckBVolume != dualDeckState.deckBVolume) {
                viewModel.setDualDeckVolumes(updated.deckAVolume, updated.deckBVolume)
            }
        },
        onToggleDeckAPlay = { viewModel.playback.playPause() },
        onToggleDeckBPlay = { viewModel.toggleDualDeckBPlay() },
        availableTracks = tracks,
        onlineTracks = remember(onlineResults, onlineRecommendations) {
            (onlineResults + onlineRecommendations).distinctBy { it.recordingIdentity }
        },
        onSelectDeckBTrack = { track -> viewModel.loadDualDeckBTrack(track) },
        onSelectDeckBOnlineTrack = { rec -> viewModel.loadDualDeckBTrack(rec) },
        onSeekDeckA = { frac ->
            val dur = durationMsFallback.takeIf { it > 0L } ?: dualDeckState.deckADurationMs
            if (dur > 0L) viewModel.seekTo((frac * dur).toLong())
        },
        onSeekDeckB = { frac -> viewModel.seekDualDeckB(frac) },
        onDeckAVolumeChange = { vol -> viewModel.setDualDeckVolumes(vol, dualDeckState.deckBVolume) },
        onDeckBVolumeChange = { vol -> viewModel.setDualDeckVolumes(dualDeckState.deckAVolume, vol) },
        onCrossfaderChange = { cf -> viewModel.setDualDeckCrossfader(cf) },
        onStopDeckB = { viewModel.stopDualDeckB() },
        onDismiss = onDismiss,
    )
}

@Composable
private fun CubicCustomizationHost(
    viewModel: MainViewModel,
    selectedExperience: AppExperience,
    uiPrefs: dev.auralis.studio.core.model.ExperienceUiPreferences,
    themeSettings: dev.auralis.studio.core.model.ThemeSettings,
    activity: android.app.Activity?,
    onOpenExperiencePicker: () -> Unit,
    onDismiss: () -> Unit,
) {
    val customState = remember(selectedExperience, uiPrefs, themeSettings) {
        UnifiedCustomizationState(
            activeExperienceId = selectedExperience.name,
            playerShape = when (uiPrefs.playerSurfaceMode) {
                PlayerSurfaceMode.STANDARD -> UnifiedPlayerShape.STANDARD
                PlayerSurfaceMode.VINYL -> UnifiedPlayerShape.VINYL
                PlayerSurfaceMode.LIQUID_ARC -> UnifiedPlayerShape.LIQUID_ARC
                PlayerSurfaceMode.RING -> UnifiedPlayerShape.RING
                PlayerSurfaceMode.CASSETTE -> UnifiedPlayerShape.CASSETTE
                PlayerSurfaceMode.SCROLLABLE -> UnifiedPlayerShape.SCROLLABLE
            },
            seekbarStyle = SeekbarStyle.entries.firstOrNull { it.name.equals(uiPrefs.seekbarStyle, true) }
                ?: uiPrefs.cubicSeekbarType.toSharedSeekbarStyle(),
            lyricsStyle = when (uiPrefs.lyricsStyle) {
                LastWaveLyricsStyle.DEFAULT -> UnifiedLyricsStyle.DEFAULT
                LastWaveLyricsStyle.FLOW -> UnifiedLyricsStyle.FLOW
                LastWaveLyricsStyle.HALO -> UnifiedLyricsStyle.HALO
                LastWaveLyricsStyle.SWEPT -> UnifiedLyricsStyle.SWEPT
            },
            lyricsFontScale = uiPrefs.lyricsFontScale,
            backdropShader = BackdropShaderStyle.entries.firstOrNull { it.name.equals(uiPrefs.backdropStyle, true) }
                ?: (uiPrefs.cubicAnimatedShader.toBackdropStyle() ?: BackdropShaderStyle.ArtworkMesh),
            appearanceMode = themeSettings.appearance,
            dynamicAlbumArtColors = themeSettings.style == ThemeStyle.DYNAMIC_ART,
            accentColorArgb = themeSettings.accentArgb,
            cornerStyle = themeSettings.cornerStyle,
        )
    }
    UnifiedCustomizationSheet(
        state = customState,
        onStateChange = { next ->
            val surfaceMode = when (next.playerShape) {
                UnifiedPlayerShape.STANDARD -> PlayerSurfaceMode.STANDARD
                UnifiedPlayerShape.VINYL -> PlayerSurfaceMode.VINYL
                UnifiedPlayerShape.LIQUID_ARC -> PlayerSurfaceMode.LIQUID_ARC
                UnifiedPlayerShape.RING -> PlayerSurfaceMode.RING
                UnifiedPlayerShape.CASSETTE -> PlayerSurfaceMode.CASSETTE
                UnifiedPlayerShape.SCROLLABLE -> PlayerSurfaceMode.SCROLLABLE
            }
            if (surfaceMode != uiPrefs.playerSurfaceMode) {
                viewModel.updateUnifiedPlayerSurface(surfaceMode)
            }
            if (!next.seekbarStyle.name.equals(uiPrefs.seekbarStyle, true)) {
                viewModel.updateUnifiedSeekbarStyle(next.seekbarStyle.name)
            }
            val mappedLyrics = when (next.lyricsStyle) {
                UnifiedLyricsStyle.DEFAULT -> LastWaveLyricsStyle.DEFAULT
                UnifiedLyricsStyle.FLOW -> LastWaveLyricsStyle.FLOW
                UnifiedLyricsStyle.HALO -> LastWaveLyricsStyle.HALO
                UnifiedLyricsStyle.SWEPT -> LastWaveLyricsStyle.SWEPT
            }
            if (mappedLyrics != uiPrefs.lyricsStyle) {
                viewModel.updateUnifiedLyricsStyle(mappedLyrics)
            }
            if (next.lyricsFontScale != uiPrefs.lyricsFontScale) {
                viewModel.updateExperienceUiPrefs { it.copy(lyricsFontScale = next.lyricsFontScale) }
            }
            if (!next.backdropShader.name.equals(uiPrefs.backdropStyle, true)) {
                viewModel.updateUnifiedBackdropStyle(next.backdropShader.name)
            }
            viewModel.updateThemeSettings { curr ->
                curr.copy(
                    appearance = next.appearanceMode,
                    style = if (next.dynamicAlbumArtColors) ThemeStyle.DYNAMIC_ART else ThemeStyle.GLASS,
                    accentArgb = next.accentColorArgb,
                    cornerStyle = next.cornerStyle,
                )
            }
        },
        onApplyExperienceRestart = { id ->
            onDismiss()
            val nextExp = AppExperience.fromId(id)
            viewModel.switchExperience(nextExp, activity = activity, restartImmediately = true)
        },
        onOpenExperiencePicker = onOpenExperiencePicker,
        onDismiss = onDismiss,
    )
}

private fun AudioDspState.toSharedEqState(sleepRemainingMs: Long?): EqualizerControlState {
    val reverb = ReverbPresetOption.entries.getOrElse(reverbPreset) { ReverbPresetOption.NONE }
    val presetId = when {
        eqPresetName.equals("Flat", true) -> "flat"
        eqPresetName.contains("Bass", true) -> "bass_boost"
        eqPresetName.contains("Vocal", true) -> "vocal"
        eqPresetName.contains("Electronic", true) -> "electronic"
        eqPresetName.contains("Rock", true) -> "rock"
        eqPresetName.contains("Acoustic", true) -> "acoustic"
        eqPresetName.contains("Jazz", true) -> "jazz"
        eqPresetName.contains("Night", true) -> "late_night"
        else -> "custom"
    }
    return EqualizerControlState(
        enabled = eqEnabled,
        bandCount = bandLevelsDb.size,
        bandsDb = bandLevelsDb,
        activePresetId = presetId,
        tonePadX = (tonePadX * 5f).roundToInt().coerceIn(-5, 5),
        tonePadY = (tonePadY * 5f).roundToInt().coerceIn(-5, 5),
        bassBoost = (bassBoostStrength / 1000f).coerceIn(0f, 1f),
        reverbPreset = reverb,
        loudness = (loudnessGainMb / 1500f).coerceIn(0f, 1f),
        balance = balanceLR,
        speed = speed,
        pitchSemitones = PitchMath.factorToSemitones(pitch).coerceIn(-12f, 12f),
        crossfadeSeconds = crossfadeSeconds.toFloat(),
        skipSilence = skipSilenceEnabled,
        sleepTimerMinutes = sleepRemainingMs?.let { ((it + 59_999L) / 60_000L).toInt() },
        sleepAfterCurrentTrack = sleepAfterCurrentTrack,
        eightDEnabled = eightDEnabled,
        eightDSpeedHz = eightDSpeed,
        eightDDepth = eightDDepth,
        eightDRoomWarmth = eightDRoomWarmth,
    )
}

private fun applySharedEqStateToViewModel(
    viewModel: MainViewModel,
    prev: EqualizerControlState,
    next: EqualizerControlState,
) {
    if (prev.enabled != next.enabled) viewModel.updateDspEqEnabled(next.enabled)
    if (prev.bandsDb != next.bandsDb || prev.activePresetId != next.activePresetId) {
        viewModel.updateDspBandLevels(next.bandsDb, next.activePresetId)
    }
    if (prev.tonePadX != next.tonePadX || prev.tonePadY != next.tonePadY) {
        viewModel.updateDspTonePad(next.tonePadX / 5f, next.tonePadY / 5f)
    }
    if (prev.bassBoost != next.bassBoost) {
        viewModel.updateDspBassBoost((next.bassBoost * 1000f).roundToInt())
    }
    if (prev.reverbPreset != next.reverbPreset) {
        viewModel.updateDspReverbPreset(next.reverbPreset.ordinal)
    }
    if (prev.loudness != next.loudness) {
        viewModel.updateDspLoudness((next.loudness * 1500f).roundToInt())
    }
    if (prev.balance != next.balance) viewModel.updateDspBalance(next.balance)
    if (prev.speed != next.speed) viewModel.updateDspSpeed(next.speed)
    if (prev.pitchSemitones != next.pitchSemitones) {
        viewModel.updateDspPitch(PitchMath.semitonesToFactor(next.pitchSemitones))
    }
    if (prev.crossfadeSeconds != next.crossfadeSeconds) {
        viewModel.updateDspCrossfadeSeconds(next.crossfadeSeconds.roundToInt())
    }
    if (prev.skipSilence != next.skipSilence) viewModel.updateDspSkipSilence(next.skipSilence)
    if (prev.sleepAfterCurrentTrack != next.sleepAfterCurrentTrack && next.sleepAfterCurrentTrack) {
        viewModel.startSleepTimerEndOfTrack()
    } else if (prev.sleepTimerMinutes != next.sleepTimerMinutes) {
        val mins = next.sleepTimerMinutes
        if (mins == null || mins <= 0) viewModel.cancelSleepTimer()
        else viewModel.startSleepTimer(mins)
    }
    if (prev.eightDEnabled != next.eightDEnabled) viewModel.updateDspEightDEnabled(next.eightDEnabled)
    if (prev.eightDSpeedHz != next.eightDSpeedHz) viewModel.updateDspEightDSpeed(next.eightDSpeedHz)
    if (prev.eightDDepth != next.eightDDepth) viewModel.updateDspEightDDepth(next.eightDDepth)
    if (prev.eightDRoomWarmth != next.eightDRoomWarmth) viewModel.updateDspEightDRoomWarmth(next.eightDRoomWarmth)
}

private fun buildSignalPathSnapshot(
    dsp: AudioDspState,
    stages: List<AudioSignalPathStage>,
    mimeType: String?,
): SignalPathSnapshot {
    val verdict = when {
        !dsp.eqEnabled && dsp.bassBoostStrength == 0 && dsp.reverbPreset == 0 && dsp.speed == 1f ->
            SignalVerdict.DIRECT
        dsp.eqEnabled || dsp.bassBoostStrength > 0 || dsp.spatialEnabled ->
            SignalVerdict.ENHANCED
        else -> SignalVerdict.BIT_PERFECT
    }
    val dspDetail = stages.firstOrNull { it.stageName.contains("DSP", true) }?.detail
        ?: if (dsp.eqEnabled) "10-Band EQ (${dsp.eqPresetName})" else "Pure Bypass"
    return SignalPathSnapshot(
        verdict = verdict,
        sourceCodec = mimeType ?: "PCM / AAC / Opus",
        sourceSampleRateHz = dsp.sampleRateHz,
        sourceBitDepth = dsp.bitDepth,
        dspEnabled = dsp.eqEnabled || dsp.bassBoostStrength > 0,
        dspSummary = dspDetail,
        outputDevice = dsp.outputRouteLabel,
        outputSampleRateHz = dsp.sampleRateHz,
        outputBitDepth = dsp.bitDepth,
    )
}
