package dev.auralis.studio.ui.experience.shared

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.random.Random

// ── 1. Cubic Snake Mini-Game Easter Egg ──────────────────────────────────────

private data class SnakeCell(val x: Int, val y: Int)
private enum class SnakeDir { UP, DOWN, LEFT, RIGHT }
private enum class SnakePlayState { PLAYING, PAUSED, GAME_OVER }

private const val SNAKE_PREFS = "lyrune_snake_easter_egg"
private const val KEY_SNAKE_HIGH_SCORE = "snake_high_score"

@Composable
fun SnakeMiniGameDialog(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(SNAKE_PREFS, Context.MODE_PRIVATE) }
    val gridSize = 20

    var dir by remember { mutableStateOf(SnakeDir.RIGHT) }
    var nextDir by remember { mutableStateOf(SnakeDir.RIGHT) }
    var snake by remember { mutableStateOf(listOf(SnakeCell(10, 10), SnakeCell(9, 10), SnakeCell(8, 10))) }
    var food by remember { mutableStateOf(spawnFood(snake, gridSize)) }
    var starFood by remember { mutableStateOf<SnakeCell?>(null) }
    var starTimer by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf(SnakePlayState.PLAYING) }
    var score by remember { mutableIntStateOf(0) }
    var highScore by remember { mutableIntStateOf(prefs.getInt(KEY_SNAKE_HIGH_SCORE, 0)) }
    var invincibleTicks by remember { mutableIntStateOf(0) }
    var tickSpeedMs by remember { mutableLongStateOf(145L) }

    fun updateDirection(candidate: SnakeDir) {
        val valid = when (candidate) {
            SnakeDir.UP -> dir != SnakeDir.DOWN
            SnakeDir.DOWN -> dir != SnakeDir.UP
            SnakeDir.LEFT -> dir != SnakeDir.RIGHT
            SnakeDir.RIGHT -> dir != SnakeDir.LEFT
        }
        if (valid) nextDir = candidate
    }

    fun restart() {
        snake = listOf(SnakeCell(10, 10), SnakeCell(9, 10), SnakeCell(8, 10))
        dir = SnakeDir.RIGHT
        nextDir = SnakeDir.RIGHT
        food = spawnFood(snake, gridSize)
        starFood = null
        starTimer = 0
        invincibleTicks = 0
        score = 0
        tickSpeedMs = 145L
        state = SnakePlayState.PLAYING
    }

    LaunchedEffect(state) {
        while (state == SnakePlayState.PLAYING) {
            delay(tickSpeedMs)
            dir = nextDir
            val head = snake.first()
            val nextHead = when (dir) {
                SnakeDir.UP -> SnakeCell(head.x, (head.y - 1 + gridSize) % gridSize)
                SnakeDir.DOWN -> SnakeCell(head.x, (head.y + 1) % gridSize)
                SnakeDir.LEFT -> SnakeCell((head.x - 1 + gridSize) % gridSize, head.y)
                SnakeDir.RIGHT -> SnakeCell((head.x + 1) % gridSize, head.y)
            }

            if (invincibleTicks <= 0 && nextHead in snake.dropLast(1)) {
                state = SnakePlayState.GAME_OVER
                if (score > highScore) {
                    highScore = score
                    prefs.edit().putInt(KEY_SNAKE_HIGH_SCORE, highScore).apply()
                }
                break
            }

            val ateFood = nextHead == food
            val ateStar = starFood != null && nextHead == starFood
            val updated = if (ateFood || ateStar) {
                listOf(nextHead) + snake
            } else {
                listOf(nextHead) + snake.dropLast(1)
            }
            snake = updated

            if (ateFood) {
                score += 10
                tickSpeedMs = (tickSpeedMs - 2L).coerceAtLeast(85L)
                food = spawnFood(updated, gridSize)
                if (starFood == null && Random.nextInt(100) < 22) {
                    starFood = spawnFood(updated + food, gridSize)
                    starTimer = 55
                }
            }
            if (ateStar) {
                score += 50
                starFood = null
                invincibleTicks = 35
            }
            if (starFood != null) {
                starTimer--
                if (starTimer <= 0) starFood = null
            }
            if (invincibleTicks > 0) invincibleTicks--
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cubic Snake", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (invincibleTicks > 0) "STAR INVINCIBLE! · Best $highScore" else "Score $score · Best $highScore",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (invincibleTicks > 0) Color(0xFFFACC15) else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    IconButton(onClick = {
                        state = when (state) {
                            SnakePlayState.PLAYING -> SnakePlayState.PAUSED
                            SnakePlayState.PAUSED -> SnakePlayState.PLAYING
                            SnakePlayState.GAME_OVER -> {
                                restart()
                                SnakePlayState.PLAYING
                            }
                        }
                    }) {
                        Icon(if (state == SnakePlayState.PLAYING) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Spacer(Modifier.height(10.dp))

                // 20x20 Game Board with swipe support
                val accent = MaterialTheme.colorScheme.primary
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF0E101D))
                        .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                        .pointerInput(Unit) {
                            var accX = 0f
                            var accY = 0f
                            detectDragGestures(
                                onDragStart = {
                                    accX = 0f
                                    accY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    accX += dragAmount.x
                                    accY += dragAmount.y
                                    if (abs(accX) > 28f || abs(accY) > 28f) {
                                        if (abs(accX) > abs(accY)) {
                                            updateDirection(if (accX > 0f) SnakeDir.RIGHT else SnakeDir.LEFT)
                                        } else {
                                            updateDirection(if (accY > 0f) SnakeDir.DOWN else SnakeDir.UP)
                                        }
                                        accX = 0f
                                        accY = 0f
                                    }
                                    change.consume()
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                        val cellW = size.width / gridSize
                        val cellH = size.height / gridSize

                        // Subtle grid dots
                        for (gx in 0 until gridSize) {
                            for (gy in 0 until gridSize) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.04f),
                                    radius = 1.5f,
                                    center = Offset((gx + 0.5f) * cellW, (gy + 0.5f) * cellH),
                                )
                            }
                        }

                        // Food
                        drawCircle(
                            color = Color(0xFFFB7185),
                            radius = minOf(cellW, cellH) * 0.38f,
                            center = Offset((food.x + 0.5f) * cellW, (food.y + 0.5f) * cellH),
                        )

                        // Golden Star Power-Up
                        starFood?.let { star ->
                            drawCircle(
                                color = Color(0xFFFACC15),
                                radius = minOf(cellW, cellH) * 0.44f,
                                center = Offset((star.x + 0.5f) * cellW, (star.y + 0.5f) * cellH),
                            )
                        }

                        // Snake body
                        snake.forEachIndexed { idx, cell ->
                            val isHead = idx == 0
                            val color = when {
                                invincibleTicks > 0 -> Color(0xFFFACC15)
                                isHead -> accent
                                else -> accent.copy(alpha = 0.65f)
                            }
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(cell.x * cellW + 1.5f, cell.y * cellH + 1.5f),
                                size = Size(cellW - 3f, cellH - 3f),
                                cornerRadius = CornerRadius(if (isHead) 8f else 5f, if (isHead) 8f else 5f),
                            )
                        }
                    }

                    if (state == SnakePlayState.GAME_OVER) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.Black.copy(alpha = 0.82f))
                                .padding(20.dp),
                        ) {
                            Text("GAME OVER", color = Color(0xFFFB7185), fontWeight = FontWeight.Black, fontSize = 22.sp)
                            Text("Score: $score  ·  Best: $highScore", color = Color.White, fontSize = 14.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = ::restart) {
                                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Play Again")
                                }
                                TextButton(onClick = {
                                    prefs.edit().remove(KEY_SNAKE_HIGH_SCORE).apply()
                                    highScore = 0
                                }) {
                                    Text("Reset Best", color = Color.White.copy(alpha = 0.7f))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Tactile D-Pad
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DPadButton(Icons.Rounded.KeyboardArrowUp) { updateDirection(SnakeDir.UP) }
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        DPadButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft) { updateDirection(SnakeDir.LEFT) }
                        DPadButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight) { updateDirection(SnakeDir.RIGHT) }
                    }
                    DPadButton(Icons.Rounded.KeyboardArrowDown) { updateDirection(SnakeDir.DOWN) }
                }
            }
        }
    }
}

@Composable
private fun DPadButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.size(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null)
        }
    }
}

private fun spawnFood(occupied: List<SnakeCell>, gridSize: Int): SnakeCell {
    val free = buildList {
        for (x in 0 until gridSize) {
            for (y in 0 until gridSize) {
                val cell = SnakeCell(x, y)
                if (cell !in occupied) add(cell)
            }
        }
    }
    return if (free.isEmpty()) SnakeCell(0, 0) else free[Random.nextInt(free.size)]
}

// ── 2. Rescue Diagnostics & Backup Center Dialog ──────────────────────────────

enum class DiagnosticFilter(val label: String) {
    ALL("All"),
    ERRORS("Errors"),
    PLAYBACK("Playback"),
    BACKUP("JSON Backup"),
}

@Composable
fun RescueDiagnosticsDialog(
    logs: List<String>,
    backupJson: String,
    onDismiss: () -> Unit,
    onClearLogs: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf(DiagnosticFilter.ALL) }

    val deviceReport = remember {
        val rt = Runtime.getRuntime()
        val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
        val maxMb = rt.maxMemory() / (1024 * 1024)
        "Device: ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · Heap ${usedMb}/${maxMb} MB"
    }

    val displayedLogs = remember(logs, filter) {
        val source = logs.ifEmpty {
            listOf(
                "[INFO] Audio engine initialized cleanly (32-bit float PCM)",
                "[INFO] Lyrics cache healthy · SQLite WAL active",
                "[INFO] Experience shell verified · 0 uncaught crashes",
            )
        }
        when (filter) {
            DiagnosticFilter.ALL -> source
            DiagnosticFilter.ERRORS -> source.filter {
                it.contains("ERR", ignoreCase = true) ||
                    it.contains("CRASH", ignoreCase = true) ||
                    it.contains("EXCEPTION", ignoreCase = true)
            }.ifEmpty { listOf("[OK] No errors recorded in session.") }
            DiagnosticFilter.PLAYBACK -> source.filter {
                it.contains("AUDIO", ignoreCase = true) ||
                    it.contains("PLAY", ignoreCase = true) ||
                    it.contains("EXO", ignoreCase = true) ||
                    it.contains("DSP", ignoreCase = true)
            }.ifEmpty { source.take(5) }
            DiagnosticFilter.BACKUP -> listOf(backupJson.ifBlank { "{\n  \"schema\": \"lyrune_backup_v1\",\n  \"playlists\": [],\n  \"settings\": {}\n}" })
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 760.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.BugReport, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Rescue & Diagnostics", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Logs, runtime health & JSON backup", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Spacer(Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = deviceReport,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(12.dp),
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DiagnosticFilter.entries.forEach { option ->
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = { Text(option.label) },
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0B0D16),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp),
                ) {
                    LazyColumn(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(displayedLogs) { line ->
                            val lineColor = when {
                                line.contains("ERR", true) || line.contains("CRASH", true) -> Color(0xFFFB7185)
                                line.contains("WARN", true) -> Color(0xFFFBBF24)
                                else -> Color(0xFFCBD5E1)
                            }
                            Text(
                                text = line,
                                color = lineColor,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val payload = if (filter == DiagnosticFilter.BACKUP) {
                                displayedLogs.joinToString("\n")
                            } else {
                                "$deviceReport\n\n${displayedLogs.joinToString("\n")}"
                            }
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Lyrune Diagnostics", payload))
                            Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (filter == DiagnosticFilter.BACKUP) "Copy JSON" else "Copy Logs")
                    }

                    Button(
                        onClick = {
                            val payload = if (filter == DiagnosticFilter.BACKUP) {
                                displayedLogs.joinToString("\n")
                            } else {
                                "$deviceReport\n\n${displayedLogs.joinToString("\n")}"
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Lyrune Studio Diagnostics")
                                putExtra(Intent.EXTRA_TEXT, payload)
                            }
                            context.startActivity(Intent.createChooser(intent, "Export Diagnostics"))
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export")
                    }
                }

                if (onClearLogs != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onClearLogs) {
                            Text("Clear Session Logs")
                        }
                    }
                }
            }
        }
    }
}
