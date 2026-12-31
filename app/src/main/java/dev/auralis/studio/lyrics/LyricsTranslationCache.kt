package dev.auralis.studio.lyrics

import dev.auralis.studio.core.model.LyricsLine
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * File-based JSON disk cache + in-memory cache for translated lyrics lines,
 * keyed by `(canonicalKey, targetLang)`.
 *
 * Avoids Room schema migrations while ensuring reopening a translated track
 * restores translations immediately with zero network requests — even offline
 * across app restarts and expiring stream URLs.
 */
class LyricsTranslationCache(private val cacheDir: File) {

    @Serializable
    private data class CachedEntry(
        val canonicalKey: String,
        val targetLang: String,
        val lines: List<CachedLine>,
    )

    @Serializable
    private data class CachedLine(
        val sourceText: String,
        val translation: String? = null,
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val memoryCache = ConcurrentHashMap<String, CachedEntry>()

    fun get(
        canonicalKey: String,
        targetLang: String,
        sourceLines: List<LyricsLine>,
    ): List<LyricsLine>? {
        if (canonicalKey.isBlank() || sourceLines.isEmpty()) return null
        val compositeKey = compositeKey(canonicalKey, targetLang)

        val entry = memoryCache[compositeKey] ?: readFromDisk(compositeKey)?.also {
            memoryCache[compositeKey] = it
        } ?: return null

        if (entry.lines.size != sourceLines.size) return null
        for (i in sourceLines.indices) {
            if (entry.lines[i].sourceText.trim() != sourceLines[i].text.trim()) return null
        }

        return sourceLines.mapIndexed { i, line ->
            val cachedTrans = entry.lines[i].translation
            if (!cachedTrans.isNullOrBlank()) line.copy(translation = cachedTrans) else line
        }
    }

    /** Looks up the first matching cached translation across multiple stable keys (zero network). */
    fun getFirst(
        canonicalKeys: List<String>,
        targetLang: String,
        sourceLines: List<LyricsLine>,
    ): List<LyricsLine>? {
        for (key in canonicalKeys) {
            val hit = get(key, targetLang, sourceLines)
            if (hit != null && hit.any { !it.translation.isNullOrBlank() }) {
                return hit
            }
        }
        return null
    }

    fun put(
        canonicalKey: String,
        targetLang: String,
        translatedLines: List<LyricsLine>,
    ) {
        if (canonicalKey.isBlank() || translatedLines.isEmpty()) return
        if (translatedLines.none { !it.translation.isNullOrBlank() }) return

        val compositeKey = compositeKey(canonicalKey, targetLang)
        val entry = CachedEntry(
            canonicalKey = canonicalKey,
            targetLang = targetLang,
            lines = translatedLines.map { CachedLine(sourceText = it.text.trim(), translation = it.translation) },
        )
        memoryCache[compositeKey] = entry
        writeToDisk(compositeKey, entry)
    }

    /** Persists translated lines under every provided stable key so stream URL changes or downloads still hit. */
    fun putAll(
        canonicalKeys: List<String>,
        targetLang: String,
        translatedLines: List<LyricsLine>,
    ) {
        if (translatedLines.none { !it.translation.isNullOrBlank() }) return
        for (key in canonicalKeys.distinct()) {
            if (key.isNotBlank()) {
                put(key, targetLang, translatedLines)
            }
        }
    }

    fun clear(canonicalKey: String) {
        if (canonicalKey.isBlank()) return
        val prefix = "$canonicalKey|"
        val matchingKeys = memoryCache.keys.filter { it.startsWith(prefix) }
        for (k in matchingKeys) {
            memoryCache.remove(k)
            fileForKey(k).delete()
        }
        if (cacheDir.exists()) {
            cacheDir.listFiles()?.forEach { file ->
                if (file.isFile && file.extension == "json") {
                    val parsed = runCatching { json.decodeFromString<CachedEntry>(file.readText(Charsets.UTF_8)) }.getOrNull()
                    if (parsed?.canonicalKey == canonicalKey) {
                        file.delete()
                    }
                }
            }
        }
    }

    private fun readFromDisk(compositeKey: String): CachedEntry? {
        val file = fileForKey(compositeKey)
        if (!file.isFile) return null
        return runCatching {
            json.decodeFromString<CachedEntry>(file.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    private fun writeToDisk(compositeKey: String, entry: CachedEntry) {
        runCatching {
            if (!cacheDir.exists()) cacheDir.mkdirs()
            val target = fileForKey(compositeKey)
            val tmp = File(cacheDir, "${target.name}.tmp")
            tmp.writeText(json.encodeToString(entry), Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    private fun compositeKey(canonicalKey: String, targetLang: String): String =
        "$canonicalKey|${targetLang.trim().lowercase()}"

    private fun fileForKey(compositeKey: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(compositeKey.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return File(cacheDir, "$hex.json")
    }
}
