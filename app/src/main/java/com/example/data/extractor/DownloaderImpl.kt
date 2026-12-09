package com.example.data.extractor

import android.webkit.CookieManager
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

class DownloaderImpl private constructor(
    private val client: OkHttpClient
) : Downloader() {

    @Throws(IOException::class, ReCaptchaException::class)
    override fun execute(request: Request): Response {
        val httpMethod = request.httpMethod()
        val url = request.url()
        val headers = request.headers()
        val dataToSend = request.dataToSend()

        val requestBody = when {
            dataToSend != null -> dataToSend.toRequestBody(null)
            httpMethod.equals("POST", ignoreCase = true) ||
                httpMethod.equals("PUT", ignoreCase = true) -> ByteArray(0).toRequestBody(null)
            else -> null
        }

        val builder = okhttp3.Request.Builder()
            .method(httpMethod, requestBody)
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "en-US,en;q=0.9")

        headers.forEach { (headerName, headerValues) ->
            if (headerValues.isNotEmpty()) {
                builder.removeHeader(headerName)
                headerValues.forEach { value ->
                    builder.addHeader(headerName, value)
                }
            }
        }

        val hasCookieHeader = headers.keys.any { it.equals("Cookie", ignoreCase = true) }
        if (!hasCookieHeader && isYouTubeDomain(url)) {
            val webViewCookies = getYouTubeWebViewCookies(url)
            if (!webViewCookies.isNullOrBlank()) {
                builder.addHeader("Cookie", webViewCookies)
            }
        }

        val okResponse = client.newCall(builder.build()).execute()
        if (okResponse.code == 429) {
            okResponse.close()
            throw ReCaptchaException("Rate limited by YouTube (HTTP 429)", url)
        }

        val responseBody = okResponse.body?.string() ?: ""
        val responseHeaders: MutableMap<String, MutableList<String>> =
            okResponse.headers.toMultimap()
                .mapValues { (_, values) -> values.toMutableList() }
                .toMutableMap()
        val latestUrl = okResponse.request.url.toString()
        val message = okResponse.message
        okResponse.close()

        return Response(
            okResponse.code,
            message,
            responseHeaders,
            responseBody,
            latestUrl
        )
    }

    private fun isYouTubeDomain(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("youtube.com") ||
            lower.contains("youtu.be") ||
            lower.contains("googlevideo.com")
    }

    companion object {
        // FluxTube Desktop Chrome UA for NewPipe Innertube / web extraction
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

        // FluxTube Mobile Chrome UA for Media3 ExoPlayer googlevideo streaming
        const val EXOPLAYER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/124.0.0.0 Mobile Safari/537.36"

        // FluxTube Android YouTube client UA for parallel chunked offline downloads
        const val DOWNLOAD_USER_AGENT =
            "com.google.android.youtube/19.02.39 (Linux; U; Android 14) gzip"

        private const val CPN_ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        private val secureRandom = SecureRandom()

        @Volatile
        private var instance: DownloaderImpl? = null

        @Volatile
        private var fallbackClient: OkHttpClient? = null

        @Volatile
        private var downloadClient: OkHttpClient? = null

        fun getInstance(): DownloaderImpl {
            return instance ?: synchronized(this) {
                instance ?: run {
                    val client = OkHttpClient.Builder()
                        .connectTimeout(25, TimeUnit.SECONDS)
                        .readTimeout(30, TimeUnit.SECONDS)
                        .writeTimeout(25, TimeUnit.SECONDS)
                        .followRedirects(true)
                        .followSslRedirects(true)
                        .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
                        .build()
                    DownloaderImpl(client).also { instance = it }
                }
            }
        }

        fun getFallbackHttpClient(): OkHttpClient {
            return fallbackClient ?: synchronized(this) {
                fallbackClient ?: OkHttpClient.Builder()
                    .readTimeout(10, TimeUnit.SECONDS)
                    .connectTimeout(7, TimeUnit.SECONDS)
                    .followRedirects(true)
                    .followSslRedirects(true)
                    .build()
                    .also { fallbackClient = it }
            }
        }

        fun getDownloadHttpClient(): OkHttpClient {
            return downloadClient ?: synchronized(this) {
                downloadClient ?: OkHttpClient.Builder()
                    .connectTimeout(20, TimeUnit.SECONDS)
                    .readTimeout(45, TimeUnit.SECONDS)
                    .followRedirects(true)
                    .followSslRedirects(true)
                    .connectionPool(ConnectionPool(32, 5, TimeUnit.MINUTES))
                    .build()
                    .also { downloadClient = it }
            }
        }

        fun generateContentPlaybackNonce(length: Int = 16): String {
            val sb = StringBuilder(length)
            repeat(length) {
                sb.append(CPN_ALPHABET[secureRandom.nextInt(CPN_ALPHABET.length)])
            }
            return sb.toString()
        }

        /**
         * FluxTube anti-throttle enhancement for googlevideo.com stream URLs:
         * Appends `ratebypass=yes` and a cryptographic 16-char `cpn` playback nonce
         * when missing to prevent single-connection bandwidth throttling.
         */
        fun enhanceStreamUrl(rawUrl: String?, sharedCpn: String? = null): String {
            val url = rawUrl?.trim().orEmpty()
            if (url.isBlank() || !url.contains("googlevideo.com", ignoreCase = true)) {
                return url
            }
            var enhanced = url
            val separator = if (enhanced.contains("?")) "&" else "?"
            val extraParams = mutableListOf<String>()
            if (!enhanced.contains("ratebypass=")) {
                extraParams += "ratebypass=yes"
            }
            if (!enhanced.contains("cpn=")) {
                val cpn = sharedCpn ?: generateContentPlaybackNonce()
                extraParams += "cpn=$cpn"
            }
            if (extraParams.isNotEmpty()) {
                enhanced = enhanced + separator + extraParams.joinToString("&")
            }
            return enhanced
        }

        fun getYouTubeWebViewCookies(url: String = "https://www.youtube.com"): String? {
            return runCatching {
                val manager = CookieManager.getInstance()
                manager.getCookie(url)
                    ?.takeIf { it.isNotBlank() }
                    ?: manager.getCookie("https://www.youtube.com")
            }.getOrNull()
        }
    }
}
