package dev.auralis.studio.ui

import android.app.Activity
import android.app.Application
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.auralis.studio.audio.AudioDspController
import dev.auralis.studio.audio.DualDeckPlayerController
import dev.auralis.studio.audio.DualDeckRuntimeState
import dev.auralis.studio.core.model.AppExperience
import dev.auralis.studio.core.model.AudioDspState
import dev.auralis.studio.core.model.AudioSignalPathStage
import dev.auralis.studio.core.model.DspEqPreset
import dev.auralis.studio.core.model.ExperienceUiPreferences
import dev.auralis.studio.core.model.LastWaveLyricsStyle
import dev.auralis.studio.core.model.PlayerSurfaceMode
import dev.auralis.studio.core.model.ExternalPlaylistBundle
import dev.auralis.studio.core.model.ListeningStatsSummary
import dev.auralis.studio.core.model.LyricsLine
import dev.auralis.studio.core.model.LyricsSource
import dev.auralis.studio.core.model.MoodGenreCard
import dev.auralis.studio.core.model.PlaylistPortabilityFormat
import dev.auralis.studio.core.model.PortableTrackEntry
import dev.auralis.studio.core.model.RewindStorySlide
import dev.auralis.studio.core.model.SharedUrlResolution
import dev.auralis.studio.core.model.SmartPlaylistKind
import dev.auralis.studio.core.model.SmartPlaylistPreset
import dev.auralis.studio.core.model.VideoCommentItem
import dev.auralis.studio.library.StatsAndDiscoveryEngine
import dev.auralis.studio.lyrics.LrcParser
import dev.auralis.studio.settings.ExperienceSwitchController
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import dev.auralis.studio.AuralisApplication
import dev.auralis.studio.R
import dev.auralis.studio.core.database.DownloadEntity
import dev.auralis.studio.core.database.DownloadStatus
import dev.auralis.studio.core.database.PlaylistEntity
import dev.auralis.studio.core.database.PlaylistTrackEntity
import dev.auralis.studio.core.model.AudioConfig
import dev.auralis.studio.core.model.HomeLayoutSettings
import dev.auralis.studio.core.model.ThemeSettings
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.core.model.SyncedLyrics
import dev.auralis.studio.core.model.LyricsUiState
import dev.auralis.studio.library.DownloadIngestionRequest
import dev.auralis.studio.lyrics.LrclibTrack
import dev.auralis.studio.lyrics.LyricsClock
import dev.auralis.studio.online.CanonicalRecording
import dev.auralis.studio.online.DownloadQuality
import dev.auralis.studio.online.LocalRecordingSource
import dev.auralis.studio.online.OnlinePlaylist
import dev.auralis.studio.online.OnlineRecordingSource
import dev.auralis.studio.online.OnlineTrack
import dev.auralis.studio.online.PlaybackSourceSelector
import dev.auralis.studio.online.ProviderResult
import dev.auralis.studio.online.UnifiedTrack
import dev.auralis.studio.online.UnifiedTrackMerger
import dev.auralis.studio.online.toStreamableTrack
import dev.auralis.studio.playback.PlaybackConnection
import dev.auralis.studio.audio.visualizer.VisualizerAnalyzer
import dev.auralis.studio.audio.stems.StemKind
import dev.auralis.studio.audio.stems.StemErrorCode
import dev.auralis.studio.audio.stems.StemModelAvailability
import dev.auralis.studio.audio.stems.StemModelManager
import dev.auralis.studio.audio.stems.StemProcessingStage
import dev.auralis.studio.audio.stems.StemSeparationRequest
import dev.auralis.studio.audio.stems.StemUiState
import dev.auralis.studio.audio.stems.VocFtLiteRtEngine
import dev.auralis.studio.audio.stems.VocFtModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

data class ActivePlaylistSession(
    val playlist: OnlinePlaylist,
    val allTracks: List<CanonicalRecording>,
    var currentIndex: Int,
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application
    private val container = (application as AuralisApplication).container
    private val dao = container.database.dao()
    private val downloadsDao = container.database.downloadsDao()
    val playback = PlaybackConnection(application, viewModelScope)
    val playbackState = playback.state
    private val visualizerAnalyzer = VisualizerAnalyzer(container.pcmAudioTap)
    val visualizerBands = visualizerAnalyzer.bands
    val visualizerWaveform = visualizerAnalyzer.waveform
    private val _lyricsState = MutableStateFlow<LyricsUiState>(LyricsUiState.NotFound)
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()
    val lyricsClock = LyricsClock()
    private val _lyricsCandidates = MutableStateFlow<List<LrclibTrack>>(emptyList())
    val lyricsCandidates: StateFlow<List<LrclibTrack>> = _lyricsCandidates.asStateFlow()
    private val _isSearchingLyricsCandidates = MutableStateFlow(false)
    val isSearchingLyricsCandidates: StateFlow<Boolean> = _isSearchingLyricsCandidates.asStateFlow()
    private val stemModelManager = StemModelManager(File(application.filesDir, "stem_models"))
    private val stemEngine = VocFtLiteRtEngine(stemModelManager)
    private val _stemState = MutableStateFlow<StemUiState>(StemUiState.CheckingModel)
    val stemState: StateFlow<StemUiState> = _stemState.asStateFlow()
    private var stemJob: Job? = null
    private val generatedStemTracks = ConcurrentHashMap<String, Track>()
    private val generatedStemSources = ConcurrentHashMap<String, Track>()
    private var currentLyricsTrack: Track? = null
    val currentPlayingOnlineTrack = MutableStateFlow<Track?>(null)

    val tracks: StateFlow<List<Track>> = combine(container.library.tracks, downloadsDao.observeAll()) { libTracks, downloadList ->
        if (downloadList.isEmpty()) return@combine libTracks
        val byUri = downloadList.filter { it.trackUri.isNotBlank() }.associateBy { it.trackUri }
        val byPath = downloadList.filter { it.destinationPath.isNotBlank() }.associateBy { it.destinationPath }
        val byId = downloadList.filter { it.trackUri.isNotBlank() }.associateBy { it.trackUri.substringAfterLast('/') }
        val byFileName = downloadList.filter { it.fileName.isNotBlank() }.associateBy { it.fileName.trim().lowercase() }
        val byFileStem = downloadList.filter { it.fileName.isNotBlank() }.associateBy { it.fileName.substringBeforeLast('.').trim().lowercase() }
        val byIdentity = downloadList.filter { it.recordingIdentity.isNotBlank() }.associateBy { it.recordingIdentity.trim().lowercase() }
        val byTitle = downloadList.filter { it.title.isNotBlank() }.associateBy { it.title.trim().lowercase() }

        libTracks.map { track ->
            val trackId = track.uri.substringAfterLast('/')
            val cleanDisplayName = track.displayName.trim().lowercase()
            val cleanStem = track.displayName.substringBeforeLast('.').trim().lowercase()
            val match = byUri[track.uri]
                ?: byPath[track.uri]
                ?: (if (trackId.isNotEmpty() && trackId.all { it.isDigit() }) byId[trackId] else null)
                ?: byFileName[cleanDisplayName]
                ?: byFileStem[cleanStem]
                ?: byIdentity[DownloadIngestionRequest.deriveRecordingIdentity(track.artist, track.title).lowercase()]
                ?: byTitle[track.title.trim().lowercase()]

            if (match != null) {
                // If title was corrupted by underscores from older downloads or media scanner, restore proper title
                val isCorruptedTitle = track.title.all { it == '_' || it == '-' || it == ' ' } || track.title.contains("___") || track.title.endsWith(".opus", true) || track.title.endsWith(".mp3", true) || track.title.endsWith(".m4a", true)
                val restoredTitle = if ((isCorruptedTitle || track.title.isBlank()) && match.title.isNotBlank()) match.title else track.title
                val restoredArtist = if ((track.artist.isBlank() || track.artist == "<unknown>" || track.artist.equals("Unknown Artist", true)) && match.artist.isNotBlank()) match.artist else track.artist
                val artwork = match.artworkUrl.takeIf { it.isNotBlank() } ?: track.customArtworkUri
                track.copy(
                    title = restoredTitle,
                    artist = restoredArtist,
                    customArtworkUri = artwork,
                )
            } else {
                track
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val favorites: StateFlow<Set<String>> = dao.observeFavoriteUris()
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    val historyUris: StateFlow<List<String>> = dao.observeHistory()
        .map { rows -> rows.map { it.trackUri } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val playlists = dao.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Persisted online track metadata mapped by URI so playlists show online + offline songs together. */
    val savedOnlinePlaylistTracks: StateFlow<Map<String, Track>> = container.playlistOnlineTracks.metadata
        .map { metaMap -> metaMap.mapValues { (_, meta) -> meta.toTrack() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, container.playlistOnlineTracks.snapshot().mapValues { it.value.toTrack() })

    fun resolvePlaylistTracks(
        uris: List<String>,
        localTracks: List<Track>,
        onlineMap: Map<String, Track>,
    ): List<Track> {
        if (uris.isEmpty()) return emptyList()
        val localByUri = localTracks.associateBy { it.uri }
        return uris.mapNotNull { uri ->
            localByUri[uri]
                ?: onlineMap[uri]
                ?: resolvedOnlineTracks[uri]
                ?: if (dev.auralis.studio.library.isOnlinePlaylistUri(uri)) {
                    dev.auralis.studio.library.SavedPlaylistTrackMeta(
                        uri = uri,
                        title = dev.auralis.studio.library.extractYouTubeVideoId(uri)?.let { "YouTube ($it)" }
                            ?: uri.substringAfterLast('/').substringBefore('?').ifBlank { uri },
                        artist = if (dev.auralis.studio.library.isYouTubeWatchUri(uri)) "YouTube" else "Online",
                    ).toTrack()
                } else null
        }
    }

    // ── GitHub Auto-Update Controller ───────────────────────────────────────
    val updateController = dev.auralis.studio.ui.controllers.UpdateController(
        appContext = appContext,
        settings = container.settings,
        networkMonitor = container.networkMonitor,
        scope = viewModelScope,
    )
    val availableUpdate: StateFlow<dev.auralis.studio.core.update.AppUpdateInfo?> = updateController.availableUpdate
    val isCheckingForUpdate: StateFlow<Boolean> = updateController.isCheckingForUpdate
    val updateStatusMessage: StateFlow<String?> = updateController.updateStatusMessage
    val autoCheckUpdates: StateFlow<Boolean> = updateController.autoCheckUpdates

    fun setAutoCheckUpdates(enabled: Boolean) = updateController.setAutoCheckUpdates(enabled)
    fun dismissUpdate() = updateController.dismissUpdate()
    fun skipUpdateVersion(tagName: String) = updateController.skipUpdateVersion(tagName)
    fun clearUpdateStatusMessage() = updateController.clearUpdateStatusMessage()
    fun checkForUpdates(manual: Boolean = false) = updateController.checkForUpdates(manual)

    // ── Personal Backup, Runtime Diagnostics & Auto-Skip Policy ────────────
    val backupAndDiagnostics = dev.auralis.studio.ui.controllers.BackupAndDiagnosticsController(
        appContext = appContext,
        dao = dao,
        settings = container.settings,
        onlineTracksStore = container.playlistOnlineTracks,
        discoveryPrefs = container.discoveryPreferences,
    )
    val diagnosticsLogs: StateFlow<List<String>> = backupAndDiagnostics.diagnosticsLogs
    private val smartRecoveryPolicy = dev.auralis.studio.ui.controllers.SmartPlaybackRecoveryPolicy()
    private var prefetchLyricsJob: Job? = null

    fun clearDiagnosticsLogs() = backupAndDiagnostics.clearDiagnosticsLogs()

    fun exportPersonalBackup() {
        viewModelScope.launch {
            val saved = backupAndDiagnostics.exportToDocuments()
            Toast.makeText(
                appContext,
                if (saved != null) appContext.getString(R.string.backup_exported)
                else appContext.getString(R.string.backup_failed),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun importPersonalBackup() {
        viewModelScope.launch {
            val res = backupAndDiagnostics.importFromDocuments()
            res.onSuccess { count ->
                Toast.makeText(appContext, appContext.getString(R.string.backup_imported, count), Toast.LENGTH_SHORT).show()
                refreshLibrary()
            }.onFailure { err ->
                Toast.makeText(appContext, err.localizedMessage ?: appContext.getString(R.string.backup_failed), Toast.LENGTH_SHORT).show()
            }
        }
    }

    val hiddenDiscoveryCount: StateFlow<Int> = combine(
        container.discoveryPreferences.hiddenArtistKeys,
        container.discoveryPreferences.hiddenTrackKeys,
    ) { artists, tracks -> artists.size + tracks.size }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    fun hideDiscoveryItem(item: dev.auralis.studio.library.DiscoveryMixItem) {
        container.discoveryPreferences.hideTrack(item)
        _discoveryFeed.value = discoveryEngine.filterHidden(_discoveryFeed.value)
        viewModelScope.launch { backupAndDiagnostics.maybeAutoBackup() }
        Toast.makeText(appContext, appContext.getString(R.string.discovery_item_hidden), Toast.LENGTH_SHORT).show()
    }

    fun hideDiscoveryArtist(artist: String) {
        container.discoveryPreferences.hideArtist(artist)
        _discoveryFeed.value = discoveryEngine.filterHidden(_discoveryFeed.value)
        viewModelScope.launch { backupAndDiagnostics.maybeAutoBackup() }
        Toast.makeText(appContext, appContext.getString(R.string.discovery_artist_hidden, artist), Toast.LENGTH_SHORT).show()
    }

    fun clearHiddenDiscovery() {
        container.discoveryPreferences.clearHidden()
        refreshDiscoveryFeed(includeOnline = true, force = true)
    }

    fun downloadDiscoveryMix(mix: dev.auralis.studio.library.DiscoveryMix) {
        val onlineItems = mix.items.mapNotNull { it.onlineRecording }
        if (onlineItems.isEmpty()) return
        downloadRecordingsBatch(onlineItems)
    }

    fun downloadRecordingsBatch(recordings: List<CanonicalRecording>) {
        if (recordings.isEmpty()) return
        Toast.makeText(appContext, appContext.getString(R.string.batch_download_started, recordings.size), Toast.LENGTH_SHORT).show()
        recordings.forEach { rec -> downloadOnlineTrack(rec) }
    }

    private data class StreamCandidate(
        val url: String,
        val headers: Map<String, String>,
        val formatId: String,
    )

    private val onlineSourceByStreamUri = ConcurrentHashMap<String, CanonicalRecording>()
    private val activeFallbackTrackByStreamUri = ConcurrentHashMap<String, Track>()
    private val fallbackFormatsByStreamUri = ConcurrentHashMap<String, java.util.ArrayDeque<StreamCandidate>>()
    private val retriedStreamIdentities = ConcurrentHashMap.newKeySet<String>()

    private fun buildPlayableCandidates(
        resolvedMedia: dev.auralis.studio.resolver.api.ResolverResult.Success,
    ): List<StreamCandidate> {
        val seenUrls = mutableSetOf<String>()
        val result = mutableListOf<StreamCandidate>()
        val rawById = resolvedMedia.media.rawFormats.associateBy { it.formatId }
        val leaseHeaders = resolvedMedia.lease?.headers.orEmpty()

        fun push(url: String?, headers: Map<String, String>, formatId: String) {
            val clean = url?.trim().orEmpty()
            if (clean.isBlank() || !seenUrls.add(clean)) return
            val effectiveHeaders = headers.takeIf { it.isNotEmpty() } ?: leaseHeaders
            dev.auralis.studio.playback.LyruneDataSourceFactory.registerHeaders(clean, effectiveHeaders)
            result.add(StreamCandidate(clean, effectiveHeaders, formatId))
        }

        val preferredDescriptor = dev.auralis.studio.resolver.api.ResolverFormatSelector.selectBestDescriptor(
            formats = resolvedMedia.media.formats,
            preference = dev.auralis.studio.resolver.api.AudioQualityPreference.BEST,
            requirePermittedDownload = false,
            allowSegmentedFallback = true,
        )
        preferredDescriptor?.let { desc ->
            rawById[desc.formatId]?.let { raw ->
                push(raw.url, raw.httpHeaders, raw.formatId.orEmpty())
            }
        }
        resolvedMedia.lease?.let { lease ->
            push(lease.url, lease.headers, lease.formatId)
        }

        val rankedFallbackDescriptors = resolvedMedia.media.formats
            .filter {
                (it.mediaKind == dev.auralis.studio.resolver.api.MediaKind.AUDIO_ONLY ||
                    it.mediaKind == dev.auralis.studio.resolver.api.MediaKind.MUXED_AUDIO_VIDEO) &&
                    it.drmState == dev.auralis.studio.resolver.api.DrmState.NONE &&
                    it.resolutionMode != dev.auralis.studio.resolver.api.ResolutionMode.ENGINE_REQUIRED
            }
            .sortedWith(
                compareByDescending<dev.auralis.studio.resolver.api.ResolvedFormatDescriptor> {
                    it.mediaKind == dev.auralis.studio.resolver.api.MediaKind.AUDIO_ONLY
                }
                    .thenByDescending { it.resolutionMode == dev.auralis.studio.resolver.api.ResolutionMode.SEGMENTED_RESOURCE }
                    .thenByDescending { it.bitrateKbps ?: 0.0 },
            )
        for (desc in rankedFallbackDescriptors) {
            rawById[desc.formatId]?.let { raw ->
                push(raw.url, raw.httpHeaders, raw.formatId.orEmpty())
            }
        }
        for (raw in resolvedMedia.media.rawFormats) {
            if (raw.isAudioOnly) push(raw.url, raw.httpHeaders, raw.formatId.orEmpty())
        }
        for (raw in resolvedMedia.media.rawFormats) {
            push(raw.url, raw.httpHeaders, raw.formatId.orEmpty())
        }
        return result
    }
    val audioConfig = MutableStateFlow(AudioConfig())
    val themeSettings = MutableStateFlow(ThemeSettings())
    val homeLayoutSettings = MutableStateFlow(HomeLayoutSettings())
    val musicFolders = container.settings.musicFolderUris
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    val minimumTrackDuration = container.settings.minimumTrackDurationMs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 15_000L)
    val searchQuery = MutableStateFlow("")
    val isScanning = MutableStateFlow(false)
    val libraryError = MutableStateFlow<String?>(null)
    private val _sleepTimerRemainingMs = MutableStateFlow<Long?>(null)
    val sleepTimerRemainingMs: StateFlow<Long?> = _sleepTimerRemainingMs.asStateFlow()
    private var sleepTimerJob: Job? = null
    private var audioSaveJob: Job? = null
    private var themeSaveJob: Job? = null

    // ── Shared Experience, DSP, Stats/Rewind, Smart Playlists & Portability ───
    val audioDspController = AudioDspController(
        context = appContext,
        scope = viewModelScope,
        onPausePlayback = {
            if (playbackState.value.isPlaying) {
                playback.playPause()
            }
        },
        onAudioConfigChanged = { updatedConfig ->
            updateAudio(updatedConfig)
        },
    )
    val audioDspState: StateFlow<AudioDspState> = audioDspController.state
    val eqPresets: List<DspEqPreset> get() = audioDspController.eqPresets

    val dualDeckController = DualDeckPlayerController(
        context = appContext,
        scope = viewModelScope,
        dataSourceFactory = dev.auralis.studio.playback.LyruneDataSourceFactory(appContext),
        trackResolver = ::resolveOnlineTrackStream,
    )
    val dualDeckState: StateFlow<DualDeckRuntimeState> = dualDeckController.dualDeckState

    val statsEngine = StatsAndDiscoveryEngine(appContext)
    val moodGenreCards: List<MoodGenreCard> get() = statsEngine.moodGenreCards

    val selectedExperience: StateFlow<AppExperience> = container.settings.selectedExperience
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppExperience.LYRUNE)

    val experienceUiPrefs: StateFlow<ExperienceUiPreferences> = container.settings.experienceUiPreferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, ExperienceUiPreferences())

    private val _statsRevision = MutableStateFlow(0)
    private var lastListenTickAtMs = 0L
    private var lastTrackedUri: String? = null
    private var pendingListenUri: String? = null
    private var pendingListenDeltaMs = 0L
    private var pendingListenTrack: Track? = null
    private var lastDiscoveryAttemptMs = 0L
    private var hasCompletedInitialLibraryScan = false
    private var hasBuiltDiscoveryWithLibrary = false
    private var lyricsResolveJob: Job? = null

    private val _isTranslatingLyrics = MutableStateFlow(false)
    val isTranslatingLyrics: StateFlow<Boolean> = _isTranslatingLyrics.asStateFlow()

    private val _isRestoringCovers = MutableStateFlow(false)
    val isRestoringCovers: StateFlow<Boolean> = _isRestoringCovers.asStateFlow()

    private val _coverRestoreMessage = MutableStateFlow<String?>(null)
    val coverRestoreMessage: StateFlow<String?> = _coverRestoreMessage.asStateFlow()

    private val _videoComments = MutableStateFlow<List<VideoCommentItem>>(emptyList())
    val videoComments: StateFlow<List<VideoCommentItem>> = _videoComments.asStateFlow()
    private val _isLoadingVideoComments = MutableStateFlow(false)
    val isLoadingVideoComments: StateFlow<Boolean> = _isLoadingVideoComments.asStateFlow()

    private val _sharedUrlResolution = MutableStateFlow<SharedUrlResolution?>(null)
    val sharedUrlResolution: StateFlow<SharedUrlResolution?> = _sharedUrlResolution.asStateFlow()
    private val _isResolvingSharedUrl = MutableStateFlow(false)
    val isResolvingSharedUrl: StateFlow<Boolean> = _isResolvingSharedUrl.asStateFlow()

    private val experienceSwitchController = ExperienceSwitchController(container.settings) {
        _sharedUrlResolution.value = null
        _videoComments.value = emptyList()
        _lyricsCandidates.value = emptyList()
        searchQuery.value = ""
    }

    private val commentsJson = Json { ignoreUnknownKeys = true; isLenient = true }
    private val commentsHttpClient by lazy {
        HttpClient(OkHttp) {
            expectSuccess = false
            install(HttpTimeout) {
                connectTimeoutMillis = 8_000
                requestTimeoutMillis = 12_000
                socketTimeoutMillis = 12_000
            }
        }
    }

    // ── Online Search & Downloads ─────────────────────────────────────────────
    private val prefs = application.getSharedPreferences("aura_studio_prefs", Context.MODE_PRIVATE)
    val downloadFolderLocation = MutableStateFlow(prefs.getString("download_folder_name", "Music/Lyrune/") ?: "Music/Lyrune/")
    val downloadFolderUri = MutableStateFlow(prefs.getString("download_folder_uri", null))

    val mediaResolver: dev.auralis.studio.resolver.api.MediaResolver get() = container.mediaResolver

    private val providerRegistry = container.musicProviders

    fun setDownloadLocation(uri: Uri, folderName: String) {
        prefs.edit()
            .putString("download_folder_uri", uri.toString())
            .putString("download_folder_name", folderName)
            .apply()
        downloadFolderUri.value = uri.toString()
        downloadFolderLocation.value = folderName
    }

    fun resetDownloadLocation() {
        prefs.edit()
            .remove("download_folder_uri")
            .putString("download_folder_name", "Music/Lyrune/")
            .apply()
        downloadFolderUri.value = null
        downloadFolderLocation.value = "Music/Lyrune/"
    }

    private val _onlineSearchQuery = MutableStateFlow("")
    val onlineSearchQuery: StateFlow<String> = _onlineSearchQuery.asStateFlow()
    private val _onlineSearchNonce = MutableStateFlow(0)
    private var loadMoreJob: Job? = null
    private var playlistSearchJob: Job? = null
    private val _onlineResults = MutableStateFlow<List<UnifiedTrack>>(emptyList())
    val onlineResults: StateFlow<List<UnifiedTrack>> = _onlineResults.asStateFlow()
    private val _isSearchingOnline = MutableStateFlow(false)
    val isSearchingOnline: StateFlow<Boolean> = _isSearchingOnline.asStateFlow()
    private val _isSearchingOnlineMore = MutableStateFlow(false)
    val isSearchingOnlineMore: StateFlow<Boolean> = _isSearchingOnlineMore.asStateFlow()
    private val _onlineSearchPage = MutableStateFlow(0)
    val onlineSearchPage: StateFlow<Int> = _onlineSearchPage.asStateFlow()
    private val _hasMoreOnline = MutableStateFlow(true)
    val hasMoreOnline: StateFlow<Boolean> = _hasMoreOnline.asStateFlow()
    private val _onlineProviderFailures = MutableStateFlow(0)
    val onlineProviderFailures: StateFlow<Int> = _onlineProviderFailures.asStateFlow()
    private val _providersPending = MutableStateFlow(0)
    val providersPending: StateFlow<Int> = _providersPending.asStateFlow()
    val downloadQuality: StateFlow<DownloadQuality> = container.settings.downloadQuality
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadQuality.BEST_AVAILABLE)
    val downloads: StateFlow<List<DownloadEntity>> = downloadsDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recentDownloads: StateFlow<List<DownloadEntity>> = downloadsDao.observeByStatus(DownloadStatus.COMPLETED.name)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recentSearches: StateFlow<List<String>> = container.settings.recentSearches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val youtubeApiKey: StateFlow<String> = container.settings.youtubeApiKey
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    fun setYoutubeApiKey(key: String) {
        viewModelScope.launch {
            container.settings.setYoutubeApiKey(key)
        }
    }

    val geminiApiKey: StateFlow<String> = container.settings.geminiApiKey
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    fun setGeminiApiKey(key: String) {
        viewModelScope.launch {
            container.settings.setGeminiApiKey(key)
        }
    }

    val translationTargetLang: StateFlow<String> = container.settings.translationTargetLang
        .stateIn(viewModelScope, SharingStarted.Eagerly, "ar")

    fun setTranslationTargetLang(langCode: String) {
        viewModelScope.launch {
            container.settings.setTranslationTargetLang(langCode)
        }
    }

    val appDisplayName: StateFlow<String> = container.settings.appDisplayName
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val activeAppIconAlias: StateFlow<String> = container.settings.activeAppIconAlias
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "default")

    val youtubeLyricsTranslation: StateFlow<Boolean> = container.settings.youtubeLyricsTranslation
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setAppDisplayName(name: String) {
        viewModelScope.launch {
            container.settings.setAppDisplayName(name)
        }
    }

    fun setActiveAppIconAlias(alias: String) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val success = dev.auralis.studio.settings.AppIconManager.setAppIcon(app, alias)
            if (success) {
                container.settings.setActiveAppIconAlias(alias)
            }
        }
    }

    fun setYoutubeLyricsTranslation(enabled: Boolean) {
        viewModelScope.launch {
            container.settings.setYoutubeLyricsTranslation(enabled)
        }
    }

    val recommendationEngine = container.smartRecommendationEngine
    val podcastRepository = container.podcastRepository
    val discoveryEngine = container.discoveryEngine
    val queueCoordinator = dev.auralis.studio.playback.PlaybackQueueCoordinator()
    private val _offlineRecommendations = MutableStateFlow<List<Track>>(emptyList())
    val offlineRecommendations: StateFlow<List<Track>> = _offlineRecommendations.asStateFlow()
    private val _onlineRecommendations = MutableStateFlow<List<UnifiedTrack>>(emptyList())
    val onlineRecommendations: StateFlow<List<UnifiedTrack>> = _onlineRecommendations.asStateFlow()

    // ── Infinite Smart Autoplay & Queue State ────────────────────────────────
    private val _autoplayEnabled = MutableStateFlow(prefs.getBoolean("infinite_autoplay_enabled", true))
    val autoplayEnabled: StateFlow<Boolean> = _autoplayEnabled.asStateFlow()

    fun setAutoplayEnabled(enabled: Boolean) {
        _autoplayEnabled.value = enabled
        prefs.edit().putBoolean("infinite_autoplay_enabled", enabled).apply()
    }

    fun toggleAutoplay() {
        setAutoplayEnabled(!_autoplayEnabled.value)
    }

    private val _onlineUpNextQueue = MutableStateFlow<List<CanonicalRecording>>(emptyList())
    val onlineUpNextQueue: StateFlow<List<CanonicalRecording>> = _onlineUpNextQueue.asStateFlow()

    private val _activePlaylistSession = MutableStateFlow<ActivePlaylistSession?>(null)
    val activePlaylistSession: StateFlow<ActivePlaylistSession?> = _activePlaylistSession.asStateFlow()

    fun clearActivePlaylistSession() {
        _activePlaylistSession.value = null
    }

    private val _onlinePlaylistResults = MutableStateFlow<List<OnlinePlaylist>>(emptyList())
    val onlinePlaylistResults: StateFlow<List<OnlinePlaylist>> = _onlinePlaylistResults.asStateFlow()

    private val _isSearchingPlaylists = MutableStateFlow(false)
    val isSearchingPlaylists: StateFlow<Boolean> = _isSearchingPlaylists.asStateFlow()

    private val playedOnlineIdentities = ConcurrentHashMap.newKeySet<String>()
    private val playedOnlineHistory = java.util.ArrayDeque<Track>()
    private val resolvedOnlineTracks = ConcurrentHashMap<String, Track>()
    private var isResolvingNextTrack = false
    private var lastResolvedTrackIdentity: String? = null

    private val _isSearchingRecommendations = MutableStateFlow(false)
    val isSearchingRecommendations: StateFlow<Boolean> = _isSearchingRecommendations.asStateFlow()
    val isLoadingRecommendations: StateFlow<Boolean> = _isSearchingRecommendations.asStateFlow()
    private var recommendationJob: Job? = null
    private var onlineRecommendationJob: Job? = null
    private var playOnlineJob: Job? = null
    private var autoplayFetchJob: Job? = null
    private var prefetchNextJob: Job? = null
    private var playNextOnlineJob: Job? = null

    // ── Workstream 4: Podcasts, Video Podcasts, Lectures & Audiobooks ───────
    private val _selectedPodcastCategory = MutableStateFlow(dev.auralis.studio.library.PodcastCategory.TECHNOLOGY)
    val selectedPodcastCategory: StateFlow<dev.auralis.studio.library.PodcastCategory> = _selectedPodcastCategory.asStateFlow()

    private val _podcastEpisodes = MutableStateFlow<List<dev.auralis.studio.library.PodcastEpisode>>(emptyList())
    val podcastEpisodes: StateFlow<List<dev.auralis.studio.library.PodcastEpisode>> = _podcastEpisodes.asStateFlow()

    private val _isLoadingPodcasts = MutableStateFlow(false)
    val isLoadingPodcasts: StateFlow<Boolean> = _isLoadingPodcasts.asStateFlow()

    private val _podcastSearchQuery = MutableStateFlow("")
    val podcastSearchQuery: StateFlow<String> = _podcastSearchQuery.asStateFlow()

    private val _activePodcastEpisode = MutableStateFlow<dev.auralis.studio.library.PodcastEpisode?>(null)
    val activePodcastEpisode: StateFlow<dev.auralis.studio.library.PodcastEpisode?> = _activePodcastEpisode.asStateFlow()

    private val _podcastPlaybackMode = MutableStateFlow(dev.auralis.studio.library.PodcastPlaybackMode.AUDIO_ONLY)
    val podcastPlaybackMode: StateFlow<dev.auralis.studio.library.PodcastPlaybackMode> = _podcastPlaybackMode.asStateFlow()

    private val _podcastVideoStreamUrl = MutableStateFlow<String?>(null)
    val podcastVideoStreamUrl: StateFlow<String?> = _podcastVideoStreamUrl.asStateFlow()

    private val _activeEpisodeTranscript = MutableStateFlow<dev.auralis.studio.library.OfflineEpisodeTranscript?>(null)
    val activeEpisodeTranscript: StateFlow<dev.auralis.studio.library.OfflineEpisodeTranscript?> = _activeEpisodeTranscript.asStateFlow()

    private val _isDownloadingTranscript = MutableStateFlow(false)
    val isDownloadingTranscript: StateFlow<Boolean> = _isDownloadingTranscript.asStateFlow()

    private val _autoSavePodcastTranscripts = MutableStateFlow(false)
    val autoSavePodcastTranscripts: StateFlow<Boolean> = _autoSavePodcastTranscripts.asStateFlow()

    private val _podcastResumePositions = MutableStateFlow<Map<String, dev.auralis.studio.library.EpisodePlaybackState>>(emptyMap())
    val podcastResumePositions: StateFlow<Map<String, dev.auralis.studio.library.EpisodePlaybackState>> = _podcastResumePositions.asStateFlow()

    // ── Workstream 5: Spotify-Style Discovery & Smart Mixes ─────────────────
    private val _discoveryFeed = MutableStateFlow(dev.auralis.studio.library.DiscoveryFeed())
    val discoveryFeed: StateFlow<dev.auralis.studio.library.DiscoveryFeed> = _discoveryFeed.asStateFlow()

    private val _isLoadingDiscovery = MutableStateFlow(false)
    val isLoadingDiscovery: StateFlow<Boolean> = _isLoadingDiscovery.asStateFlow()

    private val _activeSmartRadioMix = MutableStateFlow<dev.auralis.studio.library.DiscoveryMix?>(null)
    val activeSmartRadioMix: StateFlow<dev.auralis.studio.library.DiscoveryMix?> = _activeSmartRadioMix.asStateFlow()

    val currentPlayingTrack: StateFlow<Track?> = combine(
        playbackState.map { it.currentMediaItem }.distinctUntilChanged(),
        tracks,
        currentPlayingOnlineTrack,
    ) { mediaItem, allTracks, onlineTrack ->
        val uri = mediaItem?.mediaId ?: return@combine null
        val found = allTracks.firstOrNull { it.uri == uri }
            ?: (if (onlineTrack?.uri == uri) onlineTrack else null)
            ?: resolvedOnlineTracks[uri]
            ?: generatedTrack(uri)
        val meta = mediaItem.mediaMetadata
        if (found != null && found.artworkUri == null && meta.artworkUri != null) {
            found.copy(customArtworkUri = meta.artworkUri.toString())
        } else {
            found ?: Track(
                id = -1L,
                uri = uri,
                title = meta.title?.toString() ?: onlineTrack?.title.orEmpty(),
                artist = meta.artist?.toString() ?: onlineTrack?.artist.orEmpty(),
                album = meta.albumTitle?.toString() ?: onlineTrack?.album.orEmpty(),
                customArtworkUri = meta.artworkUri?.toString() ?: onlineTrack?.customArtworkUri,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val listeningStats: StateFlow<ListeningStatsSummary> = combine(
        tracks,
        dao.observeHistory(250),
        _statsRevision,
    ) { allTracks, roomHistory, _ ->
        statsEngine.computeStatsSummary(allTracks, roomHistory)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListeningStatsSummary())

    val rewindSlides: StateFlow<List<RewindStorySlide>> = combine(
        listeningStats,
        tracks,
    ) { summary, allTracks ->
        statsEngine.generateRewindSlides(summary, allTracks)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val smartPlaylistPresets: StateFlow<List<SmartPlaylistPreset>> = combine(
        tracks,
        favorites,
        dao.observeHistory(250),
        downloadsDao.observeByStatus(DownloadStatus.COMPLETED.name),
        _statsRevision,
    ) { allTracks, favSet, roomHistory, completedDownloads, _ ->
        val downloadedUris = completedDownloads.mapNotNull { it.trackUri.takeIf(String::isNotBlank) }.toSet()
        statsEngine.generateSmartPlaylists(
            allTracks = allTracks,
            favorites = favSet,
            roomHistory = roomHistory,
            downloadedUris = downloadedUris,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val audioSignalPath: StateFlow<List<AudioSignalPathStage>> = combine(
        audioDspState,
        currentPlayingTrack,
        audioConfig,
    ) { _, track, config ->
        audioDspController.buildSignalPathStages(track, config)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), audioDspController.buildSignalPathStages(null))

    fun refreshRecommendations(track: Track?) {
        recommendationJob?.cancel()
        recommendationJob = viewModelScope.launch {
            val offline = recommendationEngine.getOfflineRecommendations(
                currentTrack = track,
                allTracks = tracks.value,
                historyUris = historyUris.value,
                favorites = favorites.value,
                limit = 35,
            )
            _offlineRecommendations.value = offline
            if (track != null && container.networkMonitor.currentOnline) {
                _isSearchingRecommendations.value = true
                try {
                    val online = recommendationEngine.getOnlineRecommendations(track, limit = 30)
                    if (online.isNotEmpty()) {
                        _onlineRecommendations.value = online
                    } else if (_onlineRecommendations.value.isEmpty()) {
                        loadSeedOnlineRecommendations()
                    }
                } finally {
                    _isSearchingRecommendations.value = false
                }
            } else if (_onlineRecommendations.value.isEmpty() && container.networkMonitor.currentOnline) {
                refreshOnlineRecommendations()
            }
        }
    }

    fun refreshOnlineRecommendations() {
        if (!container.networkMonitor.currentOnline) return
        onlineRecommendationJob?.cancel()
        onlineRecommendationJob = viewModelScope.launch {
            _isSearchingRecommendations.value = true
            try {
                val anchorTrack = currentLyricsTrack
                    ?: currentPlayingTrack.value
                    ?: historyUris.value.firstOrNull()?.let { uri -> tracks.value.firstOrNull { it.uri == uri } }
                    ?: favorites.value.firstOrNull()?.let { uri -> tracks.value.firstOrNull { it.uri == uri } }
                    ?: tracks.value.firstOrNull()

                val recs = if (anchorTrack != null) {
                    recommendationEngine.getOnlineRecommendations(anchorTrack, limit = 30)
                } else {
                    emptyList()
                }
                if (recs.isNotEmpty()) {
                    _onlineRecommendations.value = recs
                } else {
                    loadSeedOnlineRecommendations()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w("MainViewModel", "Failed refreshing online recommendations: ${e.message}")
            } finally {
                _isSearchingRecommendations.value = false
            }
        }
    }

    private suspend fun loadSeedOnlineRecommendations() {
        val recentQuery = recentSearches.value.firstOrNull()?.takeIf { it.isNotBlank() }
        val likedArtist = favorites.value.firstOrNull()
            ?.let { uri -> tracks.value.firstOrNull { it.uri == uri }?.artist }
            ?.takeIf { it.isNotBlank() && !it.contains("unknown", ignoreCase = true) }
        val seedQueries = listOfNotNull(
            recentQuery,
            likedArtist?.let { "$it official audio" },
            "popular songs official audio",
            "arabic hit songs official audio",
            "top pop songs official audio",
        ).distinct()

        val collected = mutableListOf<dev.auralis.studio.online.OnlineTrack>()
        for (seed in seedQueries) {
            if (collected.size >= 24) break
            val res = withContext(Dispatchers.IO) {
                container.youtubeProvider.search(seed, page = 0)
            }
            if (res is ProviderResult.Success && res.data.isNotEmpty()) {
                val filtered = res.data.filter {
                    dev.auralis.studio.library.SmartRecommendationEngine.isMusicSongCandidate(it.title, it.durationMs)
                }
                collected.addAll(filtered)
            }
        }
        val merged = UnifiedTrackMerger.merge(collected).take(30)
        if (merged.isNotEmpty()) {
            _onlineRecommendations.value = merged
        }
    }

    val searchResults: StateFlow<List<Track>> = combine(
        searchQuery.debounce(180),
        tracks,
    ) { query, allTracks ->
        dev.auralis.studio.library.SearchEngine.search(allTracks, query)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        playback.onExplicitSessionStart = { anchorUri ->
            resetPlaybackSessionAnchor(anchorUri = anchorUri, clearAutoplayQueue = true, persistAnchor = true)
        }
        playback.onExplicitPlayNext = { uris ->
            prefetchNextJob?.cancel()
            prefetchNextJob = null
            isResolvingNextTrack = false
            queueCoordinator.registerExplicitPlayNext(uris)
        }
        viewModelScope.launch {
            container.settings.autoSavePodcastTranscripts.collect { enabled ->
                _autoSavePodcastTranscripts.value = enabled
            }
        }
        viewModelScope.launch {
            container.settings.podcastPlaybackMode.collect { modeStr ->
                _podcastPlaybackMode.value = runCatching {
                    dev.auralis.studio.library.PodcastPlaybackMode.valueOf(modeStr)
                }.getOrDefault(dev.auralis.studio.library.PodcastPlaybackMode.AUDIO_ONLY)
            }
        }
        viewModelScope.launch {
            _podcastResumePositions.value = podcastRepository.getAllResumePositions()
        }
        viewModelScope.launch {
            container.settings.youtubeApiKey.collect { key ->
                container.youtubeProvider.updateApiKey(key)
            }
        }
        viewModelScope.launch {
            container.settings.geminiApiKey.collect { key ->
                dev.auralis.studio.lyrics.LyricsTranslator.configuredGeminiApiKey = key.trim()
            }
        }
        viewModelScope.launch {
            audioConfig.value = container.settings.audioConfig.first()
            audioDspController.syncFromAudioConfig(audioConfig.value)
            playback.applyAudioConfig(audioConfig.value)
        }
        viewModelScope.launch {
            statsEngine.load()
            _statsRevision.value += 1
        }
        viewModelScope.launch {
            audioDspController.state.map { it.sleepTimerRemainingMs }.distinctUntilChanged().collect { remaining ->
                _sleepTimerRemainingMs.value = remaining
            }
        }
        viewModelScope.launch {
            container.settings.themeSettings.collect { settings ->
                themeSettings.value = settings
            }
        }
        viewModelScope.launch {
            container.settings.homeLayoutSettings.collect { settings ->
                homeLayoutSettings.value = settings
            }
        }

        viewModelScope.launch {
            playback.appliedAudioConfig.collect { applied ->
                if (applied != null && applied == audioConfig.value) {
                    container.settings.setAudioConfig(applied)
                }
            }
        }
        viewModelScope.launch {
            playbackState.map { it.currentMediaItem?.mediaId }
                .distinctUntilChanged()
                .collectLatest { mediaId ->
                    val track = mediaId?.let(::trackForLyrics)
                    currentLyricsTrack = track
                    // Never block track transitions, online metadata sync, or next-track prefetch on slow lyrics APIs!
                    onTrackTransitioned(track)
                    refreshRecommendations(track)
                    lyricsResolveJob?.cancel()
                    if (track == null) {
                        _lyricsState.value = LyricsUiState.NotFound
                    } else {
                        smartRecoveryPolicy.onPlaybackRecovered()
                        lyricsResolveJob = viewModelScope.launch {
                            resolveLyrics(track)
                        }
                        // Background prefetch lyrics & cached translation for the next track in queue
                        prefetchLyricsJob?.cancel()
                        prefetchLyricsJob = viewModelScope.launch {
                            delay(2_000L)
                            val q = playbackState.value.queue
                            val nextIdx = playbackState.value.currentIndex + 1
                            val nextTrack = if (nextIdx in q.indices) {
                                trackForLyrics(q[nextIdx].mediaId)
                            } else null
                            if (nextTrack != null && nextTrack.uri != track.uri) {
                                container.lyrics.prefetchLyricsAndTranslation(
                                    track = nextTrack,
                                    targetLang = translationTargetLang.value,
                                    translateIfOnline = false,
                                )
                            }
                        }
                    }
                }
        }
        viewModelScope.launch {
            tracks.collect { allTracks ->
                if (allTracks.isNotEmpty()) {
                    if (_offlineRecommendations.value.isEmpty()) {
                        refreshRecommendations(currentLyricsTrack)
                    }
                    // Rebuild discovery mixes once real local library tracks load so generic empty-library
                    // fallbacks ("trending music hits") are NEVER locked in permanently.
                    if (!hasBuiltDiscoveryWithLibrary) {
                        hasBuiltDiscoveryWithLibrary = true
                        refreshDiscoveryFeed(includeOnline = true, force = true)
                    }
                }
            }
        }
        viewModelScope.launch {
            playbackState.collect { state ->
                if (state.connected && playback.controllerInstance != null) {
                    audioDspController.attachPlayer(playback.controllerInstance)
                    dualDeckController.attachDeckAPlayer(playback.controllerInstance)
                }
                val activeTrack = currentPlayingTrack.value
                val meta = state.currentMediaItem?.mediaMetadata
                dualDeckController.syncDeckASnapshot(
                    title = activeTrack?.title?.ifBlank { meta?.title?.toString().orEmpty() }
                        ?: meta?.title?.toString().orEmpty(),
                    artist = activeTrack?.artist?.ifBlank { meta?.artist?.toString().orEmpty() }
                        ?: meta?.artist?.toString().orEmpty(),
                    artworkUri = activeTrack?.artworkUri ?: meta?.artworkUri?.toString(),
                    positionMs = state.positionMs,
                    durationMs = state.durationMs.takeIf { it > 0L } ?: activeTrack?.durationMs ?: 0L,
                    isPlaying = state.isPlaying,
                )
                val effectiveSpeed = when {
                    kotlin.math.abs(state.playbackSpeed - 1.0f) > 0.01f -> state.playbackSpeed
                    audioConfig.value.dspEnabled && kotlin.math.abs(audioConfig.value.speed - 1.0f) > 0.01f -> audioConfig.value.speed
                    else -> state.playbackSpeed
                }
                lyricsClock.update(state.positionMs, state.isPlaying, effectiveSpeed)
                val nowMs = System.currentTimeMillis()
                if (hasCompletedInitialLibraryScan &&
                    _discoveryFeed.value.dailyMixes.isEmpty() &&
                    !_isLoadingDiscovery.value &&
                    nowMs - lastDiscoveryAttemptMs >= 120_000L
                ) {
                    lastDiscoveryAttemptMs = nowMs
                    refreshDiscoveryFeed(includeOnline = true)
                }

                val currentUri = state.currentMediaItem?.mediaId
                if (state.isPlaying && !currentUri.isNullOrBlank()) {
                    if (lastTrackedUri == currentUri && lastListenTickAtMs > 0L) {
                        val delta = (nowMs - lastListenTickAtMs).coerceIn(0L, 15_000L)
                        if (delta >= 4_000L) {
                            lastListenTickAtMs = nowMs
                            pendingListenUri = currentUri
                            pendingListenTrack = activeTrack
                            pendingListenDeltaMs += delta
                            if (pendingListenDeltaMs >= 30_000L) {
                                flushPendingListenDuration(nowMs)
                            }
                        }
                    } else {
                        if (pendingListenDeltaMs > 0L && pendingListenUri != currentUri) {
                            flushPendingListenDuration(nowMs)
                        }
                        lastTrackedUri = currentUri
                        lastListenTickAtMs = nowMs
                        pendingListenUri = currentUri
                        pendingListenTrack = activeTrack
                    }
                } else {
                    if (pendingListenDeltaMs > 0L) {
                        flushPendingListenDuration(nowMs)
                    }
                    lastListenTickAtMs = 0L
                }

                // Just-In-Time Continuous Autoplay & Lookahead Resolution (N+1)
                if ((_autoplayEnabled.value || _activePlaylistSession.value != null) && state.isPlaying) {
                    val queueRemaining = state.queue.size - (state.currentIndex + 1)
                    if (queueRemaining <= 0) {
                        triggerPreFetchNextTrack()
                    }
                }
            }
        }
        viewModelScope.launch {
            combine(
                _onlineSearchQuery
                    .debounce(200)
                    .map { it.trim() },
                _onlineSearchNonce,
            ) { query, nonce -> query to nonce }
                .distinctUntilChanged()
                .flatMapLatest { (query, _) ->
                    loadMoreJob?.cancel()
                    _onlineSearchPage.value = 0
                    _hasMoreOnline.value = true
                    _isSearchingOnlineMore.value = false
                    if (query.isBlank()) {
                        _isSearchingOnline.value = false
                        _onlineResults.value = emptyList()
                        _onlineProviderFailures.value = 0
                        _providersPending.value = 0
                        flowOf(dev.auralis.studio.online.SearchSnapshot.EMPTY)
                    } else {
                        _isSearchingOnline.value = true
                        container.unifiedSearch.search(query, page = 0)
                    }
                }
                .collectLatest { snapshot ->
                    _onlineResults.value = snapshot.recordings
                    _onlineProviderFailures.value = snapshot.failures.size
                    _providersPending.value = snapshot.providersPending
                    _isSearchingOnline.value = !snapshot.isComplete
                }
        }
        refreshLibrary()
        refreshOnlineRecommendations()
        viewModelScope.launch {
            container.networkMonitor.isOnline.collect { online ->
                if (online && _onlineRecommendations.value.isEmpty()) {
                    refreshOnlineRecommendations()
                }
            }
        }
        viewModelScope.launch { refreshStemModelState() }
        viewModelScope.launch {
            downloadsDao.observeByStatus(DownloadStatus.COMPLETED.name)
                .distinctUntilChanged { old, new -> old.map { it.id } == new.map { it.id } }
                .collect { list ->
                    if (list.isNotEmpty()) {
                        delay(350)
                        refreshLibrary()
                    }
                }
        }
        // Automatically fall back to alternate formats (e.g. HLS itag 234) or refresh expired/403 YouTube streams
        playback.onPlayerErrorCallback = { error, failedUri, failedPosMs ->
            val rec = failedUri?.let { onlineSourceByStreamUri[it] }
            val failedTrack = failedUri?.let { activeFallbackTrackByStreamUri[it] ?: resolvedOnlineTracks[it] }
            val isNetworkOrHttpError =
                error.errorCodeName.contains("BAD_HTTP_STATUS") ||
                    error.errorCodeName.contains("IO_UNSPECIFIED") ||
                    error.errorCodeName.contains("PARSING_CONTAINER") ||
                    error.errorCodeName.contains("NETWORK_CONNECTION")

            val remainingQueue = if (isNetworkOrHttpError && !failedUri.isNullOrBlank()) {
                fallbackFormatsByStreamUri.remove(failedUri)
            } else null
            val nextCandidate = remainingQueue?.pollFirst()

            if (nextCandidate != null && failedTrack != null) {
                val switched = failedTrack.copy(uri = nextCandidate.url)
                dev.auralis.studio.playback.LyruneDataSourceFactory.registerHeaders(nextCandidate.url, nextCandidate.headers)
                resolvedOnlineTracks[nextCandidate.url] = switched
                activeFallbackTrackByStreamUri[nextCandidate.url] = switched
                if (rec != null) onlineSourceByStreamUri[nextCandidate.url] = rec
                if (remainingQueue.isNotEmpty()) {
                    fallbackFormatsByStreamUri[nextCandidate.url] = remainingQueue
                }
                val ytId = rec?.onlineSources?.firstOrNull { it.provider.equals("youtube", true) }?.id
                if (!ytId.isNullOrBlank()) {
                    container.lyrics.registerYouTubeVideoId(
                        trackUri = nextCandidate.url,
                        videoId = ytId,
                        isLongFormOrPodcast = switched.durationMs > 12 * 60_000L,
                    )
                }
                Log.w("MainViewModel", "Playback error (${error.errorCodeName}) for ${switched.title}; switching to fallback format ${nextCandidate.formatId}")
                dev.auralis.studio.core.RuntimeDiagnosticsLog.warn(
                    "Playback",
                    "${error.errorCodeName} on '${switched.title}'; switched to fallback format ${nextCandidate.formatId}",
                )
                currentPlayingOnlineTrack.value = switched
                playback.play(switched, listOf(switched), notifySessionReset = false, startPositionMs = failedPosMs)
                true
            } else {
                val retryKey = rec?.recordingIdentity ?: failedUri.orEmpty()
                val isRecoverable = rec != null &&
                    retryKey.isNotBlank() &&
                    isNetworkOrHttpError &&
                    retriedStreamIdentities.add(retryKey)

                if (isRecoverable && rec != null) {
                    val ytSource = rec.sources.firstOrNull { it.provider.equals("youtube", true) } as? OnlineRecordingSource
                    val watchUrl = ytSource?.originalTrack?.sourceUrl?.takeIf { it.isNotBlank() }
                        ?: ytSource?.providerTrackId?.takeIf { it.isNotBlank() }?.let { "https://www.youtube.com/watch?v=$it" }
                    viewModelScope.launch {
                        Log.w("MainViewModel", "Playback error (${error.errorCodeName}) for ${rec.title}; invalidating cache and retrying")
                        dev.auralis.studio.core.RuntimeDiagnosticsLog.warn(
                            "Playback",
                            "${error.errorCodeName} on '${rec.title}'; invalidating resolver cache & retrying",
                        )
                        container.mediaResolver.invalidate(watchUrl, ytSource?.providerTrackId)
                        val fresh = withContext(Dispatchers.IO) { resolveOnlineTrackStream(rec) }
                        if (fresh != null) {
                            resolvedOnlineTracks[fresh.uri] = fresh
                            activeFallbackTrackByStreamUri[fresh.uri] = fresh
                            onlineSourceByStreamUri[fresh.uri] = rec
                            currentPlayingOnlineTrack.value = fresh
                            playback.play(fresh, listOf(fresh), notifySessionReset = false, startPositionMs = failedPosMs)
                        } else {
                            retriedStreamIdentities.remove(retryKey)
                            dev.auralis.studio.core.RuntimeDiagnosticsLog.error(
                                "Playback",
                                "Failed to refresh stream for '${rec.title}' (${error.errorCodeName})",
                            )
                            val hasNext = playback.hasNextMediaItem() ||
                                _onlineUpNextQueue.value.isNotEmpty() ||
                                _activePlaylistSession.value?.let { it.currentIndex < it.allTracks.lastIndex } == true
                            if (smartRecoveryPolicy.shouldAutoSkipOnTerminalError(hasNext)) {
                                Toast.makeText(appContext, appContext.getString(R.string.auto_skipping_unavailable, rec.title), Toast.LENGTH_SHORT).show()
                                skipNext()
                            } else {
                                Toast.makeText(appContext, "Unable to refresh stream for ${rec.title}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    true
                } else {
                    dev.auralis.studio.core.RuntimeDiagnosticsLog.error(
                        "Playback",
                        "Terminal playback error ${error.errorCodeName} on ${rec?.title ?: failedUri.orEmpty()}",
                    )
                    false
                }
            }
        }
        // Quietly check GitHub releases on launch (respects autoCheckUpdates & 6h cooldown)
        viewModelScope.launch {
            delay(2_500L)
            checkForUpdates(manual = false)
        }
    }

    val hasAudioPermission: Boolean get() = container.library.hasPermission

    fun refreshLibrary() {
        viewModelScope.launch {
            isScanning.value = true
            val minimum = container.settings.minimumTrackDurationMs.first()
            val mediaResult = if (container.library.hasPermission) container.library.refresh(minimum) else Result.success(emptyList())
            val safResult = runCatching {
                container.safLibrary.scan(container.settings.musicFolderUris.first(), minimum)
            }
            safResult.onSuccess(container.library::updateSafTracks)
            mediaResult.exceptionOrNull()?.let { libraryError.value = it.localizedMessage }
                ?: safResult.exceptionOrNull()?.let { libraryError.value = it.localizedMessage }
                ?: run { libraryError.value = null }
            hasCompletedInitialLibraryScan = true
            isScanning.value = false
            // Hydrate cached DiscoveryFeed immediately so Daily Mixes appear instantaneously even offline
            if (_discoveryFeed.value.dailyMixes.isEmpty()) {
                val cachedFeed = container.discoveryPreferences.loadFeed(tracks.value.associateBy { it.uri })
                if (cachedFeed != null) {
                    _discoveryFeed.value = discoveryEngine.filterHidden(cachedFeed)
                }
            }
            if (!hasBuiltDiscoveryWithLibrary && _discoveryFeed.value.dailyMixes.isEmpty()) {
                if (tracks.value.isNotEmpty()) {
                    hasBuiltDiscoveryWithLibrary = true
                }
                refreshDiscoveryFeed(includeOnline = true)
            }
        }
    }

    /**
     * Deletes a downloaded track directly:
     * - Physical file and cached artwork removed from disk via [DownloadIngestionManager.deleteDownload]
     * - Download DB record, favorites, playlists, and bookmarks cleaned
     * - Removed from active playback queue if currently loaded
     * - Media library refreshed
     */
    fun deleteDownloadedTrack(track: Track) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                container.downloadManager.deleteDownload(track.uri)
                dao.removeFavorite(track.uri)
                dao.removeTrackFromAllPlaylists(track.uri)
                dao.deleteBookmarksForTrack(track.uri)
            }
            val currentQueue = playback.state.value.queue
            for (i in currentQueue.indices.reversed()) {
                if (currentQueue[i].mediaId == track.uri) {
                    playback.removeQueueItem(i)
                }
            }
            refreshLibrary()
        }
    }

    fun searchOnline(query: String) {
        val trimmed = query.trim()
        val prev = _onlineSearchQuery.value.trim()
        _onlineSearchQuery.value = query
        if (trimmed.isBlank()) {
            loadMoreJob?.cancel()
            _onlineResults.value = emptyList()
            _onlineProviderFailures.value = 0
            _isSearchingOnline.value = false
            _isSearchingOnlineMore.value = false
        } else if (trimmed == prev && (_onlineResults.value.isEmpty() || _onlineProviderFailures.value > 0)) {
            container.unifiedSearch.invalidate()
            _onlineSearchNonce.value += 1
        }
    }

    fun retryOnlineSearch() {
        val trimmed = _onlineSearchQuery.value.trim()
        if (trimmed.isBlank()) return
        container.unifiedSearch.invalidate()
        _onlineSearchNonce.value += 1
    }

    fun loadMoreOnlineResults() {
        val query = _onlineSearchQuery.value.trim()
        if (query.isBlank() || !_hasMoreOnline.value || _isSearchingOnline.value || _isSearchingOnlineMore.value) return

        val nextPage = _onlineSearchPage.value + 1
        val baseList = _onlineResults.value
        loadMoreJob?.cancel()
        loadMoreJob = viewModelScope.launch {
            _isSearchingOnlineMore.value = true
            var receivedNewItems = false
            try {
                container.unifiedSearch.search(query, page = nextPage).collect { snapshot ->
                    if (_onlineSearchQuery.value.trim() != query) return@collect
                    if (snapshot.recordings.isNotEmpty()) {
                        val existingIdentities = baseList.map { it.recordingIdentity }.toSet()
                        val updatedByIdentity = snapshot.recordings.associateBy { it.recordingIdentity }
                        val refreshedBase = baseList.map { old ->
                            val newer = updatedByIdentity[old.recordingIdentity]
                            if (newer != null && newer.sources.size > old.sources.size) newer else old
                        }
                        val newRecordings = snapshot.recordings.filterNot { it.recordingIdentity in existingIdentities }
                        if (newRecordings.isNotEmpty()) {
                            receivedNewItems = true
                            _onlineResults.value = refreshedBase + newRecordings
                            _onlineSearchPage.value = nextPage
                        }
                    }
                    if (snapshot.isComplete) {
                        _isSearchingOnlineMore.value = false
                        if (!receivedNewItems) {
                            _hasMoreOnline.value = false
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w("MainViewModel", "Failed to load more online results: ${e.message}")
            } finally {
                _isSearchingOnlineMore.value = false
            }
        }
    }

    fun commitSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isNotBlank()) {
            addRecentSearch(trimmed)
        }
    }

    fun addRecentSearch(query: String) {
        viewModelScope.launch {
            container.settings.addRecentSearch(query)
        }
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch {
            container.settings.removeRecentSearch(query)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            container.settings.clearRecentSearches()
        }
    }

    private fun isUriReadable(uriString: String): Boolean {
        if (uriString.isBlank()) return false
        val uri = Uri.parse(uriString)
        return try {
            when (uri.scheme?.lowercase()) {
                "file" -> uri.path?.let { File(it).canRead() } ?: false
                "content" -> appContext.contentResolver.openInputStream(uri)?.use { true } ?: false
                else -> File(uriString).canRead()
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun resetPlaybackSessionAnchor(
        anchorUri: String?,
        clearAutoplayQueue: Boolean = true,
        persistAnchor: Boolean = true,
    ) {
        autoplayFetchJob?.cancel()
        autoplayFetchJob = null
        prefetchNextJob?.cancel()
        prefetchNextJob = null
        isResolvingNextTrack = false
        lastResolvedTrackIdentity = null
        queueCoordinator.startNewSession(anchorUri = anchorUri, clearUpNext = clearAutoplayQueue)
        recommendationEngine.resetSessionAnchor(anchorUri)
        if (clearAutoplayQueue) {
            _onlineUpNextQueue.value = emptyList()
        }
        if (persistAnchor) {
            viewModelScope.launch(Dispatchers.IO) {
                container.settings.setPlaybackSessionAnchor(anchorUri)
                if (clearAutoplayQueue && !anchorUri.isNullOrBlank() && !anchorUri.startsWith("content://")) {
                    container.settings.clearQueue()
                }
            }
        }
    }

    fun playTrack(track: Track, queue: List<Track> = listOf(track)) {
        val effectiveQueue = queue.ifEmpty { listOf(track) }
        val hasOnlinePlaceholder = effectiveQueue.any { dev.auralis.studio.library.isOnlinePlaceholderUri(it.uri) }
        if (hasOnlinePlaceholder) {
            val startIdx = effectiveQueue.indexOfFirst { it.uri == track.uri }.coerceAtLeast(0)
            playMixedTrackList(effectiveQueue, startIndex = startIdx, shuffle = false)
            return
        }
        clearActivePlaylistSession()
        playOnlineJob?.cancel()
        currentPlayingOnlineTrack.value = null
        playback.play(track, effectiveQueue, notifySessionReset = true)
    }

    private fun Track.toCanonicalForMixedQueue(): CanonicalRecording? {
        if (dev.auralis.studio.library.isOnlinePlaceholderUri(uri)) {
            return dev.auralis.studio.library.SavedPlaylistTrackMeta.fromTrack(this).toCanonicalRecording()
        }
        val localSource = LocalRecordingSource(
            providerTrackId = uri,
            localDatabaseId = id,
            contentUri = uri,
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            artworkUrl = artworkUri.orEmpty(),
            originalLocalTrack = this,
        )
        return CanonicalRecording(
            identity = dev.auralis.studio.online.StructuredIdentity(
                normalizedTitle = title.lowercase().trim(),
                normalizedArtist = artist.lowercase().trim(),
            ),
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            artworkUrl = artworkUri.orEmpty(),
            sources = listOf(localSource),
        )
    }

    private fun playMixedTrackList(
        tracksList: List<Track>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
        playlistTitle: String = "Playlist",
    ) {
        if (tracksList.isEmpty()) return
        val ordered = if (shuffle) tracksList.shuffled() else tracksList
        val validIdx = if (shuffle) 0 else startIndex.coerceIn(ordered.indices)
        val canonicalList = ordered.mapNotNull { it.toCanonicalForMixedQueue() }
        if (canonicalList.isEmpty()) return
        val safeIdx = validIdx.coerceIn(canonicalList.indices)
        _activePlaylistSession.value = ActivePlaylistSession(
            playlist = OnlinePlaylist(
                id = "mixed_${System.currentTimeMillis()}",
                title = playlistTitle,
                author = "Lyrune",
                trackCount = canonicalList.size,
                artworkUrl = canonicalList[safeIdx].artworkUrl,
                provider = "mixed",
            ),
            allTracks = canonicalList,
            currentIndex = safeIdx,
        )
        _onlineUpNextQueue.value = canonicalList.drop(safeIdx + 1)
        playOnlineTrack(canonicalList[safeIdx], clearPlaylistSession = false)
    }

    fun playOnlineTrack(unifiedTrack: CanonicalRecording, clearPlaylistSession: Boolean = true) {
        if (clearPlaylistSession) {
            clearActivePlaylistSession()
        }
        playOnlineJob?.cancel()
        resetPlaybackSessionAnchor(
            anchorUri = unifiedTrack.recordingIdentity,
            clearAutoplayQueue = clearPlaylistSession,
            persistAnchor = true,
        )
        val capturedSessionGen = queueCoordinator.sessionGeneration
        playOnlineJob = viewModelScope.launch {
            // Check completed download in local database first
            val derivedId = DownloadIngestionRequest.deriveRecordingIdentity(unifiedTrack.artist, unifiedTrack.title)
            val downloadedUri: String? = withContext(Dispatchers.IO) {
                (downloadsDao.findCompletedByRecordingIdentity(unifiedTrack.recordingIdentity)
                    ?: downloadsDao.findCompletedByRecordingIdentity(derivedId))
                    ?.takeIf { it.status == DownloadStatus.COMPLETED.name && it.trackUri.isNotBlank() }
                    ?.trackUri
            }

            if (queueCoordinator.sessionGeneration != capturedSessionGen) return@launch

            if (downloadedUri != null) {
                val isReadable = withContext(Dispatchers.IO) { isUriReadable(downloadedUri) }
                if (queueCoordinator.sessionGeneration != capturedSessionGen) return@launch
                if (isReadable) {
                    val localTrack = container.library.track(downloadedUri)?.let {
                        if (it.customArtworkUri.isNullOrBlank() && unifiedTrack.artworkUrl.isNotBlank()) {
                            it.copy(customArtworkUri = unifiedTrack.artworkUrl)
                        } else it
                    } ?: Track(
                        id = -1L,
                        uri = downloadedUri,
                        title = unifiedTrack.title,
                        artist = unifiedTrack.artist,
                        album = unifiedTrack.album,
                        durationMs = unifiedTrack.durationMs,
                        customArtworkUri = unifiedTrack.artworkUrl.takeIf { it.isNotBlank() },
                    )
                    currentPlayingOnlineTrack.value = null
                    playback.play(localTrack, listOf(localTrack), notifySessionReset = false)
                    if (_autoplayEnabled.value && _onlineUpNextQueue.value.isEmpty() && _activePlaylistSession.value == null) {
                        fetchAndPopulateAutoplayQueue(localTrack, unifiedTrack)
                    } else {
                        triggerPreFetchNextTrack()
                    }
                    return@launch
                }
            }

            val app = getApplication<Application>()
            Toast.makeText(app, app.getString(R.string.loading_stream), Toast.LENGTH_SHORT).show()

            val trackToPlay = withContext(Dispatchers.IO) {
                val first = resolveOnlineTrackStream(unifiedTrack)
                if (first != null) {
                    first
                } else {
                    // One fresh retry after evicting cached leases in case a previous URL became stale/403
                    val ytSource = unifiedTrack.sources.firstOrNull { it.provider.equals("youtube", true) } as? OnlineRecordingSource
                    val watchUrl = ytSource?.originalTrack?.sourceUrl?.takeIf { it.isNotBlank() }
                        ?: ytSource?.providerTrackId?.takeIf { it.isNotBlank() }?.let { "https://www.youtube.com/watch?v=$it" }
                    if (ytSource != null) {
                        container.mediaResolver.invalidate(watchUrl, ytSource.providerTrackId)
                        resolveOnlineTrackStream(unifiedTrack)
                    } else null
                }
            }

            if (queueCoordinator.sessionGeneration != capturedSessionGen) return@launch

            if (trackToPlay != null) {
                retriedStreamIdentities.remove(unifiedTrack.recordingIdentity)
                currentPlayingOnlineTrack.value?.let { playedOnlineHistory.addLast(it) }
                resolvedOnlineTracks[trackToPlay.uri] = trackToPlay
                onlineSourceByStreamUri[trackToPlay.uri] = unifiedTrack
                currentPlayingOnlineTrack.value = trackToPlay
                playback.play(trackToPlay, listOf(trackToPlay), notifySessionReset = false)

                // Record identity as played
                playedOnlineIdentities.add(unifiedTrack.recordingIdentity)
                unifiedTrack.sources.forEach { playedOnlineIdentities.add(it.providerTrackId) }

                // If onlineUpNextQueue is empty and autoplay is enabled and not in playlist session, fetch recommendations
                if (_autoplayEnabled.value && _onlineUpNextQueue.value.isEmpty() && _activePlaylistSession.value == null) {
                    fetchAndPopulateAutoplayQueue(trackToPlay, unifiedTrack)
                } else {
                    triggerPreFetchNextTrack()
                }
            } else {
                Log.w("MainViewModel", "Failed to resolve stream for ${unifiedTrack.title}")
                Toast.makeText(app, "Unable to play this track right now", Toast.LENGTH_SHORT).show()
            }
        }
    }

    suspend fun resolveOnlineTrackStream(unifiedTrack: CanonicalRecording): Track? {
        val isLocalReadable: (String) -> Boolean = { uri -> isUriReadable(uri) }
        val candidates = PlaybackSourceSelector.rank(unifiedTrack.sources, isLocalReadable)
        for (candidate in candidates) {
            when (candidate) {
                is LocalRecordingSource -> {
                    val localTrack = candidate.originalLocalTrack ?: container.library.track(candidate.contentUri)
                    if (localTrack != null) {
                        return if (localTrack.customArtworkUri.isNullOrBlank() && unifiedTrack.artworkUrl.isNotBlank()) {
                            localTrack.copy(customArtworkUri = unifiedTrack.artworkUrl)
                        } else localTrack
                    }
                }
                is OnlineRecordingSource -> {
                    val onlineTrack = candidate.originalTrack
                    if (onlineTrack != null) {
                        if (onlineTrack.provider.equals("youtube", true)) {
                            val watchUrl = onlineTrack.sourceUrl.takeIf { it.isNotBlank() }
                                ?: "https://www.youtube.com/watch?v=${onlineTrack.id}"
                            val resolvedMedia = withContext(Dispatchers.IO) {
                                container.mediaResolver.resolve(
                                    dev.auralis.studio.resolver.api.ResolverRequest(
                                        sourceUrl = watchUrl,
                                        sourceId = onlineTrack.id,
                                        intent = dev.auralis.studio.resolver.api.ResolveIntent.PLAYBACK,
                                    )
                                )
                            }
                            if (resolvedMedia is dev.auralis.studio.resolver.api.ResolverResult.Success) {
                                val candidates = buildPlayableCandidates(resolvedMedia)
                                val primary = candidates.firstOrNull()
                                if (primary != null) {
                                    if (candidates.size > 1) {
                                        fallbackFormatsByStreamUri[primary.url] = java.util.ArrayDeque(candidates.drop(1))
                                    }
                                    onlineSourceByStreamUri[primary.url] = unifiedTrack
                                    container.lyrics.registerYouTubeVideoId(
                                        trackUri = primary.url,
                                        videoId = onlineTrack.id,
                                        isLongFormOrPodcast = (resolvedMedia.media.durationMs ?: unifiedTrack.durationMs) > 12 * 60_000L,
                                    )
                                    val resolvedTrack = Track(
                                        id = -1L,
                                        uri = primary.url,
                                        title = unifiedTrack.title,
                                        artist = unifiedTrack.artist,
                                        album = unifiedTrack.album,
                                        durationMs = resolvedMedia.media.durationMs ?: unifiedTrack.durationMs,
                                        customArtworkUri = unifiedTrack.artworkUrl.takeIf { it.isNotBlank() },
                                    )
                                    activeFallbackTrackByStreamUri[primary.url] = resolvedTrack
                                    return resolvedTrack
                                }
                            }
                        }
                        val resolved = providerRegistry.resolveStream(onlineTrack)
                        if (resolved is ProviderResult.Success) {
                            val track = onlineTrack.copy(
                                streamUrl = resolved.data.url.takeIf { resolved.data.kind == dev.auralis.studio.online.MediaUrlKind.STREAM },
                                previewUrl = resolved.data.url.takeIf { resolved.data.kind == dev.auralis.studio.online.MediaUrlKind.PREVIEW },
                                streamAllowed = resolved.data.kind == dev.auralis.studio.online.MediaUrlKind.STREAM,
                            ).toStreamableTrack()
                            if (track != null) return track
                        } else if (!onlineTrack.bestStreamUrl.isNullOrBlank()) {
                            val track = onlineTrack.toStreamableTrack()
                            if (track != null) return track
                        }
                    }
                }
            }
        }
        return null
    }

    private fun fetchAndPopulateAutoplayQueue(anchorTrack: Track, anchorRecording: CanonicalRecording) {
        autoplayFetchJob?.cancel()
        val capturedSessionGen = queueCoordinator.sessionGeneration
        autoplayFetchJob = viewModelScope.launch {
            val nextRecs = recommendationEngine.getOnlineRecommendations(anchorTrack, limit = 15)
            if (queueCoordinator.sessionGeneration != capturedSessionGen) return@launch
            val filtered = nextRecs.filter { rec ->
                rec.recordingIdentity !in playedOnlineIdentities &&
                    rec.sources.none { it.providerTrackId in playedOnlineIdentities }
            }
            if (filtered.isNotEmpty()) {
                queueCoordinator.setUpNextQueue(filtered)
                _onlineUpNextQueue.value = queueCoordinator.upNextQueue
                triggerPreFetchNextTrack()
            }
        }
    }

    private fun triggerPreFetchNextTrack() {
        if (!_autoplayEnabled.value && _activePlaylistSession.value == null) return
        if (isResolvingNextTrack) return

        val player = playback.controllerInstance
        if (player != null) {
            val remainingInTimeline = player.mediaItemCount - (player.currentMediaItemIndex + 1)
            if (remainingInTimeline > 0) return
        }

        val session = _activePlaylistSession.value
        val nextItem = if (session != null) {
            val nextIndex = session.currentIndex + 1
            if (nextIndex in session.allTracks.indices) {
                session.allTracks[nextIndex]
            } else null
        } else {
            _onlineUpNextQueue.value.firstOrNull()
        } ?: return

        if (nextItem.recordingIdentity == lastResolvedTrackIdentity) return

        val capturedSessionGen = queueCoordinator.sessionGeneration
        val capturedPlayNextGen = queueCoordinator.playNextGeneration
        prefetchNextJob?.cancel()
        prefetchNextJob = viewModelScope.launch {
            isResolvingNextTrack = true
            try {
                val resolvedTrack = withContext(Dispatchers.IO) {
                    resolveOnlineTrackStream(nextItem)
                }
                if (!queueCoordinator.shouldCommitPrefetch(capturedSessionGen, capturedPlayNextGen)) {
                    return@launch
                }
                if (resolvedTrack != null) {
                    if (_activePlaylistSession.value == null) {
                        queueCoordinator.removeFromUpNext(nextItem.recordingIdentity)
                        _onlineUpNextQueue.value = queueCoordinator.upNextQueue
                    }
                    lastResolvedTrackIdentity = nextItem.recordingIdentity
                    queueCoordinator.markPrefetchResolved(nextItem.recordingIdentity)
                    playedOnlineIdentities.add(nextItem.recordingIdentity)
                    nextItem.sources.forEach { playedOnlineIdentities.add(it.providerTrackId) }
                    resolvedOnlineTracks[resolvedTrack.uri] = resolvedTrack
                    playback.addToQueue(resolvedTrack)
                    // If the current track already reached STATE_ENDED before prefetch completed, advance immediately
                    val activePlayer = playback.controllerInstance
                    if (activePlayer != null && activePlayer.playbackState == androidx.media3.common.Player.STATE_ENDED &&
                        activePlayer.hasNextMediaItem()
                    ) {
                        activePlayer.seekToNextMediaItem()
                        activePlayer.prepare()
                        activePlayer.play()
                    }
                } else {
                    if (_activePlaylistSession.value == null) {
                        queueCoordinator.removeFromUpNext(nextItem.recordingIdentity)
                        _onlineUpNextQueue.value = queueCoordinator.upNextQueue
                    }
                }
            } finally {
                isResolvingNextTrack = false
            }
        }
    }

    private fun flushPendingListenDuration(nowMs: Long = System.currentTimeMillis()) {
        val uri = pendingListenUri
        val delta = pendingListenDeltaMs
        val track = pendingListenTrack
        pendingListenDeltaMs = 0L
        if (!uri.isNullOrBlank() && delta > 0L) {
            viewModelScope.launch {
                statsEngine.addListenDuration(uri, delta, track, nowMs)
                _statsRevision.value += 1
            }
        }
    }

    private fun onTrackTransitioned(track: Track?) {
        if (pendingListenDeltaMs > 0L && pendingListenUri != track?.uri) {
            flushPendingListenDuration()
        }
        if (track != null) {
            lastResolvedTrackIdentity = null
            queueCoordinator.clearResolvedIdentity()
            lastTrackedUri = track.uri
            lastListenTickAtMs = System.currentTimeMillis()
            pendingListenUri = track.uri
            pendingListenTrack = track
            viewModelScope.launch {
                statsEngine.recordPlayEvent(track, listenDurationMs = 0L)
                _statsRevision.value += 1
            }
            playedOnlineIdentities.add(track.uri)
            resolvedOnlineTracks[track.uri]?.let {
                currentPlayingOnlineTrack.value = it
            }

            // If this track was explicitly inserted via Play Next, do not corrupt or
            // advance the active playlist session index.
            if (queueCoordinator.consumeExplicitPlayNext(track.uri)) {
                return
            }

            val session = _activePlaylistSession.value
            if (session != null) {
                val foundIndex = session.allTracks.indexOfFirst { recording ->
                    recording.sources.any { source ->
                        source.providerTrackId == track.uri ||
                            (source as? LocalRecordingSource)?.contentUri == track.uri
                    } || resolvedOnlineTracks[track.uri]?.title == recording.title
                }
                if (foundIndex >= 0) {
                    session.currentIndex = foundIndex
                    _onlineUpNextQueue.value = session.allTracks.drop(foundIndex + 1)
                } else if (session.currentIndex < session.allTracks.size - 1) {
                    session.currentIndex++
                    _onlineUpNextQueue.value = session.allTracks.drop(session.currentIndex + 1)
                }
                triggerPreFetchNextTrack()
            } else {
                triggerPreFetchNextTrack()
            }

            if (_autoplayEnabled.value && _onlineUpNextQueue.value.size < 3 && _activePlaylistSession.value == null) {
                val capturedSessionGen = queueCoordinator.sessionGeneration
                autoplayFetchJob?.cancel()
                autoplayFetchJob = viewModelScope.launch {
                    val anchor = _onlineUpNextQueue.value.lastOrNull()?.let { rec ->
                        Track(
                            id = -1L,
                            uri = rec.onlineSources.firstOrNull()?.id.orEmpty(),
                            title = rec.title,
                            artist = rec.artist,
                        )
                    } ?: track

                    val newRecommendations = recommendationEngine.getOnlineRecommendations(anchor, limit = 15)
                    if (queueCoordinator.sessionGeneration != capturedSessionGen) return@launch
                    val unplayed = newRecommendations.filter { rec ->
                        rec.recordingIdentity !in playedOnlineIdentities &&
                            rec.sources.none { it.providerTrackId in playedOnlineIdentities }
                    }
                    if (unplayed.isNotEmpty()) {
                        queueCoordinator.appendUpNextQueue(unplayed)
                        _onlineUpNextQueue.value = queueCoordinator.upNextQueue
                        triggerPreFetchNextTrack()
                    }
                }
            }
        }
    }

    fun playOnlinePlaylist(playlist: OnlinePlaylist, startIndex: Int = 0, shuffle: Boolean = false) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            Toast.makeText(app, app.getString(R.string.loading_playlist_tracks), Toast.LENGTH_SHORT).show()

            val outcome = withContext(Dispatchers.IO) {
                container.youtubeProvider.fetchPlaylistTracks(playlist.id)
            }

            if (outcome !is ProviderResult.Success || outcome.data.isEmpty()) {
                Toast.makeText(app, app.getString(R.string.no_tracks_in_playlist), Toast.LENGTH_SHORT).show()
                return@launch
            }

            val canonicalRecordings = UnifiedTrackMerger.merge(outcome.data)
            if (canonicalRecordings.isEmpty()) return@launch

            val listToPlay = if (shuffle) {
                canonicalRecordings.shuffled()
            } else {
                canonicalRecordings
            }

            val validIndex = startIndex.coerceIn(listToPlay.indices)
            _activePlaylistSession.value = ActivePlaylistSession(
                playlist = playlist,
                allTracks = listToPlay,
                currentIndex = validIndex,
            )

            val selectedRecording = listToPlay[validIndex]
            val remainingRecordings = listToPlay.drop(validIndex + 1)

            _onlineUpNextQueue.value = remainingRecordings
            playOnlineTrack(selectedRecording)
        }
    }

    fun skipNext() {
        viewModelScope.launch {
            val player = playback.controllerInstance
            if (player != null && player.hasNextMediaItem() && player.currentMediaItemIndex < player.mediaItemCount - 1) {
                currentPlayingOnlineTrack.value?.let { playedOnlineHistory.addLast(it) }
                player.seekToNextMediaItem()
                return@launch
            }

            val session = _activePlaylistSession.value
            if (session != null && session.currentIndex < session.allTracks.size - 1) {
                currentPlayingOnlineTrack.value?.let { playedOnlineHistory.addLast(it) }
                session.currentIndex++
                val nextRecording = session.allTracks[session.currentIndex]
                _onlineUpNextQueue.value = session.allTracks.drop(session.currentIndex + 1)
                val resolved = withContext(Dispatchers.IO) {
                    resolveOnlineTrackStream(nextRecording)
                }
                if (resolved != null) {
                    resolvedOnlineTracks[resolved.uri] = resolved
                    currentPlayingOnlineTrack.value = resolved
                    playback.play(resolved, listOf(resolved), notifySessionReset = false)
                    triggerPreFetchNextTrack()
                    return@launch
                }
            }

            val nextRecording = _onlineUpNextQueue.value.firstOrNull()
            if (nextRecording != null) {
                currentPlayingOnlineTrack.value?.let { playedOnlineHistory.addLast(it) }
                queueCoordinator.popFirstUpNext()
                _onlineUpNextQueue.value = queueCoordinator.upNextQueue
                val resolved = withContext(Dispatchers.IO) {
                    resolveOnlineTrackStream(nextRecording)
                }
                if (resolved != null) {
                    lastResolvedTrackIdentity = nextRecording.recordingIdentity
                    queueCoordinator.markPrefetchResolved(nextRecording.recordingIdentity)
                    playedOnlineIdentities.add(nextRecording.recordingIdentity)
                    nextRecording.sources.forEach { playedOnlineIdentities.add(it.providerTrackId) }
                    resolvedOnlineTracks[resolved.uri] = resolved
                    currentPlayingOnlineTrack.value = resolved
                    playback.play(resolved, listOf(resolved), notifySessionReset = false)
                    triggerPreFetchNextTrack()
                    return@launch
                }
            }

            playback.next()
        }
    }

    fun skipPrevious() {
        viewModelScope.launch {
            val player = playback.controllerInstance
            // If the song has been playing for more than 3 seconds, standard media player rule: restart track
            val currentPos = player?.currentPosition ?: 0L
            if (currentPos > 3000L) {
                playback.seekTo(0L)
                return@launch
            }

            // Check if player has a previous track in its current playlist queue
            if (player != null && player.hasPreviousMediaItem() && player.currentMediaItemIndex > 0) {
                player.seekToPreviousMediaItem()
                return@launch
            }

            // Check if in an active online playlist session
            val session = _activePlaylistSession.value
            if (session != null && session.currentIndex > 0) {
                session.currentIndex--
                val prevRecording = session.allTracks[session.currentIndex]
                _onlineUpNextQueue.value = session.allTracks.drop(session.currentIndex + 1)
                val resolved = withContext(Dispatchers.IO) {
                    resolveOnlineTrackStream(prevRecording)
                }
                if (resolved != null) {
                    resolvedOnlineTracks[resolved.uri] = resolved
                    currentPlayingOnlineTrack.value = resolved
                    playback.play(resolved, listOf(resolved), notifySessionReset = false)
                    triggerPreFetchNextTrack()
                    return@launch
                }
            }

            // Check if we have history from played online / recommendation tracks
            if (playedOnlineHistory.isNotEmpty()) {
                val prevTrack = playedOnlineHistory.removeLast()
                currentPlayingOnlineTrack.value = prevTrack
                playback.play(prevTrack, listOf(prevTrack), notifySessionReset = false)
                triggerPreFetchNextTrack()
                return@launch
            }

            // Fallback to playback controller previous or seek to start
            playback.previous()
        }
    }

    fun searchOnlinePlaylists(query: String) {
        playlistSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            _onlinePlaylistResults.value = emptyList()
            _isSearchingPlaylists.value = false
            return
        }
        playlistSearchJob = viewModelScope.launch {
            _isSearchingPlaylists.value = true
            delay(200)
            try {
                val outcome = withContext(Dispatchers.IO) {
                    container.youtubeProvider.searchPlaylists(trimmed)
                }
                if (outcome is ProviderResult.Success) {
                    _onlinePlaylistResults.value = outcome.data
                } else {
                    _onlinePlaylistResults.value = emptyList()
                }
            } finally {
                _isSearchingPlaylists.value = false
            }
        }
    }

    suspend fun getPlaylistTracks(playlistId: String): List<OnlineTrack> = withContext(Dispatchers.IO) {
        val result = container.youtubeProvider.fetchPlaylistTracks(playlistId)
        if (result is ProviderResult.Success) result.data else emptyList()
    }

    /** One tap → at most one download. Re-entry for an active DownloadKey is ignored. */
    private val inFlightDownloads = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun downloadOnlineTrack(unifiedTrack: CanonicalRecording) {
        val app = getApplication<Application>()
        val selectedSource = unifiedTrack.bestDownloadSource(downloadQuality.value) as? OnlineRecordingSource
        val source = selectedSource?.originalTrack
            ?: unifiedTrack.sources.firstOrNull { it.provider.equals("youtube", true) }?.let { (it as? OnlineRecordingSource)?.originalTrack }

        if (source == null) {
            Toast.makeText(app, app.getString(R.string.preview_only_no_download), Toast.LENGTH_SHORT).show()
            return
        }
        // Process-safe unique work: repeated taps reuse/ignore existing work (KEEP).
        // The inFlightDownloads guard only suppresses duplicate toasts.
        if (!inFlightDownloads.add(unifiedTrack.recordingIdentity)) return
        viewModelScope.launch {
            try {
                val derivedId = DownloadIngestionRequest.deriveRecordingIdentity(unifiedTrack.artist, unifiedTrack.title)
                val existing = withContext(Dispatchers.IO) {
                    downloadsDao.findOwnedByRecordingIdentity(unifiedTrack.recordingIdentity)
                        ?: downloadsDao.findOwnedByRecordingIdentity(derivedId)
                }
                if (existing != null) {
                    val fileExists = existing.trackUri.isNotBlank() && isUriReadable(existing.trackUri)
                    if (existing.status == DownloadStatus.COMPLETED.name && fileExists) {
                        Toast.makeText(app, app.getString(R.string.downloaded), Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    if (existing.status != DownloadStatus.DOWNLOADING.name || !fileExists) {
                        withContext(Dispatchers.IO) { downloadsDao.deleteById(existing.id) }
                    } else {
                        Toast.makeText(app, app.getString(R.string.downloading), Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                }

                if (source.provider.equals("youtube", true)) {
                    val canonicalUrl = source.sourceUrl.takeIf { it.isNotBlank() }
                        ?: "https://www.youtube.com/watch?v=${source.id}"
                    val descriptor = dev.auralis.studio.resolver.api.ResolverDownloadDescriptor(
                        source = "youtube",
                        sourceId = source.id,
                        canonicalUrl = canonicalUrl,
                        title = unifiedTrack.title,
                        artist = unifiedTrack.artist,
                        album = unifiedTrack.album,
                        artworkUrl = unifiedTrack.artworkUrl,
                        expectedDurationMs = unifiedTrack.durationMs,
                        qualityPreference = when (downloadQuality.value) {
                            DownloadQuality.DATA_SAVER -> dev.auralis.studio.resolver.api.AudioQualityPreference.LOW
                            DownloadQuality.HIGH -> dev.auralis.studio.resolver.api.AudioQualityPreference.HIGH
                            DownloadQuality.BEST_AVAILABLE -> dev.auralis.studio.resolver.api.AudioQualityPreference.BEST
                        },
                        downloadCapability = dev.auralis.studio.resolver.api.DownloadCapability.PERMITTED,
                    )
                    enqueueResolverDownload(descriptor)
                    Toast.makeText(app, app.getString(R.string.downloading_location, downloadFolderLocation.value), Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val resolved = providerRegistry.resolveDownload(source, downloadQuality.value)
                if (resolved !is ProviderResult.Success) {
                    Toast.makeText(app, app.getString(R.string.preview_only_no_download), Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val verified = source.copy(
                    title = unifiedTrack.title,
                    artist = unifiedTrack.artist,
                    album = unifiedTrack.album,
                    albumArtist = unifiedTrack.albumArtist,
                    durationMs = unifiedTrack.durationMs,
                    artworkUrl = unifiedTrack.artworkUrl,
                    isrc = unifiedTrack.isrc,
                    downloadUrl = resolved.data.url,
                    downloadAllowed = true,
                    audioFormat = resolved.data.format,
                    qualityLabel = resolved.data.qualityLabel,
                )
                dev.auralis.studio.library.enqueueDownload(app, verified)
                Toast.makeText(app, app.getString(R.string.downloading_location, downloadFolderLocation.value), Toast.LENGTH_SHORT).show()
            } finally {
                inFlightDownloads.remove(unifiedTrack.recordingIdentity)
            }
        }
    }

    fun cancelDownload(onlineTrack: OnlineTrack) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            dev.auralis.studio.library.cancelDownload(app, onlineTrack.provider, onlineTrack.id)
            downloadsDao.findByKey(onlineTrack.provider, onlineTrack.id)
                ?.takeIf { it.status == DownloadStatus.DOWNLOADING.name || it.status == DownloadStatus.QUEUED.name }
                ?.let { downloadsDao.updateStatus(it.id, DownloadStatus.CANCELLED.name, "") }
        }
    }

    fun enqueueResolverDownload(descriptor: dev.auralis.studio.resolver.api.ResolverDownloadDescriptor) {
        if (descriptor.downloadCapability != dev.auralis.studio.resolver.api.DownloadCapability.PERMITTED) return
        val app = getApplication<Application>()
        dev.auralis.studio.library.enqueueDownload(app, descriptor)
        Toast.makeText(app, app.getString(R.string.downloading_location, downloadFolderLocation.value), Toast.LENGTH_SHORT).show()
    }

    fun setDownloadQuality(quality: DownloadQuality) {
        viewModelScope.launch {
            container.settings.setDownloadQuality(quality)
            container.unifiedSearch.invalidate()
        }
    }

    // ── Review broken downloads ─────────────────────────────────────────────

    val brokenDownloads = MutableStateFlow<List<dev.auralis.studio.library.DownloadRepairManager.BrokenDownload>>(emptyList())
    val isScanningBrokenDownloads = MutableStateFlow(false)
    val metadataRepairMessage = MutableStateFlow<String?>(null)

    fun scanForBrokenDownloads() {
        if (isScanningBrokenDownloads.value) return
        viewModelScope.launch {
            isScanningBrokenDownloads.value = true
            try {
                brokenDownloads.value = withContext(Dispatchers.IO) {
                    container.downloadRepair.findBrokenDownloads()
                        // Skip rows the user already chose to keep.
                        .filterNot { it.entity.errorMessage == "user_kept" }
                }
            } finally {
                isScanningBrokenDownloads.value = false
            }
        }
    }

    fun removeBrokenDownload(item: dev.auralis.studio.library.DownloadRepairManager.BrokenDownload, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val removed = withContext(Dispatchers.IO) { container.downloadRepair.removeBrokenDownload(item) }
            if (removed) {
                brokenDownloads.value = brokenDownloads.value.filterNot { it.entity.id == item.entity.id }
            }
            onDone(removed)
        }
    }

    fun keepSuspiciousFile(entityId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            container.downloadRepair.keepFile(entityId)
            brokenDownloads.value = brokenDownloads.value.filterNot { it.entity.id == entityId }
        }
    }

    fun repairPlaceholderMetadata(onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val count = withContext(Dispatchers.IO) { container.downloadRepair.repairPlaceholderMetadata() }
            metadataRepairMessage.value = appContext.getString(R.string.metadata_repaired_count, count)
            refreshLibrary()
            onDone(count)
        }
    }

    fun addMusicFolder(uri: String) {
        viewModelScope.launch {
            container.settings.addMusicFolder(uri)
            refreshLibrary()
        }
    }

    fun removeMusicFolder(uri: String) {
        viewModelScope.launch {
            container.settings.removeMusicFolder(uri)
            refreshLibrary()
        }
    }

    fun toggleFavorite(uri: String) {
        viewModelScope.launch(Dispatchers.IO) { dao.toggleFavorite(uri) }
    }

    fun updateAudio(config: AudioConfig) {
        audioConfig.value = config
        audioDspController.syncFromAudioConfig(config)
        playback.applyAudioConfig(config)
        lyricsClock.onSpeedChanged(config.speed, playbackState.value.positionMs)
        audioSaveJob?.cancel()
        audioSaveJob = viewModelScope.launch {
            delay(120)
            container.settings.setAudioConfig(config)
        }
    }

    // ── Shared Experience Switching & UI Preferences ──────────────────────────

    fun switchExperience(
        experience: AppExperience,
        activity: Activity? = null,
        restartImmediately: Boolean = activity != null,
    ) {
        viewModelScope.launch {
            experienceSwitchController.switchExperience(experience)
            if (restartImmediately && activity != null) {
                experienceSwitchController.restartAppForExperience(activity)
            }
        }
    }

    fun updateExperienceUiPrefs(prefs: ExperienceUiPreferences) {
        viewModelScope.launch {
            container.settings.setExperienceUiPreferences(prefs)
        }
    }

    fun updateExperienceUiPrefs(transform: (ExperienceUiPreferences) -> ExperienceUiPreferences) {
        updateExperienceUiPrefs(transform(experienceUiPrefs.value))
    }

    fun updateUnifiedPlayerSurface(mode: PlayerSurfaceMode) =
        updateExperienceUiPrefs { it.withUnifiedSurface(mode) }

    fun updateUnifiedSeekbarStyle(styleName: String) =
        updateExperienceUiPrefs { it.withUnifiedSeekbar(styleName) }

    fun updateUnifiedLyricsStyle(style: LastWaveLyricsStyle) =
        updateExperienceUiPrefs { it.withUnifiedLyrics(style) }

    fun updateUnifiedBackdropStyle(styleName: String) =
        updateExperienceUiPrefs { it.withUnifiedBackdrop(styleName) }

    // ── Shared Audio DSP Controls ─────────────────────────────────────────────

    fun updateDspEqEnabled(enabled: Boolean) = audioDspController.setEqEnabled(enabled)
    fun updateDspBandLevel(index: Int, gainDb: Float) = audioDspController.setBandLevel(index, gainDb)
    fun updateDspBandLevels(levelsDb: List<Float>, presetName: String = "Custom") =
        audioDspController.setBandLevels(levelsDb, presetName)
    fun updateDspEqPreset(presetName: String) = audioDspController.applyEqPreset(presetName)
    fun updateDspTonePad(tiltX: Float, contourY: Float) = audioDspController.setTonePad(tiltX, contourY)
    fun updateDspBassBoost(strength: Int) = audioDspController.setBassBoost(strength)
    fun updateDspReverbPreset(preset: Int) = audioDspController.setReverbPreset(preset)
    fun updateDspLoudness(gainMb: Int, normalized: Boolean = audioDspState.value.loudnessNormalized) =
        audioDspController.setLoudness(gainMb, normalized)
    fun updateDspSpatialEnabled(enabled: Boolean) = audioDspController.setSpatialEnabled(enabled)
    fun updateDspEightDEnabled(enabled: Boolean) = audioDspController.setEightDEnabled(enabled)
    fun updateDspEightDSpeed(speedHz: Float) = audioDspController.setEightDSpeed(speedHz)
    fun updateDspEightDDepth(depth: Float) = audioDspController.setEightDDepth(depth)
    fun updateDspEightDRoomWarmth(warmth: Float) = audioDspController.setEightDRoomWarmth(warmth)
    fun updateDspSkipSilence(enabled: Boolean) = audioDspController.setSkipSilenceEnabled(enabled)
    fun updateDspCrossfadeSeconds(seconds: Int) = audioDspController.setCrossfadeSeconds(seconds)
    fun updateDspAutomixEnabled(enabled: Boolean) = audioDspController.setAutomixEnabled(enabled)
    fun updateDspSpeed(speed: Float) {
        audioDspController.setSpeed(speed)
        lyricsClock.onSpeedChanged(audioDspController.state.value.speed, playbackState.value.positionMs)
    }
    fun updateDspPitch(pitch: Float) = audioDspController.setPitch(pitch)
    fun updateDspBalance(balance: Float) = audioDspController.setBalanceLR(balance)
    fun updateDspState(transform: (AudioDspState) -> AudioDspState) = audioDspController.updateState(transform)
    fun resetAllDsp() = audioDspController.resetAllDsp()
    fun refreshAudioRoute() = audioDspController.refreshOutputRoute()
    fun attachAudioSession(sessionId: Int) = audioDspController.attachSession(sessionId)

    // ── Real Dual-Deck Simultaneous Playback ──────────────────────────────────

    fun loadDualDeckBTrack(track: Track) = dualDeckController.loadTrackB(track)
    fun loadDualDeckBTrack(unifiedTrack: CanonicalRecording) = dualDeckController.loadTrackB(unifiedTrack)
    fun toggleDualDeckBPlay() = dualDeckController.playPauseDeckB()
    fun seekDualDeckB(fraction: Float) = dualDeckController.seekDeckBFraction(fraction)
    fun setDualDeckCrossfader(value: Float) = dualDeckController.setCrossfader(value)
    fun setDualDeckVolumes(a: Float, b: Float) = dualDeckController.setVolumes(a, b)
    fun stopDualDeckB() = dualDeckController.stopDeckB()

    fun downloadStemModel() {
        if (stemJob?.isActive == true) return
        stemJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val connection = (URL(VocFtModel.DOWNLOAD_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 60_000
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                }
                try {
                    connection.connect()
                    if (connection.responseCode !in 200..299) error("Model download failed: HTTP ${connection.responseCode}")
                    val availability = stemModelManager.install(
                        VocFtModel.descriptor,
                        connection.inputStream.buffered(),
                    ) { progress -> _stemState.value = StemUiState.DownloadingModel(progress) }
                    _stemState.value = when (availability) {
                        is StemModelAvailability.Installed -> StemUiState.ReadyForTrack
                        is StemModelAvailability.Invalid -> StemUiState.Error(StemErrorCode.MODEL_INTEGRITY, false)
                        else -> StemUiState.Error(StemErrorCode.DOWNLOAD_FAILED, false)
                    }
                } finally {
                    connection.disconnect()
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                _stemState.value = StemUiState.ModelRequired(VocFtModel.descriptor.modelBytes)
                throw cancelled
            } catch (error: Throwable) {
                Log.e("StemSeparation", "Voc_FT model download failed", error)
                _stemState.value = StemUiState.Error(StemErrorCode.DOWNLOAD_FAILED, false)
            }
        }
    }

    fun deleteStemModel() {
        cancelStemWork()
        stemModelManager.delete(VocFtModel.descriptor)
        _stemState.value = StemUiState.ModelRequired(VocFtModel.descriptor.modelBytes)
    }

    fun prepareStems(track: Track) {
        if (stemJob?.isActive == true) return
        // "Prepare again" may be pressed while one generated WAV is playing. Always resolve that
        // back to the original source instead of recursively separating an already separated stem.
        val sourceTrack = generatedStemSources[track.uri] ?: track
        val sourceIdentity = stemSourceIdentity(sourceTrack)
        stemJob = viewModelScope.launch(Dispatchers.IO) {
            val workDirectory = File(appContext.cacheDir, "stem_sources").apply { mkdirs() }
            val materialized = File(workDirectory, "${sha256(sourceIdentity)}.source")
            try {
                val estimatedFrames = (sourceTrack.durationMs.coerceAtLeast(60_000L) * 44_100L) / 1_000L
                val requiredBytes = sourceTrack.sizeBytes.coerceAtLeast(0L) + estimatedFrames * 32L
                if (appContext.filesDir.usableSpace < requiredBytes) {
                    _stemState.value = StemUiState.Error(StemErrorCode.NOT_ENOUGH_STORAGE, true)
                    return@launch
                }
                _stemState.value = StemUiState.Processing(StemProcessingStage.COPYING_SOURCE, null, sourceIdentity)
                materializeTrack(sourceTrack, materialized) { progress ->
                    _stemState.value = StemUiState.Processing(StemProcessingStage.COPYING_SOURCE, progress, sourceIdentity)
                }
                val result = stemEngine.separate(
                    StemSeparationRequest(
                        sourceIdentity = sourceIdentity,
                        sourceFile = materialized,
                        outputDirectory = File(appContext.filesDir, "stem_cache"),
                    ),
                ) { engineProgress ->
                    _stemState.value = when {
                        engineProgress <= 20 -> StemUiState.Processing(
                            StemProcessingStage.DECODING,
                            (engineProgress * 5).coerceIn(0, 100),
                            sourceIdentity,
                        )
                        engineProgress <= 90 -> StemUiState.Processing(
                            StemProcessingStage.SEPARATING,
                            (((engineProgress - 20) * 100) / 70).coerceIn(0, 100),
                            sourceIdentity,
                        )
                        else -> StemUiState.Processing(
                            StemProcessingStage.SAVING,
                            (((engineProgress - 90) * 100) / 10).coerceIn(0, 100),
                            sourceIdentity,
                        )
                    }
                }
                registerStemTracks(sourceTrack, result)
                _stemState.value = StemUiState.Complete(result, sourceIdentity)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                _stemState.value = StemUiState.ReadyForTrack
                throw cancelled
            } catch (error: Throwable) {
                Log.e("StemSeparation", "Voc_FT separation failed for ${sourceTrack.uri}", error)
                _stemState.value = StemUiState.Error(StemErrorCode.SEPARATION_FAILED, true)
            } finally {
                materialized.delete()
            }
        }
    }

    fun cancelStemWork() {
        stemEngine.cancel()
        stemJob?.cancel()
        stemJob = null
    }

    val stemGains = MutableStateFlow(dev.auralis.studio.audio.stems.StemMixerController.gains.get())

    fun setVocalsGain(gain: Float) {
        dev.auralis.studio.audio.stems.StemMixerController.setVocalsGain(gain)
        stemGains.value = dev.auralis.studio.audio.stems.StemMixerController.gains.get()
    }

    fun setInstrumentalGain(gain: Float) {
        dev.auralis.studio.audio.stems.StemMixerController.setInstrumentalGain(gain)
        stemGains.value = dev.auralis.studio.audio.stems.StemMixerController.gains.get()
    }

    fun setBassGain(gain: Float) {
        dev.auralis.studio.audio.stems.StemMixerController.setBassGain(gain)
        stemGains.value = dev.auralis.studio.audio.stems.StemMixerController.gains.get()
    }

    fun playStemMix() {
        val result = (_stemState.value as? StemUiState.Complete)?.result ?: return
        val vocalsFile = result.files[StemKind.VOCALS] ?: return
        val dir = vocalsFile.parentFile ?: return
        val stemUri = "lyrune-stem://${dir.absolutePath}"
        val sourceTrack = generatedStemSources[vocalsFile.toURI().toString()]
            ?: tracks.value.firstOrNull()
            ?: return

        val mixTrack = sourceTrack.copy(
            id = -999L,
            uri = stemUri,
            title = "${sourceTrack.title} (Stem Mix)",
            displayName = "stem_mix.wav",
            mimeType = "audio/wav",
        )
        generatedStemTracks[stemUri] = mixTrack
        generatedStemSources[stemUri] = sourceTrack
        playback.play(mixTrack, listOf(mixTrack))
    }

    fun playStem(kind: StemKind) {
        val result = (_stemState.value as? StemUiState.Complete)?.result ?: return
        val uri = result.files[kind]?.toURI()?.toString() ?: return
        val track = generatedStemTracks[uri] ?: return
        playback.play(track, listOf(track))
    }

    fun generatedTrack(uri: String): Track? = generatedStemTracks[uri]


    private suspend fun refreshStemModelState() {
        _stemState.value = when (val availability = stemEngine.availability()) {
            is StemModelAvailability.Installed -> StemUiState.ReadyForTrack
            is StemModelAvailability.DownloadRequired -> StemUiState.ModelRequired(availability.bytes)
            is StemModelAvailability.Invalid -> StemUiState.Error(StemErrorCode.MODEL_INTEGRITY, false)
            StemModelAvailability.NotOffered -> StemUiState.Error(StemErrorCode.MODEL_UNAVAILABLE, false)
        }
    }

    private fun registerStemTracks(source: Track, result: dev.auralis.studio.audio.stems.StemSeparationResult) {
        result.files.forEach { (kind, file) ->
            val uri = file.toURI().toString()
            generatedStemTracks[uri] = source.copy(
                id = -(kind.ordinal + 1L),
                uri = uri,
                title = appContext.getString(
                    if (kind == StemKind.VOCALS) R.string.stem_track_title_vocals else R.string.stem_track_title_instrumental,
                    source.title,
                ),
                album = source.album,
                displayName = file.name,
                mimeType = "audio/wav",
                sizeBytes = file.length(),
            )
            generatedStemSources[uri] = source
        }
    }

    private fun stemSourceIdentity(track: Track): String =
        "${track.uri}|${track.sizeBytes}|${track.durationMs}|${track.dateAddedSeconds}"

    private fun materializeTrack(track: Track, destination: File, onProgress: (Int?) -> Unit) {
        val uri = Uri.parse(track.uri)
        val directFile = when (uri.scheme?.lowercase()) {
            "file" -> uri.path?.let(::File)
            null -> File(track.uri)
            else -> null
        }
        if (directFile?.isFile == true) {
            directFile.inputStream().buffered().use { input -> copyMeasured(input, destination, directFile.length(), onProgress) }
            return
        }
        val input = when (uri.scheme?.lowercase()) {
            "http", "https" -> URL(track.uri).openStream()
            else -> appContext.contentResolver.openInputStream(uri)
        } ?: error("Unable to open source audio")
        input.buffered().use { copyMeasured(it, destination, track.sizeBytes.takeIf { size -> size > 0L }, onProgress) }
    }

    private fun copyMeasured(input: java.io.InputStream, destination: File, totalBytes: Long?, onProgress: (Int?) -> Unit) {
        destination.outputStream().buffered().use { output ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var copied = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                output.write(buffer, 0, count)
                copied += count
                onProgress(totalBytes?.let { ((copied * 100L) / it.coerceAtLeast(1L)).toInt().coerceIn(0, 100) })
            }
        }
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.encodeToByteArray()).joinToString("") { "%02x".format(it) }

    fun updateTheme(settings: ThemeSettings) {
        themeSettings.value = settings
        visualizerAnalyzer.setQuality(settings.visualQuality)
        themeSaveJob?.cancel()
        themeSaveJob = viewModelScope.launch {
            delay(120)
            container.settings.setTheme(settings)
        }
    }

    fun updateThemeSettings(settings: ThemeSettings) = updateTheme(settings)

    fun updateThemeSettings(transform: (ThemeSettings) -> ThemeSettings) =
        updateTheme(transform(themeSettings.value))

    fun updateHomeLayout(settings: HomeLayoutSettings) {
        homeLayoutSettings.value = settings
        viewModelScope.launch {
            container.settings.setHomeLayoutSettings(settings)
        }
    }

    fun setVisualizerActive(active: Boolean) {
        if (active) visualizerAnalyzer.start(themeSettings.value.visualQuality)
        else visualizerAnalyzer.stop()
    }

    fun retryLyrics() {
        currentLyricsTrack?.let { track -> viewModelScope.launch { resolveLyrics(track, forceRefresh = true) } }
    }

    fun updateLyricsOffset(offsetMs: Long) {
        val track = currentLyricsTrack ?: return
        val found = _lyricsState.value as? LyricsUiState.Found ?: return
        val safeOffset = offsetMs.coerceIn(SyncedLyrics.MIN_OFFSET_MS, SyncedLyrics.MAX_OFFSET_MS)
        _lyricsState.value = LyricsUiState.Found(found.lyrics.copy(offsetMs = safeOffset))
        viewModelScope.launch { container.lyrics.updateOffset(track, safeOffset) }
    }

    fun requestLyricsTranslation(forceRefresh: Boolean = false) {
        val track = currentLyricsTrack ?: currentPlayingTrack.value
        val found = _lyricsState.value as? LyricsUiState.Found
        if (track == null || found == null || found.lyrics.lines.isEmpty()) {
            Toast.makeText(appContext, appContext.getString(R.string.translation_no_lyrics_yet), Toast.LENGTH_SHORT).show()
            return
        }
        val lyrics = found.lyrics
        val targetLang = translationTargetLang.value.ifBlank { "ar" }
        if (_isTranslatingLyrics.value) return
        val beforeCount = lyrics.lines.count { !it.translation.isNullOrBlank() }
        val hasMissingTranslatable = forceRefresh || lyrics.lines.any { line ->
            line.translation.isNullOrBlank() &&
                line.text.isNotBlank() &&
                !(line.text.startsWith("[") && line.text.endsWith("]")) &&
                !(targetLang.equals("ar", true) && dev.auralis.studio.lyrics.LyricsMetadataNormalizer.isArabic(line.text))
        }
        if (hasMissingTranslatable && !container.lyrics.isNetworkAvailable()) {
            val cachedRestored = container.lyrics.applyCachedTranslation(track, lyrics, targetLang)
            val restoredCount = cachedRestored.lines.count { !it.translation.isNullOrBlank() }
            if (restoredCount > beforeCount) {
                _lyricsState.value = LyricsUiState.Found(cachedRestored)
            } else {
                Toast.makeText(appContext, appContext.getString(R.string.translation_offline_no_cache), Toast.LENGTH_SHORT).show()
            }
            return
        }

        _isTranslatingLyrics.value = true
        Toast.makeText(appContext, appContext.getString(R.string.translating_lyrics), Toast.LENGTH_SHORT).show()
        viewModelScope.launch {
            try {
                val translated = container.lyrics.translateLyricsForTrack(
                    track = track,
                    lyrics = lyrics,
                    targetLang = targetLang,
                    forceRefresh = forceRefresh,
                )
                val afterCount = translated.lines.count { !it.translation.isNullOrBlank() }
                if (currentLyricsTrack?.uri == track.uri || currentPlayingTrack.value?.uri == track.uri) {
                    _lyricsState.value = LyricsUiState.Found(translated)
                }
                if (afterCount == 0 && hasMissingTranslatable) {
                    dev.auralis.studio.core.RuntimeDiagnosticsLog.warn(
                        "Translate",
                        "0 lines translated for '${track.title}' (lang=$targetLang, force=$forceRefresh)",
                    )
                    Toast.makeText(appContext, appContext.getString(R.string.translation_failed), Toast.LENGTH_SHORT).show()
                } else {
                    dev.auralis.studio.core.RuntimeDiagnosticsLog.info(
                        "Translate",
                        "Translated $afterCount lines for '${track.title}' -> $targetLang",
                    )
                    backupAndDiagnostics.maybeAutoBackup()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w("MainViewModel", "Failed to translate lyrics: ${e.message}")
                dev.auralis.studio.core.RuntimeDiagnosticsLog.error("Translate", "Failed '${track.title}': ${e.message}")
                Toast.makeText(appContext, appContext.getString(R.string.translation_failed), Toast.LENGTH_SHORT).show()
            } finally {
                _isTranslatingLyrics.value = false
            }
        }
    }

    fun refreshTrackCover(track: Track) {
        viewModelScope.launch {
            val knownArt = downloads.value.firstOrNull { it.trackUri == track.uri || it.title.equals(track.title, true) }?.artworkUrl
                ?: track.customArtworkUri
            val updatedUri = dev.auralis.studio.library.CoverArtManager.refetchCoverForTrack(
                context = appContext,
                track = track,
                knownArtworkUrl = knownArt,
                youtubeProvider = container.youtubeProvider,
            )
            if (!updatedUri.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    downloads.value.firstOrNull { it.trackUri == track.uri }?.let { dl ->
                        downloadsDao.updateArtworkUrl(dl.id, updatedUri)
                    }
                }
                refreshLibrary()
                Toast.makeText(appContext, appContext.getString(R.string.cover_art_updated), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(appContext, appContext.getString(R.string.cover_art_not_found), Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun restoreMissingCovers() {
        if (_isRestoringCovers.value) return
        viewModelScope.launch {
            _isRestoringCovers.value = true
            _coverRestoreMessage.value = appContext.getString(R.string.restoring_covers)
            try {
                val dlByUri = downloads.value.associateBy { it.trackUri }
                val targets = tracks.value.filter { trk ->
                    val art = trk.customArtworkUri
                    val localCoverReadable = if (!art.isNullOrBlank() && art.startsWith("file://")) {
                        android.net.Uri.parse(art).path?.let { java.io.File(it).let { f -> f.exists() && f.length() > 64L } } == true
                    } else !art.isNullOrBlank()
                    !localCoverReadable
                }
                var restored = 0
                for (trk in targets) {
                    val dl = dlByUri[trk.uri]
                    val updated = dev.auralis.studio.library.CoverArtManager.refetchCoverForTrack(
                        context = appContext,
                        track = trk,
                        knownArtworkUrl = dl?.artworkUrl?.takeIf { it.startsWith("http") },
                        youtubeProvider = container.youtubeProvider,
                    )
                    if (!updated.isNullOrBlank()) {
                        restored++
                        if (dl != null) {
                            withContext(Dispatchers.IO) { downloadsDao.updateArtworkUrl(dl.id, updated) }
                        }
                    }
                }
                refreshLibrary()
                val msg = appContext.getString(R.string.covers_restored_count, restored)
                _coverRestoreMessage.value = msg
                Toast.makeText(appContext, msg, Toast.LENGTH_SHORT).show()
            } finally {
                _isRestoringCovers.value = false
            }
        }
    }

    fun importLyrics(lrcContent: String) {
        val track = currentLyricsTrack ?: return
        viewModelScope.launch {
            runCatching { container.lyrics.importLrc(track, lrcContent) }
                .onSuccess { _lyricsState.value = LyricsUiState.Found(container.lyrics.resolve(track)) }
                .onFailure { _lyricsState.value = LyricsUiState.Error(it.localizedMessage ?: appContext.getString(R.string.lyrics_import_failed)) }
        }
    }

    fun seekTo(positionMs: Long) {
        playback.seekTo(positionMs)
        lyricsClock.onSeek(positionMs)
    }

    fun loadLyricsCandidates() {
        val track = currentLyricsTrack ?: return
        viewModelScope.launch {
            _lyricsCandidates.value = emptyList()
            _isSearchingLyricsCandidates.value = true
            try {
                _lyricsCandidates.value = container.lyrics.searchCandidates(track)
            } finally {
                _isSearchingLyricsCandidates.value = false
            }
        }
    }

    fun selectLyricsCandidate(candidate: LrclibTrack) {
        val track = currentLyricsTrack ?: return
        viewModelScope.launch {
            _lyricsState.value = LyricsUiState.Loading
            val selected = container.lyrics.selectCandidate(track, candidate)
            _lyricsState.value = LyricsUiState.Found(selected)
            _lyricsCandidates.value = emptyList()
        }
    }

    fun searchLyricsManually(title: String) {
        val track = currentLyricsTrack ?: return
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return
        viewModelScope.launch {
            val hasArtistTitleSplit = listOf(" - ", " – ", " — ", " | ").any { cleanTitle.contains(it) }
            val norm = dev.auralis.studio.lyrics.LyricsMetadataNormalizer.normalize(
                cleanTitle,
                if (hasArtistTitleSplit) "" else track.artist,
            )
            resolveLyrics(track.copy(title = norm.title, artist = norm.artist), forceRefresh = true)
            if (_lyricsState.value !is LyricsUiState.Found && norm.artist.isNotBlank() && !hasArtistTitleSplit) {
                // Retry once without the track's stored artist in case uploader/channel metadata was wrong
                resolveLyrics(track.copy(title = norm.title, artist = ""), forceRefresh = true)
            }
        }
    }

    private suspend fun resolveLyrics(track: Track, forceRefresh: Boolean = false) {
        _lyricsState.value = LyricsUiState.Loading
        try {
            val resolved = container.lyrics.resolve(track, forceRefresh)
            _lyricsState.value = when {
                resolved.lines.isNotEmpty() -> LyricsUiState.Found(resolved)
                !container.lyrics.isNetworkAvailable() -> LyricsUiState.Offline
                container.lyrics.lastLookupWasRateLimited -> LyricsUiState.Error(appContext.getString(R.string.lyrics_rate_limited))
                container.lyrics.lastLookupError != null -> LyricsUiState.Error(container.lyrics.lastLookupError ?: appContext.getString(R.string.lyrics_search_failed))
                else -> LyricsUiState.NotFound
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _lyricsState.value = LyricsUiState.Error(error.localizedMessage ?: appContext.getString(R.string.lyrics_search_failed))
        }
    }

    private fun trackForLyrics(mediaId: String): Track? {
        val downloadedMetadata = downloads.value.firstOrNull {
            it.trackUri == mediaId && it.status == DownloadStatus.COMPLETED.name
        }
        tracks.value.firstOrNull { it.uri == mediaId }?.let { local ->
            return if (downloadedMetadata == null) local else local.copy(
                title = downloadedMetadata.title.takeIf(String::isNotBlank) ?: local.title,
                artist = downloadedMetadata.artist.takeIf { it.isNotBlank() && !it.equals("Music", true) && !it.equals("Lyrune", true) }
                    ?: local.artist,
                album = downloadedMetadata.album.takeIf(String::isNotBlank) ?: local.album,
                durationMs = downloadedMetadata.durationMs.takeIf { it > 0 } ?: local.durationMs,
            )
        }
        resolvedOnlineTracks[mediaId]?.let { return it }
        val item = playbackState.value.currentMediaItem ?: return null
        return Track(
            id = mediaId.hashCode().toLong(),
            uri = mediaId,
            title = downloadedMetadata?.title?.takeIf(String::isNotBlank) ?: item.mediaMetadata.title?.toString().orEmpty(),
            artist = downloadedMetadata?.artist?.takeIf(String::isNotBlank) ?: item.mediaMetadata.artist?.toString().orEmpty(),
            album = downloadedMetadata?.album?.takeIf(String::isNotBlank) ?: item.mediaMetadata.albumTitle?.toString().orEmpty(),
            albumId = null,
            durationMs = downloadedMetadata?.durationMs?.takeIf { it > 0 } ?: playbackState.value.durationMs,
            dateAddedSeconds = 0,
            displayName = item.mediaMetadata.title?.toString().orEmpty(),
            mimeType = null,
            sizeBytes = 0,
            trackNumber = null,
            year = null,
        )
    }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { dao.createPlaylist(PlaylistEntity(name = name.trim())) }
        }
    }

    fun addToPlaylist(playlistId: Long, trackUri: String) {
        viewModelScope.launch(Dispatchers.IO) {
            // Preserve online metadata when saving any online/YouTube track into a playlist
            if (dev.auralis.studio.library.isOnlinePlaylistUri(trackUri)) {
                val trackObj = tracks.value.firstOrNull { it.uri == trackUri }
                    ?: resolvedOnlineTracks[trackUri]
                    ?: currentPlayingTrack.value?.takeIf { it.uri == trackUri }
                    ?: savedOnlinePlaylistTracks.value[trackUri]
                val meta = if (trackObj != null) {
                    dev.auralis.studio.library.SavedPlaylistTrackMeta.fromTrack(trackObj)
                } else {
                    dev.auralis.studio.library.SavedPlaylistTrackMeta(
                        uri = trackUri,
                        title = dev.auralis.studio.library.extractYouTubeVideoId(trackUri)?.let { "YouTube ($it)" }
                            ?: trackUri.substringAfterLast('/'),
                        artist = if (dev.auralis.studio.library.isYouTubeWatchUri(trackUri)) "YouTube" else "Online",
                        provider = if (dev.auralis.studio.library.isYouTubeWatchUri(trackUri)) "youtube" else "",
                        providerTrackId = dev.auralis.studio.library.extractYouTubeVideoId(trackUri).orEmpty(),
                    )
                }
                container.playlistOnlineTracks.putAll(listOf(meta))
            }
            dao.insertPlaylistTrack(
                PlaylistTrackEntity(playlistId, trackUri, dao.nextPlaylistPosition(playlistId)),
            )
        }
    }

    fun playlistTrackUris(playlistId: Long): Flow<List<String>> = dao.observePlaylistTracks(playlistId)

    fun removePlaylistTrack(playlistId: Long, trackUri: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.removePlaylistTrack(playlistId, trackUri)
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch(Dispatchers.IO) { dao.deletePlaylist(playlist) }
    }

    fun playNext(track: Track) = playback.playNext(track)
    fun playNext(tracks: List<Track>) = playback.playNext(tracks)
    fun playNext(onlineTrack: CanonicalRecording) {
        playNextOnlineJob?.cancel()
        val capturedSessionGen = queueCoordinator.sessionGeneration
        val playNextGen = queueCoordinator.registerExplicitPlayNext(listOf(onlineTrack.recordingIdentity))
        prefetchNextJob?.cancel()
        prefetchNextJob = null
        isResolvingNextTrack = false

        playNextOnlineJob = viewModelScope.launch {
            val derivedId = DownloadIngestionRequest.deriveRecordingIdentity(onlineTrack.artist, onlineTrack.title)
            val downloadedUri: String? = withContext(Dispatchers.IO) {
                (downloadsDao.findCompletedByRecordingIdentity(onlineTrack.recordingIdentity)
                    ?: downloadsDao.findCompletedByRecordingIdentity(derivedId))
                    ?.takeIf { it.status == DownloadStatus.COMPLETED.name && it.trackUri.isNotBlank() }
                    ?.trackUri
            }
            if (queueCoordinator.sessionGeneration != capturedSessionGen) return@launch

            val resolvedTrack = if (downloadedUri != null && withContext(Dispatchers.IO) { isUriReadable(downloadedUri) }) {
                container.library.track(downloadedUri) ?: Track(
                    id = -1L,
                    uri = downloadedUri,
                    title = onlineTrack.title,
                    artist = onlineTrack.artist,
                    album = onlineTrack.album,
                    durationMs = onlineTrack.durationMs,
                    customArtworkUri = onlineTrack.artworkUrl.takeIf { it.isNotBlank() },
                )
            } else {
                withContext(Dispatchers.IO) { resolveOnlineTrackStream(onlineTrack) }
            }

            if (queueCoordinator.sessionGeneration != capturedSessionGen) return@launch
            if (resolvedTrack != null) {
                resolvedOnlineTracks[resolvedTrack.uri] = resolvedTrack
                queueCoordinator.registerExplicitPlayNext(listOf(resolvedTrack.uri))
                playback.playNext(resolvedTrack)
                Toast.makeText(appContext, "Added to Play Next: ${resolvedTrack.title}", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(appContext, "Unable to queue ${onlineTrack.title}", Toast.LENGTH_SHORT).show()
            }
            // Keep playNextGen referenced so linter doesn't flag unused
            if (playNextGen < 0L) Unit
        }
    }
    fun moveQueueItem(fromIndex: Int, toIndex: Int) = playback.moveMediaItem(fromIndex, toIndex)
    fun addToQueue(track: Track) = playback.addToQueue(track)

    fun shuffleAll(tracksList: List<Track>) {
        if (tracksList.isEmpty()) return
        if (tracksList.any { dev.auralis.studio.library.isOnlinePlaceholderUri(it.uri) }) {
            playMixedTrackList(tracksList, startIndex = 0, shuffle = true)
            return
        }
        val shuffled = tracksList.shuffled()
        playback.play(shuffled.first(), shuffled)
    }

    fun playAll(tracksList: List<Track>) {
        if (tracksList.isEmpty()) return
        if (tracksList.any { dev.auralis.studio.library.isOnlinePlaceholderUri(it.uri) }) {
            playMixedTrackList(tracksList, startIndex = 0, shuffle = false)
            return
        }
        playback.play(tracksList.first(), tracksList)
    }

    fun setMinimumTrackDuration(durationMs: Long) {
        viewModelScope.launch {
            container.settings.setMinimumTrackDuration(durationMs)
            refreshLibrary()
        }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        audioDspController.startSleepTimer(minutes, afterCurrentTrack = false)
        _sleepTimerRemainingMs.value = audioDspController.state.value.sleepTimerRemainingMs
    }

    fun startSleepTimerEndOfTrack() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        audioDspController.enableSleepAfterCurrentTrack()
        _sleepTimerRemainingMs.value = null
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        audioDspController.cancelSleepTimer()
        _sleepTimerRemainingMs.value = null
    }

    // ── Smart Playlists, Portability, Shared URLs, Lyrics Editing & Comments ─

    fun refreshStatsAndSmartPlaylists() {
        viewModelScope.launch {
            statsEngine.load()
            _statsRevision.value += 1
        }
    }

    fun generateAndPlaySmartPlaylist(kind: SmartPlaylistKind, shuffle: Boolean = false) {
        val preset = smartPlaylistPresets.value.firstOrNull { it.kind == kind }
            ?: statsEngine.generateSmartPlaylists(
                allTracks = tracks.value,
                favorites = favorites.value,
            ).firstOrNull { it.kind == kind }
            ?: return
        generateAndPlaySmartPlaylist(preset, shuffle)
    }

    fun generateAndPlaySmartPlaylist(preset: SmartPlaylistPreset, shuffle: Boolean = false) {
        val list = if (shuffle) preset.tracks.shuffled() else preset.tracks
        if (list.isEmpty()) {
            Toast.makeText(appContext, "${preset.title}: no matching tracks yet", Toast.LENGTH_SHORT).show()
            return
        }
        playback.play(list.first(), list)
    }

    suspend fun exportPlaylist(
        playlistId: Long,
        format: PlaylistPortabilityFormat,
    ): String {
        val allPlaylists = playlists.value.ifEmpty { dao.observePlaylists().first() }
        val target = allPlaylists.firstOrNull { it.id == playlistId }
        val uris = dao.observePlaylistTracks(playlistId).first()
        val trackByUri = tracks.value.associateBy { it.uri }
        val onlineMetaMap = container.playlistOnlineTracks.snapshot()
        val entries = uris.map { uri ->
            val local = trackByUri[uri]
            val onlineMeta = onlineMetaMap[uri]
            val fallbackTrack = resolvedOnlineTracks[uri]
            val ytId = onlineMeta?.providerTrackId?.takeIf { it.isNotBlank() }
                ?: dev.auralis.studio.library.extractYouTubeVideoId(uri).orEmpty()
            PortableTrackEntry(
                title = local?.title ?: onlineMeta?.title ?: fallbackTrack?.title ?: uri.substringAfterLast('/'),
                artist = local?.artist ?: onlineMeta?.artist ?: fallbackTrack?.artist.orEmpty(),
                album = local?.album ?: onlineMeta?.album ?: fallbackTrack?.album.orEmpty(),
                uri = uri,
                durationMs = local?.durationMs ?: onlineMeta?.durationMs ?: fallbackTrack?.durationMs ?: 0L,
                artworkUrl = local?.artworkUri ?: onlineMeta?.artworkUrl ?: fallbackTrack?.artworkUri.orEmpty(),
                provider = onlineMeta?.provider?.ifBlank { if (ytId.isNotBlank()) "youtube" else "" }
                    ?: if (ytId.isNotBlank()) "youtube" else "",
                providerTrackId = ytId,
            )
        }
        val bundle = ExternalPlaylistBundle(
            name = target?.name ?: "Lyrune Playlist",
            description = target?.description.orEmpty(),
            sourceFormat = format.name,
            tracks = entries,
            createdAtMs = System.currentTimeMillis(),
        )
        val settingsJson = if (format == PlaylistPortabilityFormat.JSON) {
            container.settings.exportSettingsJson()
        } else null
        return statsEngine.exportPlaylist(bundle, format, settingsJson)
    }

    suspend fun exportPlaylistBundle(
        bundle: ExternalPlaylistBundle,
        format: PlaylistPortabilityFormat,
    ): String {
        val settingsJson = if (format == PlaylistPortabilityFormat.JSON) {
            container.settings.exportSettingsJson()
        } else null
        return statsEngine.exportPlaylist(bundle, format, settingsJson)
    }

    suspend fun exportFullBackupJson(): String {
        val allPlaylists = playlists.value.ifEmpty { dao.observePlaylists().first() }
        val trackByUri = tracks.value.associateBy { it.uri }
        val onlineMetaMap = container.playlistOnlineTracks.snapshot()
        val bundles = allPlaylists.map { pl ->
            val uris = dao.observePlaylistTracks(pl.id).first()
            ExternalPlaylistBundle(
                name = pl.name,
                description = pl.description,
                sourceFormat = "JSON",
                tracks = uris.map { uri ->
                    val local = trackByUri[uri]
                    val onlineMeta = onlineMetaMap[uri]
                    val fallbackTrack = resolvedOnlineTracks[uri]
                    val ytId = onlineMeta?.providerTrackId?.takeIf { it.isNotBlank() }
                        ?: dev.auralis.studio.library.extractYouTubeVideoId(uri).orEmpty()
                    PortableTrackEntry(
                        title = local?.title ?: onlineMeta?.title ?: fallbackTrack?.title ?: uri.substringAfterLast('/'),
                        artist = local?.artist ?: onlineMeta?.artist ?: fallbackTrack?.artist.orEmpty(),
                        album = local?.album ?: onlineMeta?.album ?: fallbackTrack?.album.orEmpty(),
                        uri = uri,
                        durationMs = local?.durationMs ?: onlineMeta?.durationMs ?: fallbackTrack?.durationMs ?: 0L,
                        artworkUrl = local?.artworkUri ?: onlineMeta?.artworkUrl ?: fallbackTrack?.artworkUri.orEmpty(),
                        provider = onlineMeta?.provider?.ifBlank { if (ytId.isNotBlank()) "youtube" else "" }
                            ?: if (ytId.isNotBlank()) "youtube" else "",
                        providerTrackId = ytId,
                    )
                },
                createdAtMs = pl.createdAt,
            )
        }
        return statsEngine.exportJsonBackup(bundles, container.settings.exportSettingsJson())
    }

    suspend fun importPlaylist(
        rawInput: String,
        playlistName: String? = null,
        formatHint: PlaylistPortabilityFormat? = null,
    ): Result<ExternalPlaylistBundle> = runCatching {
        val parsed = statsEngine.importAuto(
            rawInput = rawInput,
            playlistName = playlistName ?: "Imported Playlist",
            formatHint = formatHint,
        )
        val effectiveName = (playlistName?.takeIf(String::isNotBlank) ?: parsed.name).ifBlank { "Imported Playlist" }
        // Preserve BOTH matched offline library tracks AND online/unmatched tracks in exact original order!
        val mergedEntries = dev.auralis.studio.library.mergeImportedPlaylistEntries(parsed.tracks, tracks.value)
        withContext(Dispatchers.IO) {
            parsed.settingsJson?.takeIf(String::isNotBlank)?.let { settings ->
                container.settings.restoreSettingsJson(settings)
            }
            val onlineMetas = mergedEntries.mapNotNull { it.meta }
            if (onlineMetas.isNotEmpty()) {
                container.playlistOnlineTracks.putAll(onlineMetas)
            }
            val existing = dao.observePlaylists().first().firstOrNull {
                it.name.equals(effectiveName, ignoreCase = true)
            }
            val playlistId = existing?.id ?: dao.createPlaylist(
                PlaylistEntity(name = effectiveName, description = parsed.description),
            )
            var pos = dao.nextPlaylistPosition(playlistId)
            for (entry in mergedEntries) {
                dao.insertPlaylistTrack(PlaylistTrackEntity(playlistId, entry.uri, pos++))
            }
        }
        parsed.copy(name = effectiveName)
    }

    fun resolveSharedUrl(url: String, autoPlay: Boolean = false) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            _isResolvingSharedUrl.value = true
            try {
                val resolution = withContext(Dispatchers.IO) { resolveSharedUrlInternal(trimmed) }
                _sharedUrlResolution.value = resolution
                if (autoPlay && resolution.errorMessage == null) {
                    val playlistId = resolution.playlistId
                    val videoId = resolution.videoId
                    if (resolution.isPlaylist && !playlistId.isNullOrBlank()) {
                        playOnlinePlaylist(
                            OnlinePlaylist(
                                id = playlistId,
                                title = resolution.title ?: "Shared Playlist",
                                author = resolution.artist ?: "YouTube",
                                trackCount = 0,
                                artworkUrl = resolution.artworkUrl.orEmpty(),
                                provider = resolution.provider,
                            ),
                        )
                    } else if (!videoId.isNullOrBlank()) {
                        val online = OnlineTrack(
                            provider = "youtube",
                            id = videoId,
                            title = resolution.title ?: "Shared Track",
                            artist = resolution.artist ?: "YouTube",
                            album = resolution.album.orEmpty(),
                            durationMs = resolution.durationMs,
                            artworkUrl = resolution.artworkUrl.orEmpty(),
                            sourceUrl = "https://www.youtube.com/watch?v=$videoId",
                            downloadAllowed = true,
                        )
                        val canonical = UnifiedTrackMerger.merge(listOf(online)).firstOrNull()
                        if (canonical != null) {
                            playOnlineTrack(canonical)
                        }
                    } else if (!resolution.streamUrl.isNullOrBlank()) {
                        val track = Track(
                            id = -1L,
                            uri = resolution.streamUrl,
                            title = resolution.title ?: "Shared Stream",
                            artist = resolution.artist.orEmpty(),
                            album = resolution.album.orEmpty(),
                            durationMs = resolution.durationMs,
                            customArtworkUri = resolution.artworkUrl,
                        )
                        playback.play(track, listOf(track))
                    }
                }
            } finally {
                _isResolvingSharedUrl.value = false
            }
        }
    }

    private suspend fun resolveSharedUrlInternal(url: String): SharedUrlResolution {
        val playlistId = Regex("""[?&]list=([a-zA-Z0-9_-]+)""").find(url)?.groupValues?.get(1)
        val videoId = extractYouTubeIdFromUrl(url)

        if (!playlistId.isNullOrBlank() && videoId.isNullOrBlank()) {
            val playlistResult = container.youtubeProvider.fetchPlaylistTracks(playlistId)
            if (playlistResult is ProviderResult.Success && playlistResult.data.isNotEmpty()) {
                val first = playlistResult.data.first()
                return SharedUrlResolution(
                    rawUrl = url,
                    provider = "youtube",
                    playlistId = playlistId,
                    title = "YouTube Playlist (${playlistResult.data.size} tracks)",
                    artist = first.artist,
                    artworkUrl = first.artworkUrl,
                    isPlaylist = true,
                )
            }
        }

        val inspectResult = runCatching {
            container.mediaResolver.inspect(
                dev.auralis.studio.resolver.api.ResolverRequest(
                    sourceUrl = url,
                    sourceId = videoId,
                    intent = dev.auralis.studio.resolver.api.ResolveIntent.INSPECT,
                ),
            )
        }.getOrNull()

        if (inspectResult is dev.auralis.studio.resolver.api.ResolverResult.Success) {
            val media = inspectResult.media
            val streamUrl = inspectResult.lease?.url
                ?: media.rawFormats.firstOrNull { it.isAudioOnly && it.url.isNotBlank() }?.url
                ?: media.rawFormats.firstOrNull { it.url.isNotBlank() }?.url
            return SharedUrlResolution(
                rawUrl = url,
                provider = media.source.ifBlank { if (videoId != null) "youtube" else "web" },
                videoId = videoId ?: media.sourceId,
                playlistId = playlistId,
                title = media.title,
                artist = media.artist,
                album = media.album,
                artworkUrl = media.artworkUrl,
                durationMs = media.durationMs ?: 0L,
                streamUrl = streamUrl,
                isPlaylist = !playlistId.isNullOrBlank() && videoId.isNullOrBlank(),
            )
        }

        if (!videoId.isNullOrBlank()) {
            val searchResult = container.youtubeProvider.search(videoId, page = 0)
            if (searchResult is ProviderResult.Success) {
                val hit = searchResult.data.firstOrNull { it.id == videoId } ?: searchResult.data.firstOrNull()
                if (hit != null) {
                    return SharedUrlResolution(
                        rawUrl = url,
                        provider = "youtube",
                        videoId = hit.id,
                        playlistId = playlistId,
                        title = hit.title,
                        artist = hit.artist,
                        album = hit.album,
                        artworkUrl = hit.artworkUrl,
                        durationMs = hit.durationMs,
                    )
                }
            }
            return SharedUrlResolution(
                rawUrl = url,
                provider = "youtube",
                videoId = videoId,
                playlistId = playlistId,
                title = "YouTube Video ($videoId)",
                artist = "YouTube",
            )
        }

        return SharedUrlResolution(
            rawUrl = url,
            errorMessage = "Unsupported or unreachable media link",
        )
    }

    fun editLyricsLines(editedLines: List<LyricsLine>, synced: Boolean? = null) {
        val track = currentLyricsTrack ?: return
        val currentFound = (_lyricsState.value as? LyricsUiState.Found)?.lyrics
        val isSynced = synced ?: currentFound?.synced ?: editedLines.any { it.timeMs >= 0L }
        val updated = SyncedLyrics(
            lines = editedLines,
            synced = isSynced,
            source = LyricsSource.LOCAL_LRC,
            offsetMs = currentFound?.offsetMs ?: 0L,
        )
        _lyricsState.value = LyricsUiState.Found(updated)
        val serialized = LrcParser.toLrcString(updated)
        viewModelScope.launch {
            runCatching { container.lyrics.importLrc(track, serialized) }
        }
    }

    fun fetchVideoComments(videoIdOrUrl: String? = null) {
        val candidate = videoIdOrUrl?.takeIf { it.isNotBlank() }
            ?: currentPlayingTrack.value?.uri
            ?: currentPlayingOnlineTrack.value?.uri
        val videoId = candidate?.let(::extractYouTubeIdFromUrl)
        if (videoId.isNullOrBlank()) {
            _videoComments.value = emptyList()
            return
        }
        if (!container.networkMonitor.currentOnline) {
            _videoComments.value = emptyList()
            return
        }
        viewModelScope.launch {
            _isLoadingVideoComments.value = true
            try {
                _videoComments.value = withContext(Dispatchers.IO) {
                    fetchYouTubeCommentsInnertube(videoId)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w("MainViewModel", "Failed fetching video comments: ${e.message}")
                _videoComments.value = emptyList()
            } finally {
                _isLoadingVideoComments.value = false
            }
        }
    }

    private suspend fun fetchYouTubeCommentsInnertube(videoId: String): List<VideoCommentItem> {
        val nextBody = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", "WEB")
                    put("clientVersion", "2.20241120.01.00")
                    put("hl", "en")
                    put("gl", "US")
                }
            }
            put("videoId", videoId)
        }.toString()

        val nextResp = commentsHttpClient.post("https://www.youtube.com/youtubei/v1/next?prettyPrint=false") {
            contentType(ContentType.Application.Json)
            header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            setBody(nextBody)
        }
        if (nextResp.status.value !in 200..299) return emptyList()
        val nextJson = commentsJson.parseToJsonElement(nextResp.bodyAsText())
        val commentsToken = findCommentsContinuationToken(nextJson) ?: return emptyList()

        val commentsReqBody = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", "WEB")
                    put("clientVersion", "2.20241120.01.00")
                    put("hl", "en")
                    put("gl", "US")
                }
            }
            put("continuation", commentsToken)
        }.toString()

        val commentsResp = commentsHttpClient.post("https://www.youtube.com/youtubei/v1/next?prettyPrint=false") {
            contentType(ContentType.Application.Json)
            header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            setBody(commentsReqBody)
        }
        if (commentsResp.status.value !in 200..299) return emptyList()
        val commentsRoot = commentsJson.parseToJsonElement(commentsResp.bodyAsText())
        return extractCommentItems(commentsRoot).take(40)
    }

    private fun findCommentsContinuationToken(element: JsonElement): String? {
        when (element) {
            is JsonObject -> {
                val cir = element["continuationItemRenderer"]?.jsonObject
                val token = cir?.get("continuationEndpoint")?.jsonObject
                    ?.get("continuationCommand")?.jsonObject
                    ?.get("token")?.jsonPrimitive?.contentOrNull
                if (!token.isNullOrBlank()) {
                    val sectionId = element.toString()
                    if (sectionId.contains("comment", ignoreCase = true) || token.startsWith("Eg0")) {
                        return token
                    }
                }
                for ((_, child) in element) {
                    val found = findCommentsContinuationToken(child)
                    if (found != null) return found
                }
            }
            is JsonArray -> {
                for (child in element) {
                    val found = findCommentsContinuationToken(child)
                    if (found != null) return found
                }
            }
            else -> Unit
        }
        return null
    }

    private fun extractCommentItems(root: JsonElement): List<VideoCommentItem> {
        val items = mutableListOf<VideoCommentItem>()
        val seen = mutableSetOf<String>()

        fun walk(el: JsonElement) {
            when (el) {
                is JsonObject -> {
                    val payload = el["commentEntityPayload"]?.jsonObject
                    if (payload != null) {
                        val props = payload["properties"]?.jsonObject
                        val id = props?.get("commentId")?.jsonPrimitive?.contentOrNull
                            ?: payload.hashCode().toString()
                        val text = props?.get("content")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull.orEmpty()
                        val published = props?.get("publishedTime")?.jsonPrimitive?.contentOrNull.orEmpty()
                        val authorObj = payload["author"]?.jsonObject
                        val author = authorObj?.get("displayName")?.jsonPrimitive?.contentOrNull ?: "Listener"
                        val avatar = authorObj?.get("avatarThumbnailUrl")?.jsonPrimitive?.contentOrNull.orEmpty()
                        val likes = payload["toolbar"]?.jsonObject?.get("likeCountLiked")?.jsonPrimitive?.contentOrNull
                            ?: payload["toolbar"]?.jsonObject?.get("likeCountNotliked")?.jsonPrimitive?.contentOrNull
                            ?: ""
                        if (text.isNotBlank() && seen.add(id)) {
                            items.add(
                                VideoCommentItem(
                                    id = id,
                                    author = author,
                                    text = text,
                                    publishedText = published,
                                    likeCountText = likes,
                                    authorAvatarUrl = avatar,
                                ),
                            )
                        }
                    }
                    val legacy = el["commentRenderer"]?.jsonObject
                    if (legacy != null) {
                        val id = legacy["commentId"]?.jsonPrimitive?.contentOrNull ?: legacy.hashCode().toString()
                        val text = legacy["contentText"]?.jsonObject?.get("runs")?.jsonArray
                            ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                            ?.joinToString("").orEmpty()
                        val author = legacy["authorText"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull ?: "Listener"
                        val published = legacy["publishedTimeText"]?.jsonObject?.get("runs")?.jsonArray
                            ?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty()
                        val likes = legacy["voteCount"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull.orEmpty()
                        if (text.isNotBlank() && seen.add(id)) {
                            items.add(
                                VideoCommentItem(
                                    id = id,
                                    author = author,
                                    text = text,
                                    publishedText = published,
                                    likeCountText = likes,
                                ),
                            )
                        }
                    }
                    for ((_, v) in el) walk(v)
                }
                is JsonArray -> for (child in el) walk(child)
                else -> Unit
            }
        }
        walk(root)
        return items
    }

    private fun extractYouTubeIdFromUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        Regex("""[?&]v=([a-zA-Z0-9_-]{11})""").find(trimmed)?.groupValues?.get(1)?.let { return it }
        Regex("""youtu\.be/([a-zA-Z0-9_-]{11})""").find(trimmed)?.groupValues?.get(1)?.let { return it }
        Regex("""youtube\.com/shorts/([a-zA-Z0-9_-]{11})""").find(trimmed)?.groupValues?.get(1)?.let { return it }
        if (trimmed.length == 11 && trimmed.matches(Regex("^[a-zA-Z0-9_-]{11}$"))) return trimmed
        return null
    }

    // ── Workstream 4: Podcasts, Video Podcasts, Lectures & Audiobooks ───────

    fun selectPodcastCategory(category: dev.auralis.studio.library.PodcastCategory) {
        _selectedPodcastCategory.value = category
        viewModelScope.launch {
            _isLoadingPodcasts.value = true
            try {
                _podcastEpisodes.value = podcastRepository.fetchCategoryEpisodes(category, forceRefresh = true)
            } finally {
                _isLoadingPodcasts.value = false
            }
        }
    }

    fun searchPodcasts(query: String, category: dev.auralis.studio.library.PodcastCategory? = null) {
        _podcastSearchQuery.value = query
        viewModelScope.launch {
            _isLoadingPodcasts.value = true
            try {
                _podcastEpisodes.value = podcastRepository.searchEpisodes(query, category = category)
            } finally {
                _isLoadingPodcasts.value = false
            }
        }
    }

    fun loadPersonalizedPodcasts() {
        viewModelScope.launch {
            _isLoadingPodcasts.value = true
            try {
                val recentTitles = tracks.value.take(5).map { it.artist }.filter { it.isNotBlank() }
                _podcastEpisodes.value = podcastRepository.fetchPersonalizedRecommendations(
                    recentTopics = listOf(_selectedPodcastCategory.value.displayName),
                    historyTitles = recentTitles,
                )
            } finally {
                _isLoadingPodcasts.value = false
            }
        }
    }

    fun setPodcastPlaybackMode(mode: dev.auralis.studio.library.PodcastPlaybackMode) {
        _podcastPlaybackMode.value = mode
        viewModelScope.launch {
            container.settings.setPodcastPlaybackMode(mode.name)
        }
    }

    fun setAutoSavePodcastTranscripts(enabled: Boolean) {
        _autoSavePodcastTranscripts.value = enabled
        viewModelScope.launch {
            container.settings.setAutoSavePodcastTranscripts(enabled)
        }
    }

    fun playPodcastEpisode(
        episode: dev.auralis.studio.library.PodcastEpisode,
        mode: dev.auralis.studio.library.PodcastPlaybackMode = _podcastPlaybackMode.value,
    ) {
        _activePodcastEpisode.value = episode
        _podcastPlaybackMode.value = mode
        _podcastVideoStreamUrl.value = null
        clearActivePlaylistSession()
        playOnlineJob?.cancel()
        resetPlaybackSessionAnchor(anchorUri = episode.id, clearAutoplayQueue = true, persistAnchor = true)

        playOnlineJob = viewModelScope.launch {
            val savedTranscript = podcastRepository.loadOfflineTranscript(episode.id)
            _activeEpisodeTranscript.value = savedTranscript

            val watchUrl = episode.sourceUrl.ifBlank {
                "https://www.youtube.com/watch?v=${episode.videoId}"
            }
            val resolved = withContext(Dispatchers.IO) {
                container.mediaResolver.resolve(
                    dev.auralis.studio.resolver.api.ResolverRequest(
                        sourceUrl = watchUrl,
                        sourceId = episode.videoId,
                        intent = dev.auralis.studio.resolver.api.ResolveIntent.PLAYBACK,
                    )
                )
            }
            if (resolved is dev.auralis.studio.resolver.api.ResolverResult.Success) {
                val candidates = buildPlayableCandidates(resolved)
                val primary = candidates.firstOrNull()
                val videoUrl = resolved.media.rawFormats.firstOrNull {
                    !it.isAudioOnly && it.url.isNotBlank()
                }?.url ?: primary?.url

                if (mode == dev.auralis.studio.library.PodcastPlaybackMode.VIDEO) {
                    _podcastVideoStreamUrl.value = videoUrl
                }
                val streamUri = primary?.url ?: videoUrl
                if (!streamUri.isNullOrBlank()) {
                    if (candidates.size > 1) {
                        fallbackFormatsByStreamUri[streamUri] = java.util.ArrayDeque(candidates.drop(1))
                    }
                    container.lyrics.registerYouTubeVideoId(
                        trackUri = streamUri,
                        videoId = episode.videoId,
                        isLongFormOrPodcast = true,
                    )
                    val epTrack = Track(
                        id = -1L,
                        uri = streamUri,
                        title = episode.title,
                        artist = episode.author,
                        album = episode.category.displayName,
                        durationMs = resolved.media.durationMs ?: episode.durationMs,
                        customArtworkUri = episode.artworkUrl.takeIf { it.isNotBlank() },
                    )
                    resolvedOnlineTracks[streamUri] = epTrack
                    activeFallbackTrackByStreamUri[streamUri] = epTrack
                    episode.canonicalRecording?.let { onlineSourceByStreamUri[streamUri] = it }
                    currentPlayingOnlineTrack.value = epTrack
                    playback.play(epTrack, listOf(epTrack), notifySessionReset = false)
                    val resumePos = podcastRepository.getResumePosition(episode.id)?.positionMs ?: episode.resumePositionMs
                    if (resumePos > 2_000L) {
                        playback.seekTo(resumePos)
                    }
                    if (_autoSavePodcastTranscripts.value && savedTranscript == null) {
                        downloadEpisodeTranscriptAndTranslation(episode, translateToLang = null)
                    }
                }
            } else {
                Toast.makeText(appContext, "Unable to play episode right now", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun saveCurrentPodcastProgress(positionMs: Long, durationMs: Long) {
        val episode = _activePodcastEpisode.value ?: return
        viewModelScope.launch {
            val completed = durationMs > 0L && positionMs >= (durationMs - 15_000L)
            podcastRepository.saveResumePosition(episode.id, positionMs, durationMs, completed)
            _podcastResumePositions.value = podcastRepository.getAllResumePositions()
        }
    }

    fun downloadPodcastEpisode(episode: dev.auralis.studio.library.PodcastEpisode) {
        val canonicalUrl = episode.sourceUrl.ifBlank {
            "https://www.youtube.com/watch?v=${episode.videoId}"
        }
        val descriptor = dev.auralis.studio.resolver.api.ResolverDownloadDescriptor(
            source = "youtube",
            sourceId = episode.videoId,
            canonicalUrl = canonicalUrl,
            title = episode.title,
            artist = episode.author,
            album = episode.category.displayName,
            artworkUrl = episode.artworkUrl,
            expectedDurationMs = episode.durationMs,
            qualityPreference = when (downloadQuality.value) {
                DownloadQuality.DATA_SAVER -> dev.auralis.studio.resolver.api.AudioQualityPreference.LOW
                DownloadQuality.HIGH -> dev.auralis.studio.resolver.api.AudioQualityPreference.HIGH
                DownloadQuality.BEST_AVAILABLE -> dev.auralis.studio.resolver.api.AudioQualityPreference.BEST
            },
            downloadCapability = dev.auralis.studio.resolver.api.DownloadCapability.PERMITTED,
            allowLongForm = true,
            isPodcastOrAudiobook = true,
        )
        enqueueResolverDownload(descriptor)
        if (_autoSavePodcastTranscripts.value) {
            downloadEpisodeTranscriptAndTranslation(episode, translateToLang = null)
        }
        Toast.makeText(appContext, appContext.getString(R.string.downloading_location, downloadFolderLocation.value), Toast.LENGTH_SHORT).show()
    }

    fun downloadEpisodeTranscriptAndTranslation(
        episode: dev.auralis.studio.library.PodcastEpisode,
        translateToLang: String? = "ar",
    ) {
        viewModelScope.launch {
            _isDownloadingTranscript.value = true
            try {
                val saved = podcastRepository.downloadAndPersistTranscript(
                    episode = episode,
                    translateToLang = translateToLang,
                    localAudioPath = episode.localAudioPath,
                )
                if (saved != null) {
                    _activeEpisodeTranscript.value = saved
                    Toast.makeText(appContext, "Transcript saved offline", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(appContext, "No captions available for this episode", Toast.LENGTH_SHORT).show()
                }
            } finally {
                _isDownloadingTranscript.value = false
            }
        }
    }

    fun loadEpisodeTranscript(episodeId: String) {
        viewModelScope.launch {
            _activeEpisodeTranscript.value = podcastRepository.loadOfflineTranscript(episodeId)
        }
    }

    // ── Workstream 5: Spotify-Style Discovery & Smart Mixes ─────────────────

    private var discoveryJob: Job? = null

    fun refreshDiscoveryFeed(includeOnline: Boolean = true, force: Boolean = false) {
        if (_isLoadingDiscovery.value && !force) return
        if (force) discoveryJob?.cancel()
        lastDiscoveryAttemptMs = System.currentTimeMillis()
        discoveryJob = viewModelScope.launch {
            _isLoadingDiscovery.value = true
            try {
                val history = withContext(Dispatchers.IO) {
                    dao.observeHistory(200).first()
                }
                val currentTracks = tracks.value
                if (currentTracks.isNotEmpty()) {
                    hasBuiltDiscoveryWithLibrary = true
                }
                _discoveryFeed.value = discoveryEngine.generateDiscoveryFeed(
                    allTracks = currentTracks,
                    recentHistory = history,
                    favorites = favorites.value,
                    includeOnline = includeOnline,
                )
            } finally {
                _isLoadingDiscovery.value = false
            }
        }
    }

    fun playDiscoveryMix(
        mix: dev.auralis.studio.library.DiscoveryMix,
        startIndex: Int = 0,
        shuffle: Boolean = false,
    ) {
        if (mix.items.isEmpty()) return
        val ordered = if (shuffle) mix.items.shuffled() else mix.items
        val validIndex = if (shuffle) 0 else startIndex.coerceIn(ordered.indices)

        // Unify BOTH local offline and online tracks in ONE ordered mixed session so nothing is ever dropped
        val mixedCanonical = ordered.mapNotNull { item ->
            item.onlineRecording
                ?: item.localTrack?.toCanonicalForMixedQueue()
        }
        if (mixedCanonical.isEmpty()) return
        val safeIdx = validIndex.coerceIn(mixedCanonical.indices)

        if (mixedCanonical.all { it.isLocal }) {
            val localTracks = ordered.mapNotNull { it.localTrack }
            playTrack(localTracks[safeIdx.coerceIn(localTracks.indices)], localTracks)
            return
        }

        _activePlaylistSession.value = ActivePlaylistSession(
            playlist = OnlinePlaylist(
                id = mix.id,
                title = mix.title,
                author = mix.anchorLabel ?: "Lyrune",
                trackCount = mixedCanonical.size,
                artworkUrl = mix.artworkUrl.orEmpty(),
                provider = "mixed",
            ),
            allTracks = mixedCanonical,
            currentIndex = safeIdx,
        )
        _onlineUpNextQueue.value = mixedCanonical.drop(safeIdx + 1)
        playOnlineTrack(mixedCanonical[safeIdx], clearPlaylistSession = false)
    }

    fun startSmartRadio(
        seedTrack: Track? = null,
        seedRecording: CanonicalRecording? = null,
        moodQuery: String? = null,
    ) {
        viewModelScope.launch {
            _isLoadingDiscovery.value = true
            try {
                val mix = discoveryEngine.buildSmartRadio(
                    seedTrack = seedTrack,
                    seedRecording = seedRecording,
                    moodQuery = moodQuery,
                    allTracks = tracks.value,
                    favorites = favorites.value,
                    limit = 25,
                )
                _activeSmartRadioMix.value = mix
                playDiscoveryMix(mix, startIndex = 0, shuffle = false)
            } finally {
                _isLoadingDiscovery.value = false
            }
        }
    }

    fun saveMixAsPlaylist(
        mix: dev.auralis.studio.library.DiscoveryMix,
        customName: String? = null,
    ) {
        val playlistName = (customName ?: mix.title).trim()
        if (playlistName.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val savedEntries = mutableListOf<Pair<String, dev.auralis.studio.library.SavedPlaylistTrackMeta?>>()
            val seenUris = mutableSetOf<String>()

            for (item in mix.items) {
                val localUri = item.localTrack?.uri?.takeIf { it.isNotBlank() }
                if (localUri != null && seenUris.add(localUri)) {
                    savedEntries.add(localUri to null)
                    continue
                }
                val rec = item.onlineRecording
                val src = rec?.onlineSources?.firstOrNull()
                val onlineUri = src?.sourceUrl?.takeIf { it.isNotBlank() }
                    ?: src?.id?.takeIf { it.isNotBlank() }?.let { "https://www.youtube.com/watch?v=$it" }
                if (!onlineUri.isNullOrBlank() && seenUris.add(onlineUri)) {
                    val ytId = src?.id?.takeIf { src.provider.equals("youtube", true) }
                        ?: dev.auralis.studio.library.extractYouTubeVideoId(onlineUri).orEmpty()
                    val meta = dev.auralis.studio.library.SavedPlaylistTrackMeta(
                        uri = onlineUri,
                        title = item.title.ifBlank { rec?.title.orEmpty() },
                        artist = item.artist.ifBlank { rec?.artist.orEmpty() },
                        album = item.album.ifBlank { rec?.album.orEmpty() },
                        durationMs = if (item.durationMs > 0L) item.durationMs else (rec?.durationMs ?: 0L),
                        artworkUrl = item.artworkUrl.ifBlank { rec?.artworkUrl.orEmpty() },
                        provider = src?.provider.orEmpty().ifBlank { if (ytId.isNotBlank()) "youtube" else "" },
                        providerTrackId = ytId,
                    )
                    savedEntries.add(onlineUri to meta)
                }
            }

            if (savedEntries.isEmpty()) return@launch

            val onlineMetas = savedEntries.mapNotNull { it.second }
            if (onlineMetas.isNotEmpty()) {
                container.playlistOnlineTracks.putAll(onlineMetas)
            }

            val result = runCatching {
                val existing = dao.observePlaylists().first().firstOrNull {
                    it.name.equals(playlistName, ignoreCase = true)
                }
                val playlistId = existing?.id ?: dao.createPlaylist(
                    PlaylistEntity(
                        name = playlistName,
                        description = mix.subtitle,
                    ),
                )
                var pos = dao.nextPlaylistPosition(playlistId)
                val existingUris = if (existing != null) {
                    dao.observePlaylistTracks(playlistId).first().toSet()
                } else emptySet()
                var addedCount = 0
                for ((uri, _) in savedEntries) {
                    if (uri !in existingUris) {
                        dao.insertPlaylistTrack(PlaylistTrackEntity(playlistId, uri, pos++))
                        addedCount++
                    }
                }
                val offlineCount = savedEntries.count { it.second == null }
                val onlineCount = onlineMetas.size
                Triple(playlistName, addedCount, offlineCount to onlineCount)
            }
            withContext(Dispatchers.Main) {
                result.onSuccess { (name, added, counts) ->
                    Toast.makeText(
                        appContext,
                        "Saved '$name' (${savedEntries.size} tracks: ${counts.first} offline, ${counts.second} online)",
                        Toast.LENGTH_SHORT,
                    ).show()
                }.onFailure { err ->
                    Toast.makeText(appContext, "Could not save playlist: ${err.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onCleared() {
        val pendingUri = pendingListenUri
        val pendingDelta = pendingListenDeltaMs
        val pendingTrack = pendingListenTrack
        pendingListenDeltaMs = 0L
        if (!pendingUri.isNullOrBlank() && pendingDelta > 0L) {
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                statsEngine.addListenDuration(pendingUri, pendingDelta, pendingTrack)
            }
        }
        updateController.close()
        prefetchLyricsJob?.cancel()
        prefetchLyricsJob = null
        lyricsResolveJob?.cancel()
        lyricsResolveJob = null
        recommendationJob?.cancel()
        recommendationJob = null
        onlineRecommendationJob?.cancel()
        onlineRecommendationJob = null
        playOnlineJob?.cancel()
        playOnlineJob = null
        autoplayFetchJob?.cancel()
        autoplayFetchJob = null
        prefetchNextJob?.cancel()
        prefetchNextJob = null
        playNextOnlineJob?.cancel()
        playNextOnlineJob = null
        dualDeckController.release()
        audioDspController.release()
        visualizerAnalyzer.stop()
        playback.release()
        super.onCleared()
    }
}
