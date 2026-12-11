package dev.auralis.studio.playback

import dev.auralis.studio.online.CanonicalRecording
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Thread-safe coordinator for playback session anchoring, autoplay/prefetch
 * generation gating, and explicit `Play Next` queue insertion math.
 *
 * Ensures that:
 * - Starting a new track/session immediately invalidates any in-flight autoplay
 *   or prefetch work from the previous session (Song A -> Song B).
 * - Explicit `Play Next` insertions always land at `currentIndex + 1` and
 *   prevent in-flight autoplay prefetches from jumping ahead of user choices.
 * - Explicit `Play Next` items played during an active playlist session do not
 *   corrupt or prematurely advance the playlist's `currentIndex`.
 */
class PlaybackQueueCoordinator {

    private val _sessionGeneration = AtomicLong(0L)
    val sessionGeneration: Long get() = _sessionGeneration.get()

    private val _playNextGeneration = AtomicLong(0L)
    val playNextGeneration: Long get() = _playNextGeneration.get()

    @Volatile
    var sessionAnchorUri: String? = null
        private set

    @Volatile
    var lastResolvedTrackIdentity: String? = null
        private set

    @Volatile
    var upNextQueue: List<CanonicalRecording> = emptyList()
        private set

    private val explicitPlayNextUris = ConcurrentHashMap.newKeySet<String>()

    /**
     * Resets the active playback session to [anchorUri], incrementing [sessionGeneration]
     * so any in-flight autoplay or lookahead prefetch jobs from the prior track are discarded.
     */
    fun startNewSession(anchorUri: String?, clearUpNext: Boolean = true): Long {
        val nextGen = _sessionGeneration.incrementAndGet()
        sessionAnchorUri = anchorUri?.takeIf { it.isNotBlank() }
        lastResolvedTrackIdentity = null
        explicitPlayNextUris.clear()
        if (clearUpNext) {
            upNextQueue = emptyList()
        }
        return nextGen
    }

    fun setUpNextQueue(items: List<CanonicalRecording>) {
        upNextQueue = items
    }

    fun appendUpNextQueue(items: List<CanonicalRecording>) {
        if (items.isEmpty()) return
        val existingIds = upNextQueue.map { it.recordingIdentity }.toHashSet()
        val deduped = items.filter { it.recordingIdentity !in existingIds }
        if (deduped.isNotEmpty()) {
            upNextQueue = upNextQueue + deduped
        }
    }

    fun removeFromUpNext(recordingIdentity: String) {
        upNextQueue = upNextQueue.filterNot { it.recordingIdentity == recordingIdentity }
    }

    fun popFirstUpNext(): CanonicalRecording? {
        val current = upNextQueue
        val first = current.firstOrNull() ?: return null
        upNextQueue = current.drop(1)
        return first
    }

    fun markPrefetchResolved(recordingIdentity: String?) {
        lastResolvedTrackIdentity = recordingIdentity
    }

    fun clearResolvedIdentity() {
        lastResolvedTrackIdentity = null
    }

    /**
     * Registers explicit user `Play Next` URIs and increments [playNextGeneration]
     * so any in-flight autoplay prefetch captured earlier cannot commit ahead of them.
     */
    fun registerExplicitPlayNext(uris: Collection<String>): Long {
        uris.filter { it.isNotBlank() }.forEach { explicitPlayNextUris.add(it) }
        return _playNextGeneration.incrementAndGet()
    }

    /**
     * Returns `true` if [uri] was inserted via an explicit `Play Next` action and
     * consumes the marker.
     */
    fun consumeExplicitPlayNext(uri: String?): Boolean {
        if (uri.isNullOrBlank()) return false
        return explicitPlayNextUris.remove(uri)
    }

    /**
     * Returns `true` only if neither a new playback session nor an explicit `Play Next`
     * has occurred since the prefetch began.
     */
    fun shouldCommitPrefetch(capturedSessionGen: Long, capturedPlayNextGen: Long): Boolean {
        return capturedSessionGen == _sessionGeneration.get() &&
            capturedPlayNextGen == _playNextGeneration.get()
    }

    /**
     * Inserts [items] into [queue] immediately after [currentIndex] (at `currentIndex + 1`).
     * Returns the insertion index used.
     */
    fun <T> insertPlayNext(
        queue: MutableList<T>,
        currentIndex: Int,
        items: List<T>,
    ): Int {
        if (items.isEmpty()) return computePlayNextInsertIndex(currentIndex, queue.size)
        val insertIndex = computePlayNextInsertIndex(currentIndex, queue.size)
        queue.addAll(insertIndex, items)
        return insertIndex
    }

    companion object {
        fun computePlayNextInsertIndex(currentIndex: Int, queueSize: Int): Int {
            if (queueSize <= 0 || currentIndex < 0) return 0
            return (currentIndex + 1).coerceAtMost(queueSize)
        }
    }
}
