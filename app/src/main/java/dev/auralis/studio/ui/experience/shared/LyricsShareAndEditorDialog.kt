package dev.auralis.studio.ui.experience.shared

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import dev.auralis.studio.core.model.LyricsLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

enum class LyricsCardTheme(
    val label: String,
    val startColor: Color,
    val endColor: Color,
    val textColor: Color,
    val secondaryTextColor: Color,
    val badgeColor: Color,
) {
    DARK_GLASS(
        label = "Dark Glass",
        startColor = Color(0xFF14182B),
        endColor = Color(0xFF0A0C16),
        textColor = Color(0xFFF8FAFC),
        secondaryTextColor = Color(0xFF94A3B8),
        badgeColor = Color(0x33FFFFFF),
    ),
    VIBRANT_ARTWORK(
        label = "Vibrant Art",
        startColor = Color(0xFF6D28D9),
        endColor = Color(0xFF1E1B4B),
        textColor = Color.White,
        secondaryTextColor = Color(0xFFE2E8F0),
        badgeColor = Color(0x40FFFFFF),
    ),
    MINIMAL_WHITE(
        label = "Minimal White",
        startColor = Color(0xFFF8FAFC),
        endColor = Color(0xFFE2E8F0),
        textColor = Color(0xFF0F172A),
        secondaryTextColor = Color(0xFF475569),
        badgeColor = Color(0x180F172A),
    ),
    VOLT_LIME(
        label = "Volt Lime",
        startColor = Color(0xFFD9F99D),
        endColor = Color(0xFF84CC16),
        textColor = Color(0xFF090D04),
        secondaryTextColor = Color(0xFF1E293B),
        badgeColor = Color(0x1F000000),
    ),
}

/**
 * Interactive Lyrics Share Card builder: select 1-8 lines, pick from 4 curated card themes
 * (Dark Glass, Vibrant Artwork, Minimal White, Volt Lime), preview live, and share as a rendered
 * PNG image or formatted quote text via Android ShareSheet.
 */
@Composable
fun LyricsShareCardDialog(
    trackTitle: String,
    artist: String,
    artworkUri: String?,
    lines: List<LyricsLine>,
    onDismiss: () -> Unit,
    initialSelectedIndex: Int = 0,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val visualPalette = rememberArtworkVisualPalette(artworkUri)

    val nonBlankLines = remember(lines) { lines.filter { it.text.isNotBlank() } }
    val selectedIndices = remember(nonBlankLines) {
        mutableStateListOf<Int>().apply {
            if (nonBlankLines.isNotEmpty()) {
                val start = initialSelectedIndex.coerceIn(0, nonBlankLines.lastIndex)
                val end = (start + 2).coerceAtMost(nonBlankLines.lastIndex)
                for (i in start..end) add(i)
            }
        }
    }
    var cardTheme by remember { mutableStateOf(LyricsCardTheme.DARK_GLASS) }
    var isExporting by remember { mutableStateOf(false) }

    val selectedLines = remember(selectedIndices.toList(), nonBlankLines) {
        selectedIndices.sorted().mapNotNull { nonBlankLines.getOrNull(it)?.text }
    }

    val resolvedColors = remember(cardTheme, visualPalette) {
        if (cardTheme == LyricsCardTheme.VIBRANT_ARTWORK) {
            listOf(visualPalette.vibrant, visualPalette.darkBackdrop)
        } else {
            listOf(cardTheme.startColor, cardTheme.endColor)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 780.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Share Lyric Card",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${selectedIndices.size}/8 lines",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Theme Selector Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LyricsCardTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = cardTheme == theme,
                            onClick = { cardTheme = theme },
                            label = { Text(theme.label) },
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Live Preview Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(resolvedColors))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                        .padding(22.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(cardTheme.badgeColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!artworkUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = artworkUri,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(Icons.Rounded.MusicNote, null, tint = cardTheme.textColor)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = trackTitle.ifBlank { "Untitled Track" },
                                    color = cardTheme.textColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = artist.ifBlank { "Unknown Artist" },
                                    color = cardTheme.secondaryTextColor,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (selectedLines.isEmpty()) {
                                Text(
                                    text = "Tap 1 to 8 lyric lines below to compose your card.",
                                    color = cardTheme.secondaryTextColor,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            } else {
                                selectedLines.forEach { lyricText ->
                                    Text(
                                        text = lyricText,
                                        color = cardTheme.textColor,
                                        fontSize = 18.sp,
                                        lineHeight = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "LYRUNE STUDIO",
                                color = cardTheme.secondaryTextColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.4.sp,
                            )
                            Icon(
                                imageVector = Icons.Rounded.FormatQuote,
                                contentDescription = null,
                                tint = cardTheme.secondaryTextColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Line Selection List
                Text(
                    text = "Select up to 8 lines",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 210.dp),
                ) {
                    if (nonBlankLines.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("No lyrics available for this track.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.padding(8.dp)) {
                            itemsIndexed(nonBlankLines) { idx, line ->
                                val isSelected = idx in selectedIndices
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                            else Color.Transparent
                                        )
                                        .clickable {
                                            if (isSelected) {
                                                selectedIndices.remove(idx)
                                            } else if (selectedIndices.size < 8) {
                                                selectedIndices.add(idx)
                                            } else {
                                                Toast.makeText(context, "Maximum 8 lines per card", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surfaceVariant
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (isSelected) {
                                            Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = line.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Export / Share Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        enabled = selectedLines.isNotEmpty() && !isExporting,
                        onClick = {
                            val quote = buildString {
                                append("\"")
                                append(selectedLines.joinToString("\n"))
                                append("\"\n\n— ")
                                append(artist.ifBlank { "Unknown Artist" })
                                append(" · ")
                                append(trackTitle.ifBlank { "Untitled" })
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, quote)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share Lyric Quote"))
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Quote Text")
                    }

                    Button(
                        enabled = selectedLines.isNotEmpty() && !isExporting,
                        onClick = {
                            isExporting = true
                            scope.launch {
                                val uri = renderAndStoreShareBitmap(
                                    context = context,
                                    trackTitle = trackTitle,
                                    artist = artist,
                                    artworkUri = artworkUri,
                                    lines = selectedLines,
                                    startColor = resolvedColors[0],
                                    endColor = resolvedColors[1],
                                    textColor = cardTheme.textColor,
                                    secondaryColor = cardTheme.secondaryTextColor,
                                )
                                isExporting = false
                                if (uri != null) {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Lyric Card"))
                                } else {
                                    Toast.makeText(context, "Unable to export PNG card", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Image, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isExporting) "Rendering..." else "Share PNG")
                    }
                }
            }
        }
    }
}

/**
 * Inline lyric line & timestamp editor for customizing or repairing synced/plain lyrics per track.
 */
@Composable
fun LyricsEditorDialog(
    trackTitle: String,
    initialLines: List<LyricsLine>,
    onSave: (List<LyricsLine>) -> Unit,
    onDismiss: () -> Unit,
) {
    val editableLines = remember(initialLines) {
        mutableStateListOf<LyricsLine>().apply {
            if (initialLines.isEmpty()) add(LyricsLine(timeMs = 0L, text = ""))
            else addAll(initialLines)
        }
    }
    var showRawImport by remember { mutableStateOf(false) }
    var rawLrcDraft by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 780.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Lyrics Editor", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = trackTitle.ifBlank { "Current Track" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = { showRawImport = !showRawImport }) {
                        Text(if (showRawImport) "Line Editor" else "Paste LRC")
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Global Timestamp Nudge Toolbar
                if (!showRawImport) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(-500L to "-0.5s", -100L to "-0.1s", 100L to "+0.1s", 500L to "+0.5s").forEach { (delta, label) ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    for (i in editableLines.indices) {
                                        val item = editableLines[i]
                                        if (item.timeMs >= 0L) {
                                            editableLines[i] = item.copy(timeMs = (item.timeMs + delta).coerceAtLeast(0L))
                                        }
                                    }
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (showRawImport) {
                    OutlinedTextField(
                        value = rawLrcDraft,
                        onValueChange = { rawLrcDraft = it },
                        label = { Text("Paste [mm:ss.xx] LRC or plain lyrics") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val parsed = parseQuickLrc(rawLrcDraft)
                            if (parsed.isNotEmpty()) {
                                editableLines.clear()
                                editableLines.addAll(parsed)
                                showRawImport = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Import Lines")
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .heightIn(min = 240.dp, max = 440.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(editableLines) { idx, line ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = if (line.timeMs >= 0L) formatLrcTimestamp(line.timeMs) else "[plain]",
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 12.sp,
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (line.timeMs >= 0L) {
                                                TextButton(
                                                    onClick = {
                                                        editableLines[idx] = line.copy(timeMs = (line.timeMs - 250L).coerceAtLeast(0L))
                                                    },
                                                ) { Text("-250ms", fontSize = 11.sp) }
                                                TextButton(
                                                    onClick = {
                                                        editableLines[idx] = line.copy(timeMs = line.timeMs + 250L)
                                                    },
                                                ) { Text("+250ms", fontSize = 11.sp) }
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (editableLines.size > 1) editableLines.removeAt(idx)
                                                },
                                                modifier = Modifier.size(30.dp),
                                            ) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Delete line", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                    OutlinedTextField(
                                        value = line.text,
                                        onValueChange = { updated -> editableLines[idx] = line.copy(text = updated) },
                                        singleLine = true,
                                        placeholder = { Text("Lyric text") },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val lastTime = editableLines.lastOrNull()?.timeMs?.coerceAtLeast(0L) ?: 0L
                            editableLines.add(LyricsLine(timeMs = lastTime + 3_000L, text = ""))
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Line")
                    }
                    Button(
                        onClick = {
                            val cleaned = editableLines
                                .filter { it.text.isNotBlank() }
                                .sortedBy { if (it.timeMs < 0L) Long.MAX_VALUE else it.timeMs }
                            onSave(cleaned)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Save Lyrics")
                    }
                }
            }
        }
    }
}

private suspend fun renderAndStoreShareBitmap(
    context: Context,
    trackTitle: String,
    artist: String,
    artworkUri: String?,
    lines: List<String>,
    startColor: Color,
    endColor: Color,
    textColor: Color,
    secondaryColor: Color,
): Uri? = withContext(Dispatchers.IO) {
    runCatching {
        val cardW = 1080
        val margin = 84f
        val contentW = (cardW - margin * 2).toInt()
        val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor.toArgb()
            textSize = 52f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val joinedText = lines.joinToString("\n")
        val textLayout = StaticLayout.Builder
            .obtain(joinedText, 0, joinedText.length, quotePaint, contentW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(14f, 1.0f)
            .build()

        val headerH = 220f
        val footerH = 140f
        val cardH = (headerH + textLayout.height + footerH + margin).roundToInt().coerceIn(720, 1920)
        val bitmap = Bitmap.createBitmap(cardW, cardH, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)

        // Gradient background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, cardW.toFloat(), cardH.toFloat(),
                startColor.toArgb(), endColor.toArgb(),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(RectF(0f, 0f, cardW.toFloat(), cardH.toFloat()), 48f, 48f, bgPaint)

        // Artwork thumbnail
        val coverBmp = artworkUri?.let { loadArtworkBitmap(context.applicationContext, it, 160) }
        val thumbSize = 112f
        val thumbRect = RectF(margin, margin, margin + thumbSize, margin + thumbSize)
        if (coverBmp != null) {
            val scaled = Bitmap.createScaledBitmap(coverBmp, thumbSize.toInt(), thumbSize.toInt(), true)
            canvas.drawBitmap(scaled, null, thumbRect, Paint(Paint.ANTI_ALIAS_FLAG))
        } else {
            val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.argb(40, 255, 255, 255) }
            canvas.drawRoundRect(thumbRect, 20f, 20f, placeholderPaint)
        }

        // Title & Artist
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor.toArgb()
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryColor.toArgb()
            textSize = 32f
        }
        val textX = margin + thumbSize + 28f
        canvas.drawText(trackTitle.ifBlank { "Untitled Track" }.take(34), textX, margin + 48f, titlePaint)
        canvas.drawText(artist.ifBlank { "Unknown Artist" }.take(38), textX, margin + 92f, artistPaint)

        // Lyrics Block
        canvas.save()
        canvas.translate(margin, headerH + 16f)
        textLayout.draw(canvas)
        canvas.restore()

        // Footer watermark
        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryColor.toArgb()
            textSize = 26f
            letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("LYRUNE STUDIO", margin, cardH - 56f, footPaint)

        // Save to MediaStore Pictures/Lyrune
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "lyrune_lyric_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Lyrune")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching null
        resolver.openOutputStream(uri)?.use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        uri
    }.getOrNull()
}

private fun formatLrcTimestamp(timeMs: Long): String {
    val totalSec = (timeMs / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val hundredths = ((timeMs % 1000L) / 10L).coerceIn(0L, 99L)
    return String.format(Locale.US, "[%02d:%02d.%02d]", mins, secs, hundredths)
}

private fun parseQuickLrc(raw: String): List<LyricsLine> {
    val regex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?](.*)""")
    return raw.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { line ->
            val m = regex.matchEntire(line)
            if (m != null) {
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = m.groupValues[3]
                val msFrac = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val text = m.groupValues[4].trim()
                LyricsLine(timeMs = min * 60_000L + sec * 1_000L + msFrac, text = text)
            } else {
                LyricsLine(timeMs = -1L, text = line)
            }
        }
        .filter { it.text.isNotEmpty() }
        .toList()
}
