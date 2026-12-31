package dev.auralis.studio.ui.controllers

import android.content.Context
import dev.auralis.studio.core.RuntimeDiagnosticsLog
import dev.auralis.studio.core.database.AppDao
import dev.auralis.studio.core.database.PlaylistEntity
import dev.auralis.studio.core.datastore.SettingsRepository
import dev.auralis.studio.library.BackupPlaylistEntry
import dev.auralis.studio.library.DiscoveryPreferencesStore
import dev.auralis.studio.library.PersonalBackupBundle
import dev.auralis.studio.library.PersonalBackupManager
import dev.auralis.studio.library.PlaylistOnlineTrackStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Coordinates secret-free personal backups (favorites, playlists, online track metadata,
 * offline lyric translation cache, and discovery hidden preferences) plus runtime diagnostics.
 */
class BackupAndDiagnosticsController(
    private val appContext: Context,
    private val dao: AppDao,
    private val settings: SettingsRepository,
    private val onlineTracksStore: PlaylistOnlineTrackStore,
    private val discoveryPrefs: DiscoveryPreferencesStore,
) {
    val diagnosticsLogs: StateFlow<List<String>> = RuntimeDiagnosticsLog.logs

    @Volatile
    private var lastAutoBackupMs = 0L

    fun clearDiagnosticsLogs() {
        RuntimeDiagnosticsLog.clear()
    }

    suspend fun buildPersonalBackupJson(): String = withContext(Dispatchers.IO) {
        val favs = dao.observeFavoriteUris().first()
        val playlists = dao.observePlaylists().first().map { pl ->
            BackupPlaylistEntry(
                name = pl.name,
                trackUris = dao.observePlaylistTracks(pl.id).first(),
            )
        }
        val (hiddenArtists, hiddenTracks) = discoveryPrefs.exportHiddenSnapshot()
        val translations = PersonalBackupManager.snapshotTranslationFiles(appContext)
        val targetLang = settings.translationTargetLang.first()
        val bundle = PersonalBackupBundle(
            favorites = favs,
            playlists = playlists,
            onlineTrackMetadata = onlineTracksStore.snapshot(),
            hiddenDiscoveryArtists = hiddenArtists.toList(),
            hiddenDiscoveryTracks = hiddenTracks.toList(),
            lyricsTranslationsJson = translations,
            translationTargetLang = targetLang,
        )
        PersonalBackupManager.encodeBundle(bundle)
    }

    suspend fun exportToDocuments(): String? = withContext(Dispatchers.IO) {
        val json = buildPersonalBackupJson()
        val uri = PersonalBackupManager.saveToPublicDocuments(appContext, json)
        if (uri != null) {
            RuntimeDiagnosticsLog.info("Backup", "Exported personal backup to Documents/Lyrune")
        } else {
            RuntimeDiagnosticsLog.warn("Backup", "Could not save personal backup to Documents/Lyrune")
        }
        uri
    }

    suspend fun maybeAutoBackup() = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (now - lastAutoBackupMs < AUTO_BACKUP_COOLDOWN_MS) return@withContext
        lastAutoBackupMs = now
        runCatching { exportToDocuments() }
    }

    suspend fun importPersonalBackupJson(rawJson: String): Result<Int> = withContext(Dispatchers.IO) {
        val bundle = PersonalBackupManager.decodeBundle(rawJson)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid backup file"))
        runCatching {
            var restoredItems = 0
            // 1. Restore favorites
            val existingFavs = dao.observeFavoriteUris().first().toSet()
            bundle.favorites.filter { it.isNotBlank() && it !in existingFavs }.forEach { uri ->
                dao.addFavorite(dev.auralis.studio.core.database.FavoriteEntity(uri))
                restoredItems++
            }
            // 2. Restore online playlist track metadata
            if (bundle.onlineTrackMetadata.isNotEmpty()) {
                onlineTracksStore.putAll(bundle.onlineTrackMetadata.values.toList())
            }
            // 3. Restore playlists cleanly without duplicating names
            val existingPlaylists = dao.observePlaylists().first().associateBy { it.name.trim().lowercase() }
            for (pl in bundle.playlists) {
                val cleanName = pl.name.trim()
                if (cleanName.isBlank()) continue
                val existing = existingPlaylists[cleanName.lowercase()]
                val playlistId = existing?.id ?: dao.createPlaylist(PlaylistEntity(name = cleanName))
                val currentUris = dao.observePlaylistTracks(playlistId).first().toSet()
                pl.trackUris.filter { it.isNotBlank() && it !in currentUris }.forEachIndexed { idx, uri ->
                    dao.insertPlaylistTrack(
                        dev.auralis.studio.core.database.PlaylistTrackEntity(
                            playlistId = playlistId,
                            trackUri = uri,
                            position = currentUris.size + idx,
                        ),
                    )
                    restoredItems++
                }
            }
            // 4. Restore discovery hidden artists & tracks
            discoveryPrefs.restoreHiddenSnapshot(
                bundle.hiddenDiscoveryArtists.toSet(),
                bundle.hiddenDiscoveryTracks.toSet(),
            )
            // 5. Restore offline lyric translations
            restoredItems += PersonalBackupManager.restoreTranslationFiles(appContext, bundle.lyricsTranslationsJson)
            // 6. Restore target translation language
            if (bundle.translationTargetLang.isNotBlank()) {
                settings.setTranslationTargetLang(bundle.translationTargetLang)
            }
            RuntimeDiagnosticsLog.info("Backup", "Imported backup ($restoredItems items restored)")
            restoredItems
        }.onFailure { err ->
            RuntimeDiagnosticsLog.error("Backup", "Import failed: ${err.message}")
        }
    }

    suspend fun importFromDocuments(): Result<Int> = withContext(Dispatchers.IO) {
        val raw = PersonalBackupManager.loadFromPublicDocuments(appContext)
            ?: return@withContext Result.failure(IllegalStateException("No backup found in Documents/Lyrune"))
        importPersonalBackupJson(raw)
    }

    companion object {
        private const val AUTO_BACKUP_COOLDOWN_MS = 60_000L
    }
}
