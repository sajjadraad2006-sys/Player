package dev.auralis.studio.core.update

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class AppUpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val tagName: String,
    val releaseName: String,
    val changelog: String,
    val releaseUrl: String,
    val downloadUrl: String,
    val publishedAt: String = "",
    val isNewer: Boolean = true,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

/**
 * Checks GitHub Releases API for newer app versions and returns a direct link
 * to the GitHub release page and APK download asset.
 */
class GitHubUpdateChecker(
    private val owner: String = DEFAULT_REPO_OWNER,
    private val repo: String = DEFAULT_REPO_NAME,
    httpClient: HttpClient? = null,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = httpClient ?: HttpClient(OkHttp) {
        expectSuccess = false
        install(HttpTimeout) {
            connectTimeoutMillis = 8_000L
            requestTimeoutMillis = 12_000L
            socketTimeoutMillis = 12_000L
        }
    }

    suspend fun checkLatestRelease(currentVersion: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val apiUrl = "https://api.github.com/repos/$owner/$repo/releases/latest"
            val resp = client.get(apiUrl) {
                header("Accept", "application/vnd.github+json")
                header("User-Agent", "Lyrune/$currentVersion (Android)")
            }

            if (resp.status.value == 404) {
                return@withContext UpdateCheckResult.UpToDate(currentVersion, currentVersion)
            }
            if (!resp.status.isSuccess()) {
                return@withContext UpdateCheckResult.Error("GitHub returned HTTP ${resp.status.value}")
            }

            val body = resp.bodyAsText()
            parseLatestReleaseJson(body, currentVersion)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.localizedMessage ?: "Unable to reach GitHub")
        }
    }

    internal fun parseLatestReleaseJson(rawJson: String, currentVersion: String): UpdateCheckResult {
        return try {
            val root = json.parseToJsonElement(rawJson).jsonObject
            val tagName = root["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val htmlUrl = root["html_url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                .ifBlank { "https://github.com/$owner/$repo/releases" }
            if (tagName.isBlank()) {
                return UpdateCheckResult.Error("Latest GitHub release had no version tag")
            }

            val isDraft = root["draft"]?.jsonPrimitive?.contentOrNull == "true"
            val isPrerelease = root["prerelease"]?.jsonPrimitive?.contentOrNull == "true"
            if (isDraft || isPrerelease) {
                return UpdateCheckResult.UpToDate(currentVersion, normalizeVersion(tagName))
            }

            val releaseName = root["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                .ifBlank { "Release $tagName" }
            val changelog = root["body"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val publishedAt = root["published_at"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

            val assets = root["assets"]?.jsonArray.orEmpty()
            var preferredApkUrl: String? = null
            var fallbackApkUrl: String? = null
            for (assetEl in assets) {
                val obj = runCatching { assetEl.jsonObject }.getOrNull() ?: continue
                val name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val dlUrl = obj["browser_download_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (dlUrl.isBlank()) continue
                if (name.equals("Lyrune.apk", ignoreCase = true)) {
                    preferredApkUrl = dlUrl
                    break
                } else if (name.endsWith(".apk", ignoreCase = true) && fallbackApkUrl == null) {
                    fallbackApkUrl = dlUrl
                }
            }
            val downloadUrl = preferredApkUrl ?: fallbackApkUrl ?: htmlUrl
            val latestClean = normalizeVersion(tagName)
            val newer = isVersionNewer(currentVersion, latestClean)

            if (newer) {
                UpdateCheckResult.UpdateAvailable(
                    AppUpdateInfo(
                        currentVersion = normalizeVersion(currentVersion),
                        latestVersion = latestClean,
                        tagName = tagName,
                        releaseName = releaseName,
                        changelog = changelog,
                        releaseUrl = htmlUrl,
                        downloadUrl = downloadUrl,
                        publishedAt = publishedAt,
                        isNewer = true,
                    ),
                )
            } else {
                UpdateCheckResult.UpToDate(
                    currentVersion = normalizeVersion(currentVersion),
                    latestVersion = latestClean,
                )
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.localizedMessage ?: "Malformed GitHub release response")
        }
    }

    fun close() {
        client.close()
    }

    companion object {
        const val DEFAULT_REPO_OWNER = "sajjadraad2006-sys"
        const val DEFAULT_REPO_NAME = "Player"
        const val AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1_000L // 6 hours

        fun normalizeVersion(raw: String): String {
            return raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
                .trim()
        }

        fun isVersionNewer(currentVersion: String, remoteVersion: String): Boolean {
            val curParts = parseNumericParts(currentVersion)
            val remParts = parseNumericParts(remoteVersion)
            if (remParts.isEmpty()) return false
            val maxLen = maxOf(curParts.size, remParts.size)
            for (i in 0 until maxLen) {
                val c = curParts.getOrElse(i) { 0 }
                val r = remParts.getOrElse(i) { 0 }
                if (r > c) return true
                if (r < c) return false
            }
            return false
        }

        private fun parseNumericParts(version: String): List<Int> {
            return normalizeVersion(version)
                .split('.')
                .mapNotNull { seg ->
                    seg.takeWhile { it.isDigit() }.toIntOrNull()
                }
        }
    }
}
