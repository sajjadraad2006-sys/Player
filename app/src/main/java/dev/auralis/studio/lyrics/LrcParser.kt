package dev.auralis.studio.lyrics

import dev.auralis.studio.core.model.LyricsLine
import dev.auralis.studio.core.model.LyricsWord
import dev.auralis.studio.core.model.SyncedLyrics
import dev.auralis.studio.core.model.LyricsSource

/**
 * Parses LRC format lyrics strings (standard and extended [mm:ss.xx] timestamps, plus genuine <mm:ss.xx> word tags).
 * Produces a [SyncedLyrics] with sorted, deduplicated lines.
 */
object LrcParser {

    private val TIMESTAMP_RE = Regex("""^\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\](.*)$""")
    private val OFFSET_RE    = Regex("""^\[offset:\s*([+-]?\d+)\s*\]$""", RegexOption.IGNORE_CASE)
    private val META_RE      = Regex("""^\[(?:ti|ar|al|by|length|offset|re|ve|la|tool|au):[^\]]*\]$""", RegexOption.IGNORE_CASE)
    private val WORD_TAG_RE  = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>([^<]*)""")
    private val AUDIO_DESCRIPTION_RE = Regex(
        """^\[(?:music|applause|intro|instrumental|outro|solo|cheering|laughter|guitar solo|drum solo|piano solo|vocalizing|beatboxing|موسيقى|تصفيق|عزف|لحن)[^\]]*\]$""",
        RegexOption.IGNORE_CASE
    )
    private val PAREN_DESCRIPTION_RE = Regex(
        """^\((?:music|applause|intro|instrumental|outro|solo|cheering|laughter|guitar solo|drum solo|piano solo|موسيقى|تصفيق|عزف)[^)]*\)$""",
        RegexOption.IGNORE_CASE
    )

    private fun parseFractionMs(raw: String): Long = when (raw.length) {
        0 -> 0L
        1 -> (raw.toLongOrNull() ?: 0L) * 100L
        2 -> (raw.toLongOrNull() ?: 0L) * 10L
        else -> raw.take(3).toLongOrNull() ?: 0L
    }

    /**
     * Parses a raw LRC string and returns a [SyncedLyrics].
     * If no timestamp lines are found, returns a plain (unsynced) lyrics result.
     */
    fun parse(lrc: String, source: LyricsSource = LyricsSource.LOCAL_LRC): SyncedLyrics {
        val lines = mutableListOf<LyricsLine>()
        var hasTimestamps = false
        var parsedOffsetMs = 0L

        for (rawLine in lrc.removePrefix("\uFEFF").lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            // Check for standard LRC offset tag: [offset:+/-ms]
            val offsetMatch = OFFSET_RE.matchEntire(line)
            if (offsetMatch != null) {
                parsedOffsetMs += offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                continue
            }
            if (META_RE.matches(line)) continue

            // Handle multiple line timestamps: [00:01.23][00:03.45]text
            val allTimestamps = mutableListOf<Long>()
            var rest = line
            while (rest.startsWith("[")) {
                val m = TIMESTAMP_RE.find(rest) ?: break
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toLongOrNull() ?: 0L
                val fracMs = parseFractionMs(m.groupValues[3])
                allTimestamps.add((min * 60 + sec) * 1000L + fracMs)
                rest = m.groupValues[4]
                hasTimestamps = true
            }

            // Check for genuine word timestamps <mm:ss.xx> inside the line
            val wordMatches = WORD_TAG_RE.findAll(rest).toList()
            val words = if (wordMatches.isNotEmpty()) {
                val list = mutableListOf<LyricsWord>()
                val leadingText = rest.substring(0, wordMatches.first().range.first)
                    .replace(Regex("""<[^>]+>"""), "")
                val leadStartMs = allTimestamps.lastOrNull() ?: -1L
                if (leadingText.isNotBlank() && leadStartMs >= 0L) {
                    list.add(LyricsWord(startTimeMs = leadStartMs, endTimeMs = -1L, text = leadingText))
                }
                for (match in wordMatches) {
                    val wMin = match.groupValues[1].toLongOrNull() ?: 0L
                    val wSec = match.groupValues[2].toLongOrNull() ?: 0L
                    val wFracMs = parseFractionMs(match.groupValues[3])
                    val wStartMs = (wMin * 60 + wSec) * 1000L + wFracMs
                    val wText = match.groupValues[4]
                    if (wText.isNotEmpty()) {
                        list.add(LyricsWord(startTimeMs = wStartMs, endTimeMs = -1L, text = wText))
                    }
                }
                if (list.isNotEmpty()) list else null
            } else {
                null
            }

            val rawExtracted = if (words != null) {
                words.joinToString("") { it.text }.trim()
            } else {
                rest.replace(Regex("""<[^>]+>"""), "").trim()
            }

            val parts = rawExtracted.split("||", limit = 2)
            val mainText = parts[0].trim()
            val translationText = parts.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }

            // Normalize non-vocal audio descriptions to clean instrumental tag
            val cleanText = when {
                AUDIO_DESCRIPTION_RE.matches(mainText) || PAREN_DESCRIPTION_RE.matches(mainText) -> "[Instrumental]"
                else -> mainText
            }

            if (allTimestamps.isEmpty()) {
                // Plain line — treat as unsynced if we later find no timestamps at all
                lines.add(LyricsLine(-1L, cleanText, words, translationText))
            } else {
                for (ts in allTimestamps) {
                    lines.add(LyricsLine(ts, cleanText, words, translationText))
                }
            }
        }

        if (!hasTimestamps) {
            // Return unsynced lyrics
            val plainText = lines.filter { it.text.isNotBlank() }
            return SyncedLyrics(plainText, synced = false, source = source)
        }

        // Sort by timestamp and deduplicate identical consecutive lines
        val sorted = lines
            .filter { it.timeMs >= 0 }
            .sortedWith(compareBy({ it.timeMs }, { it.text.isBlank() }))

        val deduplicated = mutableListOf<LyricsLine>()
        for (l in sorted) {
            val last = deduplicated.lastOrNull()
            if (last != null && last.timeMs == l.timeMs && last.text == l.text) {
                continue
            }
            deduplicated.add(l)
        }

        return SyncedLyrics(deduplicated, synced = true, source = source, offsetMs = parsedOffsetMs)
    }

    /** Converts a [SyncedLyrics] back to LRC string format for storage. */
    fun toLrcString(lyrics: SyncedLyrics): String {
        if (!lyrics.synced) return lyrics.lines.joinToString("\n") { it.text }
        return lyrics.lines.joinToString("\n") { line ->
            val totalSec = line.timeMs / 1000
            val min      = totalSec / 60
            val sec      = totalSec % 60
            val cs       = (line.timeMs % 1000) / 10
            if (line.words != null && line.words.isNotEmpty()) {
                val wordsStr = line.words.joinToString("") { w ->
                    val wTotalSec = w.startTimeMs / 1000
                    val wMin = wTotalSec / 60
                    val wSec = wTotalSec % 60
                    val wCs = (w.startTimeMs % 1000) / 10
                    "<%02d:%02d.%02d>%s".format(wMin, wSec, wCs, w.text)
                }
                "[%02d:%02d.%02d]%s".format(min, sec, cs, wordsStr)
            } else {
                "[%02d:%02d.%02d]%s".format(min, sec, cs, line.text)
            }
        }
    }
}

