package dev.auralis.studio.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight, secret-redacted ring-buffer diagnostics log for runtime playback,
 * download, resolver, and lyrics/translation events.
 * Persists the latest entries to disk so users can inspect failures after restarts.
 */
object RuntimeDiagnosticsLog {
    private const val MAX_ENTRIES = 60
    private val lock = Any()
    private val entries = ArrayDeque<String>(MAX_ENTRIES)
    private var backingFile: File? = null

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private val secretPatterns = listOf(
        Regex("""(key|token|sig|signature|authorization|cookie|lsig|api_?key)=[^&\s]+""", RegexOption.IGNORE_CASE),
        Regex("""AIza[0-9A-Za-z\-_]{20,}"""),
        Regex("""https?://[^\s?]+\?[^\s]+"""),
    )

    fun attachFile(file: File) {
        synchronized(lock) {
            backingFile = file
            if (entries.isEmpty() && file.exists()) {
                runCatching {
                    file.readLines(Charsets.UTF_8)
                        .filter { it.isNotBlank() }
                        .takeLast(MAX_ENTRIES)
                        .forEach { entries.addLast(it) }
                    _logs.value = entries.toList().asReversed()
                }
            }
        }
    }

    fun info(tag: String, message: String) = record("INFO", tag, message)
    fun warn(tag: String, message: String) = record("WARN", tag, message)
    fun error(tag: String, message: String) = record("ERR", tag, message)

    fun record(level: String, tag: String, message: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val safeMsg = redactSecrets(message).take(320)
        val line = "[$ts][$level][$tag] $safeMsg"
        synchronized(lock) {
            while (entries.size >= MAX_ENTRIES) {
                entries.removeFirst()
            }
            entries.addLast(line)
            _logs.value = entries.toList().asReversed()
            backingFile?.let { file ->
                runCatching {
                    file.parentFile?.mkdirs()
                    file.writeText(entries.joinToString("\n"), Charsets.UTF_8)
                }
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            entries.clear()
            _logs.value = emptyList()
            backingFile?.let { file ->
                runCatching { if (file.exists()) file.delete() }
            }
        }
    }

    fun snapshot(): List<String> = synchronized(lock) { entries.toList().asReversed() }

    internal fun redactSecrets(input: String): String {
        var out = input
        out = secretPatterns[0].replace(out) { "${it.groupValues[1]}=<redacted>" }
        out = secretPatterns[1].replace(out, "<redacted-key>")
        out = secretPatterns[2].replace(out) { match ->
            val qIdx = match.value.indexOf('?')
            if (qIdx >= 0) "${match.value.substring(0, qIdx)}?<redacted>" else match.value
        }
        return out
    }
}
