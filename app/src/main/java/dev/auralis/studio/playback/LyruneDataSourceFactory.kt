package dev.auralis.studio.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import dev.auralis.studio.audio.stems.StemMixingDataSource
import java.util.concurrent.ConcurrentHashMap

/**
 * Universal DataSource.Factory that intercepts `lyrune-stem://` URIs to route through
 * the synchronized [StemMixingDataSource], and configures per-URI HTTP headers (such as
 * `android_vr` / `ios` User-Agents from yt-dlp) so `googlevideo.com` never rejects requests
 * with HTTP 400/403 due to mismatched client User-Agent or forced `Origin` headers.
 */
@OptIn(UnstableApi::class)
class LyruneDataSourceFactory(
    private val context: Context,
) : DataSource.Factory {

    private val defaultFactory = DefaultDataSource.Factory(
        context,
        DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(25_000),
    )

    override fun createDataSource(): DataSource = object : DataSource {
        private var activeSource: DataSource? = null
        private val stemSource = StemMixingDataSource()
        private val defaultSource = defaultFactory.createDataSource()
        private val transferListeners = mutableListOf<TransferListener>()

        override fun addTransferListener(transferListener: TransferListener) {
            transferListeners.add(transferListener)
            defaultSource.addTransferListener(transferListener)
            stemSource.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val scheme = dataSpec.uri.scheme?.lowercase()
            val source: DataSource = when {
                scheme == "lyrune-stem" || scheme == "stem" -> stemSource
                scheme == "http" || scheme == "https" -> {
                    val uriStr = dataSpec.uri.toString()
                    val headers = resolveEffectiveHeaders(uriStr)
                    val userAgent = headers.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
                        ?: DEFAULT_WEB_UA
                    val extraProps = headers.filterKeys { !it.equals("User-Agent", ignoreCase = true) }
                    val httpSource = DefaultHttpDataSource.Factory()
                        .setUserAgent(userAgent)
                        .setDefaultRequestProperties(extraProps)
                        .setAllowCrossProtocolRedirects(true)
                        .setConnectTimeoutMs(15_000)
                        .setReadTimeoutMs(25_000)
                        .createDataSource()
                    transferListeners.forEach { httpSource.addTransferListener(it) }
                    httpSource
                }
                else -> defaultSource
            }
            activeSource = source
            return source.open(dataSpec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            return activeSource?.read(buffer, offset, length) ?: -1
        }

        override fun getUri() = activeSource?.uri

        override fun close() {
            activeSource?.close()
            activeSource = null
        }
    }

    companion object {
        private const val DEFAULT_WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
        private const val ANDROID_VR_UA =
            "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
        private const val IOS_UA =
            "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X;)"

        private val streamHeaders = ConcurrentHashMap<String, Map<String, String>>()

        fun registerHeaders(url: String, headers: Map<String, String>) {
            if (url.isBlank()) return
            if (streamHeaders.size > 64) {
                streamHeaders.clear()
            }
            if (headers.isNotEmpty()) {
                streamHeaders[url] = headers
            }
        }

        internal fun resolveEffectiveHeaders(url: String): Map<String, String> {
            val registered = streamHeaders[url]
            if (!registered.isNullOrEmpty()) return registered

            return when {
                url.contains("c=ANDROID_VR", ignoreCase = true) -> mapOf("User-Agent" to ANDROID_VR_UA)
                url.contains("c=IOS", ignoreCase = true) -> mapOf("User-Agent" to IOS_UA)
                url.contains("c=WEB", ignoreCase = true) || url.contains("c=TVHTML5", ignoreCase = true) -> mapOf(
                    "User-Agent" to DEFAULT_WEB_UA,
                    "Origin" to "https://www.youtube.com",
                    "Referer" to "https://www.youtube.com/",
                )
                else -> mapOf("User-Agent" to DEFAULT_WEB_UA)
            }
        }
    }
}
