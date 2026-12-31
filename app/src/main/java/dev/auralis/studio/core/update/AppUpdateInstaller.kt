package dev.auralis.studio.core.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import dev.auralis.studio.core.RuntimeDiagnosticsLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(val progressFraction: Float, val bytesRead: Long, val totalBytes: Long) : UpdateDownloadState
    data class ReadyToInstall(val apkFile: File) : UpdateDownloadState
    data class Error(val message: String) : UpdateDownloadState
}

/**
 * Downloads release APKs from GitHub directly into app cache and launches
 * Android's native package installer via [FileProvider].
 */
object AppUpdateInstaller {
    private const val UPDATES_DIR = "updates"
    private const val APK_FILE_NAME = "Lyrune-update.apk"
    private const val MIN_VALID_APK_BYTES = 512L * 1024L

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val _state = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val state: StateFlow<UpdateDownloadState> = _state.asStateFlow()

    fun reset() {
        _state.value = UpdateDownloadState.Idle
    }

    suspend fun downloadAndInstall(context: Context, apkUrl: String): Boolean = withContext(Dispatchers.IO) {
        if (!apkUrl.endsWith(".apk", ignoreCase = true) && !apkUrl.contains("/releases/download/", ignoreCase = true)) {
            _state.value = UpdateDownloadState.Error("Release asset is not a direct APK link")
            return@withContext false
        }
        val dir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
        val target = File(dir, APK_FILE_NAME)
        val tmp = File(dir, "$APK_FILE_NAME.tmp")
        try {
            _state.value = UpdateDownloadState.Downloading(0f, 0L, 0L)
            val req = Request.Builder()
                .url(apkUrl)
                .header("User-Agent", "Lyrune-Updater/1.0 (Android)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val msg = "Download failed (HTTP ${resp.code})"
                    RuntimeDiagnosticsLog.error("Updater", msg)
                    _state.value = UpdateDownloadState.Error(msg)
                    return@withContext false
                }
                val body = resp.body ?: run {
                    _state.value = UpdateDownloadState.Error("Empty APK response")
                    return@withContext false
                }
                val total = body.contentLength().coerceAtLeast(0L)
                var written = 0L
                val buf = ByteArray(32 * 1024)
                var lastReport = 0L
                body.byteStream().use { input ->
                    FileOutputStream(tmp).use { output ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            written += read
                            val now = System.currentTimeMillis()
                            if (now - lastReport >= 120L || (total > 0L && written >= total)) {
                                lastReport = now
                                val frac = if (total > 0L) (written.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                _state.value = UpdateDownloadState.Downloading(frac, written, total)
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (!isValidApkFile(tmp)) {
                tmp.delete()
                val msg = "Downloaded file failed APK verification"
                RuntimeDiagnosticsLog.error("Updater", msg)
                _state.value = UpdateDownloadState.Error(msg)
                return@withContext false
            }

            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            _state.value = UpdateDownloadState.ReadyToInstall(target)
            RuntimeDiagnosticsLog.info("Updater", "APK ready (${target.length() / 1024} KB)")
            launchInstaller(context, target)
            true
        } catch (ce: CancellationException) {
            tmp.delete()
            _state.value = UpdateDownloadState.Idle
            throw ce
        } catch (e: Exception) {
            tmp.delete()
            val msg = e.localizedMessage ?: "APK download failed"
            RuntimeDiagnosticsLog.error("Updater", msg)
            _state.value = UpdateDownloadState.Error(msg)
            false
        }
    }

    fun launchInstaller(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            runCatching {
                val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
            }
            return false
        }
        return runCatching {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.onFailure { err ->
            RuntimeDiagnosticsLog.error("Updater", "Install intent failed: ${err.message}")
            _state.value = UpdateDownloadState.Error(err.localizedMessage ?: "Could not launch installer")
        }.getOrDefault(false)
    }

    internal fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || file.length() < MIN_VALID_APK_BYTES) return false
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(4)
                input.read(header) == 4 &&
                    header[0] == 'P'.code.toByte() &&
                    header[1] == 'K'.code.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }
        }.getOrDefault(false)
    }
}
