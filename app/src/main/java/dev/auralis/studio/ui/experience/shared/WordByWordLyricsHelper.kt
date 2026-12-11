package dev.auralis.studio.ui.experience.shared

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import dev.auralis.studio.core.model.LyricsLine
import java.util.Locale

/**
 * Builds a progressive word-by-word karaoke [AnnotatedString] for an active [LyricsLine].
 * Handles both synthesized word timings (trailing space included) and provider word timings.
 */
fun buildKaraokeLineAnnotatedString(
    line: LyricsLine,
    activeWordIdx: Int,
    positionMs: Long,
    offsetMs: Long,
    activeColor: Color,
    passedColor: Color,
    upcomingColor: Color,
): AnnotatedString? {
    val words = line.words ?: return null
    if (words.isEmpty()) return null
    val adjustedPos = positionMs - offsetMs
    return buildAnnotatedString {
        words.forEachIndexed { wIdx, word ->
            val isWordCurrent = if (activeWordIdx >= 0) {
                wIdx == activeWordIdx
            } else {
                val wordEnd = when {
                    word.endTimeMs > word.startTimeMs -> word.endTimeMs
                    wIdx + 1 < words.size -> words[wIdx + 1].startTimeMs
                    else -> word.startTimeMs + 2_000L
                }
                adjustedPos >= word.startTimeMs && adjustedPos < wordEnd
            }
            val isWordPassed = if (activeWordIdx >= 0) {
                wIdx < activeWordIdx
            } else {
                adjustedPos >= word.startTimeMs && !isWordCurrent
            }

            val wordColor = when {
                isWordCurrent -> activeColor
                isWordPassed -> passedColor
                else -> upcomingColor
            }
            val wordWeight = if (isWordCurrent) FontWeight.ExtraBold else FontWeight.SemiBold

            withStyle(SpanStyle(color = wordColor, fontWeight = wordWeight)) {
                append(word.text)
                if (wIdx < words.lastIndex && !word.text.endsWith(" ")) {
                    append(" ")
                }
            }
        }
    }
}

fun formatMediaDurationCompact(durationMs: Long): String {
    if (durationMs <= 0L) return "--:--"
    val totalSec = durationMs / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
