package dev.auralis.studio.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import dev.auralis.studio.core.model.AudioConfig
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.playback.PlaybackCommands.toBundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.media3.session.SessionResult
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val connected: Boolean = false,
    val currentMediaItem: MediaItem? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val bufferedPositionMs: Long = 0,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val queue: List<MediaItem> = emptyList(),
    val currentIndex: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val error: String? = null,
)

class PlaybackConnection(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()
    private var controller: MediaController? = null
    private var ticker: Job? = null
    private var cachedQueue: List<MediaItem> = emptyList()
    private var pendingConfig: AudioConfig? = null
    private val _appliedAudioConfig = MutableStateFlow<AudioConfig?>(null)
    val appliedAudioConfig: StateFlow<AudioConfig?> = _appliedAudioConfig.asStateFlow()

    var onPlayerErrorCallback: ((androidx.media3.common.PlaybackException, String?, Long) -> Boolean)? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val rebuildQueue = events.containsAny(
                Player.EVENT_TIMELINE_CHANGED,
                Player.EVENT_MEDIA_ITEM_TRANSITION,
                Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
            ) || cachedQueue.size != player.mediaItemCount
            publish(player, rebuildQueue = rebuildQueue)
            syncTickerState(player)
        }
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            controller?.let { player ->
                publish(player, rebuildQueue = true)
                syncTickerState(player)
            }
        }
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying && _state.value.error != null) {
                _state.value = _state.value.copy(error = null)
            }
            controller?.let { player ->
                publish(player, rebuildQueue = false)
                syncTickerState(player)
            }
        }
        override fun onPlaybackStateChanged(playbackState: Int) {
            controller?.let { player ->
                val forceRebuild = playbackState == Player.STATE_ENDED || playbackState == Player.STATE_READY
                publish(player, rebuildQueue = forceRebuild)
                syncTickerState(player)
            }
        }
        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            controller?.let(::syncTickerState)
            val currentUri = controller?.currentMediaItem?.mediaId
            val currentPos = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L
            val handled = onPlayerErrorCallback?.invoke(error, currentUri, currentPos) == true
            if (!handled) {
                _state.value = _state.value.copy(error = formatPlaybackError(error))
            }
        }
    }

    fun forceSync() {
        controller?.let { player ->
            publish(player, rebuildQueue = true)
            syncTickerState(player)
        }
    }

    private fun formatPlaybackError(error: androidx.media3.common.PlaybackException): String {
        val codeName = error.errorCodeName
        return when {
            codeName.contains("BAD_HTTP_STATUS") || codeName.contains("IO_UNSPECIFIED") ->
                "Stream expired or blocked by server — tap play to refresh"
            codeName.contains("NETWORK_CONNECTION") || codeName.contains("TIMEOUT") ->
                "Network connection failed — check your internet"
            codeName.contains("PARSING_CONTAINER") || codeName.contains("DECODING") ->
                "Unsupported audio stream format"
            else -> error.localizedMessage?.takeUnless { it.equals("Source error", true) }
                ?: "Playback failed ($codeName)"
        }
    }

    private val controllerFuture = MediaController.Builder(
        appContext,
        SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java)),
    ).buildAsync().also { future ->
        future.addListener(
            {
                runCatching { future.get() }
                    .onSuccess { mediaController ->
                        controller = mediaController
                        mediaController.addListener(listener)
                        publish(mediaController, rebuildQueue = true)
                        pendingConfig?.let(::applyAudioConfig)
                        syncTickerState(mediaController)
                    }
                    .onFailure { _state.value = _state.value.copy(error = it.localizedMessage) }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    val controllerInstance: MediaController? get() = controller
    val hasNext: Boolean get() = controller?.hasNextMediaItem() == true
    val hasPrevious: Boolean get() = controller?.hasPreviousMediaItem() == true
    fun hasNextMediaItem(): Boolean = controller?.hasNextMediaItem() == true
    fun hasPreviousMediaItem(): Boolean = controller?.hasPreviousMediaItem() == true

    var onExplicitSessionStart: ((anchorUri: String) -> Unit)? = null
    var onExplicitPlayNext: ((uris: List<String>) -> Unit)? = null

    fun play(track: Track, queue: List<Track>, notifySessionReset: Boolean = true, startPositionMs: Long = 0L) {
        if (notifySessionReset) {
            onExplicitSessionStart?.invoke(track.uri)
        }
        val player = controller ?: return
        val items = queue.map { it.toMediaItem() }
        val index = queue.indexOfFirst { it.uri == track.uri }.coerceAtLeast(0)
        _state.value = _state.value.copy(error = null)
        player.setMediaItems(items, index, startPositionMs.coerceAtLeast(0L))
        player.prepare()
        player.play()
        publish(player)
    }

    fun playPause() {
        controller?.let { if (it.isPlaying) it.pause() else it.play() }
    }

    fun next() = controller?.seekToNextMediaItem() ?: Unit
    fun previous() = controller?.seekToPreviousMediaItem() ?: Unit
    fun seekTo(positionMs: Long) = controller?.seekTo(positionMs) ?: Unit
    fun playQueueIndex(index: Int) = controller?.seekToDefaultPosition(index) ?: Unit

    fun playNext(track: Track) {
        onExplicitPlayNext?.invoke(listOf(track.uri))
        val player = controller ?: return
        val item = track.toMediaItem()
        if (player.mediaItemCount == 0) {
            player.setMediaItems(listOf(item), 0, 0L)
            player.prepare()
        } else {
            val index = PlaybackQueueCoordinator.computePlayNextInsertIndex(
                currentIndex = player.currentMediaItemIndex,
                queueSize = player.mediaItemCount,
            )
            player.addMediaItem(index, item)
        }
        publish(player)
    }

    fun playNext(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        onExplicitPlayNext?.invoke(tracks.map { it.uri })
        val player = controller ?: return
        val items = tracks.map { it.toMediaItem() }
        if (player.mediaItemCount == 0) {
            player.setMediaItems(items, 0, 0L)
            player.prepare()
        } else {
            val index = PlaybackQueueCoordinator.computePlayNextInsertIndex(
                currentIndex = player.currentMediaItemIndex,
                queueSize = player.mediaItemCount,
            )
            player.addMediaItems(index, items)
        }
        publish(player)
    }

    fun moveMediaItem(fromIndex: Int, toIndex: Int) {
        val player = controller ?: return
        if (fromIndex in 0 until player.mediaItemCount && toIndex in 0 until player.mediaItemCount && fromIndex != toIndex) {
            player.moveMediaItem(fromIndex, toIndex)
            publish(player)
        }
    }

    fun addToQueue(track: Track) {
        val player = controller ?: return
        player.addMediaItem(track.toMediaItem())
        publish(player)
    }

    fun removeQueueItem(index: Int) {
        val player = controller ?: return
        if (index in 0 until player.mediaItemCount) {
            player.removeMediaItem(index)
            publish(player)
        }
    }

    fun clearQueue() {
        val player = controller ?: return
        player.clearMediaItems()
        publish(player)
    }

    fun toggleShuffle() {
        controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun applyAudioConfig(config: AudioConfig) {
        pendingConfig = config
        val future = controller?.sendCustomCommand(PlaybackCommands.setAudioConfigCommand, config.toBundle()) ?: return
        future.addListener(
            {
                runCatching { future.get() }
                    .onSuccess { result ->
                        if (result.resultCode == SessionResult.RESULT_SUCCESS && pendingConfig == config) {
                            _appliedAudioConfig.value = config
                        } else if (result.resultCode != SessionResult.RESULT_SUCCESS) {
                            _state.value = _state.value.copy(error = "Audio settings were not applied")
                        }
                    }
                    .onFailure { _state.value = _state.value.copy(error = it.localizedMessage) }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    fun release() {
        ticker?.cancel()
        controller?.removeListener(listener)
        controller = null
        MediaController.releaseFuture(controllerFuture)
    }

    private fun publish(player: Player, rebuildQueue: Boolean = true) {
        if (rebuildQueue || cachedQueue.size != player.mediaItemCount) {
            cachedQueue = List(player.mediaItemCount) { player.getMediaItemAt(it) }
        }
        val safeIndex = player.currentMediaItemIndex.coerceAtLeast(0)
        val activeItem = if (safeIndex in cachedQueue.indices) cachedQueue[safeIndex] else player.currentMediaItem
        val ended = player.playbackState == Player.STATE_ENDED
        val rawDuration = player.duration.takeIf { it > 0 } ?: 0L
        val rawPosition = player.currentPosition.coerceAtLeast(0L)
        _state.value = PlaybackUiState(
            connected = true,
            currentMediaItem = activeItem,
            isPlaying = if (ended) false else player.isPlaying,
            positionMs = if (rawDuration > 0L) rawPosition.coerceAtMost(rawDuration) else rawPosition,
            durationMs = rawDuration,
            bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0),
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
            queue = cachedQueue,
            currentIndex = safeIndex,
            playbackSpeed = player.playbackParameters.speed.takeIf { it > 0.1f } ?: 1.0f,
            error = _state.value.error,
        )
    }

    private fun syncTickerState(player: Player) {
        val ended = player.playbackState == Player.STATE_ENDED
        val shouldTick = !ended && (player.isPlaying || player.playbackState == Player.STATE_BUFFERING)
        if (shouldTick) {
            startTicker()
        } else {
            ticker?.cancel()
            ticker = null
        }
    }

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                val player = controller ?: break
                val ended = player.playbackState == Player.STATE_ENDED
                val playing = !ended && player.isPlaying
                val buffering = player.playbackState == Player.STATE_BUFFERING
                if (!playing && !buffering) {
                    publish(player, rebuildQueue = ended)
                    break
                }
                val dur = player.duration
                val pos = player.currentPosition
                val nearBoundary = dur > 0L && pos >= dur - 450L
                publish(player, rebuildQueue = nearBoundary)
                // Anchor interval: 250 ms while playing (LyricsClock interpolates between anchors),
                // 500 ms while buffering; ticker stops completely when paused/idle/ended.
                delay(if (playing) 250L else 500L)
            }
            ticker = null
        }
    }

    private fun Track.toMediaItem(): MediaItem = MediaItem.Builder()
        .setMediaId(uri)
        .setUri(Uri.parse(uri))
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(artworkUri?.let(Uri::parse))
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .build(),
        )
        .build()
}
