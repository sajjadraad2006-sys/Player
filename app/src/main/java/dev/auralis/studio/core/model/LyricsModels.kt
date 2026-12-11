package dev.auralis.studio.core.model

/**
 * Represents a single word inside a timed lyric line.

 *
 * @param startTimeMs  Word start timestamp in milliseconds.
 * @param endTimeMs    Word end timestamp if explicitly provided, or -1L if unknown (UI will transition at next word's start).
 * @param text         The word text string.
 */
data class LyricsWord(
    val startTimeMs: Long,
    val endTimeMs: Long = -1L,
    val text: String,
)

/**
 * Represents a single line in a lyrics display (synced or plain).
 *
 * @param timeMs  Start timestamp in milliseconds. -1 for plain/unsynced lyrics.
 * @param text    The lyric line content.
 * @param words   Optional list of word timestamps for genuine word-by-word synchronization.
 */
data class LyricsLine(
    val timeMs: Long,
    val text: String,
    val words: List<LyricsWord>? = null,
    val translation: String? = null,
) {
    val hasWordTiming: Boolean get() = !words.isNullOrEmpty()
}


/** Where a lyrics result came from — used for cache provenance and priority. */
enum class LyricsSource {
    EMBEDDED,       // read directly from audio file metadata tags
    LOCAL_LRC,      // matched from a local .lrc file alongside the audio
    CACHE,          // fetched from a provider and cached
    LRCLIB,         // live result from LRCLIB API
    YOUTUBE_CAPTIONS, // synced captions extracted from YouTube video
}

/**
 * Complete resolved lyrics for a track.
 *
 * @param lines   Ordered lyric lines. Empty for no lyrics.
 * @param synced  True if [lines] carry valid timestamps (synced LRC).
 * @param source  Where these lyrics originated.
 * @param offsetMs  User-adjustable timing correction applied to all synced timestamps.
 */
data class SyncedLyrics(
    val lines: List<LyricsLine>,
    val synced: Boolean,
    val source: LyricsSource,
    val offsetMs: Long = 0L,
) {
    companion object {
        const val MIN_OFFSET_MS = -120_000L
        const val MAX_OFFSET_MS = 120_000L
        val EMPTY = SyncedLyrics(emptyList(), synced = false, source = LyricsSource.EMBEDDED)
    }

    /**
     * Returns the active timed line using a lower-bound binary search.
     * [offsetMs] is playback-time correction only; source timestamps are never rewritten.
     */
    fun activeIndex(positionMs: Long): Int {
        if (!synced || lines.isEmpty()) return -1
        val adjusted = positionMs - offsetMs
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val middle = (low + high).ushr(1)
            if (lines[middle].timeMs <= adjusted) {
                result = middle
                low = middle + 1
            } else {
                high = middle - 1
            }
        }
        return result
    }

    fun windowAt(positionMs: Long): LyricsWindow {
        val active = activeIndex(positionMs)
        return LyricsWindow(
            previous = lines.getOrNull(active - 1),
            current = lines.getOrNull(active),
            next = lines.getOrNull(active + 1),
            activeIndex = active,
        )
    }

    /** Playback position at which a timed line should become active. */
    fun seekPositionFor(line: LyricsLine): Long = (line.timeMs + offsetMs).coerceAtLeast(0L)

    /**
     * Ensures every synced vocal line has word-level timing spans ([LyricsLine.words])
     * for universal word-by-word karaoke highlighting.
     *
     * Lines that already carry genuine provider word timings are preserved unchanged.
     * Line-only synced lines receive smooth character-length-weighted spans between
     * `line[i].timeMs` and `min(nextLine.timeMs, line[i].timeMs + estimatedDuration)`.
     */
    fun withSynthesizedWordTimings(): SyncedLyrics {
        if (!synced || lines.isEmpty()) return this

        val updated = lines.mapIndexed { index, line ->
            if (line.hasWordTiming || line.timeMs < 0L || line.text.isBlank()) {
                return@mapIndexed line
            }
            val trimmed = line.text.trim()
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                return@mapIndexed line
            }

            val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (tokens.isEmpty()) return@mapIndexed line

            val estimatedDurationMs = (trimmed.length * 180L).coerceIn(1_500L, 6_000L)
            val nextStartMs = (index + 1 until lines.size)
                .asSequence()
                .map { lines[it].timeMs }
                .firstOrNull { it > line.timeMs }
            val lineEndMs = if (nextStartMs != null) {
                minOf(nextStartMs, line.timeMs + estimatedDurationMs)
            } else {
                line.timeMs + estimatedDurationMs
            }.coerceAtLeast(line.timeMs + 200L)

            val totalDurationMs = (lineEndMs - line.timeMs).coerceAtLeast(tokens.size.toLong())
            val weights = tokens.map { it.length.coerceAtLeast(1).toLong() }
            val totalWeight = weights.sum().coerceAtLeast(1L)

            val words = ArrayList<LyricsWord>(tokens.size)
            var cursorMs = line.timeMs
            for (wIdx in tokens.indices) {
                val wordText = if (wIdx == tokens.lastIndex) tokens[wIdx] else "${tokens[wIdx]} "
                val endMs = if (wIdx == tokens.lastIndex) {
                    lineEndMs
                } else {
                    val span = (totalDurationMs * weights[wIdx]) / totalWeight
                    (cursorMs + span.coerceAtLeast(1L)).coerceAtMost(lineEndMs)
                }
                words.add(LyricsWord(startTimeMs = cursorMs, endTimeMs = endMs, text = wordText))
                cursorMs = endMs
            }

            line.copy(words = words)
        }

        return copy(lines = updated)
    }

    /**
     * Returns the active word index within [lineIndex] at [positionMs], or -1 if unavailable.
     */
    fun activeWordIndex(lineIndex: Int, positionMs: Long): Int {
        val line = lines.getOrNull(lineIndex) ?: return -1
        val words = line.words ?: return -1
        if (words.isEmpty()) return -1
        val adjusted = positionMs - offsetMs
        var active = -1
        for (i in words.indices) {
            if (words[i].startTimeMs <= adjusted) {
                active = i
            } else {
                break
            }
        }
        return active
    }
}

data class LyricsWindow(
    val previous: LyricsLine?,
    val current: LyricsLine?,
    val next: LyricsLine?,
    val activeIndex: Int,
)

sealed interface LyricsUiState {
    data object Loading : LyricsUiState
    data class Found(val lyrics: SyncedLyrics) : LyricsUiState
    data object NotFound : LyricsUiState
    data object Offline : LyricsUiState
    data class Error(val message: String) : LyricsUiState
}
