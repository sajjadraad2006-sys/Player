package dev.auralis.studio.core.update

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubUpdateCheckerTest {

    @Test
    fun isVersionNewer_handlesPrefixesAndMultiDigitSegments() {
        assertTrue(GitHubUpdateChecker.isVersionNewer("1.0.7", "v1.0.8"))
        assertTrue(GitHubUpdateChecker.isVersionNewer("1.0.9", "1.0.10"))
        assertTrue(GitHubUpdateChecker.isVersionNewer("1.0.7", "1.1.0"))
        assertTrue(GitHubUpdateChecker.isVersionNewer("1.2", "1.2.1"))
        assertFalse(GitHubUpdateChecker.isVersionNewer("1.0.8", "v1.0.8"))
        assertFalse(GitHubUpdateChecker.isVersionNewer("1.0.9", "1.0.8"))
        assertFalse(GitHubUpdateChecker.isVersionNewer("2.0.0", "1.9.9"))
    }

    @Test
    fun checkLatestRelease_returnsUpdateWithPreferredApkAndReleaseLink() = runTest {
        val mockClient = HttpClient(MockEngine) {
            engine {
                addHandler {
                    respond(
                        content = """
                            {
                              "tag_name": "v1.0.9",
                              "name": "Lyrune 1.0.9",
                              "body": "- Fixed lyrics\n- Improved Daily Mix",
                              "html_url": "https://github.com/sajjadraad2006-sys/Player/releases/tag/v1.0.9",
                              "published_at": "2026-12-19T00:00:00Z",
                              "draft": false,
                              "prerelease": false,
                              "assets": [
                                {
                                  "name": "Lyrune-debug.apk",
                                  "browser_download_url": "https://github.com/sajjadraad2006-sys/Player/releases/download/v1.0.9/Lyrune-debug.apk"
                                },
                                {
                                  "name": "Lyrune.apk",
                                  "browser_download_url": "https://github.com/sajjadraad2006-sys/Player/releases/download/v1.0.9/Lyrune.apk"
                                }
                              ]
                            }
                        """.trimIndent(),
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            }
        }
        val checker = GitHubUpdateChecker(httpClient = mockClient)
        try {
            val result = checker.checkLatestRelease("1.0.7")
            assertTrue(result is UpdateCheckResult.UpdateAvailable)
            val info = (result as UpdateCheckResult.UpdateAvailable).info
            assertEquals("1.0.9", info.latestVersion)
            assertEquals("https://github.com/sajjadraad2006-sys/Player/releases/tag/v1.0.9", info.releaseUrl)
            assertEquals("https://github.com/sajjadraad2006-sys/Player/releases/download/v1.0.9/Lyrune.apk", info.downloadUrl)
        } finally {
            checker.close()
        }
    }

    @Test
    fun checkLatestRelease_returnsUpToDateWhenSameVersionOr404() = runTest {
        val mockSame = HttpClient(MockEngine) {
            engine {
                addHandler {
                    respond(
                        content = """{"tag_name":"v1.0.7","html_url":"https://github.com/sajjadraad2006-sys/Player/releases/tag/v1.0.7","assets":[]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            }
        }
        val mock404 = HttpClient(MockEngine) {
            engine {
                addHandler { respond("{}", HttpStatusCode.NotFound) }
            }
        }
        try {
            val resSame = GitHubUpdateChecker(httpClient = mockSame).checkLatestRelease("1.0.7")
            assertTrue(resSame is UpdateCheckResult.UpToDate)
            val res404 = GitHubUpdateChecker(httpClient = mock404).checkLatestRelease("1.0.7")
            assertTrue(res404 is UpdateCheckResult.UpToDate)
        } finally {
            mockSame.close()
            mock404.close()
        }
    }
}
