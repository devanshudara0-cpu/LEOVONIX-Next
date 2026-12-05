package com.leovonix.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Dns
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.dnsoverhttps.DnsOverHttps
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class HttpResult(
    val code: Int,
    val body: String,
    val finalUrl: String,
    val headers: Map<String, String> = emptyMap()
) {
    val contentType: String
        get() = headers.entries.firstOrNull { it.key.equals("Content-Type", true) }?.value.orEmpty()
}

object Network {
    /** Settings toggles (read by the framework client builder + search). */
    @Volatile
    var bypassCloudflareEnabled = false

    @Volatile
    var hideDeadResults = false

    /** Provider ids that failed/timed out this session (for "Hide dead results"). */
    val deadProviders: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    // Resume-Everywhere QR handoff: set on scan, consumed by the player for the initial seek.
    @Volatile
    var resumeMediaId: String? = null

    @Volatile
    var resumePositionMs: Long = 0L

    const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private const val MAX_RETRIES = 1 // retry
    private const val BASE_DELAY_MS = 400L

    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()

    val sessionCookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            if (cookies.isEmpty()) return
            val host = url.host.lowercase()
            val now = System.currentTimeMillis()
            val list = cookieStore.getOrPut(host) { mutableListOf() }
            synchronized(list) {
                list.removeAll { it.expiresAt < now }
                for (c in cookies) {
                    list.removeAll { it.name == c.name && it.domain == c.domain && it.path == c.path }
                    if (c.value.isNotEmpty() && c.expiresAt >= now) {
                        list.add(c)
                    }
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val host = url.host.lowercase()
            val now = System.currentTimeMillis()
            val matched = mutableListOf<Cookie>()
            for ((storedHost, list) in cookieStore) {
                if (host == storedHost || host.endsWith(".$storedHost") || storedHost.endsWith(".$host")) {
                    synchronized(list) {
                        list.removeAll { it.expiresAt < now }
                        for (c in list) {
                            if (c.matches(url) || host == storedHost || host.endsWith(".${c.domain.trimStart('.')}")) {
                                matched.add(c)
                            }
                        }
                    }
                }
            }
            return matched.distinctBy { "${it.name}=${it.domain}" }
        }
    }

    private val bootstrapClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .connectionPool(ConnectionPool(2, 2, TimeUnit.MINUTES))
        .build()

    private val dohResolver: Dns? = runCatching {
        DnsOverHttps.Builder()
            .client(bootstrapClient)
            .url("https://cloudflare-dns.com/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                InetAddress.getByName("1.1.1.1"),
                InetAddress.getByName("1.0.0.1")
            )
            .includeIPv6(false)
            .build()
    }.getOrNull()

    val resilientDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            if (hostname == "localhost" || hostname == "127.0.0.1") {
                return Dns.SYSTEM.lookup(hostname)
            }
            val doh = dohResolver
            if (doh != null) {
                val resolved = runCatching { doh.lookup(hostname) }.getOrNull()
                if (!resolved.isNullOrEmpty()) return resolved
            }
            return try {
                Dns.SYSTEM.lookup(hostname)
            } catch (e: UnknownHostException) {
                throw UnknownHostException("DNS lookup failed for $hostname (DoH & System)").initCause(e) as UnknownHostException
            }
        }
    }

    val client: OkHttpClient = OkHttpClient.Builder()
        .dns(resilientDns)
        .cookieJar(sessionCookieJar)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .connectionPool(ConnectionPool(10, 2, TimeUnit.MINUTES))
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    @Volatile
    private var leoInitialized = false

    fun initLeoClients(context: android.content.Context) {
        if (leoInitialized) return
        synchronized(this) {
            if (leoInitialized) return
            val appCtx = context.applicationContext ?: context
            com.leovonix.core.LeoApp.init(appCtx)
            com.leovonix.core.network.buildDefaultClient(appCtx, false).also { okClient ->
                com.leovonix.core.app.baseClient = okClient
            }
            com.leovonix.core.network.buildDefaultClient(appCtx, true).also { insecureClient ->
                @Suppress("OPT_IN_USAGE")
                com.leovonix.core.insecureApp.baseClient = insecureClient
            }
            runCatching {
                org.schabi.newpipe.extractor.NewPipe.init(
                    com.leovonix.core.network.NewPipeOkHttpDownloader
                )
            }
            leoInitialized = true
        }
    }

    fun playerOkHttpClient(extraInterceptor: okhttp3.Interceptor? = null): OkHttpClient {
        val builder = client.newBuilder()
            .connectTimeout(45, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.SECONDS)
        if (extraInterceptor != null) {
            builder.addInterceptor(extraInterceptor)
        }
        return builder.build()
    }

    fun cookiesForUrl(url: String): String {
        val httpUrl = url.toHttpUrlOrNull() ?: return ""
        return sessionCookieJar.loadForRequest(httpUrl)
            .joinToString("; ") { "${it.name}=${it.value}" }
    }

    /**
     * Follows redirects on a stream URL with a minimal probe (Range 0-0, short timeout) and returns
     * the URL ExoPlayer will actually land on. Resolvers often hand back a redirector link; without
     * this, Referer/Origin/Cookie end up pinned to the wrong host and the real CDN 403s the player.
     * Falls back to the original URL on any failure so a flaky probe never blocks playback.
     */
    suspend fun resolveFinalLocation(url: String, headers: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            val httpUrl = url.toHttpUrlOrNull() ?: return@withContext url
            val request = Request.Builder()
                .url(httpUrl)
                .header("Range", "bytes=0-0")
                .apply {
                    headers.forEach { (k, v) -> if (v.isNotBlank() && !k.equals("Range", ignoreCase = true)) header(k, v) }
                }
                .build()
            val probe = client.newBuilder()
                .callTimeout(8, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .build()
            runCatching {
                probe.newCall(request).execute().use { resp -> resp.request.url.toString() }
            }.getOrDefault(url)
        }

    /**
     * Builds the header set ExoPlayer needs for [finalUrl] without clobbering what the resolver
     * already supplied: User-Agent always present, Referer + a same-origin Origin derived from it,
     * and any session Cookie collected for that host — the combination that keeps CDNs from 403ing
     * a stream link that was only ever tested with a fuller browser-style request.
     */
    fun finalStreamHeaders(finalUrl: String, referer: String?, extraHeaders: Map<String, String> = emptyMap()): Map<String, String> {
        val merged = extraHeaders.filterValues { it.isNotBlank() }.toMutableMap()
        if (merged.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
            merged["User-Agent"] = USER_AGENT
        }
        if (!referer.isNullOrBlank() && merged.keys.none { it.equals("Referer", ignoreCase = true) }) {
            merged["Referer"] = referer
            if (merged.keys.none { it.equals("Origin", ignoreCase = true) }) {
                runCatching {
                    val u = java.net.URI(referer)
                    merged["Origin"] = "${u.scheme}://${u.host}"
                }
            }
        }
        if (merged.keys.none { it.equals("Cookie", ignoreCase = true) }) {
            val cookie = cookiesForUrl(finalUrl)
            if (cookie.isNotBlank()) merged["Cookie"] = cookie
        }
        return merged
    }

    private val streamKindCache = ConcurrentHashMap<String, StreamKind>()

    /**
     * Detects HLS / DASH / progressive for stream URLs without a telling extension by reading the
     * Content-Type and the first bytes of the response (sent with the headers ExoPlayer will use).
     * Returns null when it cannot tell, so the caller keeps its own guess.
     */
    suspend fun sniffStreamKind(url: String, headers: Map<String, String>): StreamKind? =
        withContext(Dispatchers.IO) {
            streamKindCache[url]?.let { return@withContext it }
            val httpUrl = url.toHttpUrlOrNull() ?: return@withContext null
            val request = Request.Builder()
                .url(httpUrl)
                .header("Range", "bytes=0-2047")
                .apply {
                    headers.forEach { (k, v) ->
                        if (v.isNotBlank() && !k.equals("Range", ignoreCase = true)) header(k, v)
                    }
                }
                .build()
            val probe = client.newBuilder()
                .callTimeout(10, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .build()
            val kind = runCatching {
                probe.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val type = resp.header("Content-Type").orEmpty().lowercase()
                    val head = String(resp.peekBody(2048L).bytes(), Charsets.ISO_8859_1)
                    when {
                        head.contains("#EXTM3U") || type.contains("mpegurl") -> StreamKind.M3U8
                        head.contains("<MPD", ignoreCase = true) || type.contains("dash+xml") -> StreamKind.DASH
                        type.startsWith("video/") || type.contains("octet-stream") ||
                            type.contains("matroska") || type.contains("mp4") -> StreamKind.VIDEO
                        else -> null
                    }
                }
            }.getOrNull()
            if (kind != null) streamKindCache[url] = kind
            kind
        }

    suspend fun getText(url: String, headers: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) { getHttpResultWithRetry(url, headers, 0).body }

    suspend fun getHttpResult(url: String, headers: Map<String, String> = emptyMap()): HttpResult =
        withContext(Dispatchers.IO) { getHttpResultWithRetry(url, headers, 0) }

    suspend fun getHttpResultWithRetry(url: String, headers: Map<String, String>, attempt: Int): HttpResult {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,application/json,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
        headers.forEach { (key, value) -> reqBuilder.header(key, value) }

        val call = client.newCall(reqBuilder.build())
        return try {
            call.execute().use { response ->
                val body = response.body?.string().orEmpty()
                val finalUrl = response.request.url.toString()
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code} for $url")
                }
                val respHeaders = mutableMapOf<String, String>()
                for (name in response.headers.names()) {
                    response.header(name)?.let { respHeaders[name] = it }
                }
                HttpResult(response.code, body, finalUrl, respHeaders)
            }
        } catch (e: Exception) {
            if (attempt < MAX_RETRIES) {
                val delayMs = BASE_DELAY_MS * (2L shl attempt) + (Math.random() * 150).toLong()
                delay(delayMs)
                return getHttpResultWithRetry(url, headers, attempt + 1)
            }
            throw e
        }
    }

    suspend fun postJson(url: String, jsonBody: String, headers: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) { postJsonWithRetry(url, jsonBody, headers, 0) }

    suspend fun postJsonWithRetry(url: String, jsonBody: String, headers: Map<String, String>, attempt: Int): String {
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val body = jsonBody.toRequestBody(mediaType)
        val reqBuilder = Request.Builder()
            .url(url)
            .post(body)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json; charset=utf-8")
        headers.forEach { (key, value) -> reqBuilder.header(key, value) }

        val call = client.newCall(reqBuilder.build())
        return try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code} for $url")
                }
                response.body?.string().orEmpty()
            }
        } catch (e: Exception) {
            if (attempt < MAX_RETRIES) {
                val delayMs = BASE_DELAY_MS * (2L shl attempt) + (Math.random() * 150).toLong()
                delay(delayMs)
                return postJsonWithRetry(url, jsonBody, headers, attempt + 1)
            }
            throw e
        }
    }

    suspend fun postForm(url: String, formFields: Map<String, String>, headers: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            val formBuilder = FormBody.Builder()
            formFields.forEach { (k, v) -> formBuilder.add(k, v) }
            val reqBuilder = Request.Builder()
                .url(url)
                .post(formBuilder.build())
                .header("User-Agent", USER_AGENT)
                .header("Accept", "*/*")
            headers.forEach { (k, v) -> reqBuilder.header(k, v) }
            client.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code} for $url")
                }
                response.body?.string().orEmpty()
            }
        }
}