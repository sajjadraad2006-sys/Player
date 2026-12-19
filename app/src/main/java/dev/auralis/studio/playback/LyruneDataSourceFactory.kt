package dev.auralis.studio.playback

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import dev.auralis.studio.audio.stems.StemMixingDataSource
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Universal DataSource.Factory that intercepts `lyrune-stem://` URIs to route through
 * [StemMixingDataSource], routes `http`/`https` streams through [OkHttpStreamDataSource] with
 * clean per-URI client headers from yt-dlp (matching `OkHttp` HTTP/2 + TLS + Range handling),
 * and delegates `content://` / `file://` to [DefaultDataSource].
 */
@OptIn(UnstableApi::class)
class LyruneDataSourceFactory(
    private val context: Context,
) : DataSource.Factory {

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val defaultFactory = DefaultDataSource.Factory(context)

    override fun createDataSource(): DataSource = object : DataSource {
        private var activeSource: DataSource? = null
        private val stemSource = StemMixingDataSource()
        private val defaultSource = defaultFactory.createDataSource()
        private val httpSource = OkHttpStreamDataSource(okHttpClient)
        private val transferListeners = mutableListOf<TransferListener>()

        override fun addTransferListener(transferListener: TransferListener) {
            transferListeners.add(transferListener)
            defaultSource.addTransferListener(transferListener)
            stemSource.addTransferListener(transferListener)
            httpSource.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val scheme = dataSpec.uri.scheme?.lowercase()
            val source: DataSource = when {
                scheme == "lyrune-stem" || scheme == "stem" -> stemSource
                scheme == "http" || scheme == "https" -> httpSource
                else -> defaultSource
            }
            activeSource = source
            return source.open(dataSpec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            return activeSource?.read(buffer, offset, length) ?: -1
        }

        override fun getUri(): Uri? = activeSource?.uri

        override fun getResponseHeaders(): Map<String, List<String>> =
            activeSource?.responseHeaders ?: emptyMap()

        override fun close() {
            activeSource?.close()
            activeSource = null
        }
    }

    private class OkHttpStreamDataSource(
        private val client: OkHttpClient,
    ) : BaseDataSource(/* isNetwork = */ true) {

        private var dataSpec: DataSpec? = null
        private var response: Response? = null
        private var responseByteStream: InputStream? = null
        private var opened = false
        private var bytesToRead = C.LENGTH_UNSET.toLong()
        private var bytesRead = 0L

        override fun open(dataSpec: DataSpec): Long {
            this.dataSpec = dataSpec
            bytesRead = 0L
            bytesToRead = C.LENGTH_UNSET.toLong()
            transferInitializing(dataSpec)

            val url = dataSpec.uri.toString()
            val headers = resolveEffectiveHeaders(url)
            val userAgent = headers.entries
                .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
                ?: DEFAULT_WEB_UA

            val reqBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Accept", "*/*")

            headers.forEach { (k, v) ->
                if (!k.equals("User-Agent", ignoreCase = true) &&
                    !k.equals("Accept", ignoreCase = true) &&
                    !k.equals("Sec-Fetch-Mode", ignoreCase = true) &&
                    !k.equals("Range", ignoreCase = true) &&
                    !k.equals("Cookie", ignoreCase = true) &&
                    !k.equals("Authorization", ignoreCase = true)
                ) {
                    reqBuilder.header(k, v)
                }
            }

            if (dataSpec.position != 0L || dataSpec.length != C.LENGTH_UNSET.toLong()) {
                val rangeHeader = buildString {
                    append("bytes=").append(dataSpec.position).append("-")
                    if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                        append(dataSpec.position + dataSpec.length - 1L)
                    }
                }
                reqBuilder.header("Range", rangeHeader)
            }

            val resp = try {
                client.newCall(reqBuilder.build()).execute()
            } catch (e: IOException) {
                throw HttpDataSource.HttpDataSourceException.createForIOException(
                    e,
                    dataSpec,
                    HttpDataSource.HttpDataSourceException.TYPE_OPEN,
                )
            }
            response = resp

            if (!resp.isSuccessful) {
                val responseHeaders = resp.headers.toMultimap()
                val errBody = runCatching { resp.body?.bytes() ?: ByteArray(0) }.getOrDefault(ByteArray(0))
                val code = resp.code
                val msg = resp.message
                closeQuietly()
                throw HttpDataSource.InvalidResponseCodeException(
                    code,
                    msg,
                    null,
                    responseHeaders,
                    dataSpec,
                    errBody,
                )
            }

            val body = resp.body ?: run {
                closeQuietly()
                throw HttpDataSource.HttpDataSourceException(
                    "Empty HTTP response body",
                    dataSpec,
                    androidx.media3.common.PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                    HttpDataSource.HttpDataSourceException.TYPE_OPEN,
                )
            }

            responseByteStream = body.byteStream()
            val contentLength = body.contentLength()
            bytesToRead = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                dataSpec.length
            } else if (contentLength >= 0L) {
                contentLength
            } else {
                C.LENGTH_UNSET.toLong()
            }

            opened = true
            transferStarted(dataSpec)
            return bytesToRead
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            val stream = responseByteStream ?: return C.RESULT_END_OF_INPUT
            val readLimit = if (bytesToRead != C.LENGTH_UNSET.toLong()) {
                val remaining = bytesToRead - bytesRead
                if (remaining <= 0L) return C.RESULT_END_OF_INPUT
                minOf(length.toLong(), remaining).toInt()
            } else {
                length
            }
            val read = try {
                stream.read(buffer, offset, readLimit)
            } catch (e: IOException) {
                throw HttpDataSource.HttpDataSourceException.createForIOException(
                    e,
                    dataSpec!!,
                    HttpDataSource.HttpDataSourceException.TYPE_READ,
                )
            }
            if (read == -1) return C.RESULT_END_OF_INPUT
            bytesRead += read
            bytesTransferred(read)
            return read
        }

        override fun getUri(): Uri? = response?.request?.url?.toString()?.let(Uri::parse) ?: dataSpec?.uri

        override fun getResponseHeaders(): Map<String, List<String>> =
            response?.headers?.toMultimap() ?: emptyMap()

        override fun close() {
            closeQuietly()
            if (opened) {
                opened = false
                transferEnded()
            }
            dataSpec = null
        }

        private fun closeQuietly() {
            runCatching { responseByteStream?.close() }
            runCatching { response?.close() }
            responseByteStream = null
            response = null
        }
    }

    companion object {
        private const val DEFAULT_WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
        private const val ANDROID_UA =
            "com.google.android.youtube/20.10.38 (Linux; U; Android 11) gzip"
        private const val ANDROID_VR_UA =
            "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
        private const val IOS_UA =
            "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X;)"
        private const val VISIONOS_UA =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15"

        private val streamHeaders = object : LinkedHashMap<String, Map<String, String>>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Map<String, String>>?): Boolean =
                size > 96
        }

        fun registerHeaders(url: String, headers: Map<String, String>) {
            if (url.isBlank() || headers.isEmpty()) return
            synchronized(streamHeaders) {
                streamHeaders[url] = headers
            }
        }

        internal fun resolveEffectiveHeaders(url: String): Map<String, String> {
            val registered = synchronized(streamHeaders) { streamHeaders[url] }
            if (!registered.isNullOrEmpty()) return registered

            return when {
                url.contains("c=ANDROID_VR", ignoreCase = true) -> mapOf("User-Agent" to ANDROID_VR_UA)
                url.contains("c=ANDROID", ignoreCase = true) -> mapOf("User-Agent" to ANDROID_UA)
                url.contains("c=IOS", ignoreCase = true) -> mapOf("User-Agent" to IOS_UA)
                url.contains("c=VISIONOS", ignoreCase = true) -> mapOf("User-Agent" to VISIONOS_UA)
                url.contains("c=WEB", ignoreCase = true) ||
                    url.contains("c=TVHTML5", ignoreCase = true) ||
                    url.contains("c=MWEB", ignoreCase = true) -> mapOf(
                    "User-Agent" to DEFAULT_WEB_UA,
                    "Origin" to "https://www.youtube.com",
                    "Referer" to "https://www.youtube.com/",
                )
                else -> mapOf("User-Agent" to DEFAULT_WEB_UA)
            }
        }
    }
}
