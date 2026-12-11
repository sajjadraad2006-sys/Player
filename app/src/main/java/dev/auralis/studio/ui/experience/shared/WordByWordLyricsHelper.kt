package dev.auralis.studio.ui.experience.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import dev.auralis.studio.core.model.LyricsLine
import dev.auralis.studio.lyrics.LyricsClock
import kotlinx.coroutines.isActive
import java.util.Locale

/**
 * Provides a 60fps interpolated playback position from [lyricsClock] (which is already
 * scaled by live playback speed), falling back to [positionMs] when [lyricsClock] is null.
 */
@Composable
fun rememberSmoothLyricsPositionMs(
    positionMs: Long,
    isSynced: Boolean,
    lyricsClock: LyricsClock?,
    trackKey: Any? = null,
): Long {
    val latestPositionMs by rememberUpdatedState(positionMs)
    var smoothPositionMs by remember(trackKey) { mutableLongStateOf(positionMs) }

    LaunchedEffect(positionMs, trackKey) {
        if (lyricsClock == null) {
            smoothPositionMs = positionMs
        }
    }

    LaunchedEffect(isSynced, lyricsClock, trackKey) {
        if (isSynced && lyricsClock != null) {
            while (isActive) {
                withFrameNanos {
                    smoothPositionMs = lyricsClock.tick()
                }
            }
        } else {
            smoothPositionMs = latestPositionMs
        }
    }

    return smoothPositionMs
}

/**
 * Builds a smooth, continuously interpolated word-by-word karaoke [AnnotatedString]
 * for an active [LyricsLine]. Handles both synthesized word timings and provider word timings.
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
            val wordEnd = when {
                word.endTimeMs > word.startTimeMs -> word.endTimeMs
                wIdx + 1 < words.size -> words[wIdx + 1].startTimeMs
                else -> word.startTimeMs + 1_600L
            }.coerceAtLeast(word.startTimeMs + 80L)
            val spanMs = (wordEnd - word.startTimeMs).coerceAtLeast(80L)

            val wordColor = when {
                adjustedPos < word.startTimeMs -> {
                    // Subtle 60ms anticipation fade-in before word start
                    val leadIn = ((adjustedPos - (word.startTimeMs - 60L)).toFloat() / 60f).coerceIn(0f, 1f)
                    if (leadIn > 0f) lerp(upcomingColor, activeColor, leadIn * 0.25f) else upcomingColor
                }
                adjustedPos < wordEnd -> {
                    val p = ((adjustedPos - word.startTimeMs).toFloat() / spanMs.toFloat()).coerceIn(0f, 1f)
                    val smooth = p * p * (3f - 2f * p)
                    lerp(upcomingColor, activeColor, 0.25f + 0.75f * smooth)
                }
                else -> {
                    val settle = ((adjustedPos - wordEnd).toFloat() / 180f).coerceIn(0f, 1f)
                    lerp(activeColor, passedColor, settle)
                }
            }

            val isWordCurrent = if (activeWordIdx >= 0) {
                wIdx == activeWordIdx
            } else {
                adjustedPos >= word.startTimeMs && adjustedPos < wordEnd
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
