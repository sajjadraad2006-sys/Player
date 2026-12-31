package dev.auralis.studio.ui.experience.lastwave

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.auralis.studio.core.model.AppExperience
import dev.auralis.studio.core.model.LastWaveLyricsStyle
import dev.auralis.studio.core.model.LastWaveNavMode
import dev.auralis.studio.core.model.PlayerSurfaceMode
import dev.auralis.studio.core.model.ThemeStyle
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.ui.MainViewModel
import dev.auralis.studio.ui.experience.shared.BackdropShaderStyle
import dev.auralis.studio.ui.experience.shared.DjDeckState
import dev.auralis.studio.ui.experience.shared.DualDeckMixSheet
import dev.auralis.studio.ui.experience.shared.DualDeckMixState
import dev.auralis.studio.ui.experience.shared.EqPresetOption
import dev.auralis.studio.ui.experience.shared.EpisodeTranscriptReaderDialog
import dev.auralis.studio.ui.experience.shared.EqualizerAndSignalDialog
import dev.auralis.studio.ui.experience.shared.EqualizerControlState
import dev.auralis.studio.ui.experience.shared.ExperiencePickerSheet
import dev.auralis.studio.ui.experience.shared.PodcastsAndAudiobooksHub
import dev.auralis.studio.ui.experience.shared.SpotifyDiscoverySection
import dev.auralis.studio.ui.experience.shared.ReverbPresetOption
import dev.auralis.studio.ui.experience.shared.RewindStoryDeckDialog
import dev.auralis.studio.ui.experience.shared.RewindStorySlide as SharedRewindSlide
import dev.auralis.studio.ui.experience.shared.SeekbarStyle
import dev.auralis.studio.ui.experience.shared.SignalPathDialog
import dev.auralis.studio.ui.experience.shared.SignalPathSnapshot
import dev.auralis.studio.ui.experience.shared.SignalVerdict
import dev.auralis.studio.ui.experience.shared.UnifiedCustomizationSheet
import dev.auralis.studio.ui.experience.shared.UnifiedCustomizationState
import dev.auralis.studio.ui.experience.shared.UnifiedFeaturesHubDialog
import dev.auralis.studio.ui.experience.shared.UnifiedLyricsStyle
import dev.auralis.studio.ui.experience.shared.UnifiedPlayerShape
import dev.auralis.studio.ui.experience.shared.rememberArtworkVisualPalette
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private enum class LastWaveOverlay {
    NONE,
    SEARCH,
    SETTINGS,
}

@Composable
fun LastWaveExperienceRoot(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()

    val selectedExperience by viewModel.selectedExperience.collectAsStateWithLifecycle()
    val uiPrefs by viewModel.experienceUiPrefs.collectAsStateWithLifecycle()
    val themeSettings by viewModel.themeSettings.collectAsStateWithLifecycle()
    val homeLayout by viewModel.homeLayoutSettings.collectAsStateWithLifecycle()
    val appDisplayName by viewModel.appDisplayName.collectAsStateWithLifecycle()

    val tracks by viewModel.tracks.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val historyUris by viewModel.historyUris.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val currentTrack by viewModel.currentPlayingTrack.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val audioDspState by viewModel.audioDspState.collectAsStateWithLifecycle()
    val signalStages by viewModel.audioSignalPath.collectAsStateWithLifecycle()
    val sleepTimerRemainingMs by viewModel.sleepTimerRemainingMs.collectAsStateWithLifecycle()

    val listeningStats by viewModel.listeningStats.collectAsStateWithLifecycle()
    val rewindSlides by viewModel.rewindSlides.collectAsStateWithLifecycle()
    val smartPresets by viewModel.smartPlaylistPresets.collectAsStateWithLifecycle()
    val offlineRecommendations by viewModel.offlineRecommendations.collectAsStateWithLifecycle()
    val onlineRecommendations by viewModel.onlineRecommendations.collectAsStateWithLifecycle()
    val isLoadingRecommendations by viewModel.isLoadingRecommendations.collectAsStateWithLifecycle()
    val dualDeckRuntimeState by viewModel.dualDeckState.collectAsStateWithLifecycle()
    val autoplayEnabled by viewModel.autoplayEnabled.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val onlineResults by viewModel.onlineResults.collectAsStateWithLifecycle()
    val isSearchingOnline by viewModel.isSearchingOnline.collectAsStateWithLifecycle()
    val hasMoreOnline by viewModel.hasMoreOnline.collectAsStateWithLifecycle()
    val onlinePlaylists by viewModel.onlinePlaylistResults.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()

    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val downloadQuality by viewModel.downloadQuality.collectAsStateWithLifecycle()
    val downloadFolderLocation by viewModel.downloadFolderLocation.collectAsStateWithLifecycle()
    val musicFolders by viewModel.musicFolders.collectAsStateWithLifecycle()
    val minimumDuration by viewModel.minimumTrackDuration.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()

    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val lyricsCandidates by viewModel.lyricsCandidates.collectAsStateWithLifecycle()
    val isSearchingLyricsCandidates by viewModel.isSearchingLyricsCandidates.collectAsStateWithLifecycle()
    val youtubeLyricsTranslation by viewModel.youtubeLyricsTranslation.collectAsStateWithLifecycle()

    val videoComments by viewModel.videoComments.collectAsStateWithLifecycle()
    val isLoadingComments by viewModel.isLoadingVideoComments.collectAsStateWithLifecycle()
    val sharedUrlResolution by viewModel.sharedUrlResolution.collectAsStateWithLifecycle()
    val isResolvingSharedUrl by viewModel.isResolvingSharedUrl.collectAsStateWithLifecycle()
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
    var lastWavePodcastMode by rememberSaveable { mutableStateOf(false) }
    var transcriptDialogEpisodeTitle by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(lastWavePodcastMode) {
        if (lastWavePodcastMode && podcastEpisodes.isEmpty()) {
            viewModel.loadPersonalizedPodcasts()
        }
    }
    LaunchedEffect(tracks.size) {
        if (tracks.isNotEmpty() && discoveryFeed.dailyMixes.isEmpty()) {
            viewModel.refreshDiscoveryFeed()
        }
    }

    // Persistent LastWave UI preferences (accent preset + backdrop shader)
    val lwPrefs = remember { context.getSharedPreferences("lastwave_ui_prefs", Context.MODE_PRIVATE) }
    var accentPreset by remember {
        val savedId = lwPrefs.getString("accent_preset", null)
        val initial = LastWaveAccentPreset.entries.firstOrNull { it.id == savedId }
            ?: if (uiPrefs.lastwaveSignatureTheme) LastWaveAccentPreset.SIGNATURE
            else LastWaveAccentPreset.fromAccentArgb(themeSettings.accentArgb, uiPrefs.lastwaveSignatureTheme)
        mutableStateOf(initial)
    }
    var shaderStyle by remember {
        val savedShader = lwPrefs.getString("player_shader", BackdropShaderStyle.FluidWave.name)
        mutableStateOf(
            BackdropShaderStyle.entries.firstOrNull { it.name == savedShader }
                ?: BackdropShaderStyle.FluidWave,
        )
    }

    val artworkPalette = rememberArtworkVisualPalette(currentTrack?.artworkUri)

    // Permissions check
    fun hasAudioPermissionNow(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    var audioPermissionGranted by remember { mutableStateOf(hasAudioPermissionNow()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = hasAudioPermissionNow()
                if (now && !audioPermissionGranted) viewModel.refreshLibrary()
                audioPermissionGranted = now
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        audioPermissionGranted = granted
        if (granted) viewModel.refreshLibrary()
    }

    // Navigation & Overlay states
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { LastWaveTab.entries.size })
    var overlay by rememberSaveable { mutableStateOf(LastWaveOverlay.NONE) }
    var playerVisible by rememberSaveable { mutableStateOf(false) }

    var showQuickActions by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showExperiencePicker by remember { mutableStateOf(false) }
    var showLinkResolver by remember { mutableStateOf(false) }
    var showRewindFromHeader by remember { mutableStateOf(false) }
    var showPortabilitySheet by remember { mutableStateOf(false) }
    var showRootFeaturesHub by remember { mutableStateOf(false) }
    var showRootCustomization by remember { mutableStateOf(false) }
    var showRootDualDeck by remember { mutableStateOf(false) }
    var showRootEq8D by remember { mutableStateOf(false) }
    var showRootSignalPath by remember { mutableStateOf(false) }
    var contextMenuTrack by remember { mutableStateOf<Track?>(null) }
    var playlistPickerTrack by remember { mutableStateOf<Track?>(null) }

    BackHandler(enabled = playerVisible || overlay != LastWaveOverlay.NONE || pagerState.currentPage != 0) {
        when {
            playerVisible -> playerVisible = false
            overlay != LastWaveOverlay.NONE -> overlay = LastWaveOverlay.NONE
            pagerState.currentPage != 0 -> scope.launch { pagerState.animateScrollToPage(0) }
        }
    }

    val durationMs = playbackState.durationMs.coerceAtLeast(currentTrack?.durationMs ?: 0L).coerceAtLeast(1L)
    val playbackProgress = (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

    LastWaveExpressiveTheme(
        themeSettings = themeSettings,
        isSignatureTheme = uiPrefs.lastwaveSignatureTheme,
        accentPreset = accentPreset,
        artworkPalette = artworkPalette,
    ) {
        val selectedTab = LastWaveTab.entries[pagerState.currentPage.coerceIn(0, LastWaveTab.entries.lastIndex)]
        val isLiked = currentTrack?.uri?.let { it in favorites } == true

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (overlay == LastWaveOverlay.NONE) {
                    ExpressiveHeader(
                        brandTitle = appDisplayName.ifBlank { "LastWave" },
                        subtitle = timeOfDayGreeting(),
                        sleepTimerRemainingMs = sleepTimerRemainingMs,
                        onOpenSearch = { overlay = LastWaveOverlay.SEARCH },
                        onVoiceOrRecognize = { spoken ->
                            if (!spoken.isNullOrBlank()) {
                                viewModel.searchQuery.value = spoken
                                viewModel.searchOnline(spoken)
                                overlay = LastWaveOverlay.SEARCH
                            }
                        },
                        onOpenSleepTimer = { showSleepTimerDialog = true },
                        onOpenQuickActions = { showQuickActions = true },
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AnimatedContent(
                        targetState = overlay,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                        label = "lastwaveOverlay",
                    ) { activeOverlay ->
                        when (activeOverlay) {
                            LastWaveOverlay.SEARCH -> {
                                LastWaveSearchScreen(
                                    localQuery = searchQuery,
                                    localResults = searchResults,
                                    onlineResults = onlineResults,
                                    onlinePlaylists = onlinePlaylists,
                                    isSearchingOnline = isSearchingOnline,
                                    hasMoreOnline = hasMoreOnline,
                                    recentSearches = recentSearches,
                                    favorites = favorites,
                                    currentTrackUri = currentTrack?.uri,
                                    onQueryChange = { q ->
                                        viewModel.searchQuery.value = q
                                        viewModel.searchOnline(q)
                                        viewModel.searchOnlinePlaylists(q)
                                    },
                                    onCommitSearch = { viewModel.commitSearch(it) },
                                    onRemoveRecent = { viewModel.removeRecentSearch(it) },
                                    onClearRecent = { viewModel.clearRecentSearches() },
                                    onLoadMoreOnline = { viewModel.loadMoreOnlineResults() },
                                    onPlayLocal = { t, q ->
                                        viewModel.playback.play(t, q)
                                        playerVisible = true
                                    },
                                    onPlayOnline = { rec ->
                                        viewModel.playOnlineTrack(rec)
                                        playerVisible = true
                                    },
                                    onDownloadOnline = { viewModel.downloadOnlineTrack(it) },
                                    onPlayOnlinePlaylist = { pl ->
                                        viewModel.playOnlinePlaylist(pl)
                                        playerVisible = true
                                    },
                                    onTrackMore = { contextMenuTrack = it },
                                    onClose = { overlay = LastWaveOverlay.NONE },
                                )
                            }

                            LastWaveOverlay.SETTINGS -> {
                                LastWaveSettingsScreen(
                                    selectedExperience = selectedExperience,
                                    appDisplayName = appDisplayName,
                                    themeSettings = themeSettings,
                                    uiPrefs = uiPrefs,
                                    homeLayout = homeLayout,
                                    accentPreset = accentPreset,
                                    shaderStyle = shaderStyle,
                                    dspState = audioDspState,
                                    musicFolders = musicFolders,
                                    minimumTrackDurationMs = minimumDuration,
                                    downloadQuality = downloadQuality,
                                    downloadFolderLocation = downloadFolderLocation,
                                    youtubeLyricsTranslation = youtubeLyricsTranslation,
                                    onBack = { overlay = LastWaveOverlay.NONE },
                                    onSetDisplayName = { viewModel.setAppDisplayName(it) },
                                    onSwitchExperience = { exp ->
                                        viewModel.switchExperience(exp, activity, restartImmediately = activity != null)
                                    },
                                    onUpdateTheme = { viewModel.updateTheme(it) },
                                    onSelectAccentPreset = { preset ->
                                        accentPreset = preset
                                        lwPrefs.edit().putString("accent_preset", preset.id).apply()
                                    },
                                    onUpdateUiPrefs = { viewModel.updateExperienceUiPrefs(it) },
                                    onUpdateHomeLayout = { viewModel.updateHomeLayout(it) },
                                    onChangeShaderStyle = { st ->
                                        shaderStyle = st
                                        lwPrefs.edit().putString("player_shader", st.name).apply()
                                    },
                                    onUpdateDspState = { next -> viewModel.updateDspState { next } },
                                    onResetAllDsp = { viewModel.resetAllDsp() },
                                    onAddMusicFolder = { viewModel.addMusicFolder(it) },
                                    onRemoveMusicFolder = { viewModel.removeMusicFolder(it) },
                                    onSetMinimumDuration = { viewModel.setMinimumTrackDuration(it) },
                                    onRefreshLibrary = { viewModel.refreshLibrary() },
                                    onSetDownloadQuality = { viewModel.setDownloadQuality(it) },
                                    onResetDownloadLocation = { viewModel.resetDownloadLocation() },
                                    onRepairMetadata = { viewModel.repairPlaceholderMetadata() },
                                    onSetYoutubeLyricsTranslation = { viewModel.setYoutubeLyricsTranslation(it) },
                                    geminiApiKey = viewModel.geminiApiKey.collectAsStateWithLifecycle().value,
                                    onSetGeminiApiKey = viewModel::setGeminiApiKey,
                                    onRestoreMissingCovers = viewModel::restoreMissingCovers,
                                    onExportPersonalBackup = viewModel::exportPersonalBackup,
                                    onImportPersonalBackup = viewModel::importPersonalBackup,
                                    runtimeLogs = viewModel.diagnosticsLogs.collectAsStateWithLifecycle().value,
                                    onClearRuntimeLogs = viewModel::clearDiagnosticsLogs,
                                    onExportFullBackup = { viewModel.exportFullBackupJson() },
                                    onRestoreBackupJson = { raw -> viewModel.importPlaylist(raw, "Restored Backup", null) },
                                    onOpenPortability = { showPortabilitySheet = true },
                                    onOpenDualDeck = { showRootDualDeck = true },
                                    onOpenEqualizerAnd8D = { showRootEq8D = true },
                                    onOpenSignalPath = { showRootSignalPath = true },
                                    onOpenStatsAndRewind = { showRewindFromHeader = true },
                                    onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
                                    deckBPlaying = dualDeckRuntimeState.deckBPlaying,
                                )
                            }

                            LastWaveOverlay.NONE -> {
                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier.fillMaxSize(),
                                ) { page ->
                                    when (LastWaveTab.entries[page]) {
                                        LastWaveTab.FEED -> {
                                            LastWaveFeedScreen(
                                                tracks = tracks,
                                                favorites = favorites,
                                                historyUris = historyUris,
                                                currentTrack = currentTrack,
                                                isPlaying = playbackState.isPlaying,
                                                autoplayEnabled = autoplayEnabled,
                                                homeLayout = homeLayout,
                                                offlineRecommendations = offlineRecommendations,
                                                onlineRecommendations = onlineRecommendations,
                                                isLoadingRecommendations = isLoadingRecommendations,
                                                smartPresets = smartPresets,
                                                moodGenreCards = viewModel.moodGenreCards,
                                                listeningStats = listeningStats,
                                                onlineResults = onlineResults,
                                                onlinePlaylists = onlinePlaylists,
                                                isSearchingOnline = isSearchingOnline,
                                                hasAudioPermission = audioPermissionGranted,
                                                onRequestPermission = {
                                                    val perm = if (Build.VERSION.SDK_INT >= 33) {
                                                        Manifest.permission.READ_MEDIA_AUDIO
                                                    } else {
                                                        Manifest.permission.READ_EXTERNAL_STORAGE
                                                    }
                                                    permissionLauncher.launch(perm)
                                                },
                                                onPlayTrack = { t, q ->
                                                    viewModel.playback.play(t, q)
                                                    playerVisible = true
                                                },
                                                onPlayOnlineTrack = { rec ->
                                                    viewModel.playOnlineTrack(rec)
                                                    playerVisible = true
                                                },
                                                onDownloadOnlineTrack = { viewModel.downloadOnlineTrack(it) },
                                                onPlayOnlinePlaylist = { pl ->
                                                    viewModel.playOnlinePlaylist(pl)
                                                    playerVisible = true
                                                },
                                                onPlaySmartPreset = { preset, shuffle ->
                                                    viewModel.generateAndPlaySmartPlaylist(preset, shuffle)
                                                    playerVisible = true
                                                },
                                                onShuffleAll = { list ->
                                                    viewModel.shuffleAll(list)
                                                    playerVisible = true
                                                },
                                                onToggleAutoplay = { viewModel.toggleAutoplay() },
                                                onRefreshOnlineRecommendations = { viewModel.refreshOnlineRecommendations() },
                                                onSearchOnline = { viewModel.searchOnline(it) },
                                                onSearchPlaylists = { viewModel.searchOnlinePlaylists(it) },
                                                onTrackMore = { contextMenuTrack = it },
                                                onOpenSearch = { overlay = LastWaveOverlay.SEARCH },
                                                isPodcastMode = lastWavePodcastMode,
                                                onSelectPodcastMode = { lastWavePodcastMode = it },
                                                podcastContent = {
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
                                                        accentColor = MaterialTheme.colorScheme.primary,
                                                        cardColor = Color.White.copy(alpha = 0.08f),
                                                        textColor = Color.White,
                                                        secondaryTextColor = Color.White.copy(alpha = 0.72f),
                                                    )
                                                },
                                                discoveryContent = {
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
                                                        accentColor = MaterialTheme.colorScheme.primary,
                                                        cardColor = Color.White.copy(alpha = 0.08f),
                                                        textColor = Color.White,
                                                        secondaryTextColor = Color.White.copy(alpha = 0.72f),
                                                    )
                                                },
                                            )
                                        }

                                        LastWaveTab.STATS -> {
                                            LastWaveStatsScreen(
                                                stats = listeningStats,
                                                rewindSlides = rewindSlides,
                                                tracks = tracks,
                                                historyUris = historyUris,
                                                favorites = favorites,
                                                currentTrackUri = currentTrack?.uri,
                                                onRefreshStats = { viewModel.refreshStatsAndSmartPlaylists() },
                                                onPlayTrack = { t, q ->
                                                    viewModel.playback.play(t, q)
                                                    playerVisible = true
                                                },
                                                onTrackMore = { contextMenuTrack = it },
                                            )
                                        }

                                        LastWaveTab.PLAYLISTS -> {
                                            LastWavePlaylistsScreen(
                                                playlists = playlists,
                                                smartPresets = smartPresets,
                                                tracks = tracks,
                                                favorites = favorites,
                                                downloads = downloads,
                                                downloadQuality = downloadQuality,
                                                downloadFolderLocation = downloadFolderLocation,
                                                musicFolders = musicFolders,
                                                currentTrackUri = currentTrack?.uri,
                                                isScanning = isScanning,
                                                observePlaylistTracks = { id -> viewModel.playlistTrackUris(id) },
                                                savedOnlineTracks = viewModel.savedOnlinePlaylistTracks.collectAsStateWithLifecycle().value,
                                                onCreatePlaylist = { viewModel.createPlaylist(it) },
                                                onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                                onRemovePlaylistTrack = { id, uri -> viewModel.removePlaylistTrack(id, uri) },
                                                onPlayTracks = { t, q ->
                                                    viewModel.playTrack(t, q)
                                                    playerVisible = true
                                                },
                                                onShuffleAll = { list ->
                                                    viewModel.shuffleAll(list)
                                                    playerVisible = true
                                                },
                                                onGenerateSmartPlaylist = { preset, shuffle ->
                                                    viewModel.generateAndPlaySmartPlaylist(preset, shuffle)
                                                    playerVisible = true
                                                },
                                                onExportPlaylist = { id, fmt -> viewModel.exportPlaylist(id, fmt) },
                                                onImportPlaylist = { raw, name, fmt -> viewModel.importPlaylist(raw, name, fmt) },
                                                onAddMusicFolder = { viewModel.addMusicFolder(it) },
                                                onRemoveMusicFolder = { viewModel.removeMusicFolder(it) },
                                                onRefreshLibrary = { viewModel.refreshLibrary() },
                                                onSetDownloadQuality = { viewModel.setDownloadQuality(it) },
                                                onCancelDownload = { viewModel.cancelDownload(it) },
                                                onDeleteDownloadedTrack = { viewModel.deleteDownloadedTrack(it) },
                                                onRepairMetadata = { viewModel.repairPlaceholderMetadata() },
                                                onTrackMore = { contextMenuTrack = it },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Navigation + MiniPlayer (when on main pager)
            if (overlay == LastWaveOverlay.NONE && !playerVisible) {
                val showFloatingOrb = uiPrefs.lastwaveFloatingOrb && currentTrack != null && uiPrefs.lastwaveNavMode != LastWaveNavMode.FLOATING_DOCK
                if (showFloatingOrb && currentTrack != null) {
                    DraggableNowPlayingButton(
                        track = currentTrack!!,
                        isPlaying = playbackState.isPlaying,
                        progress = playbackProgress,
                        onClick = { playerVisible = true },
                        onTogglePlay = { viewModel.playback.playPause() },
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .navigationBarsPadding()
                            .padding(bottom = 160.dp),
                    )
                }

                LiquidNavigationBar(
                    selectedTab = selectedTab,
                    navMode = uiPrefs.lastwaveNavMode,
                    onSelectTab = { tab ->
                        scope.launch { pagerState.animateScrollToPage(tab.ordinal) }
                    },
                    currentTrack = currentTrack,
                    isPlaying = playbackState.isPlaying,
                    progress = playbackProgress,
                    isLiked = isLiked,
                    onTogglePlay = { viewModel.playback.playPause() },
                    onNext = { viewModel.skipNext() },
                    onPrevious = { viewModel.skipPrevious() },
                    onToggleLike = { currentTrack?.uri?.let { viewModel.toggleFavorite(it) } },
                    onOpenPlayer = { playerVisible = true },
                    showMiniPlayer = currentTrack != null,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding(),
                )
            }

            // Full Player Host Overlay
            AnimatedVisibility(
                visible = playerVisible,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                LastWavePlayerHost(
                    track = currentTrack,
                    playbackState = playbackState,
                    lyricsClock = viewModel.lyricsClock,
                    artworkPalette = artworkPalette,
                    isLiked = isLiked,
                    uiPrefs = uiPrefs,
                    themeSettings = themeSettings,
                    selectedExperience = selectedExperience,
                    shaderStyle = shaderStyle,
                    audioDspState = audioDspState,
                    signalStages = signalStages,
                    dualDeckRuntimeState = dualDeckRuntimeState,
                    availableTracks = tracks,
                    onlineTracks = remember(onlineResults, onlineRecommendations) {
                        (onlineResults + onlineRecommendations).distinctBy { it.uiKey }
                    },
                    lyricsState = lyricsState,
                    lyricsCandidates = lyricsCandidates,
                    isSearchingLyricsCandidates = isSearchingLyricsCandidates,
                    sleepTimerRemainingMs = sleepTimerRemainingMs,
                    autoplayEnabled = autoplayEnabled,
                    videoComments = videoComments,
                    isLoadingComments = isLoadingComments,
                    onCollapse = { playerVisible = false },
                    onPlayPause = { viewModel.playback.playPause() },
                    onNext = { viewModel.skipNext() },
                    onPrevious = { viewModel.skipPrevious() },
                    onSeekTo = { viewModel.seekTo(it) },
                    onToggleLike = { currentTrack?.uri?.let { viewModel.toggleFavorite(it) } },
                    onToggleShuffle = { viewModel.playback.toggleShuffle() },
                    onCycleRepeat = { viewModel.playback.cycleRepeat() },
                    onUpdateUiPrefs = { viewModel.updateExperienceUiPrefs(it) },
                    onUpdateTheme = { viewModel.updateTheme(it) },
                    onSwitchExperience = { exp ->
                        viewModel.switchExperience(exp, activity, restartImmediately = activity != null)
                    },
                    onOpenExperiencePicker = { showExperiencePicker = true },
                    onChangeShaderStyle = { st ->
                        shaderStyle = st
                        lwPrefs.edit().putString("player_shader", st.name).apply()
                    },
                    onUpdateDspState = { next -> viewModel.updateDspState { next } },
                    onUpdateEightDEnabled = { viewModel.updateDspEightDEnabled(it) },
                    onUpdateEightDSpeed = { viewModel.updateDspEightDSpeed(it) },
                    onUpdateEightDDepth = { viewModel.updateDspEightDDepth(it) },
                    onUpdateEightDRoomWarmth = { viewModel.updateDspEightDRoomWarmth(it) },
                    onLoadDualDeckBTrack = { viewModel.loadDualDeckBTrack(it) },
                    onLoadDualDeckBOnlineTrack = { viewModel.loadDualDeckBTrack(it) },
                    onToggleDualDeckBPlay = { viewModel.toggleDualDeckBPlay() },
                    onSeekDualDeckB = { viewModel.seekDualDeckB(it) },
                    onSetDualDeckCrossfader = { viewModel.setDualDeckCrossfader(it) },
                    onSetDualDeckVolumes = { a, b -> viewModel.setDualDeckVolumes(a, b) },
                    onStopDualDeckB = { viewModel.stopDualDeckB() },
                    onStartSleepTimer = { viewModel.startSleepTimer(it) },
                    onEndOfTrackSleepTimer = { viewModel.startSleepTimerEndOfTrack() },
                    onCancelSleepTimer = { viewModel.cancelSleepTimer() },
                    onOpenSleepTimerDialog = { showSleepTimerDialog = true },
                    onRetryLyrics = { viewModel.retryLyrics() },
                    onRequestLyricsTranslation = { viewModel.requestLyricsTranslation() },
                    onUpdateLyricsOffset = { viewModel.updateLyricsOffset(it) },
                    onLoadLyricsCandidates = { viewModel.loadLyricsCandidates() },
                    onSelectLyricsCandidate = { viewModel.selectLyricsCandidate(it) },
                    onSearchLyricsManually = { viewModel.searchLyricsManually(it) },
                    onEditLyricsLines = { lines -> viewModel.editLyricsLines(lines) },
                    onPlayQueueIndex = { viewModel.playback.playQueueIndex(it) },
                    onMoveQueueItem = { from, to -> viewModel.moveQueueItem(from, to) },
                    onRemoveQueueItem = { viewModel.playback.removeQueueItem(it) },
                    onClearQueue = { viewModel.playback.clearQueue() },
                    onToggleAutoplay = { viewModel.toggleAutoplay() },
                    onFetchComments = { viewModel.fetchVideoComments() },
                    onAddToPlaylist = { playlistPickerTrack = it },
                )
            }
        }

        // Modals & Sheets
        if (showQuickActions) {
            LastWaveQuickActionsSheet(
                sleepTimerRemainingMs = sleepTimerRemainingMs,
                onOpenSettings = { overlay = LastWaveOverlay.SETTINGS },
                onOpenCustomization = { showRootCustomization = true },
                onOpenFeaturesHub = { showRootFeaturesHub = true },
                onOpenStats = {
                    overlay = LastWaveOverlay.NONE
                    scope.launch { pagerState.animateScrollToPage(LastWaveTab.STATS.ordinal) }
                },
                onOpenRewind = { showRewindFromHeader = true },
                onOpenSleepTimer = { showSleepTimerDialog = true },
                onOpenExperiencePicker = { showExperiencePicker = true },
                onOpenLinkResolver = { showLinkResolver = true },
                onDismiss = { showQuickActions = false },
            )
        }

        if (showSleepTimerDialog) {
            SleepTimerDialog(
                remainingMs = sleepTimerRemainingMs,
                onStartMinutes = { viewModel.startSleepTimer(it) },
                onEndOfTrack = { viewModel.startSleepTimerEndOfTrack() },
                onCancel = { viewModel.cancelSleepTimer() },
                onDismiss = { showSleepTimerDialog = false },
            )
        }

        if (showExperiencePicker) {
            ExperiencePickerSheet(
                currentExperienceId = selectedExperience.name,
                onApplyAndRestart = { selectedId ->
                    showExperiencePicker = false
                    viewModel.switchExperience(
                        AppExperience.fromId(selectedId),
                        activity,
                        restartImmediately = activity != null,
                    )
                },
                onDismiss = { showExperiencePicker = false },
            )
        }

        if (showLinkResolver) {
            SharedUrlResolverDialog(
                resolution = sharedUrlResolution,
                isResolving = isResolvingSharedUrl,
                onResolve = { url, autoPlay ->
                    viewModel.resolveSharedUrl(url, autoPlay)
                    if (autoPlay) playerVisible = true
                },
                onDismiss = { showLinkResolver = false },
            )
        }

        if (showRewindFromHeader) {
            val slides = remember(rewindSlides) {
                if (rewindSlides.isNotEmpty()) {
                    rewindSlides.map { s ->
                        SharedRewindSlide(
                            eyebrow = s.kind.name.replace('_', ' '),
                            headline = s.headline,
                            metricValue = s.primaryMetric,
                            caption = s.secondaryText,
                            gradientStart = parseHexColor(s.accentHex, Color(0xFF063E45)),
                            gradientEnd = parseHexColor(s.backgroundHex, Color(0xFF01181B)),
                        )
                    }
                } else {
                    SharedRewindSlide.sampleFromStats(dev.auralis.studio.ui.experience.shared.ListeningStatsSummary())
                }
            }
            RewindStoryDeckDialog(
                slides = slides,
                onDismiss = { showRewindFromHeader = false },
                onShareSummary = { s ->
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "LastWave Rewind · ${s.headline}: ${s.metricValue}")
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Rewind"))
                },
            )
        }

        if (showPortabilitySheet) {
            PlaylistPortabilitySheet(
                playlists = playlists,
                onExportPlaylist = { id, fmt -> viewModel.exportPlaylist(id, fmt) },
                onImportPlaylist = { raw, name, fmt -> viewModel.importPlaylist(raw, name, fmt) },
                onDismiss = { showPortabilitySheet = false },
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

        if (showRootFeaturesHub) {
            UnifiedFeaturesHubDialog(
                onOpenDualDeck = { showRootFeaturesHub = false; showRootDualDeck = true },
                onOpenEqualizerAnd8D = { showRootFeaturesHub = false; showRootEq8D = true },
                onOpenSignalPath = { showRootFeaturesHub = false; showRootSignalPath = true },
                onOpenStatsAndRewind = { showRootFeaturesHub = false; showRewindFromHeader = true },
                onOpenPlaylistPortability = { showRootFeaturesHub = false; showPortabilitySheet = true },
                onOpenCustomization = { showRootFeaturesHub = false; showRootCustomization = true },
                activeExperienceTitle = selectedExperience.title,
                eightDActive = audioDspState.eightDEnabled,
                deckBPlaying = dualDeckRuntimeState.deckBPlaying,
                onDismiss = { showRootFeaturesHub = false },
            )
        }

        if (showRootCustomization) {
            val resolvedBackdrop = BackdropShaderStyle.entries.firstOrNull {
                it.name.equals(uiPrefs.backdropStyle, ignoreCase = true)
            } ?: shaderStyle
            UnifiedCustomizationSheet(
                state = UnifiedCustomizationState(
                    activeExperienceId = selectedExperience.name,
                    playerShape = UnifiedPlayerShape.entries.firstOrNull { it.id == uiPrefs.playerSurfaceMode.name }
                        ?: UnifiedPlayerShape.STANDARD,
                    seekbarStyle = SeekbarStyle.entries.firstOrNull { it.name.equals(uiPrefs.seekbarStyle, ignoreCase = true) }
                        ?: SeekbarStyle.WavyRolling,
                    lyricsStyle = UnifiedLyricsStyle.entries.firstOrNull { it.id == uiPrefs.lyricsStyle.name }
                        ?: UnifiedLyricsStyle.FLOW,
                    lyricsFontScale = uiPrefs.lyricsFontScale,
                    backdropShader = resolvedBackdrop,
                    appearanceMode = themeSettings.appearance,
                    dynamicAlbumArtColors = themeSettings.style == ThemeStyle.DYNAMIC_ART,
                    accentColorArgb = themeSettings.accentArgb,
                    cornerStyle = themeSettings.cornerStyle,
                ),
                onStateChange = { updated ->
                    val nextSurface = PlayerSurfaceMode.entries.firstOrNull { it.name == updated.playerShape.id }
                        ?: PlayerSurfaceMode.STANDARD
                    val nextLyrics = LastWaveLyricsStyle.entries.firstOrNull { it.name == updated.lyricsStyle.id }
                        ?: LastWaveLyricsStyle.FLOW
                    viewModel.updateExperienceUiPrefs { prefs ->
                        prefs.withUnifiedSurface(nextSurface)
                            .withUnifiedSeekbar(updated.seekbarStyle.name)
                            .withUnifiedLyrics(nextLyrics)
                            .withUnifiedBackdrop(updated.backdropShader.name)
                            .copy(lyricsFontScale = updated.lyricsFontScale)
                    }
                    if (updated.backdropShader != shaderStyle) {
                        shaderStyle = updated.backdropShader
                        lwPrefs.edit().putString("player_shader", updated.backdropShader.name).apply()
                    }
                    val nextPreset = if (updated.dynamicAlbumArtColors) {
                        LastWaveAccentPreset.DYNAMIC
                    } else {
                        LastWaveAccentPreset.fromAccentArgb(updated.accentColorArgb, isSignature = false)
                    }
                    accentPreset = nextPreset
                    lwPrefs.edit().putString("accent_preset", nextPreset.id).apply()
                    viewModel.updateTheme(
                        themeSettings.copy(
                            appearance = updated.appearanceMode,
                            style = if (updated.dynamicAlbumArtColors) ThemeStyle.DYNAMIC_ART else ThemeStyle.GLASS,
                            accentArgb = updated.accentColorArgb,
                            cornerStyle = updated.cornerStyle,
                        ),
                    )
                },
                onApplyExperienceRestart = { selectedId ->
                    showRootCustomization = false
                    viewModel.switchExperience(
                        AppExperience.fromId(selectedId),
                        activity,
                        restartImmediately = activity != null,
                    )
                },
                onOpenExperiencePicker = {
                    showRootCustomization = false
                    showExperiencePicker = true
                },
                onDismiss = { showRootCustomization = false },
            )
        }

        if (showRootDualDeck) {
            val deckBDur = dualDeckRuntimeState.deckBDurationMs.coerceAtLeast(1L)
            val deckBProg = if (dualDeckRuntimeState.deckBDurationMs > 0L) {
                (dualDeckRuntimeState.deckBPositionMs.toFloat() / deckBDur.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            val onlinePool = remember(onlineResults, onlineRecommendations) {
                (onlineResults + onlineRecommendations).distinctBy { it.uiKey }
            }
            DualDeckMixSheet(
                state = DualDeckMixState(
                    deckA = DjDeckState(
                        label = "DECK A",
                        title = dualDeckRuntimeState.deckATitle.ifBlank { currentTrack?.title ?: "Active Track" },
                        artist = dualDeckRuntimeState.deckAArtist.ifBlank { currentTrack?.artist ?: "LastWave" },
                        artworkUri = dualDeckRuntimeState.deckAArtworkUri ?: currentTrack?.artworkUri,
                        bpm = 124f,
                        progress = playbackProgress,
                        isPlaying = playbackState.isPlaying,
                        volume = dualDeckRuntimeState.deckAVolume,
                        positionMs = playbackState.positionMs,
                        durationMs = durationMs,
                    ),
                    deckB = DjDeckState(
                        label = "DECK B",
                        title = dualDeckRuntimeState.deckBTitle.ifBlank { "Select Deck B Track" },
                        artist = dualDeckRuntimeState.deckBArtist.ifBlank { "Tap below to load a track" },
                        artworkUri = dualDeckRuntimeState.deckBArtworkUri,
                        bpm = 124f,
                        progress = deckBProg,
                        isPlaying = dualDeckRuntimeState.deckBPlaying,
                        volume = dualDeckRuntimeState.deckBVolume,
                        positionMs = dualDeckRuntimeState.deckBPositionMs,
                        durationMs = dualDeckRuntimeState.deckBDurationMs,
                    ),
                    crossfader = dualDeckRuntimeState.crossfader,
                    deckBLoading = dualDeckRuntimeState.deckBLoading,
                    deckBError = dualDeckRuntimeState.deckBError,
                    deckAVolume = dualDeckRuntimeState.deckAVolume,
                    deckBVolume = dualDeckRuntimeState.deckBVolume,
                ),
                onStateChange = { },
                onToggleDeckAPlay = { viewModel.playback.playPause() },
                onToggleDeckBPlay = { viewModel.toggleDualDeckBPlay() },
                availableTracks = tracks,
                onlineTracks = onlinePool,
                onSelectDeckBTrack = { viewModel.loadDualDeckBTrack(it) },
                onSelectDeckBOnlineTrack = { viewModel.loadDualDeckBTrack(it) },
                onSeekDeckA = { frac -> viewModel.seekTo((frac * durationMs).toLong()) },
                onSeekDeckB = { viewModel.seekDualDeckB(it) },
                onDeckAVolumeChange = { v -> viewModel.setDualDeckVolumes(v, dualDeckRuntimeState.deckBVolume) },
                onDeckBVolumeChange = { v -> viewModel.setDualDeckVolumes(dualDeckRuntimeState.deckAVolume, v) },
                onCrossfaderChange = { viewModel.setDualDeckCrossfader(it) },
                onStopDeckB = { viewModel.stopDualDeckB() },
                onDismiss = { showRootDualDeck = false },
            )
        }

        if (showRootEq8D) {
            val reverbIdx = audioDspState.reverbPreset.coerceIn(0, ReverbPresetOption.entries.lastIndex)
            val matchedPreset = EqPresetOption.BuiltIn.firstOrNull {
                it.name.equals(audioDspState.eqPresetName, ignoreCase = true)
            }?.id ?: "flat"
            EqualizerAndSignalDialog(
                state = EqualizerControlState(
                    enabled = audioDspState.eqEnabled,
                    bandCount = audioDspState.bandLevelsDb.size.let { if (it == 7) 7 else 10 },
                    bandsDb = audioDspState.bandLevelsDb,
                    activePresetId = matchedPreset,
                    tonePadX = (audioDspState.tonePadX * 5f).roundToInt().coerceIn(-5, 5),
                    tonePadY = (audioDspState.tonePadY * 5f).roundToInt().coerceIn(-5, 5),
                    bassBoost = (audioDspState.bassBoostStrength / 1000f).coerceIn(0f, 1f),
                    reverbPreset = ReverbPresetOption.entries[reverbIdx],
                    loudness = (audioDspState.loudnessGainMb / 1500f).coerceIn(0f, 1f),
                    balance = audioDspState.balanceLR,
                    speed = audioDspState.speed,
                    pitchSemitones = ((audioDspState.pitch - 1f) * 12f).coerceIn(-12f, 12f),
                    crossfadeSeconds = audioDspState.crossfadeSeconds.toFloat(),
                    skipSilence = audioDspState.skipSilenceEnabled,
                    sleepTimerMinutes = sleepTimerRemainingMs?.let { ((it + 59_999L) / 60_000L).toInt().coerceAtLeast(1) },
                    sleepAfterCurrentTrack = audioDspState.sleepAfterCurrentTrack,
                    eightDEnabled = audioDspState.eightDEnabled,
                    eightDSpeedHz = audioDspState.eightDSpeed,
                    eightDDepth = audioDspState.eightDDepth,
                    eightDRoomWarmth = audioDspState.eightDRoomWarmth,
                ),
                onStateChange = { updated ->
                    viewModel.updateDspState { prev ->
                        prev.copy(
                            eqEnabled = updated.enabled,
                            bandLevelsDb = updated.bandsDb,
                            eqPresetName = EqPresetOption.BuiltIn.firstOrNull { it.id == updated.activePresetId }?.name ?: "Custom",
                            tonePadX = updated.tonePadX / 5f,
                            tonePadY = updated.tonePadY / 5f,
                            bassBoostStrength = (updated.bassBoost * 1000f).roundToInt().coerceIn(0, 1000),
                            reverbPreset = updated.reverbPreset.ordinal,
                            loudnessGainMb = (updated.loudness * 1500f).roundToInt().coerceIn(0, 1500),
                            loudnessNormalized = updated.loudness > 0.02f,
                            balanceLR = updated.balance,
                            speed = updated.speed,
                            pitch = (1f + updated.pitchSemitones / 12f).coerceIn(0.5f, 2f),
                            crossfadeSeconds = updated.crossfadeSeconds.roundToInt().coerceIn(0, 15),
                            skipSilenceEnabled = updated.skipSilence,
                            eightDEnabled = updated.eightDEnabled,
                            eightDSpeed = updated.eightDSpeedHz,
                            eightDDepth = updated.eightDDepth,
                            eightDRoomWarmth = updated.eightDRoomWarmth,
                        )
                    }
                    viewModel.updateDspEightDEnabled(updated.eightDEnabled)
                    viewModel.updateDspEightDSpeed(updated.eightDSpeedHz)
                    viewModel.updateDspEightDDepth(updated.eightDDepth)
                    viewModel.updateDspEightDRoomWarmth(updated.eightDRoomWarmth)
                },
                onOpenSignalPath = { showRootEq8D = false; showRootSignalPath = true },
                onOpenDualDeck = { showRootEq8D = false; showRootDualDeck = true },
                onDismiss = { showRootEq8D = false },
            )
        }

        if (showRootSignalPath) {
            SignalPathDialog(
                snapshot = SignalPathSnapshot(
                    verdict = when {
                        !audioDspState.eqEnabled && audioDspState.sampleRateHz >= 48_000 -> SignalVerdict.BIT_PERFECT
                        audioDspState.eqEnabled -> SignalVerdict.ENHANCED
                        else -> SignalVerdict.DIRECT
                    },
                    sourceCodec = currentTrack?.mimeType?.substringAfter('/')?.uppercase() ?: "FLAC / AAC",
                    sourceSampleRateHz = audioDspState.sampleRateHz,
                    sourceBitDepth = audioDspState.bitDepth,
                    sourceBitrateKbps = if (audioDspState.bitDepth >= 24) 2116 else 1411,
                    decoderName = signalStages.getOrNull(1)?.title ?: "Media3 / FFmpeg PCM",
                    decoderFormat = signalStages.getOrNull(1)?.detail ?: "32-bit Float PCM",
                    dspEnabled = audioDspState.eqEnabled,
                    dspSummary = buildString {
                        append(if (audioDspState.eqEnabled) "10-Band EQ (${audioDspState.eqPresetName})" else "Bypassed")
                        if (audioDspState.eightDEnabled) append(" + 8D Spatial")
                        if (audioDspState.automixEnabled) append(" + AutoMix")
                    },
                    outputDevice = audioDspState.outputRouteLabel,
                    outputSampleRateHz = audioDspState.sampleRateHz,
                    outputBitDepth = audioDspState.bitDepth,
                ),
                onDismiss = { showRootSignalPath = false },
            )
        }

        contextMenuTrack?.let { t ->
            val isDownloaded = remember(t.uri, downloads) {
                downloads.any { it.trackUri == t.uri }
            }
            TrackContextMenuSheet(
                track = t,
                isLiked = t.uri in favorites,
                onToggleLike = { viewModel.toggleFavorite(t.uri) },
                onPlayNext = {
                    viewModel.playNext(t)
                    Toast.makeText(context, "Playing next", Toast.LENGTH_SHORT).show()
                },
                onAddToQueue = {
                    viewModel.addToQueue(t)
                    Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
                },
                onAddToPlaylist = { playlistPickerTrack = t },
                onDeleteDownload = if (isDownloaded) {
                    { viewModel.deleteDownloadedTrack(t) }
                } else null,
                onDismiss = { contextMenuTrack = null },
            )
        }

        playlistPickerTrack?.let { t ->
            PlaylistPickerDialog(
                track = t,
                playlists = playlists,
                onSelectPlaylist = { plId ->
                    viewModel.addToPlaylist(plId, t.uri)
                    Toast.makeText(context, "Added to playlist", Toast.LENGTH_SHORT).show()
                },
                onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                onDismiss = { playlistPickerTrack = null },
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
