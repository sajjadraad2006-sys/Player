package dev.auralis.studio.library

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class PersonalBackupBundle(
    val schemaVersion: Int = 1,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val favorites: List<String> = emptyList(),
    val playlists: List<BackupPlaylistEntry> = emptyList(),
    val onlineTrackMetadata: Map<String, SavedPlaylistTrackMeta> = emptyMap(),
    val hiddenDiscoveryArtists: List<String> = emptyList(),
    val hiddenDiscoveryTracks: List<String> = emptyList(),
    val lyricsTranslationsJson: Map<String, String> = emptyMap(),
    val translationTargetLang: String = "ar",
)

@Serializable
data class BackupPlaylistEntry(
    val name: String,
    val trackUris: List<String> = emptyList(),
)

/**
 * Exports and imports a single portable personal-library JSON backup (favorites,
 * playlists, online track metadata, saved offline lyric translations, and discovery
 * "Not interested" preferences). Strictly excludes API keys and tokens.
 */
object PersonalBackupManager {
    const val BACKUP_FILE_NAME = "lyrune-backup.json"
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; isLenient = true }

    fun encodeBundle(bundle: PersonalBackupBundle): String = json.encodeToString(bundle)

    fun decodeBundle(rawJson: String): PersonalBackupBundle? = runCatching {
        json.decodeFromString<PersonalBackupBundle>(rawJson)
    }.getOrNull()

    fun snapshotTranslationFiles(context: Context): Map<String, String> {
        val dir = File(context.filesDir, "lyrics_translations")
        if (!dir.exists()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        dir.listFiles()?.filter { it.isFile && it.extension.equals("json", true) && it.length() < 512 * 1024L }
            ?.forEach { file ->
                runCatching { out[file.name] = file.readText(Charsets.UTF_8) }
            }
        return out
    }

    fun restoreTranslationFiles(context: Context, filesMap: Map<String, String>): Int {
        if (filesMap.isEmpty()) return 0
        val dir = File(context.filesDir, "lyrics_translations").apply { mkdirs() }
        var restored = 0
        for ((name, content) in filesMap) {
            val safeName = File(name).name
            if (!safeName.endsWith(".json", true) || content.isBlank()) continue
            runCatching {
                File(dir, safeName).writeText(content, Charsets.UTF_8)
                restored++
            }
        }
        return restored
    }

    suspend fun saveToPublicDocuments(context: Context, jsonContent: String): String? = withContext(Dispatchers.IO) {
        val bytes = jsonContent.toByteArray(Charsets.UTF_8)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val existing = resolver.query(
                    MediaStore.Files.getContentUri("external"),
                    arrayOf(MediaStore.MediaColumns._ID),
                    "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
                    arrayOf(BACKUP_FILE_NAME, "%Documents/Lyrune%"),
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), cursor.getLong(0))
                    } else null
                }
                if (existing != null) {
                    resolver.openOutputStream(existing, "wt")?.use { it.write(bytes) }
                    return@runCatching existing.toString()
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, BACKUP_FILE_NAME)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/Lyrune")
                }
                val inserted = resolver.insert(MediaStore.Files.getContentUri("external"), values)
                    ?: return@runCatching null
                resolver.openOutputStream(inserted)?.use { it.write(bytes) }
                inserted.toString()
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "Lyrune")
                    .apply { mkdirs() }
                val target = File(dir, BACKUP_FILE_NAME)
                target.writeBytes(bytes)
                Uri.fromFile(target).toString()
            }
        }.getOrNull()
    }

    suspend fun loadFromPublicDocuments(context: Context): String? = withContext(Dispatchers.IO) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val existing = resolver.query(
                    MediaStore.Files.getContentUri("external"),
                    arrayOf(MediaStore.MediaColumns._ID),
                    "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
                    arrayOf(BACKUP_FILE_NAME, "%Documents/Lyrune%"),
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), cursor.getLong(0))
                    } else null
                } ?: return@runCatching null
                resolver.openInputStream(existing)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            } else {
                val file = File(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "Lyrune"), BACKUP_FILE_NAME)
                if (file.exists()) file.readText(Charsets.UTF_8) else null
            }
        }.getOrNull()
    }
}
