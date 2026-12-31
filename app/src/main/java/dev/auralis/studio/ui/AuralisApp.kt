package dev.auralis.studio.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import dev.auralis.studio.core.model.Track
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import dev.auralis.studio.core.model.AnimationStyle
import dev.auralis.studio.ui.sheets.RecommendationPlaylistSheet
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.size
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.auralis.studio.AuralisApplication
import dev.auralis.studio.MainActivity
import dev.auralis.studio.R
import dev.auralis.studio.settings.AppIconManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import dev.auralis.studio.core.model.AppExperience
import dev.auralis.studio.core.model.AudioDspState
import dev.auralis.studio.core.model.ListeningStatsSummary
import dev.auralis.studio.core.model.LyricsUiState
import dev.auralis.studio.core.model.PitchMath
import dev.auralis.studio.core.model.RewindStorySlide as ModelRewindStorySlide
import dev.auralis.studio.designsystem.AuralisBackground
import dev.auralis.studio.designsystem.AuralisTheme
import dev.auralis.studio.designsystem.LocalAuralisTokens
import dev.auralis.studio.designsystem.LocalAuralisControlColors
import dev.auralis.studio.designsystem.rememberArtworkPalette
import dev.auralis.studio.ui.components.GlassCard
import dev.auralis.studio.ui.components.MiniPlayer
import dev.auralis.studio.ui.experience.bitchord.BitChordExperienceRoot
import dev.auralis.studio.ui.experience.cubic.CubicExperienceRoot
import dev.auralis.studio.ui.experience.lastwave.LastWaveExperienceRoot
import dev.auralis.studio.core.model.LastWaveLyricsStyle
import dev.auralis.studio.core.model.PlayerSurfaceMode
import dev.auralis.studio.core.model.ThemeStyle
import dev.auralis.studio.ui.experience.shared.BackdropShaderStyle
import dev.auralis.studio.ui.experience.shared.CrossfaderCurve
import dev.auralis.studio.ui.experience.shared.DjDeckState
import dev.auralis.studio.ui.experience.shared.DualDeckMixSheet
import dev.auralis.studio.ui.experience.shared.DualDeckMixState
import dev.auralis.studio.ui.experience.shared.EqPresetOption
import dev.auralis.studio.ui.experience.shared.EqualizerAndSignalDialog
import dev.auralis.studio.ui.experience.shared.EqualizerControlState
import dev.auralis.studio.ui.experience.shared.LyricsEditorDialog
import dev.auralis.studio.ui.experience.shared.LyricsShareCardDialog
import dev.auralis.studio.ui.experience.shared.RescueDiagnosticsDialog
import dev.auralis.studio.ui.experience.shared.ReverbPresetOption
import dev.auralis.studio.ui.experience.shared.RewindStoryDeckDialog
import dev.auralis.studio.ui.experience.shared.RewindStorySlide as UiRewindStorySlide
import dev.auralis.studio.ui.experience.shared.SeekbarStyle
import dev.auralis.studio.ui.experience.shared.SignalPathDialog
import dev.auralis.studio.ui.experience.shared.SignalPathSnapshot
import dev.auralis.studio.ui.experience.shared.SignalVerdict
import dev.auralis.studio.ui.experience.shared.SnakeMiniGameDialog
import dev.auralis.studio.ui.experience.shared.EpisodeTranscriptReaderDialog
import dev.auralis.studio.ui.experience.shared.PodcastsAndAudiobooksHub
import dev.auralis.studio.ui.experience.shared.SpotifyDiscoverySection
import dev.auralis.studio.ui.experience.shared.UnifiedCustomizationSheet
import dev.auralis.studio.ui.experience.shared.UnifiedCustomizationState
import dev.auralis.studio.ui.experience.shared.UnifiedFeaturesHubDialog
import dev.auralis.studio.ui.experience.shared.UnifiedLyricsStyle
import dev.auralis.studio.ui.experience.shared.UnifiedPlayerShape
import dev.auralis.studio.ui.screens.AudioLabScreen
import dev.auralis.studio.ui.screens.HomeScreen
import dev.auralis.studio.ui.screens.LibraryScreen
import dev.auralis.studio.ui.screens.PlayerScreen
import dev.auralis.studio.ui.screens.SearchScreen
import dev.auralis.studio.ui.screens.SettingsScreen
import dev.auralis.studio.ui.sheets.AudioEffectsSheet
import dev.auralis.studio.ui.sheets.RecommendationsSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private enum class MainDestination { HOME, LIBRARY, SEARCH, AUDIO_LAB, SETTINGS }

@Composable
fun AuralisApp(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val settingsRepo = remember(context) {
        (context.applicationContext as AuralisApplication).container.settings
    }
    val coroutineScope = rememberCoroutineScope()

    // Gate UI rendering on DataStore's initial disk load so onboarding/notification
    // prompts and user settings never flash default values or overwrite persisted prefs.
    val shellPrefs by settingsRepo.appShellPreferences.collectAsStateWithLifecycle(initialValue = null)
    val loadedTheme by settingsRepo.themeSettings.collectAsStateWithLifecycle(initialValue = null)
    val loadedHomeLayout by settingsRepo.homeLayoutSettings.collectAsStateWithLifecycle(initialValue = null)

    val currentShellPrefs = shellPrefs
    val currentTheme = loadedTheme
    val currentHomeLayout = loadedHomeLayout
    if (currentShellPrefs == null || currentTheme == null || currentHomeLayout == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF090A12)),
        )
        return
    }

    val tracks by viewModel.tracks.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val history by viewModel.historyUris.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val savedOnlinePlaylistTracks by viewModel.savedOnlinePlaylistTracks.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    val isCheckingForUpdate by viewModel.isCheckingForUpdate.collectAsStateWithLifecycle()
    val updateStatusMessage by viewModel.updateStatusMessage.collectAsStateWithLifecycle()
    val autoCheckUpdates by viewModel.autoCheckUpdates.collectAsStateWithLifecycle()
    val currentTrack by viewModel.currentPlayingTrack.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val playbackError by remember(viewModel.playbackState) {
        viewModel.playbackState.map { it.error }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(null)
    val config by viewModel.audioConfig.collectAsStateWithLifecycle()
    val theme = currentTheme
    val results by viewModel.searchResults.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val scanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val onlineResults by viewModel.onlineResults.collectAsStateWithLifecycle()
    val isSearchingOnline by viewModel.isSearchingOnline.collectAsStateWithLifecycle()
    val isSearchingOnlineMore by viewModel.isSearchingOnlineMore.collectAsStateWithLifecycle()
    val onlinePlaylists by viewModel.onlinePlaylistResults.collectAsStateWithLifecycle()
    val isSearchingPlaylists by viewModel.isSearchingPlaylists.collectAsStateWithLifecycle()
    val autoplayEnabled by viewModel.autoplayEnabled.collectAsStateWithLifecycle()
    val onlineProviderFailures by viewModel.onlineProviderFailures.collectAsStateWithLifecycle()
    val folders = currentShellPrefs.musicFolderUris
    val minimumDuration by viewModel.minimumTrackDuration.collectAsStateWithLifecycle()
    val sleepRemaining by viewModel.sleepTimerRemainingMs.collectAsStateWithLifecycle()
    val libraryError by viewModel.libraryError.collectAsStateWithLifecycle()
    val downloadLocation by viewModel.downloadFolderLocation.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val stemState by viewModel.stemState.collectAsStateWithLifecycle()
    val stemGains by viewModel.stemGains.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val downloadQuality by viewModel.downloadQuality.collectAsStateWithLifecycle()
    val lyricsCandidates by viewModel.lyricsCandidates.collectAsStateWithLifecycle()
    val isSearchingLyricsCandidates by viewModel.isSearchingLyricsCandidates.collectAsStateWithLifecycle()
    val youtubeApiKey by viewModel.youtubeApiKey.collectAsStateWithLifecycle()
    val geminiApiKey by viewModel.geminiApiKey.collectAsStateWithLifecycle()
    val homeLayout = currentHomeLayout
    val offlineRecommendations by viewModel.offlineRecommendations.collectAsStateWithLifecycle()
    val appDisplayName = currentShellPrefs.appDisplayName
    val activeAppIconAlias = currentShellPrefs.activeAppIconAlias
    val customAppIconPath = currentShellPrefs.customAppIconPath
    val useCustomAppIcon = currentShellPrefs.useCustomAppIcon
    val youtubeLyricsTranslation = currentShellPrefs.youtubeLyricsTranslation
    val hasMoreOnline by viewModel.hasMoreOnline.collectAsStateWithLifecycle()
    val collectedExperience by viewModel.selectedExperience.collectAsStateWithLifecycle()
    val selectedExperience = if (collectedExperience == currentShellPrefs.selectedExperience) {
        collectedExperience
    } else {
        currentShellPrefs.selectedExperience
    }
    val hostActivity = remember(context) { context.findActivity() }
    val effectiveAppName = appDisplayName.takeIf { it.isNotBlank() } ?: stringResource(R.string.app_name)

    fun hasAudioPermissionNow(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    fun hasNotificationPermissionNow(): Boolean {
        return Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    var audioPermissionGranted by remember { mutableStateOf(hasAudioPermissionNow()) }
    var notificationPermissionGranted by remember { mutableStateOf(hasNotificationPermissionNow()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val audioNow = hasAudioPermissionNow()
                if (audioNow && !audioPermissionGranted) {
                    viewModel.refreshLibrary()
                }
                audioPermissionGranted = audioNow
                notificationPermissionGranted = hasNotificationPermissionNow()
                viewModel.playback.forceSync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var destinationName by rememberSaveable { mutableStateOf(MainDestination.HOME.name) }
    var playerVisible by rememberSaveable { mutableStateOf(false) }
    var quickAudioVisible by rememberSaveable { mutableStateOf(false) }
    var recommendationsVisible by rememberSaveable { mutableStateOf(false) }
    var recommendationMixSeedTrack by remember { mutableStateOf<Track?>(null) }
    var recommendationMixTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var welcomeDismissed by rememberSaveable { mutableStateOf(false) }
    var pendingNotificationAfterAudio by rememberSaveable { mutableStateOf(false) }
    var showBrandReveal by rememberSaveable { mutableStateOf(true) }
    var showLyruneEqualizer by rememberSaveable { mutableStateOf(false) }
    var showLyruneSignalPath by rememberSaveable { mutableStateOf(false) }
    var showLyruneRewindDeck by rememberSaveable { mutableStateOf(false) }
    var showLyruneDiagnostics by rememberSaveable { mutableStateOf(false) }
    var showLyruneDualDeck by rememberSaveable { mutableStateOf(false) }
    var showLyruneCustomization by rememberSaveable { mutableStateOf(false) }
    var showLyruneFeaturesHub by rememberSaveable { mutableStateOf(false) }
    var showLyruneSnake by rememberSaveable { mutableStateOf(false) }
    var showLyruneLyricsEditor by rememberSaveable { mutableStateOf(false) }
    var showLyruneLyricsShare by rememberSaveable { mutableStateOf(false) }
    var showLyruneSmartPlaylists by rememberSaveable { mutableStateOf(false) }
    var lyruneCrossfaderCurve by remember { mutableStateOf(CrossfaderCurve.SMOOTH) }
    var lyruneSyncLocked by rememberSaveable { mutableStateOf(true) }
    var lyruneDiagnosticsBackupJson by remember { mutableStateOf("{}") }

    val experienceUiPrefs by viewModel.experienceUiPrefs.collectAsStateWithLifecycle()
    val dualDeckRuntime by viewModel.dualDeckState.collectAsStateWithLifecycle()
    val lyruneDspState by viewModel.audioDspState.collectAsStateWithLifecycle()
    val lyruneOnlineRecs by viewModel.onlineRecommendations.collectAsStateWithLifecycle()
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
    var lyrunePodcastMode by rememberSaveable { mutableStateOf(false) }
    var transcriptDialogEpisodeTitle by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(lyrunePodcastMode) {
        if (lyrunePodcastMode && podcastEpisodes.isEmpty()) {
            viewModel.loadPersonalizedPodcasts()
        }
    }
    LaunchedEffect(tracks.size) {
        if (tracks.isNotEmpty() && discoveryFeed.dailyMixes.isEmpty()) {
            viewModel.refreshDiscoveryFeed()
        }
    }

    LaunchedEffect(Unit) {
        delay(550)
        showBrandReveal = false
    }

    LaunchedEffect(showLyruneDiagnostics) {
        if (showLyruneDiagnostics) {
            lyruneDiagnosticsBackupJson = runCatching { viewModel.exportFullBackupJson() }.getOrDefault("{}")
        }
    }
    val destination = runCatching { MainDestination.valueOf(destinationName) }.getOrDefault(MainDestination.HOME)
    val artworkPalette = rememberArtworkPalette(currentTrack?.artworkUri)
    val snackbar = remember { SnackbarHostState() }
    val unknownError = stringResource(R.string.unknown_error)

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationPermissionGranted = granted
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        audioPermissionGranted = granted
        if (granted) viewModel.refreshLibrary()
        if (pendingNotificationAfterAudio) {
            pendingNotificationAfterAudio = false
            if (Build.VERSION.SDK_INT >= 33 && !hasNotificationPermissionNow()) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            viewModel.addMusicFolder(it.toString())
            coroutineScope.launch { settingsRepo.setHasCompletedOnboarding(true) }
            welcomeDismissed = true
        }
    }
    val downloadFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            val folderName = it.path?.substringAfterLast(':')?.ifBlank { null } ?: it.lastPathSegment ?: it.toString()
            viewModel.setDownloadLocation(it, folderName)
        }
    }
    val lyricsImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            runCatching { context.contentResolver.openInputStream(it)?.bufferedReader()?.use { reader -> reader.readText() } }
                .getOrNull()?.takeIf(String::isNotBlank)?.let(viewModel::importLyrics)
        }
    }
    val requestMusicPermission = {
        permissionLauncher.launch(
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE,
        )
    }
    val chooseFolder = { folderLauncher.launch(null) }

    LaunchedEffect(appDisplayName, activeAppIconAlias, useCustomAppIcon, customAppIconPath, selectedExperience) {
        (context as? MainActivity)?.updateTaskBranding(
            displayName = appDisplayName,
            activeAliasId = activeAppIconAlias,
            useCustomIcon = useCustomAppIcon,
            customIconPath = customAppIconPath,
            selectedExperience = selectedExperience,
        )
    }

    LaunchedEffect(libraryError, playbackError) {
        (libraryError ?: playbackError)?.let { snackbar.showSnackbar(it.ifBlank { unknownError }) }
    }

    LaunchedEffect(updateStatusMessage) {
        updateStatusMessage?.let { msg ->
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
            viewModel.clearUpdateStatusMessage()
        }
    }

    LaunchedEffect(playerVisible, theme.visualQuality) {
        viewModel.setVisualizerActive(playerVisible)
    }

    Box(Modifier.fillMaxSize()) {
        when (selectedExperience) {
            AppExperience.BITCHORD -> BitChordExperienceRoot(viewModel = viewModel)
            AppExperience.CUBIC -> CubicExperienceRoot(viewModel = viewModel)
            AppExperience.LASTWAVE -> LastWaveExperienceRoot(viewModel = viewModel)
            AppExperience.LYRUNE -> {
                AuralisTheme(theme, artworkPalette) {
                    AuralisBackground(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize()) {
                BackHandler(enabled = destination == MainDestination.SETTINGS) {
                    destinationName = MainDestination.HOME.name
                }
                BackHandler(enabled = destination == MainDestination.SEARCH) {
                    destinationName = MainDestination.HOME.name
                }
                BackHandler(enabled = destination == MainDestination.LIBRARY) {
                    destinationName = MainDestination.HOME.name
                }
                BackHandler(enabled = destination == MainDestination.AUDIO_LAB) {
                    destinationName = MainDestination.HOME.name
                }

                Scaffold(
                    containerColor      = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost        = { SnackbarHost(snackbar) },
                    bottomBar = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding(),
                        ) {
                            currentTrack?.let {
                                MiniPlayer(
                                    track       = it,
                                    playbackStateFlow = viewModel.playbackState,
                                    onOpen      = { playerVisible = true },
                                    onPlayPause = viewModel.playback::playPause,
                                    onNext      = viewModel::skipNext,
                                    onPrevious  = viewModel::skipPrevious,
                                    modifier    = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                            AuralisBottomNavBar(
                                currentDestination = destination,
                                onNavigate = { destinationName = it.name },
                            )
                        }
                    },
                ) { padding ->
                    val commonModifier = Modifier.fillMaxSize().padding(padding).graphicsLayer { clip = true }
                    AnimatedContent(
                        targetState = destination,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                                scaleIn(initialScale = 0.98f, animationSpec = tween(220, easing = FastOutSlowInEasing)))
                                .togetherWith(
                                    fadeOut(animationSpec = tween(150))
                                )
                        },
                        label = "screen_destination",
                    ) { targetDestination ->
                        when (targetDestination) {
                            MainDestination.HOME -> HomeScreen(
                                tracks = tracks,
                                favorites = favorites,
                                historyUris = history,
                                playlists = playlists,
                                currentTrack = currentTrack,
                                isPlaying = playback.isPlaying,
                                isScanning = scanning,
                                onRefresh = viewModel::refreshLibrary,
                                onChooseFolder = chooseFolder,
                                onPlay = viewModel::playTrack,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                onAddToPlaylist = viewModel::addToPlaylist,
                                onPreset = { viewModel.updateAudio(it.config) },
                                modifier = commonModifier,
                                folders = folders,
                                onCreatePlaylist = viewModel::createPlaylist,
                                onDeletePlaylist = viewModel::deletePlaylist,
                                onRemovePlaylistTrack = viewModel::removePlaylistTrack,
                                playlistTrackUris = viewModel::playlistTrackUris,
                                savedOnlineTracks = savedOnlinePlaylistTracks,
                                onNavigateToSearch = { destinationName = MainDestination.SEARCH.name },
                                onNavigateToSettings = { destinationName = MainDestination.SETTINGS.name },
                                onNavigateToLibrary = { destinationName = MainDestination.LIBRARY.name },
                                layoutSettings = homeLayout,
                                onUpdateLayoutSettings = viewModel::updateHomeLayout,
                                recommendations = offlineRecommendations,
                                onlineRecommendations = lyruneOnlineRecs,
                                onPlayOnlineTrack = viewModel::playOnlineTrack,
                                onPlayNextOnline = viewModel::playNext,
                                onOpenRecommendationMix = { seed, mix ->
                                    recommendationMixSeedTrack = seed
                                    recommendationMixTracks = mix
                                },
                                appDisplayName = appDisplayName,
                                isPodcastMode = lyrunePodcastMode,
                                onSelectPodcastMode = { lyrunePodcastMode = it },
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
                                    )
                                },
                            )
                            MainDestination.LIBRARY -> LibraryScreen(
                                tracks = tracks,
                                favorites = favorites,
                                playlists = playlists,
                                completedDownloads = downloads,
                                onDeleteDownload = viewModel::deleteDownloadedTrack,
                                onRefreshTrackCover = viewModel::refreshTrackCover,
                                playbackQueue = playback.queue,
                                currentQueueIndex = playback.currentIndex,
                                onMoveQueueItem = viewModel::moveQueueItem,
                                onQueueIndex = viewModel.playback::playQueueIndex,
                                onRemoveQueueItem = viewModel.playback::removeQueueItem,
                                currentTrack = currentTrack,
                                playlistTrackUris = viewModel::playlistTrackUris,
                                savedOnlineTracks = savedOnlinePlaylistTracks,
                                onCreatePlaylist = viewModel::createPlaylist,
                                onDeletePlaylist = viewModel::deletePlaylist,
                                onPlay = viewModel::playTrack,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                onAddToPlaylist = viewModel::addToPlaylist,
                                onBack = { destinationName = MainDestination.HOME.name },
                                modifier = commonModifier,
                            )
                            MainDestination.SEARCH -> SearchScreen(
                                query                 = query,
                                results               = results,
                                favorites             = favorites,
                                playlists             = playlists,
                                currentTrack          = currentTrack,
                                onlineResults         = onlineResults,
                                isSearchingOnline     = isSearchingOnline,
                                isSearchingOnlineMore = isSearchingOnlineMore,
                                hasMoreOnline         = hasMoreOnline,
                                onLoadMoreOnline      = viewModel::loadMoreOnlineResults,
                                onlinePlaylists       = onlinePlaylists,
                                isSearchingPlaylists  = isSearchingPlaylists,
                                onSearchPlaylists     = viewModel::searchOnlinePlaylists,
                                onPlayPlaylist        = viewModel::playOnlinePlaylist,
                                onFetchPlaylistTracks = viewModel::getPlaylistTracks,
                                providerFailures      = onlineProviderFailures,
                                recentSearches        = recentSearches,
                                downloads             = downloads,
                                onQueryChange         = { viewModel.searchQuery.value = it },
                                onSearchOnline        = viewModel::searchOnline,
                                onCommitSearch        = viewModel::commitSearch,
                                onClearRecentSearches = viewModel::clearRecentSearches,
                                onRemoveRecentSearch  = viewModel::removeRecentSearch,
                                onPlay                = viewModel.playback::play,
                                onPlayOnline          = viewModel::playOnlineTrack,
                                onDownloadOnline      = viewModel::downloadOnlineTrack,
                                onToggleFavorite      = viewModel::toggleFavorite,
                                onPlayNext            = viewModel::playNext,
                                onAddToQueue          = viewModel::addToQueue,
                                onAddToPlaylist       = viewModel::addToPlaylist,
                                mediaResolver         = viewModel.mediaResolver,
                                onEnqueueResolverDownload = viewModel::enqueueResolverDownload,
                                youtubeApiKey         = youtubeApiKey,
                                onSaveYoutubeApiKey   = viewModel::setYoutubeApiKey,
                                onBack                = { destinationName = MainDestination.HOME.name },
                                modifier              = commonModifier,
                            )
                            MainDestination.SETTINGS -> SettingsScreen(
                                theme = theme,
                                folders = folders,
                                minimumDurationMs = minimumDuration,
                                notificationPermissionGranted = notificationPermissionGranted,
                                audioPermissionGranted = audioPermissionGranted,
                                downloadLocation = downloadLocation,
                                downloadQuality = downloadQuality,
                                onThemeChange = viewModel::updateTheme,
                                onMinimumDuration = viewModel::setMinimumTrackDuration,
                                onChooseFolder = chooseFolder,
                                onRemoveFolder = viewModel::removeMusicFolder,
                                onRequestNotifications = { if (Build.VERSION.SDK_INT >= 33) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                onRequestAudioPermission = requestMusicPermission,
                                onNavigateHome = { destinationName = MainDestination.HOME.name },
                                onChooseDownloadFolder = { downloadFolderLauncher.launch(null) },
                                onResetDownloadFolder = viewModel::resetDownloadLocation,
                                onDownloadQualityChange = viewModel::setDownloadQuality,
                                brokenDownloads = viewModel.brokenDownloads.collectAsStateWithLifecycle().value,
                                isScanningBrokenDownloads = viewModel.isScanningBrokenDownloads.collectAsStateWithLifecycle().value,
                                onScanBrokenDownloads = viewModel::scanForBrokenDownloads,
                                onRemoveBrokenDownload = viewModel::removeBrokenDownload,
                                onKeepSuspiciousFile = viewModel::keepSuspiciousFile,
                                onRepairDownloadMetadata = viewModel::repairPlaceholderMetadata,
                                metadataRepairMessage = viewModel.metadataRepairMessage.collectAsStateWithLifecycle().value,
                                isRestoringCovers = viewModel.isRestoringCovers.collectAsStateWithLifecycle().value,
                                coverRestoreMessage = viewModel.coverRestoreMessage.collectAsStateWithLifecycle().value,
                                onRestoreMissingCovers = viewModel::restoreMissingCovers,
                                onExportPersonalBackup = viewModel::exportPersonalBackup,
                                onImportPersonalBackup = viewModel::importPersonalBackup,
                                homeLayout = homeLayout,
                                onHomeLayoutChange = viewModel::updateHomeLayout,
                                appDisplayName = appDisplayName,
                                activeAppIconAlias = activeAppIconAlias,
                                customAppIconPath = customAppIconPath,
                                useCustomAppIcon = useCustomAppIcon,
                                onAppDisplayNameChange = { name ->
                                    coroutineScope.launch { settingsRepo.setAppDisplayName(name) }
                                },
                                onAppIconChange = { alias ->
                                    coroutineScope.launch {
                                        val changed = withContext(Dispatchers.IO) {
                                            AppIconManager.setAppIcon(context.applicationContext, alias)
                                        }
                                        if (changed) {
                                            settingsRepo.setActiveAppIconAlias(alias)
                                            val label = context.getString(AppIconManager.findById(alias).titleRes)
                                            android.widget.Toast.makeText(
                                                context,
                                                context.getString(R.string.icon_changed_to, label),
                                                android.widget.Toast.LENGTH_SHORT,
                                            ).show()
                                        } else {
                                            android.widget.Toast.makeText(
                                                context,
                                                context.getString(R.string.icon_change_failed),
                                                android.widget.Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    }
                                },
                                onCustomAppIconSaved = { path ->
                                    coroutineScope.launch {
                                        settingsRepo.setCustomAppIcon(path, useCustom = true)
                                    }
                                },
                                onSelectCustomIcon = {
                                    coroutineScope.launch {
                                        settingsRepo.setUseCustomAppIcon(true)
                                    }
                                },
                                onRemoveCustomIcon = {
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) {
                                            AppIconManager.deleteCustomIcons(context.applicationContext)
                                        }
                                        settingsRepo.setCustomAppIcon(null, useCustom = false)
                                    }
                                },
                                youtubeLyricsTranslation = youtubeLyricsTranslation,
                                onYoutubeLyricsTranslationChange = { enabled ->
                                    coroutineScope.launch { settingsRepo.setYoutubeLyricsTranslation(enabled) }
                                },
                                geminiApiKey = geminiApiKey,
                                onGeminiApiKeyChange = viewModel::setGeminiApiKey,
                                translationTargetLang = viewModel.translationTargetLang.collectAsStateWithLifecycle().value,
                                onTranslationTargetLangChange = viewModel::setTranslationTargetLang,
                                selectedExperience = selectedExperience,
                                onSwitchExperience = { nextExp ->
                                    viewModel.switchExperience(nextExp, hostActivity, restartImmediately = true)
                                },
                                onOpenEqualizerAndSignal = { showLyruneEqualizer = true },
                                onOpenSignalPath = {
                                    viewModel.refreshAudioRoute()
                                    showLyruneSignalPath = true
                                },
                                onOpenRewindDeck = { showLyruneRewindDeck = true },
                                onOpenRescueDiagnostics = { showLyruneDiagnostics = true },
                                onOpenCustomization = { showLyruneCustomization = true },
                                onOpenFeaturesHub = { showLyruneFeaturesHub = true },
                                onOpenDualDeck = { showLyruneDualDeck = true },
                                eightDActive = lyruneDspState.eightDEnabled,
                                deckBPlaying = dualDeckRuntime.deckBPlaying,
                                autoCheckUpdates = autoCheckUpdates,
                                isCheckingForUpdate = isCheckingForUpdate,
                                onAutoCheckUpdatesChange = viewModel::setAutoCheckUpdates,
                                onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
                                modifier = commonModifier,
                            )
                            MainDestination.AUDIO_LAB -> AudioLabScreen(
                                config = config,
                                onChange = viewModel::updateAudio,
                                stemState = stemState,
                                stemGains = stemGains,
                                currentTrack = currentTrack,
                                onDownloadStemModel = viewModel::downloadStemModel,
                                onDeleteStemModel = viewModel::deleteStemModel,
                                onPrepareStems = viewModel::prepareStems,
                                onCancelStemWork = viewModel::cancelStemWork,
                                onPlayStem = viewModel::playStem,
                                onVocalsGainChange = viewModel::setVocalsGain,
                                onInstrumentalGainChange = viewModel::setInstrumentalGain,
                                onBassGainChange = viewModel::setBassGain,
                                onPlayStemMix = viewModel::playStemMix,
                                onBack = { destinationName = MainDestination.HOME.name },
                                modifier = commonModifier,
                            )
                        }
                    }
                }

                // Fullscreen Player with slide up/down animation
                AnimatedVisibility(
                    visible = playerVisible,
                    enter = slideInVertically(
                        initialOffsetY = { it },
                        animationSpec = when (theme.animationStyle) {
                            AnimationStyle.SPRING -> spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
                            AnimationStyle.FAST -> tween(200, easing = FastOutLinearInEasing)
                            AnimationStyle.REDUCED -> tween(100)
                            else -> tween(340, easing = FastOutSlowInEasing)
                        }
                    ) + fadeIn(animationSpec = tween(240)),
                    exit = slideOutVertically(
                        targetOffsetY = { it },
                        animationSpec = when (theme.animationStyle) {
                            AnimationStyle.SPRING -> spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                            AnimationStyle.FAST -> tween(180, easing = FastOutLinearInEasing)
                            AnimationStyle.REDUCED -> tween(100)
                            else -> tween(300, easing = FastOutSlowInEasing)
                        }
                    ) + fadeOut(animationSpec = tween(200)),
                ) {
                    BackHandler { playerVisible = false }

                    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
                    val visualizerBands by viewModel.visualizerBands.collectAsStateWithLifecycle()
                    val visualizerWaveform by viewModel.visualizerWaveform.collectAsStateWithLifecycle()

                    PlayerScreen(
                        state               = playback,
                        track               = currentTrack,
                        tracks              = tracks,
                        isFavorite          = currentTrack?.uri in favorites,
                        sleepRemainingMs    = sleepRemaining,
                        lyricsState         = lyricsState,
                        visualizerBands     = visualizerBands,
                        visualizerWaveform  = visualizerWaveform,
                        onBack              = { playerVisible = false },
                        onPlayPause         = viewModel.playback::playPause,
                        onNext              = viewModel::skipNext,
                        onPrevious          = viewModel::skipPrevious,
                        onSeek              = viewModel::seekTo,
                        onToggleFavorite    = { currentTrack?.let { viewModel.toggleFavorite(it.uri) } },
                        onShuffle           = viewModel.playback::toggleShuffle,
                        onRepeat            = viewModel.playback::cycleRepeat,
                        onQueueIndex        = viewModel.playback::playQueueIndex,
                        onRemoveQueue       = viewModel.playback::removeQueueItem,
                        onClearQueue        = viewModel.playback::clearQueue,
                        onMoveQueue         = viewModel::moveQueueItem,
                        onOpenAudioLab      = { playerVisible = false; destinationName = MainDestination.AUDIO_LAB.name },
                        onOpenQuickAudio    = { quickAudioVisible = true },
                        onSleepTimer        = viewModel::startSleepTimer,
                        onCancelSleepTimer  = viewModel::cancelSleepTimer,
                        onRetryLyrics       = viewModel::retryLyrics,
                        onImportLyrics      = { lyricsImportLauncher.launch("*/*") },
                        onManualLyricsSearch = viewModel::searchLyricsManually,
                        onLyricsOffsetChange = viewModel::updateLyricsOffset,
                        lyricsClock         = viewModel.lyricsClock,
                        lyricsCandidates    = lyricsCandidates,
                        isSearchingLyricsCandidates = isSearchingLyricsCandidates,
                        onLoadLyricsCandidates = viewModel::loadLyricsCandidates,
                        onSelectLyricsCandidate = viewModel::selectLyricsCandidate,
                        onRequestLyricsTranslation = { viewModel.requestLyricsTranslation(forceRefresh = false) },
                        onForceRetranslateLyrics = { viewModel.requestLyricsTranslation(forceRefresh = true) },
                        isTranslatingLyrics = viewModel.isTranslatingLyrics.collectAsStateWithLifecycle().value,
                        onOpenRecommendations = { recommendationsVisible = true },
                        experienceUiPrefs   = experienceUiPrefs,
                        onOpenCustomization = { showLyruneCustomization = true },
                        onOpenFeaturesHub   = { showLyruneFeaturesHub = true },
                        onOpenDualDeck      = { showLyruneDualDeck = true },
                        onOpenEqualizer8D   = { showLyruneEqualizer = true },
                        eightDActive        = lyruneDspState.eightDEnabled,
                        deckBPlaying        = dualDeckRuntime.deckBPlaying,
                    )
                    // Audio effects sheet shown over the player
                    if (quickAudioVisible) {
                        AudioEffectsSheet(
                            config         = config,
                            onConfigChange = { viewModel.updateAudio(it) },
                            onDismiss      = { quickAudioVisible = false },
                        )
                    }
                    // Recommendations sheet shown over the player
                    if (recommendationsVisible) {
                        RecommendationsSheet(
                            currentTrack = currentTrack,
                            offlineRecommendations = offlineRecommendations,
                            onlineRecommendations = viewModel.onlineRecommendations.collectAsStateWithLifecycle().value,
                            isSearchingOnline = viewModel.isSearchingRecommendations.collectAsStateWithLifecycle().value,
                            downloads = downloads,
                            autoplayEnabled = autoplayEnabled,
                            onToggleAutoplay = viewModel::setAutoplayEnabled,
                            onPlayOffline = { track, list ->
                                viewModel.playback.play(track, list)
                                recommendationsVisible = false
                            },
                            onPlayOnline = { onlineTrack ->
                                viewModel.playOnlineTrack(onlineTrack)
                                recommendationsVisible = false
                            },
                            onDownloadOnline = { onlineTrack ->
                                viewModel.downloadOnlineTrack(onlineTrack)
                            },
                            onAddToQueue = viewModel::addToQueue,
                            onPlayNext = viewModel::playNext,
                            onDismiss = { recommendationsVisible = false },
                        )
                    }
                }

                // Smart Recommendation Playlist Sheet
                RecommendationPlaylistSheet(
                    visible = recommendationMixSeedTrack != null,
                    seedTrack = recommendationMixSeedTrack,
                    recommendations = recommendationMixTracks,
                    onDismiss = {
                        recommendationMixSeedTrack = null
                        recommendationMixTracks = emptyList()
                    },
                    onPlayImmediately = { seed, mix ->
                        viewModel.playback.play(seed, mix)
                        recommendationMixSeedTrack = null
                        recommendationMixTracks = emptyList()
                    },
                    onQueueAsNext = { mix ->
                        viewModel.playNext(mix)
                        recommendationMixSeedTrack = null
                        recommendationMixTracks = emptyList()
                    },
                    onPlayTrack = { trk ->
                        viewModel.playback.play(trk, recommendationMixTracks)
                        recommendationMixSeedTrack = null
                        recommendationMixTracks = emptyList()
                    },
                    onPlayNextTrack = { trk ->
                        viewModel.playNext(trk)
                    },
                    onAddToQueue = { trk ->
                        viewModel.addToQueue(trk)
                    },
                )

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

            if (showLyruneFeaturesHub) {
                UnifiedFeaturesHubDialog(
                    onOpenDualDeck = {
                        showLyruneFeaturesHub = false
                        showLyruneDualDeck = true
                    },
                    onOpenEqualizerAnd8D = {
                        showLyruneFeaturesHub = false
                        showLyruneEqualizer = true
                    },
                    onOpenSignalPath = {
                        showLyruneFeaturesHub = false
                        viewModel.refreshAudioRoute()
                        showLyruneSignalPath = true
                    },
                    onOpenStatsAndRewind = {
                        showLyruneFeaturesHub = false
                        showLyruneRewindDeck = true
                    },
                    onOpenSmartPlaylists = {
                        showLyruneFeaturesHub = false
                        showLyruneSmartPlaylists = true
                    },
                    onOpenPlaylistPortability = {
                        showLyruneFeaturesHub = false
                        showLyruneDiagnostics = true
                    },
                    onOpenLyricsEditorAndShare = {
                        showLyruneFeaturesHub = false
                        if (lyricsState is dev.auralis.studio.core.model.LyricsUiState.Found) {
                            showLyruneLyricsShare = true
                        } else {
                            showLyruneLyricsEditor = true
                        }
                    },
                    onOpenSnakeMiniGame = {
                        showLyruneFeaturesHub = false
                        showLyruneSnake = true
                    },
                    onOpenRescueDiagnostics = {
                        showLyruneFeaturesHub = false
                        showLyruneDiagnostics = true
                    },
                    onOpenCustomization = {
                        showLyruneFeaturesHub = false
                        showLyruneCustomization = true
                    },
                    activeExperienceTitle = selectedExperience.title,
                    eightDActive = lyruneDspState.eightDEnabled,
                    deckBPlaying = dualDeckRuntime.deckBPlaying,
                    onDismiss = { showLyruneFeaturesHub = false },
                )
            }

            if (showLyruneCustomization) {
                val customState = remember(experienceUiPrefs, theme, selectedExperience) {
                    UnifiedCustomizationState(
                        activeExperienceId = selectedExperience.id,
                        playerShape = UnifiedPlayerShape.entries.firstOrNull {
                            it.id == experienceUiPrefs.playerSurfaceMode.name
                        } ?: UnifiedPlayerShape.STANDARD,
                        seekbarStyle = SeekbarStyle.entries.firstOrNull {
                            it.name.equals(experienceUiPrefs.seekbarStyle, ignoreCase = true)
                        } ?: SeekbarStyle.WavyRolling,
                        lyricsStyle = UnifiedLyricsStyle.entries.firstOrNull {
                            it.id == experienceUiPrefs.lyricsStyle.name
                        } ?: UnifiedLyricsStyle.FLOW,
                        lyricsFontScale = experienceUiPrefs.lyricsFontScale,
                        backdropShader = BackdropShaderStyle.entries.firstOrNull {
                            it.name.equals(experienceUiPrefs.backdropStyle, ignoreCase = true)
                        } ?: BackdropShaderStyle.ArtworkMesh,
                        appearanceMode = theme.appearance,
                        dynamicAlbumArtColors = theme.style == ThemeStyle.DYNAMIC_ART,
                        accentColorArgb = theme.accentArgb,
                        cornerStyle = theme.cornerStyle,
                    )
                }
                UnifiedCustomizationSheet(
                    state = customState,
                    onStateChange = { next ->
                        val nextShape = PlayerSurfaceMode.entries.firstOrNull { it.name == next.playerShape.id }
                            ?: PlayerSurfaceMode.STANDARD
                        if (nextShape != experienceUiPrefs.playerSurfaceMode) {
                            viewModel.updateUnifiedPlayerSurface(nextShape)
                        }
                        if (!next.seekbarStyle.name.equals(experienceUiPrefs.seekbarStyle, ignoreCase = true)) {
                            viewModel.updateUnifiedSeekbarStyle(next.seekbarStyle.name)
                        }
                        val nextLyrics = LastWaveLyricsStyle.entries.firstOrNull { it.name == next.lyricsStyle.id }
                            ?: LastWaveLyricsStyle.FLOW
                        if (nextLyrics != experienceUiPrefs.lyricsStyle) {
                            viewModel.updateUnifiedLyricsStyle(nextLyrics)
                        }
                        if (next.lyricsFontScale != experienceUiPrefs.lyricsFontScale) {
                            viewModel.updateExperienceUiPrefs { it.copy(lyricsFontScale = next.lyricsFontScale) }
                        }
                        if (!next.backdropShader.name.equals(experienceUiPrefs.backdropStyle, ignoreCase = true)) {
                            viewModel.updateUnifiedBackdropStyle(next.backdropShader.name)
                        }
                        val currentDynamic = theme.style == ThemeStyle.DYNAMIC_ART
                        if (next.appearanceMode != theme.appearance ||
                            next.dynamicAlbumArtColors != currentDynamic ||
                            next.accentColorArgb != theme.accentArgb ||
                            next.cornerStyle != theme.cornerStyle
                        ) {
                            viewModel.updateThemeSettings {
                                it.copy(
                                    appearance = next.appearanceMode,
                                    style = if (next.dynamicAlbumArtColors) {
                                        ThemeStyle.DYNAMIC_ART
                                    } else if (it.style == ThemeStyle.DYNAMIC_ART) {
                                        ThemeStyle.GLASS
                                    } else {
                                        it.style
                                    },
                                    accentArgb = next.accentColorArgb,
                                    cornerStyle = next.cornerStyle,
                                )
                            }
                        }
                    },
                    onApplyExperienceRestart = { expId ->
                        showLyruneCustomization = false
                        viewModel.switchExperience(AppExperience.fromId(expId), hostActivity, restartImmediately = true)
                    },
                    onDismiss = { showLyruneCustomization = false },
                )
            }

            if (showLyruneDualDeck) {
                val deckADuration = dualDeckRuntime.deckADurationMs.coerceAtLeast(1L)
                val deckBDuration = dualDeckRuntime.deckBDurationMs.coerceAtLeast(1L)
                val combinedOnline = remember(onlineResults, lyruneOnlineRecs) {
                    (onlineResults + lyruneOnlineRecs).distinctBy { it.uiKey }
                }
                val dualDeckMixState = remember(dualDeckRuntime, currentTrack, lyruneCrossfaderCurve, lyruneSyncLocked) {
                    DualDeckMixState(
                        deckA = DjDeckState(
                            label = "DECK A",
                            title = dualDeckRuntime.deckATitle.ifBlank { currentTrack?.title ?: "No Track" },
                            artist = dualDeckRuntime.deckAArtist.ifBlank { currentTrack?.artist ?: "Deck A" },
                            artworkUri = dualDeckRuntime.deckAArtworkUri ?: currentTrack?.artworkUri,
                            progress = (dualDeckRuntime.deckAPositionMs.toFloat() / deckADuration.toFloat()).coerceIn(0f, 1f),
                            isPlaying = dualDeckRuntime.deckAPlaying,
                            volume = dualDeckRuntime.deckAVolume,
                            positionMs = dualDeckRuntime.deckAPositionMs,
                            durationMs = dualDeckRuntime.deckADurationMs,
                        ),
                        deckB = DjDeckState(
                            label = "DECK B",
                            title = dualDeckRuntime.deckBTitle.ifBlank { "Pick a track for Deck B" },
                            artist = dualDeckRuntime.deckBArtist.ifBlank { "Tap Select Track" },
                            artworkUri = dualDeckRuntime.deckBArtworkUri,
                            progress = (dualDeckRuntime.deckBPositionMs.toFloat() / deckBDuration.toFloat()).coerceIn(0f, 1f),
                            isPlaying = dualDeckRuntime.deckBPlaying,
                            volume = dualDeckRuntime.deckBVolume,
                            positionMs = dualDeckRuntime.deckBPositionMs,
                            durationMs = dualDeckRuntime.deckBDurationMs,
                        ),
                        crossfader = dualDeckRuntime.crossfader,
                        curve = lyruneCrossfaderCurve,
                        syncLocked = lyruneSyncLocked,
                        deckBLoading = dualDeckRuntime.deckBLoading,
                        deckBError = dualDeckRuntime.deckBError,
                        deckAVolume = dualDeckRuntime.deckAVolume,
                        deckBVolume = dualDeckRuntime.deckBVolume,
                    )
                }
                DualDeckMixSheet(
                    state = dualDeckMixState,
                    onStateChange = { next ->
                        lyruneCrossfaderCurve = next.curve
                        lyruneSyncLocked = next.syncLocked
                    },
                    onToggleDeckAPlay = viewModel.playback::playPause,
                    onToggleDeckBPlay = viewModel::toggleDualDeckBPlay,
                    availableTracks = tracks,
                    onlineTracks = combinedOnline,
                    onSelectDeckBTrack = viewModel::loadDualDeckBTrack,
                    onSelectDeckBOnlineTrack = viewModel::loadDualDeckBTrack,
                    onSeekDeckA = { frac -> viewModel.seekTo((frac * deckADuration).toLong()) },
                    onSeekDeckB = viewModel::seekDualDeckB,
                    onDeckAVolumeChange = { vol -> viewModel.setDualDeckVolumes(vol, dualDeckRuntime.deckBVolume) },
                    onDeckBVolumeChange = { vol -> viewModel.setDualDeckVolumes(dualDeckRuntime.deckAVolume, vol) },
                    onCrossfaderChange = viewModel::setDualDeckCrossfader,
                    onStopDeckB = viewModel::stopDualDeckB,
                    onDismiss = { showLyruneDualDeck = false },
                )
            }

            if (showLyruneEqualizer) {
                val eqState = remember(lyruneDspState, sleepRemaining) {
                    mapLyruneDspToEqualizerState(lyruneDspState, sleepRemaining)
                }
                EqualizerAndSignalDialog(
                    state = eqState,
                    onStateChange = { updated ->
                        applyLyruneEqualizerState(viewModel, eqState, updated)
                    },
                    onOpenSignalPath = {
                        showLyruneEqualizer = false
                        viewModel.refreshAudioRoute()
                        showLyruneSignalPath = true
                    },
                    onOpenDualDeck = {
                        showLyruneEqualizer = false
                        showLyruneDualDeck = true
                    },
                    onDismiss = { showLyruneEqualizer = false },
                )
            }

            if (showLyruneSignalPath) {
                val signalStages by viewModel.audioSignalPath.collectAsStateWithLifecycle()
                val snapshot = remember(signalStages, lyruneDspState, currentTrack) {
                    buildLyruneSignalPathSnapshot(
                        dsp = lyruneDspState,
                        track = currentTrack,
                        stageDetails = signalStages.map { "${it.stageName}: ${it.detail}" },
                    )
                }
                SignalPathDialog(
                    snapshot = snapshot,
                    onDismiss = { showLyruneSignalPath = false },
                )
            }

            if (showLyruneRewindDeck) {
                val rewindSlides by viewModel.rewindSlides.collectAsStateWithLifecycle()
                val listeningStats by viewModel.listeningStats.collectAsStateWithLifecycle()
                val uiSlides = remember(rewindSlides, listeningStats) {
                    mapLyruneRewindSlides(rewindSlides, listeningStats)
                }
                RewindStoryDeckDialog(
                    slides = uiSlides,
                    onDismiss = { showLyruneRewindDeck = false },
                )
            }

            if (showLyruneSmartPlaylists) {
                val presets by viewModel.smartPlaylistPresets.collectAsStateWithLifecycle()
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { showLyruneSmartPlaylists = false },
                    title = { Text("Smart Playlists") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (presets.isEmpty()) {
                                Text("Play more tracks to unlock smart mixes.")
                            } else {
                                presets.forEach { preset ->
                                    GlassCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = {
                                            viewModel.generateAndPlaySmartPlaylist(preset)
                                            showLyruneSmartPlaylists = false
                                        },
                                    ) {
                                        Column(Modifier.padding(12.dp)) {
                                            Text(preset.title, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${preset.trackCount} tracks - ${preset.subtitle}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = { showLyruneSmartPlaylists = false }) {
                            Text(stringResource(R.string.close))
                        }
                    },
                )
            }

            if (showLyruneLyricsShare && lyricsState is dev.auralis.studio.core.model.LyricsUiState.Found) {
                val foundLyrics = (lyricsState as dev.auralis.studio.core.model.LyricsUiState.Found).lyrics
                LyricsShareCardDialog(
                    trackTitle = currentTrack?.title ?: "Untitled",
                    artist = currentTrack?.artist ?: "Unknown Artist",
                    artworkUri = currentTrack?.artworkUri,
                    lines = foundLyrics.lines,
                    initialSelectedIndex = foundLyrics.activeIndex(playback.positionMs).coerceAtLeast(0),
                    onDismiss = { showLyruneLyricsShare = false },
                )
            }

            if (showLyruneLyricsEditor) {
                val initialLines = (lyricsState as? dev.auralis.studio.core.model.LyricsUiState.Found)?.lyrics?.lines ?: emptyList()
                LyricsEditorDialog(
                    trackTitle = currentTrack?.title ?: "Track Lyrics",
                    initialLines = initialLines,
                    onSave = { edited ->
                        viewModel.editLyricsLines(edited)
                        showLyruneLyricsEditor = false
                    },
                    onDismiss = { showLyruneLyricsEditor = false },
                )
            }

            if (showLyruneSnake) {
                SnakeMiniGameDialog(onDismiss = { showLyruneSnake = false })
            }

            if (showLyruneDiagnostics) {
                val signalStages by viewModel.audioSignalPath.collectAsStateWithLifecycle()
                val runtimeLogs by viewModel.diagnosticsLogs.collectAsStateWithLifecycle()
                val logs = remember(lyruneDspState, playback, tracks.size, signalStages, runtimeLogs) {
                    buildList {
                        add("Experience: ${selectedExperience.id} (${selectedExperience.title}) · v${dev.auralis.studio.BuildConfig.VERSION_NAME}")
                        add("Tracks indexed: ${tracks.size} · Playlists: ${playlists.size} · Downloads: ${downloads.size}")
                        add("Playback connected: ${playback.connected} · Playing: ${playback.isPlaying} · Queue: ${playback.queue.size}")
                        add("Audio Route: ${lyruneDspState.outputRouteLabel} (${lyruneDspState.sampleRateHz} Hz / ${lyruneDspState.bitDepth}-bit)")
                        add("DSP EQ: ${lyruneDspState.eqEnabled} (${lyruneDspState.eqPresetName}) · 8D: ${lyruneDspState.eightDEnabled} · Automix: ${lyruneDspState.automixEnabled}")
                        playback.error?.let { add("[ERR] Playback error: $it") }
                        addAll(runtimeLogs)
                        signalStages.forEach { st ->
                            add("[Signal] ${st.stageName}: ${st.title} — ${st.detail}")
                        }
                    }
                }
                RescueDiagnosticsDialog(
                    logs = logs,
                    backupJson = lyruneDiagnosticsBackupJson,
                    onDismiss = { showLyruneDiagnostics = false },
                    onClearLogs = viewModel::clearDiagnosticsLogs,
                )
            }
        }
    }
            }
        }
    }

        if (!currentShellPrefs.hasCompletedOnboarding && !audioPermissionGranted && folders.isEmpty() && !welcomeDismissed) {
            AuralisTheme(theme, artworkPalette) {
                FirstLaunchWelcomeDialog(
                    appName = appDisplayName.takeIf { it.isNotBlank() } ?: selectedExperience.title,
                    onGrant = {
                        welcomeDismissed = true
                        coroutineScope.launch { settingsRepo.setHasCompletedOnboarding(true) }
                        if (!audioPermissionGranted) {
                            pendingNotificationAfterAudio = Build.VERSION.SDK_INT >= 33 && !notificationPermissionGranted
                            requestMusicPermission()
                        } else if (Build.VERSION.SDK_INT >= 33 && !notificationPermissionGranted) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onChooseFolder = {
                        welcomeDismissed = true
                        coroutineScope.launch { settingsRepo.setHasCompletedOnboarding(true) }
                        chooseFolder()
                    },
                    onDismiss = {
                        welcomeDismissed = true
                        coroutineScope.launch { settingsRepo.setHasCompletedOnboarding(true) }
                    },
                )
            }
        }

        AnimatedVisibility(
            visible = showBrandReveal,
            exit = fadeOut(animationSpec = tween(260)),
        ) {
            ColdStartBrandRevealOverlay(
                experience = selectedExperience,
                customDisplayName = appDisplayName,
            )
        }

        availableUpdate?.let { update ->
            AuralisTheme(theme, artworkPalette) {
                dev.auralis.studio.ui.components.AppUpdateDialog(
                    update = update,
                    onDismiss = viewModel::dismissUpdate,
                    onSkipVersion = viewModel::skipUpdateVersion,
                )
            }
        }
    }
}

@Composable
private fun FirstLaunchWelcomeDialog(
    appName: String,
    onGrant: () -> Unit,
    onChooseFolder: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(R.string.welcome_to_app_name, appName),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.first_launch_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface.copy(alpha = 0.8f),
                )
                Text(
                    stringResource(R.string.permission_explanation),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurface.copy(alpha = 0.6f),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onGrant()
                    onDismiss()
                },
            ) {
                Text(stringResource(R.string.grant_music_access))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                androidx.compose.material3.TextButton(onClick = onChooseFolder) {
                    Text(stringResource(R.string.choose_folder))
                }
                androidx.compose.material3.TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.continue_to_app))
                }
            }
        },
    )
}

@Composable
private fun AuralisBottomNavBar(
    currentDestination: MainDestination,
    onNavigate: (MainDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = listOf(
        Triple(MainDestination.HOME, Icons.Default.Home, R.string.home),
        Triple(MainDestination.LIBRARY, Icons.Default.LibraryMusic, R.string.library),
        Triple(MainDestination.SEARCH, Icons.Default.Search, R.string.search),
        Triple(MainDestination.AUDIO_LAB, Icons.Default.Tune, R.string.audio_lab),
        Triple(MainDestination.SETTINGS, Icons.Default.Settings, R.string.settings),
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp).copy(alpha = 0.95f),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { (dest, icon, labelRes) ->
                val selected = currentDestination == dest
                val scale by animateFloatAsState(
                    targetValue = if (selected) 1.05f else 1.0f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f),
                    label = "nav_item_scale",
                )

                Surface(
                    onClick = { onNavigate(dest) },
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else Color.Transparent,
                    modifier = Modifier.scale(scale),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = stringResource(labelRes),
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            modifier = Modifier.size(22.dp),
                        )
                        if (selected) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColdStartBrandRevealOverlay(
    experience: AppExperience,
    customDisplayName: String,
) {
    val accentColor = remember(experience.accentHex) {
        parseBrandHexColor(experience.accentHex, Color(0xFFA78BFA))
    }
    val backdropColor = remember(experience.defaultDarkHex) {
        parseBrandHexColor(experience.defaultDarkHex, Color(0xFF090A12))
    }
    val brandText = customDisplayName.trim().ifBlank { experience.brandLogoText }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.24f),
                        backdropColor,
                        backdropColor,
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            Text(
                text = brandText,
                color = Color.White,
                fontSize = 36.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.5.sp,
                textAlign = TextAlign.Center,
            )
            Text(
                text = experience.tagline,
                color = Color.White.copy(alpha = 0.68f),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun parseBrandHexColor(hex: String, fallback: Color): Color {
    val cleaned = hex.trim().removePrefix("#")
    val parsed = cleaned.toLongOrNull(16) ?: return fallback
    return when (cleaned.length) {
        6 -> Color(0xFF000000L or parsed)
        8 -> Color(parsed)
        else -> fallback
    }
}

private fun mapLyruneDspToEqualizerState(
    dsp: AudioDspState,
    sleepRemainingMs: Long?,
): EqualizerControlState {
    val bandCount = if (dsp.bandLevelsDb.size == 7) 7 else 10
    val presetId = EqPresetOption.BuiltIn.firstOrNull {
        it.name.equals(dsp.eqPresetName, ignoreCase = true)
    }?.id ?: "flat"
    val reverb = ReverbPresetOption.entries.getOrElse(dsp.reverbPreset) { ReverbPresetOption.NONE }
    return EqualizerControlState(
        enabled = dsp.eqEnabled,
        bandCount = bandCount,
        bandsDb = dsp.bandLevelsDb,
        activePresetId = presetId,
        tonePadX = (dsp.tonePadX * 5f).roundToInt().coerceIn(-5, 5),
        tonePadY = (dsp.tonePadY * 5f).roundToInt().coerceIn(-5, 5),
        bassBoost = (dsp.bassBoostStrength / 1000f).coerceIn(0f, 1f),
        reverbPreset = reverb,
        loudness = (dsp.loudnessGainMb / 1500f).coerceIn(0f, 1f),
        balance = dsp.balanceLR.coerceIn(-1f, 1f),
        speed = dsp.speed.coerceIn(0.25f, 3.0f),
        pitchSemitones = PitchMath.factorToSemitones(dsp.pitch).coerceIn(-12f, 12f),
        crossfadeSeconds = dsp.crossfadeSeconds.toFloat(),
        skipSilence = dsp.skipSilenceEnabled,
        sleepTimerMinutes = sleepRemainingMs?.let { ((it / 60_000L) + 1).toInt() },
        sleepAfterCurrentTrack = dsp.sleepAfterCurrentTrack,
        eightDEnabled = dsp.eightDEnabled,
        eightDSpeedHz = dsp.eightDSpeed.coerceIn(0.05f, 0.80f),
        eightDDepth = dsp.eightDDepth.coerceIn(0f, 1f),
        eightDRoomWarmth = dsp.eightDRoomWarmth.coerceIn(0f, 1f),
    )
}

private fun applyLyruneEqualizerState(
    viewModel: MainViewModel,
    prev: EqualizerControlState,
    next: EqualizerControlState,
) {
    if (prev.enabled != next.enabled) viewModel.updateDspEqEnabled(next.enabled)
    if (prev.bandsDb != next.bandsDb || prev.activePresetId != next.activePresetId) {
        val presetName = EqPresetOption.BuiltIn.firstOrNull { it.id == next.activePresetId }?.name ?: "Custom"
        viewModel.updateDspBandLevels(next.bandsDb, presetName)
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
    if (prev.balance != next.balance) {
        viewModel.updateDspBalance(next.balance)
    }
    if (prev.speed != next.speed) {
        viewModel.updateDspSpeed(next.speed)
    }
    if (prev.pitchSemitones != next.pitchSemitones) {
        viewModel.updateDspPitch(PitchMath.semitonesToFactor(next.pitchSemitones))
    }
    if (prev.crossfadeSeconds != next.crossfadeSeconds) {
        viewModel.updateDspCrossfadeSeconds(next.crossfadeSeconds.roundToInt())
    }
    if (prev.skipSilence != next.skipSilence) {
        viewModel.updateDspSkipSilence(next.skipSilence)
    }
    if (prev.eightDEnabled != next.eightDEnabled) {
        viewModel.updateDspEightDEnabled(next.eightDEnabled)
    }
    if (prev.eightDSpeedHz != next.eightDSpeedHz) {
        viewModel.updateDspEightDSpeed(next.eightDSpeedHz)
    }
    if (prev.eightDDepth != next.eightDDepth) {
        viewModel.updateDspEightDDepth(next.eightDDepth)
    }
    if (prev.eightDRoomWarmth != next.eightDRoomWarmth) {
        viewModel.updateDspEightDRoomWarmth(next.eightDRoomWarmth)
    }
    if (prev.sleepAfterCurrentTrack != next.sleepAfterCurrentTrack && next.sleepAfterCurrentTrack) {
        viewModel.startSleepTimerEndOfTrack()
    } else if (prev.sleepTimerMinutes != next.sleepTimerMinutes) {
        val mins = next.sleepTimerMinutes
        if (mins != null) viewModel.startSleepTimer(mins) else viewModel.cancelSleepTimer()
    }
}

private fun buildLyruneSignalPathSnapshot(
    dsp: AudioDspState,
    track: Track?,
    stageDetails: List<String>,
): SignalPathSnapshot {
    val codec = when {
        track?.mimeType?.contains("flac", true) == true -> "FLAC Lossless"
        track?.mimeType?.contains("wav", true) == true -> "WAV Uncompressed PCM"
        track?.uri?.startsWith("http") == true -> "Adaptive Lossless / AAC Stream"
        else -> track?.mimeType ?: "Local PCM / Audio"
    }
    val verdict = when {
        !dsp.eqEnabled && !dsp.spatialEnabled && dsp.bassBoostStrength == 0 -> SignalVerdict.BIT_PERFECT
        dsp.eqEnabled || dsp.spatialEnabled -> SignalVerdict.ENHANCED
        else -> SignalVerdict.DIRECT
    }
    return SignalPathSnapshot(
        verdict = verdict,
        sourceCodec = codec,
        sourceSampleRateHz = dsp.sampleRateHz,
        sourceBitDepth = dsp.bitDepth,
        sourceBitrateKbps = if (dsp.bitDepth >= 24) 2304 else 1411,
        decoderName = "Media3 / ExoPlayer Float32",
        decoderFormat = "32-bit Float PCM",
        dspEnabled = dsp.eqEnabled || dsp.spatialEnabled || dsp.bassBoostStrength > 0,
        dspSummary = if (dsp.eqEnabled) "${dsp.bandLevelsDb.size}-Band EQ (${dsp.eqPresetName})" else stageDetails.firstOrNull() ?: "Direct Bypass",
        outputDevice = dsp.outputRouteLabel,
        outputSampleRateHz = dsp.sampleRateHz,
        outputBitDepth = dsp.bitDepth,
    )
}

private fun mapLyruneRewindSlides(
    slides: List<ModelRewindStorySlide>,
    stats: ListeningStatsSummary,
): List<UiRewindStorySlide> {
    if (slides.isEmpty()) {
        val totalMinutes = stats.totalListenMs / 60_000L
        return listOf(
            UiRewindStorySlide(
                eyebrow = "YOUR SOUND",
                headline = "${stats.totalPlays} total plays",
                metricValue = "$totalMinutes min",
                caption = stats.topArtists.firstOrNull()?.let { "Top artist: ${it.artist}" }
                    ?: "Keep listening to unlock your Rewind story!",
                gradientStart = Color(0xFFA78BFA),
                gradientEnd = Color(0xFF1A1024),
            ),
        )
    }
    return slides.map { s ->
        UiRewindStorySlide(
            eyebrow = s.kind.name.replace('_', ' '),
            headline = s.headline,
            metricValue = s.primaryMetric,
            caption = s.secondaryText,
            gradientStart = parseBrandHexColor(s.accentHex, Color(0xFFA78BFA)),
            gradientEnd = parseBrandHexColor(s.backgroundHex, Color(0xFF1A1024)),
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

