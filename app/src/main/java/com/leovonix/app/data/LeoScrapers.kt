package com.leovonix.app.data

import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

private const val SCRAPER_TAG = "LEOVONIX_Scraper"

/** Diagnostic log for scraper failures: HTTP status (from Network's exception message) or selector misses. */
internal fun scraperLog(provider: String, stage: String, message: String) {
    Log.d(SCRAPER_TAG, "[$provider] $stage: $message")
}

internal object ScraperUtils {
    private val activeDomainCache = ConcurrentHashMap<String, String>()

    fun matchTitleTokens(title: String, query: String): Boolean {
        val qLower = query.lowercase().trim()
        if (qLower.isBlank()) return true
        val cleanTitle = cleanText(title, 300).lowercase()
        if (cleanTitle.contains(qLower)) return true

        val rawTokens = qLower.split(Regex("[^a-z0-9]+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (rawTokens.isEmpty()) return true

        val longTokens = rawTokens.filter { it.length >= 3 || it.all(Char::isDigit) }
        val tokens = if (longTokens.isNotEmpty()) longTokens else rawTokens.filter { it.length >= 2 }
        if (tokens.isEmpty()) return cleanTitle.contains(qLower)

        return if (tokens.size >= 2) {
            tokens.all { token -> cleanTitle.contains(token) }
        } else {
            tokens.any { token -> cleanTitle.contains(token) }
        }
    }

    fun extractPosterUrl(htmlBlock: String, baseUrl: String): String {
        val patterns = listOf(
            Regex("""data-lazy-src="([^"]+)"""", RegexOption.IGNORE_CASE),
            Regex("""data-src="([^"]+)"""", RegexOption.IGNORE_CASE),
            Regex("""data-original="([^"]+)"""", RegexOption.IGNORE_CASE),
            Regex("""data-bg="([^"]+)"""", RegexOption.IGNORE_CASE),
            Regex("""<img[^>]+src="([^"]+)"""", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            for (match in regex.findAll(htmlBlock)) {
                val raw = match.groupValues[1].trim()
                if (raw.isBlank() ||
                    raw.startsWith("data:image", true) ||
                    raw.contains("placeholder", true) ||
                    raw.contains("blank.gif", true) ||
                    raw.endsWith(".svg", true)
                ) continue
                return absoluteUrl(baseUrl, raw)
            }
        }
        return ""
    }

    suspend fun fetchWithMirrors(
        providerKey: String,
        domains: List<String>,
        pathAndQuery: String,
        extraHeaders: Map<String, String> = emptyMap(),
        validator: (String) -> Boolean = { it.length > 200 }
    ): Pair<String, String>? = withContext(Dispatchers.IO) {
        val ordered = buildList {
            activeDomainCache[providerKey]?.let { add(it) }
            domains.forEach { d -> if (d !in this) add(d) }
        }
        for (domain in ordered) {
            val base = domain.trimEnd('/')
            val url = "$base/${pathAndQuery.trimStart('/')}"
            val result = runCatching {
                Network.getHttpResult(
                    url,
                    mapOf("Referer" to "$base/", "Origin" to base) + extraHeaders
                )
            }.onFailure {
                scraperLog(providerKey, "fetch", "mirror $base failed for '$pathAndQuery': ${it.message}")
            }.getOrNull()
            if (result != null && result.body.isNotBlank() && validator(result.body)) {
                val resolvedBase = runCatching {
                    val uri = URI(result.finalUrl)
                    "${uri.scheme}://${uri.authority}"
                }.getOrDefault(base)
                activeDomainCache[providerKey] = resolvedBase
                return@withContext resolvedBase to result.body
            }
        }
        null
    }

    fun qualityScore(snippet: String): String {
        val lower = snippet.lowercase()
        return when {
            "2160p" in lower || "4k" in lower -> "4K"
            "1080p" in lower -> "1080p"
            "720p" in lower -> "720p"
            "480p" in lower -> "480p"
            else -> "1080p"
        }
    }

    fun registerHeaders(
        streamUrl: String,
        referer: String? = null,
        origin: String? = null,
        extra: Map<String, String> = emptyMap()
    ): String {
        val headers = mutableMapOf<String, String>()
        headers["User-Agent"] = Network.USER_AGENT
        if (!referer.isNullOrBlank()) {
            headers["Referer"] = referer
            if (origin.isNullOrBlank()) {
                runCatching {
                    val uri = URI(referer)
                    headers["Origin"] = "${uri.scheme}://${uri.authority}"
                }
            }
        }
        if (!origin.isNullOrBlank()) {
            headers["Origin"] = origin
        }
        val cookie = Network.cookiesForUrl(streamUrl).ifBlank {
            referer?.let { Network.cookiesForUrl(it) }.orEmpty()
        }
        if (cookie.isNotBlank()) {
            headers["Cookie"] = cookie
        }
        extra.forEach { (k, v) ->
            if (v.isNotBlank()) headers[k] = v
        }
        MediaRegistry.putStreamHeaders(streamUrl, headers)
        return streamUrl
    }

    fun isPlayableStreamUrl(url: String): Boolean {
        val lower = url.lowercase().trim()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        val hosterPages = listOf(
            "gdshine.org/s/", "hshare.lol", "mvlink.blog", "boldb.site", "joshapp.blog",
            "hubcloud.", "hubdrive.", "vcloud.", "gdflix.", "driveseed.", "driveleech.",
            "modrefer.in", "modpro.", "ozolinks.", "fxlinks.", "mdrive.", "nexdrive.",
            "hblinks.", "gamerxyt.com/hubcloud.php", "gadgetsweb.", "hdstream4u.", "hcloud.ink"
        )
        if (hosterPages.any { it in lower }) return false
        return lower.contains(".mp4") ||
            lower.contains(".mkv") ||
            lower.contains(".m3u8") ||
            lower.contains(".mpd") ||
            lower.contains(".webm") ||
            lower.contains(".ts") ||
            lower.contains("workers.dev") ||
            lower.contains("r2.cloudflarestorage.com") ||
            lower.contains("r2.dev/") ||
            lower.contains("pixeldrain.com/api/file") ||
            lower.contains("googlevideo.com") ||
            lower.contains("/playlist/") ||
            lower.contains("/hls/") ||
            lower.contains("master.txt") ||
            lower.contains("token=")
    }

    fun extractQualityLinks(html: String, baseUrl: String, linkRegex: Regex): List<Pair<String, String>> {
        val list = mutableListOf<Pair<String, String>>()
        for (m in linkRegex.findAll(html)) {
            val rawUrl = m.groupValues[1].replace("&amp;", "&").trim()
            if (rawUrl.isBlank()) continue
            val url = absoluteUrl(baseUrl, rawUrl)
            val start = maxOf(0, m.range.first - 320)
            val end = minOf(html.length, m.range.last + 120)
            val snippet = html.substring(start, end)
            list += qualityScore(snippet) to url
        }
        return list.distinctBy { it.second }
    }

    fun orderCandidatesByQuality(
        linksWithSnippets: List<Pair<String, String>>,
        preferredQuality: String
    ): List<String> {
        if (linksWithSnippets.isEmpty()) return emptyList()
        val targetH = when {
            preferredQuality.contains("4k", true) || preferredQuality.contains("2160", true) -> 2160
            preferredQuality.contains("1080", true) -> 1080
            preferredQuality.contains("720", true) -> 720
            preferredQuality.contains("480", true) -> 480
            else -> 1080
        }
        fun heightOf(snippet: String): Int {
            Regex("""(2160|1080|720|480)\s*p?""", RegexOption.IGNORE_CASE).find(snippet)
                ?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
            if (snippet.contains("4k", true)) return 2160
            return 0
        }
        // Exact match first, then closest BELOW/equal (never silently the heaviest), then above.
        return linksWithSnippets
            .distinctBy { it.second }
            .sortedBy { (_, snippet) ->
                val h = heightOf(snippet)
                when {
                    h == targetH -> 0
                    h in 1..targetH -> 1 + (targetH - h)
                    h > targetH -> 1000 + (h - targetH)
                    else -> 2000
                }
            }
            .map { it.second }
    }

    fun unpackDeanEdwards(html: String): String {
        val packerRegex = Regex(
            """eval\(function\(p,a,c,k,e,[dr]\)\{[\s\S]*?\}\('([\s\S]*?)',\s*(\d+),\s*(\d+),\s*'([^']*)'\.split\('\|'\)"""
        )
        val sb = StringBuilder()
        for (m in packerRegex.findAll(html)) {
            runCatching {
                val p = m.groupValues[1]
                val a = m.groupValues[2].toInt()
                val c = m.groupValues[3].toInt()
                val k = m.groupValues[4].split('|')
                fun baseN(num: Int, radix: Int): String {
                    val chars = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
                    if (num == 0) return "0"
                    var n = num
                    val res = StringBuilder()
                    while (n > 0) {
                        res.append(chars[n % radix])
                        n /= radix
                    }
                    return res.reverse().toString()
                }
                val dict = HashMap<String, String>(c)
                for (i in 0 until c) {
                    val key = baseN(i, a)
                    val value = k.getOrNull(i)?.takeIf { it.isNotBlank() } ?: key
                    dict[key] = value
                }
                val decoded = Regex("""\b\w+\b""").replace(p) { token ->
                    dict[token.value] ?: token.value
                }
                sb.append(decoded).append('\n')
            }
        }
        return sb.toString()
    }

    fun extractDirectVideoFromHtml(html: String, baseUrl: String, referer: String): String? {
        val combined = html + "\n" + unpackDeanEdwards(html)

        Regex("""https?://[^"'\s<>]+\.r2\.cloudflarestorage\.com/[^"'\s<>]+""").find(combined)?.value?.let {
            return registerHeaders(it.replace("&amp;", "&"), referer)
        }
        Regex("""https?://[^\s"'<>]*\.r2\.dev/[^"'\s<>]+""").find(combined)?.value?.let {
            return registerHeaders(it.replace("&amp;", "&"), referer)
        }
        Regex("""https?://[^\s"'<>]*workers\.dev/\?[^"'\s<>]+""").find(combined)?.value?.let {
            return registerHeaders(it.replace("&amp;", "&"), referer)
        }
        Regex("""https?://[^\s"'<>]*workers\.dev/[^"'\s<>]+""").find(combined)?.value?.let {
            return registerHeaders(it.replace("&amp;", "&"), referer)
        }
        Regex("""https?://pixeldrain\.(?:com|dev)/api/file/[a-zA-Z0-9]+[^"'\s<>]*""").find(combined)?.value?.let {
            return registerHeaders(it.replace("&amp;", "&"), referer)
        }
        Regex("""https?://pixeldrain\.(?:com|dev)/u/([a-zA-Z0-9]+)""").find(combined)?.groupValues?.get(1)?.let { id ->
            return registerHeaders("https://pixeldrain.com/api/file/$id", "https://pixeldrain.com/")
        }

        val sourcePatterns = listOf(
            Regex("""(?:file|source|src|url)\s*[:=]\s*["']([^"']+\.(?:m3u8|mp4|mkv|mpd|webm|ts)(?:\?[^"']*)?)["']""", RegexOption.IGNORE_CASE),
            Regex("""<source[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<video[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        )
        for (regex in sourcePatterns) {
            for (m in regex.findAll(combined)) {
                val raw = m.groupValues[1].replace("\\/", "/").replace("&amp;", "&").trim()
                if (raw.isBlank() || raw.contains("trailer", true) || raw.endsWith(".jpg", true) || raw.endsWith(".png", true)) continue
                val abs = absoluteUrl(baseUrl, raw)
                if (abs.startsWith("http", true)) {
                    return registerHeaders(abs, referer)
                }
            }
        }

        val mediaRegex = Regex("""https?://[^"'\s<>]+\.(?:m3u8|mp4|mkv|mpd|webm)(?:\?[^"'\s<>]*)?""", RegexOption.IGNORE_CASE)
        for (m in mediaRegex.findAll(combined)) {
            val raw = m.value.replace("\\/", "/").replace("&amp;", "&")
            if (raw.contains("sample", true) || raw.contains("trailer", true) || raw.contains("preview", true)) continue
            return registerHeaders(raw, referer)
        }
        return null
    }

    suspend fun resolveGdshine(gdshineUrl: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val shortId = gdshineUrl.trimEnd('/').substringAfterLast('/')
            val infoJsonStr = Network.getText(
                "https://gdshine.org/api/files/s/$shortId",
                mapOf("Referer" to gdshineUrl)
            )
            val fileId = Regex(""""id"\s*:\s*"([^"]+)"""").find(infoJsonStr)?.groupValues?.get(1) ?: return@runCatching null
            val workerJsonStr = Network.postJson(
                "https://gdshine.org/api/downloads/$fileId/via-worker",
                "{}",
                mapOf("Referer" to gdshineUrl, "Origin" to "https://gdshine.org")
            )
            val copyUrl = Regex(""""copyUrl"\s*:\s*"([^"]+)"""").find(workerJsonStr)?.groupValues?.get(1)
                ?: Regex(""""streamUrl"\s*:\s*"([^"]+)"""").find(workerJsonStr)?.groupValues?.get(1)
                ?: Regex(""""url"\s*:\s*"([^"]+)"""").find(workerJsonStr)?.groupValues?.get(1)
            copyUrl?.replace("\\/", "/")?.let { registerHeaders(it, "https://gdshine.org/") }
        }.getOrNull()
    }

    private suspend fun resolveGoFile(goFileUrl: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val contentId = goFileUrl.trimEnd('/').substringAfterLast('/')
            val accJson = Network.postJson("https://api.gofile.io/accounts", "{}")
            val token = JSONObject(accJson).optJSONObject("data")?.optString("token").orEmpty()
            if (token.isBlank()) return@runCatching null
            val contentJson = Network.getText(
                "https://api.gofile.io/contents/$contentId?wt=4fd6sg89d7s6",
                mapOf("Authorization" to "Bearer $token")
            )
            val data = JSONObject(contentJson).optJSONObject("data") ?: return@runCatching null
            val children = data.optJSONObject("children") ?: return@runCatching null
            val keys = children.keys()
            while (keys.hasNext()) {
                val child = children.optJSONObject(keys.next()) ?: continue
                val link = child.optString("link").trim()
                if (link.startsWith("http", true)) {
                    return@runCatching registerHeaders(
                        link,
                        referer = "https://gofile.io/",
                        extra = mapOf("Cookie" to "accountToken=$token")
                    )
                }
            }
            null
        }.getOrNull()
    }

    suspend fun resolveUniversalHost(
        rawUrl: String,
        referer: String,
        preferredQuality: String = "1080p",
        depth: Int = 0
    ): String? = withContext(Dispatchers.IO) {
        if (depth > 5) return@withContext null
        val url = rawUrl.replace("&amp;", "&").trim()
        if (!url.startsWith("http", true)) return@withContext null

        if (isPlayableStreamUrl(url)) {
            return@withContext registerHeaders(url, referer)
        }

        val lower = url.lowercase()

        if ("modrefer.in" in lower && "url=" in lower) {
            val encoded = url.substringAfter("url=").substringBefore("&")
            val decoded = runCatching {
                val urlDecoded = URLDecoder.decode(encoded, "UTF-8")
                String(Base64.decode(urlDecoded, Base64.DEFAULT), Charsets.UTF_8).trim()
            }.getOrNull()
            if (!decoded.isNullOrBlank() && decoded.startsWith("http", true)) {
                return@withContext resolveUniversalHost(decoded, url, preferredQuality, depth + 1)
            }
        }

        if ("gdshine.org/s/" in lower) {
            resolveGdshine(url)?.let { return@withContext it }
        }
        if ("gofile.io/d/" in lower) {
            resolveGoFile(url)?.let { return@withContext it }
        }
        if ("pixeldrain." in lower && "/u/" in lower) {
            val id = url.substringAfter("/u/").substringBefore("?").substringBefore("/")
            if (id.isNotBlank()) {
                return@withContext registerHeaders("https://pixeldrain.com/api/file/$id", "https://pixeldrain.com/")
            }
        }

        val res = runCatching {
            Network.getHttpResult(url, mapOf("Referer" to referer))
        }.getOrNull() ?: return@withContext null

        if (res.finalUrl != url && isPlayableStreamUrl(res.finalUrl)) {
            return@withContext registerHeaders(res.finalUrl, url)
        }
        if (res.contentType.contains("video/", true) ||
            res.contentType.contains("mpegurl", true) ||
            res.contentType.contains("dash+xml", true)
        ) {
            return@withContext registerHeaders(res.finalUrl, referer)
        }

        val html = res.body
        val baseUri = runCatching {
            val u = URI(res.finalUrl)
            "${u.scheme}://${u.authority}"
        }.getOrDefault(url)

        extractDirectVideoFromHtml(html, baseUri, res.finalUrl)?.let { return@withContext it }

        val jsRedirect = Regex("""(?:window\.location(?:\.href)?|location\.replace|var\s+url)\s*(?:=|\()\s*["']([^"']+)["']""")
            .find(html)?.groupValues?.get(1)
            ?: Regex("""<meta[^>]+http-equiv=["']refresh["'][^>]+content=["'][^"']*url=([^"'\s>]+)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.get(1)
        if (!jsRedirect.isNullOrBlank() && (jsRedirect.startsWith("http", true) || jsRedirect.startsWith("/"))) {
            val nextUrl = absoluteUrl(res.finalUrl, jsRedirect)
            if (nextUrl != url && nextUrl != res.finalUrl) {
                resolveUniversalHost(nextUrl, res.finalUrl, preferredQuality, depth + 1)?.let { return@withContext it }
            }
        }

        // Try all GamerXYT / hcloud intermediate links on the page
        val intermediateMatches = (
            Regex("""https?://gamerxyt\.com/hubcloud\.php\?[^"'\s<>]+""").findAll(html).map { it.value } +
            Regex("""href=["']([^"']*hcloud\.ink/redirect\.php\?url=[^"']+)["']""").findAll(html).map { absoluteUrl(res.finalUrl, it.groupValues[1]) }
        ).distinct().take(5).toList()
        for (inter in intermediateMatches) {
            resolveUniversalHost(inter, res.finalUrl, preferredQuality, depth + 1)?.let { return@withContext it }
        }

        // Direct CDN worker/hubcdn/fsl/gpdl buttons
        val directBtnRegex = Regex("""href=["']([^"']*(?:fsl\.|hubcdn\.|gpdl\.|workers\.dev|r2\.cloudflarestorage|r2\.dev|pixeldrain\.|googleusercontent)[^"']*)["']""", RegexOption.IGNORE_CASE)
        for (m in directBtnRegex.findAll(html)) {
            val cand = absoluteUrl(res.finalUrl, m.groupValues[1].replace("&amp;", "&"))
            if (cand != url && cand != res.finalUrl && cand.startsWith("http", true)) {
                return@withContext registerHeaders(cand, res.finalUrl)
            }
        }

        // Collect all multi-hoster buttons (HubCloud / Driveseed / GDFlix / HShare / BoldB / FastDL / GoFile) and try up to 5 sequentially
        val hostButtonRegex = Regex(
            """href=["']([^"']*(?:/zfile/|/wfile/|instant[^"']*|hubcloud\.|vcloud\.|hubdrive\.|gdflix\.|gdshine\.|fastdl\.|driveseed\.|driveleech\.|pixeldrain\.|gofile\.io|hshare\.lol|boldb\.site|ozolinks\.|fxlinks\.|modpro\.)[^"']*)["']""",
            RegexOption.IGNORE_CASE
        )
        val hostCandidates = hostButtonRegex.findAll(html)
            .map { absoluteUrl(res.finalUrl, it.groupValues[1].replace("&amp;", "&")) }
            .distinct()
            .filter { it != url && it != res.finalUrl }
            .take(5)
            .toList()
        for (cand in hostCandidates) {
            resolveUniversalHost(cand, res.finalUrl, preferredQuality, depth + 1)?.let { return@withContext it }
        }

        // Generic iframe embed fallback
        val iframeRegex = Regex("""<iframe[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        for (m in iframeRegex.findAll(html).take(3)) {
            val iframeSrc = absoluteUrl(res.finalUrl, m.groupValues[1])
            if (iframeSrc.contains("youtube", true) || iframeSrc.contains("recaptcha", true) || iframeSrc.contains("disqus", true)) continue
            if (iframeSrc != url && iframeSrc != res.finalUrl) {
                resolveUniversalHost(iframeSrc, res.finalUrl, preferredQuality, depth + 1)?.let { return@withContext it }
            }
        }

        null
    }
}

// =========================================================================
// 1. HINDMOVIEZ
// =========================================================================
object HindMoviezScraper {
    private val mirrors = listOf(
        "https://v5.hindmovie.im",
        "https://hindmoviez.wtf",
        "https://hindmoviez.day",
        "https://hindmovie.im",
        "https://v4.hindmovie.im"
    )
    var domain: String = mirrors.first()

    suspend fun home(): List<Media> = search("", bypassFilter = true)

    suspend fun search(query: String, bypassFilter: Boolean = false): List<Media> = withContext(Dispatchers.IO) {
        val path = if (query.isBlank()) "" else "?s=${URLEncoder.encode(query, "UTF-8")}"
        val (activeBase, html) = ScraperUtils.fetchWithMirrors("hindmoviez", mirrors, path) {
            it.contains("<article", ignoreCase = true) || it.contains("entry-title", ignoreCase = true)
        } ?: return@withContext emptyList()
        domain = activeBase

        val articles = Regex("""<article[^>]*>[\s\S]*?</article>""").findAll(html).toList()
        val list = mutableListOf<Media>()

        for (art in articles) {
            val content = art.value
            val rawLink = Regex("""<a[^>]+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
            val link = absoluteUrl(activeBase, rawLink)
            val titleMatch = Regex("""aria-label="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: Regex("""class="entry-title-link"[^>]*>([^<]+)</a>""").find(content)?.groupValues?.get(1)
                ?: Regex("""<h[23][^>]*>[\s\S]*?<a[^>]*>([^<]+)</a>""").find(content)?.groupValues?.get(1)
                ?: Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: continue

            val cleanTitle = cleanText(titleMatch, 140)
            if (!bypassFilter && !ScraperUtils.matchTitleTokens(cleanTitle, query)) continue

            val img = ScraperUtils.extractPosterUrl(content, activeBase)
            val isSeries = cleanTitle.contains("Season", true) || cleanTitle.contains("Series", true) || link.contains("season", true)
            list += Media(
                id = "hindmoviez:${link.hashCode()}",
                title = cleanTitle,
                year = parseYear(cleanTitle),
                rating = 8.0,
                durationMinutes = 0,
                genres = if (isSeries) listOf("Web Series", "Hindi") else listOf("Hindi", "Movies"),
                synopsis = "Stream directly from HindMoviez server.",
                posterUrl = img,
                backdropUrl = img,
                videoUrl = "",
                source = "HindMoviez",
                providerId = "hindmoviez",
                providerItemId = link,
                isSeries = isSeries
            )
        }
        list.distinctBy { it.providerItemId }
    }

    private val seasonLinksCache = ConcurrentHashMap<String, Map<Int, List<String>>>()

    suspend fun loadEpisodes(pageUrl: String): List<Season> = withContext(Dispatchers.IO) {
        runCatching {
            val html = Network.getText(pageUrl, mapOf("Referer" to "$domain/"))
            val seasonMvMap = mutableMapOf<Int, MutableList<String>>()

            val sections = html.split(Regex("(?i)<h[2-4][^>]*>"))
            for (sec in sections) {
                val heading = sec.substringBefore("</").lowercase()
                val sNum = Regex("""season\s*0*(\d+)""").find(heading)?.groupValues?.get(1)?.toIntOrNull()
                if (sNum != null) {
                    val links = Regex("""href="([^"]*(?:mvlink\.blog/(?:web/)?\d+|episode\.joshapp\.blog/\d+|joshapp\.blog/\d+))"""")
                        .findAll(sec).map { absoluteUrl(pageUrl, it.groupValues[1]) }.toList()
                    if (links.isNotEmpty()) {
                        seasonMvMap.getOrPut(sNum) { mutableListOf() }.addAll(links)
                    }
                }
            }

            if (seasonMvMap.isEmpty()) {
                val mvlinks = Regex("""href="([^"]*(?:mvlink\.blog/(?:web/)?\d+))"""").findAll(html).map { absoluteUrl(pageUrl, it.groupValues[1]) }.toList()
                val joshLinks = Regex("""href="([^"]*(?:episode\.joshapp\.blog/\d+|joshapp\.blog/\d+))"""").findAll(html).map { absoluteUrl(pageUrl, it.groupValues[1]) }.toList()
                if (mvlinks.isNotEmpty()) seasonMvMap[1] = mvlinks.toMutableList()
                else if (joshLinks.isNotEmpty()) seasonMvMap[1] = joshLinks.toMutableList()
            }

            if (seasonMvMap.isEmpty()) return@withContext emptyList()
            seasonLinksCache[pageUrl] = seasonMvMap

            val availableSeasonNumbers = seasonMvMap.keys.sorted()
            val initialSeasonNum = availableSeasonNumbers.first()
            val initialEpisodes = fetchEpisodesForSeason(pageUrl, initialSeasonNum, seasonMvMap[initialSeasonNum].orEmpty())

            availableSeasonNumbers.map { sNum ->
                val eps = if (sNum == initialSeasonNum) initialEpisodes else emptyList()
                Season(seasonNumber = sNum, title = "Season $sNum", episodes = eps)
            }
        }.getOrDefault(emptyList())
    }

    suspend fun loadSeasonEpisodes(pageUrl: String, targetSeason: Int): List<Episode> = withContext(Dispatchers.IO) {
        val cachedMap = seasonLinksCache[pageUrl] ?: runCatching {
            loadEpisodes(pageUrl)
            seasonLinksCache[pageUrl]
        }.getOrNull() ?: emptyMap()

        val links = cachedMap[targetSeason].orEmpty()
        if (links.isEmpty()) return@withContext emptyList()
        fetchEpisodesForSeason(pageUrl, targetSeason, links)
    }

    private suspend fun fetchEpisodesForSeason(pageUrl: String, seasonNum: Int, links: List<String>): List<Episode> {
        val episodes = mutableListOf<Episode>()
        val targetLink = links.firstOrNull { it.contains("1080p", ignoreCase = true) }
            ?: links.lastOrNull()
            ?: links.firstOrNull()
            ?: return emptyList()

        val html = runCatching { Network.getText(targetLink, mapOf("Referer" to pageUrl)) }.getOrNull() ?: return emptyList()
        val epRegex = if (targetLink.contains("joshapp", true)) {
            Regex("""<a[^>]+href="([^"]*boldb\.site/\?id=[^"]+)"[^>]*>([\s\S]*?)</a>""")
        } else {
            Regex("""<a[^>]+href="([^"]*hshare\.lol/\?id=[^"]+)"[^>]*>([\s\S]*?)</a>""")
        }
        var num = 1
        for (m in epRegex.findAll(html)) {
            val link = absoluteUrl(targetLink, m.groupValues[1])
            val txt = cleanText(m.groupValues[2], 100)
            if (txt.contains("batch", true) || txt.contains("zip", true) || txt.contains("pack", true)) continue
            val epNum = Regex("""(?:Episode|EP|E)\s*0*(\d+)""", RegexOption.IGNORE_CASE).find(txt)?.groupValues?.get(1)?.toIntOrNull()
                ?: Regex("""\.S\d+E0*(\d+)""", RegexOption.IGNORE_CASE).find(link)?.groupValues?.get(1)?.toIntOrNull()
                ?: num
            episodes += Episode(
                id = "ep:$seasonNum:$epNum:${link.hashCode()}",
                episodeNumber = epNum,
                seasonNumber = seasonNum,
                title = "Episode $epNum" + if (txt.isNotBlank() && !txt.equals("Episode $epNum", true)) " - $txt" else "",
                data = link
            )
            num++
        }
        return episodes.distinctBy { it.episodeNumber }.sortedBy { it.episodeNumber }
    }

    suspend fun resolveStream(pageUrl: String, preferredQuality: String = "1080p"): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = absoluteUrl(domain, pageUrl)
            if (url.contains("boldb.site", true) || url.contains("hshare.lol", true) || url.contains("gdshine.org", true)) {
                ScraperUtils.resolveUniversalHost(url, "$domain/", preferredQuality)?.let { return@runCatching it }
            }

            val postHtml = Network.getText(url, mapOf("Referer" to "$domain/"))

            // 1. Try ALL mvlink.blog hubs across preferred qualities (up to 5 candidates)
            val mvCandidates = ScraperUtils.orderCandidatesByQuality(
                ScraperUtils.extractQualityLinks(postHtml, url, Regex("""href="([^"]*(?:mvlink\.blog/(?:web/)?\d+))"""")),
                preferredQuality
            ).take(5)
            for (mvUrl in mvCandidates) {
                val mvHtml = runCatching { Network.getText(mvUrl, mapOf("Referer" to url)) }.getOrNull() ?: continue
                val hshares = ScraperUtils.orderCandidatesByQuality(
                    ScraperUtils.extractQualityLinks(mvHtml, mvUrl, Regex("""href="([^"]*hshare\.lol/\?id=[^"]+)"""")),
                    preferredQuality
                ).take(5)
                for (hs in hshares) {
                    ScraperUtils.resolveUniversalHost(hs, mvUrl, preferredQuality)?.let { return@runCatching it }
                }
                ScraperUtils.resolveUniversalHost(mvUrl, url, preferredQuality)?.let { return@runCatching it }
            }

            // 2. Try ALL joshapp.blog hubs across preferred qualities (up to 5 candidates)
            val joshCandidates = ScraperUtils.orderCandidatesByQuality(
                ScraperUtils.extractQualityLinks(postHtml, url, Regex("""href="([^"]*(?:links\.joshapp\.blog/\d+|joshapp\.blog/\d+))"""")),
                preferredQuality
            ).take(5)
            for (joshUrl in joshCandidates) {
                val joshHtml = runCatching { Network.getText(joshUrl, mapOf("Referer" to url)) }.getOrNull() ?: continue
                val boldLinks = (
                    Regex("""https?://boldb\.site/\?id=[^"'\s<>]+""").findAll(joshHtml).map { it.value } +
                    Regex("""https?://gdshine\.org/s/[a-zA-Z0-9_-]+""").findAll(joshHtml).map { it.value }
                ).distinct().take(5).toList()
                for (bLink in boldLinks) {
                    ScraperUtils.resolveUniversalHost(bLink, joshUrl, preferredQuality)?.let { return@runCatching it }
                }
            }

            // 3. Fallback: try any hubcloud/vcloud/hubdrive/direct candidates on the post page (up to 5)
            val otherCandidates = ScraperUtils.orderCandidatesByQuality(
                ScraperUtils.extractQualityLinks(
                    postHtml,
                    url,
                    Regex("""href="([^"]*(?:hubcloud\.|vcloud\.|hubdrive\.|gdflix\.|driveseed\.|workers\.dev|pixeldrain\.)[^"]*)"""", RegexOption.IGNORE_CASE)
                ),
                preferredQuality
            ).take(5)
            for (cand in otherCandidates) {
                ScraperUtils.resolveUniversalHost(cand, url, preferredQuality)?.let { return@runCatching it }
            }

            ScraperUtils.extractDirectVideoFromHtml(postHtml, url, url)
        }.onFailure { scraperLog("hindmoviez", "resolve", "failed for $pageUrl: ${it.message}") }
            .getOrNull()
    }
}

// =========================================================================
// 2. HDHUB4U
// =========================================================================
object HDHub4uScraper {
    private val mirrors = listOf(
        "https://hdhub4u.hot",
        "https://hdhub4u.tv",
        "https://hdhub4u.rehab",
        "https://hdhub4u.supply",
        "https://hdhub4u.football",
        "https://hdhub4u.ink",
        "https://hdhub4u.mx"
    )
    var domain: String = mirrors.first()

    suspend fun home(): List<Media> = search("", bypassFilter = true)

    suspend fun search(query: String, bypassFilter: Boolean = false): List<Media> = withContext(Dispatchers.IO) {
        val path = if (query.isBlank()) "" else "?s=${URLEncoder.encode(query, "UTF-8")}"
        val (activeBase, html) = ScraperUtils.fetchWithMirrors("hdhub4u", mirrors, path) {
            it.contains("<figure", true) || it.contains("<article", true) || it.contains("thumb", true)
        } ?: return@withContext emptyList()
        domain = activeBase

        val blocks = Regex("""<figure[\s\S]*?</figure>|<li[^>]*class="[^"]*thumb[^"]*"[^>]*>[\s\S]*?</li>|<article[\s\S]*?</article>""").findAll(html).toList()
        val list = mutableListOf<Media>()

        for (blk in blocks) {
            val content = blk.value
            val linkMatch = Regex("""<a[^>]+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
            val label = Regex("""aria-label="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: Regex("""<figcaption[^>]*>([\s\S]*?)</figcaption>""").find(content)?.groupValues?.get(1)
                ?: Regex("""<p[^>]*>([\s\S]*?)</p>""").find(content)?.groupValues?.get(1)
                ?: Regex("""<h[23][^>]*>[\s\S]*?<a[^>]*>([^<]+)</a>""").find(content)?.groupValues?.get(1)
                ?: continue

            val cleanTitle = cleanText(label.substringBefore("|").substringBefore("[").trim(), 140)
            if (cleanTitle.length < 2) continue
            if (!bypassFilter && !ScraperUtils.matchTitleTokens(label, query)) continue

            val img = ScraperUtils.extractPosterUrl(content, activeBase)
            val fullLink = absoluteUrl(activeBase, linkMatch)
            val isSeries = label.contains("Season", true) || label.contains("Episode", true) || label.contains("Series", true)
            list += Media(
                id = "hdhub4u:${fullLink.hashCode()}",
                title = cleanTitle,
                year = parseYear(label),
                rating = 8.1,
                durationMinutes = 0,
                genres = if (isSeries) listOf("Web Series", "Hindi") else listOf("Bollywood", "4K"),
                synopsis = cleanText(label, 300),
                posterUrl = img,
                backdropUrl = img,
                videoUrl = "",
                source = "HDHub4u",
                providerId = "hdhub4u",
                providerItemId = fullLink,
                isSeries = isSeries
            )
        }
        list.distinctBy { it.providerItemId }
    }

    suspend fun loadEpisodes(pageUrl: String): List<Season> = withContext(Dispatchers.IO) {
        runCatching {
            val html = Network.getText(pageUrl, mapOf("Referer" to "$domain/"))
            val epRegex = Regex("""<a[^>]+href="([^"]*(?:hubcloud\.|hubdrive\.|vcloud\.|hblinks\.|gadgetsweb\.|hdstream4u\.)[^"]*)"[^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
            val episodes = mutableListOf<Episode>()
            var fallbackIndex = 1
            for (m in epRegex.findAll(html)) {
                val link = absoluteUrl(pageUrl, m.groupValues[1])
                val snippetStart = maxOf(0, m.range.first - 120)
                val nearby = cleanText(html.substring(snippetStart, minOf(html.length, m.range.last + 40)), 140)
                val label = cleanText(m.groupValues[2], 80)
                val combined = "$nearby $label"
                val epNum = Regex("""(?:Episode|EP|E)\s*0*(\d+)""", RegexOption.IGNORE_CASE).find(combined)?.groupValues?.get(1)?.toIntOrNull()
                    ?: fallbackIndex
                val sNum = Regex("""(?:Season|S)\s*0*(\d+)""", RegexOption.IGNORE_CASE).find(combined)?.groupValues?.get(1)?.toIntOrNull()
                    ?: 1
                episodes += Episode(
                    id = "hdhub:s${sNum}e${epNum}:${link.hashCode()}",
                    episodeNumber = epNum,
                    seasonNumber = sNum,
                    title = if (label.isNotBlank() && !label.contains("download", true)) label else "Episode $epNum",
                    data = link
                )
                fallbackIndex++
            }
            episodes
                .groupBy { it.seasonNumber }
                .map { (sNum, eps) ->
                    Season(sNum, "Season $sNum", eps.distinctBy { it.episodeNumber }.sortedBy { it.episodeNumber })
                }
                .sortedBy { it.seasonNumber }
        }.getOrDefault(emptyList())
    }

    suspend fun resolveStream(pageUrl: String, preferredQuality: String = "1080p"): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = absoluteUrl(domain, pageUrl)
            if (url.contains("hubcloud", true) || url.contains("hubdrive", true) || url.contains("vcloud", true) || url.contains("hblinks", true) || url.contains("gamerxyt", true)) {
                ScraperUtils.resolveUniversalHost(url, "$domain/", preferredQuality)?.let { return@runCatching it }
            }

            val postHtml = Network.getText(url, mapOf("Referer" to "$domain/"))
            val rawCandidates = ScraperUtils.extractQualityLinks(
                postHtml,
                url,
                Regex("""href="([^"]*(?:hubdrive\.[a-z]+/(?:file|packs)/[^"]+|hubcloud\.[a-z]+/[^"]+|vcloud\.[a-z]+/[^"]+|hblinks\.[a-z]+/[^"]+|hdstream4u\.[a-z]+/[^"]+|gadgetsweb\.[a-z]+/[^"]+|gdflix\.[a-z]+/[^"]+|driveseed\.[a-z]+/[^"]+))"""", RegexOption.IGNORE_CASE)
            )
            val ordered = ScraperUtils.orderCandidatesByQuality(rawCandidates, preferredQuality).take(5)
            for (candidate in ordered) {
                ScraperUtils.resolveUniversalHost(candidate, url, preferredQuality)?.let { return@runCatching it }
            }
            ScraperUtils.extractDirectVideoFromHtml(postHtml, url, url)
        }.onFailure { scraperLog("hdhub4u", "resolve", "failed for $pageUrl: ${it.message}") }
            .getOrNull()
    }

    suspend fun resolveCloudLink(cloudUrl: String, referer: String): String? =
        ScraperUtils.resolveUniversalHost(cloudUrl, referer)
}

// =========================================================================
// 3. VEGAMOVIES
// =========================================================================
object VegaMoviesScraper {
    private val mirrors = listOf(
        "https://vegamovies.fail",
        "https://vegamovies.rs",
        "https://vegamovies.nl",
        "https://vegamovies.ms",
        "https://vegamovies.li",
        "https://vegamovies.skin",
        "https://rogmovies.cfd"
    )
    var domain: String = mirrors.first()

    suspend fun home(): List<Media> = search("", bypassFilter = true)

    suspend fun search(query: String, bypassFilter: Boolean = false): List<Media> = withContext(Dispatchers.IO) {
        val path = if (query.isBlank()) "" else "?s=${URLEncoder.encode(query, "UTF-8")}"
        val (activeBase, html) = ScraperUtils.fetchWithMirrors("vegamovies", mirrors, path) {
            it.contains("<article", true) || it.contains("post-title", true) || it.contains("entry-title", true) || it.contains("blog-item", true)
        } ?: return@withContext emptyList()
        domain = activeBase

        val blocks = Regex("""<article[^>]*>[\s\S]*?</article>|<div[^>]*class="[^"]*(?:blog-item|post-item|inside-article)[^"]*"[^>]*>[\s\S]*?</div>\s*</div>""").findAll(html).toList()
        val list = mutableListOf<Media>()

        for (blk in blocks) {
            val content = blk.value
            val rawLink = Regex("""<a[^>]+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
            val link = absoluteUrl(activeBase, rawLink)
            val titleMatch = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: Regex("""class="entry-title-link"[^>]*>([^<]+)</a>""").find(content)?.groupValues?.get(1)
                ?: Regex("""<h[23][^>]*>[\s\S]*?<a[^>]*>([^<]+)</a>""").find(content)?.groupValues?.get(1)
                ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: continue

            val cleanTitle = cleanText(titleMatch.removePrefix("Download ").trim(), 140)
            if (cleanTitle.length < 2) continue
            if (!bypassFilter && !ScraperUtils.matchTitleTokens(cleanTitle, query)) continue

            val img = ScraperUtils.extractPosterUrl(content, activeBase)
            val isSeries = cleanTitle.contains("Season", true) || cleanTitle.contains("Episode", true) || cleanTitle.contains("Series", true)
            list += Media(
                id = "vegamovies:${link.hashCode()}",
                title = cleanTitle,
                year = parseYear(cleanTitle),
                rating = 8.1,
                durationMinutes = 0,
                genres = if (isSeries) listOf("Web Series", "Hindi") else listOf("Hindi", "Dual Audio"),
                synopsis = "Stream directly from VegaMovies server.",
                posterUrl = img,
                backdropUrl = img,
                videoUrl = "",
                source = "VegaMovies",
                providerId = "vegamovies",
                providerItemId = link,
                isSeries = isSeries
            )
        }
        list.distinctBy { it.providerItemId }
    }

    suspend fun loadEpisodes(pageUrl: String): List<Season> = withContext(Dispatchers.IO) {
        runCatching {
            val html = Network.getText(pageUrl, mapOf("Referer" to "$domain/"))
            val hubLinks = ScraperUtils.orderCandidatesByQuality(
                ScraperUtils.extractQualityLinks(
                    html,
                    pageUrl,
                    Regex("""href="([^"]*(?:nexdrive\.|vcloud\.|hubcloud\.|fastdl\.|links\.|mdrive\.)[^"]*)"""", RegexOption.IGNORE_CASE)
                ),
                "1080p"
            )
            for (chosen in hubLinks.take(3)) {
                val hubHtml = runCatching { Network.getText(chosen, mapOf("Referer" to pageUrl)) }.getOrNull() ?: continue
                val epRegex = Regex("""<a[^>]+href="([^"]*(?:vcloud\.|hubcloud\.|fastdl\.|gdflix\.|driveseed\.|workers\.dev|pixeldrain\.)[^"]*)"[^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
                val episodes = mutableListOf<Episode>()
                var idx = 1
                for (m in epRegex.findAll(hubHtml)) {
                    val epLink = absoluteUrl(chosen, m.groupValues[1])
                    val txt = cleanText(m.groupValues[2], 90)
                    if (txt.contains("zip", true) || txt.contains("batch", true)) continue
                    val epNum = Regex("""(?:Episode|EP|E)\s*0*(\d+)""", RegexOption.IGNORE_CASE).find(txt)?.groupValues?.get(1)?.toIntOrNull()
                        ?: idx
                    episodes += Episode(
                        id = "vega:s1e${epNum}:${epLink.hashCode()}",
                        episodeNumber = epNum,
                        seasonNumber = 1,
                        title = if (txt.isNotBlank()) txt else "Episode $epNum",
                        data = epLink
                    )
                    idx++
                }
                if (episodes.isNotEmpty()) {
                    return@runCatching listOf(Season(1, "Season 1", episodes.distinctBy { it.episodeNumber }.sortedBy { it.episodeNumber }))
                }
            }
            emptyList()
        }.getOrDefault(emptyList())
    }

    suspend fun resolveStream(pageUrl: String, preferredQuality: String = "1080p"): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = absoluteUrl(domain, pageUrl)
            ScraperUtils.resolveUniversalHost(url, "$domain/", preferredQuality)?.let { return@runCatching it }

            val html = Network.getText(url, mapOf("Referer" to "$domain/"))
            val ordered = ScraperUtils.orderCandidatesByQuality(
                ScraperUtils.extractQualityLinks(
                    html,
                    url,
                    Regex("""href="([^"]*(?:vcloud\.|hubcloud\.|hubdrive\.|nexdrive\.|fastdl\.|gdflix\.|driveseed\.|workers\.dev|pixeldrain\.)[^"]*)"""", RegexOption.IGNORE_CASE)
                ),
                preferredQuality
            ).take(5)
            for (candidate in ordered) {
                ScraperUtils.resolveUniversalHost(candidate, url, preferredQuality)?.let { return@runCatching it }
            }
            ScraperUtils.extractDirectVideoFromHtml(html, url, url)
        }.onFailure { scraperLog("vegamovies", "resolve", "failed for $pageUrl: ${it.message}") }
            .getOrNull()
    }
}

// =========================================================================
// 4. BOLLYFLIX
// =========================================================================
object BollyflixScraper {
    private val mirrors = listOf(
        "https://new1.bollyflix.tours",
        "https://bollyflix.diy",
        "https://bollyflix.wtf",
        "https://bollyflix.to",
        "https://bollyflix.foo",
        "https://bollyflix.org"
    )
    var domain: String = mirrors.first()

    suspend fun home(): List<Media> = search("", bypassFilter = true)

    suspend fun search(query: String, bypassFilter: Boolean = false): List<Media> = withContext(Dispatchers.IO) {
        val path = if (query.isBlank()) "" else "?s=${URLEncoder.encode(query, "UTF-8")}"
        val (activeBase, html) = ScraperUtils.fetchWithMirrors("bollyflix", mirrors, path) {
            it.contains("<article", true) || it.contains("latestPost", true)
        } ?: return@withContext emptyList()
        domain = activeBase

        val articles = Regex("""<article[^>]*>[\s\S]*?</article>""").findAll(html).toList()
        val list = mutableListOf<Media>()

        for (art in articles) {
            val content = art.value
            val rawLink = Regex("""<a[^>]+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
            val link = absoluteUrl(activeBase, rawLink)
            val rawTitle = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: Regex("""<h[23][^>]*>[\s\S]*?<a[^>]*>([^<]+)</a>""").find(content)?.groupValues?.get(1)
                ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: continue

            val cleanTitle = cleanText(rawTitle.removePrefix("Download ").trim(), 140)
            if (!bypassFilter && !ScraperUtils.matchTitleTokens(cleanTitle, query)) continue

            val img = ScraperUtils.extractPosterUrl(content, activeBase)
            val isSeries = cleanTitle.contains("Season", true) || cleanTitle.contains("Series", true) || cleanTitle.contains("Episode", true)
            list += Media(
                id = "bollyflix:${link.hashCode()}",
                title = cleanTitle,
                year = parseYear(cleanTitle),
                rating = 8.2,
                durationMinutes = 0,
                genres = if (isSeries) listOf("Bollyflix", "Web Series") else listOf("Bollyflix", "Dual Audio"),
                synopsis = "Stream directly from Bollyflix server.",
                posterUrl = img,
                backdropUrl = img,
                videoUrl = "",
                source = "Bollyflix",
                providerId = "bollyflix",
                providerItemId = link,
                isSeries = isSeries
            )
        }
        list.distinctBy { it.providerItemId }
    }

    suspend fun loadEpisodes(pageUrl: String): List<Season> = withContext(Dispatchers.IO) {
        runCatching {
            val html = Network.getText(pageUrl, mapOf("Referer" to "$domain/"))
            val linkHubs = ScraperUtils.orderCandidatesByQuality(
                ScraperUtils.extractQualityLinks(
                    html,
                    pageUrl,
                    Regex("""href="([^"]*(?:ozolinks\.|fxlinks\.|gdflix\.|fastdl\.|hubcloud\.|vcloud\.)[^"]*)"""", RegexOption.IGNORE_CASE)
                ),
                "1080p"
            )
            for (chosen in linkHubs.take(3)) {
                val hubHtml = runCatching { Network.getText(chosen, mapOf("Referer" to pageUrl)) }.getOrNull() ?: continue
                val epRegex = Regex("""<a[^>]+href="([^"]*(?:gdflix\.|fastdl\.|hubcloud\.|vcloud\.|gdshine\.|pixeldrain\.|driveseed\.|workers\.dev)[^"]*)"[^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
                val episodes = mutableListOf<Episode>()
                var idx = 1
                for (m in epRegex.findAll(hubHtml)) {
                    val epLink = absoluteUrl(chosen, m.groupValues[1])
                    val txt = cleanText(m.groupValues[2], 90)
                    if (txt.contains("zip", true) || txt.contains("batch", true)) continue
                    val epNum = Regex("""(?:Episode|EP|E)\s*0*(\d+)""", RegexOption.IGNORE_CASE).find(txt)?.groupValues?.get(1)?.toIntOrNull()
                        ?: idx
                    episodes += Episode(
                        id = "bollyflix:s1e${epNum}:${epLink.hashCode()}",
                        episodeNumber = epNum,
                        seasonNumber = 1,
                        title = if (txt.isNotBlank()) txt else "Episode $epNum",
                        data = epLink
                    )
                    idx++
                }
                if (episodes.isNotEmpty()) {
                    return@runCatching listOf(Season(1, "Season 1", episodes.distinctBy { it.episodeNumber }.sortedBy { it.episodeNumber }))
                }
            }
            emptyList()
        }.getOrDefault(emptyList())
    }

    suspend fun resolveStream(pageUrl: String, preferredQuality: String = "1080p"): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = absoluteUrl(domain, pageUrl)
            ScraperUtils.resolveUniversalHost(url, "$domain/", preferredQuality)?.let { return@runCatching it }

            val html = Network.getText(url, mapOf("Referer" to "$domain/"))
            val ordered = ScraperUtils.orderCandidatesByQuality(
                ScraperUtils.extractQualityLinks(
                    html,
                    url,
                    Regex("""href="([^"]*(?:ozolinks\.|fxlinks\.|gdflix\.|fastdl\.|hubcloud\.|vcloud\.|hubdrive\.|driveseed\.|gdshine\.|pixeldrain\.|workers\.dev)[^"]*)"""", RegexOption.IGNORE_CASE)
                ),
                preferredQuality
            ).take(5)
            for (candidate in ordered) {
                ScraperUtils.resolveUniversalHost(candidate, url, preferredQuality)?.let { return@runCatching it }
            }
            ScraperUtils.extractDirectVideoFromHtml(html, url, url)
        }.onFailure { scraperLog("bollyflix", "resolve", "failed for $pageUrl: ${it.message}") }
            .getOrNull()
    }
}

// =========================================================================
// 5. MOVIESMOD
// =========================================================================
object MoviesmodScraper {
    private val mirrors = listOf(
        "https://moviesmod.bot",
        "https://moviesmod.surf",
        "https://moviesmod.town",
        "https://moviesmod.org",
        "https://moviesmod.free",
        "https://topmovies.surf"
    )
    var domain: String = mirrors.first()

    suspend fun home(): List<Media> = search("", bypassFilter = true)

    suspend fun search(query: String, bypassFilter: Boolean = false): List<Media> = withContext(Dispatchers.IO) {
        val wpPath = if (query.isBlank()) "" else "?s=${URLEncoder.encode(query, "UTF-8")}"
        val mirrorHit = ScraperUtils.fetchWithMirrors("moviesmod", mirrors, wpPath) {
            it.contains("<article", true) || it.contains("latestPost", true)
        } ?: if (query.isNotBlank()) {
            ScraperUtils.fetchWithMirrors("moviesmod", mirrors, "search/${URLEncoder.encode(query, "UTF-8")}") {
                it.contains("<article", true) || it.contains("latestPost", true)
            }
        } else null
        val (activeBase, html) = mirrorHit ?: return@withContext emptyList()
        domain = activeBase

        val articles = Regex("""<article[^>]*>[\s\S]*?</article>""").findAll(html).toList()
        val list = mutableListOf<Media>()

        for (art in articles) {
            val content = art.value
            val rawLink = Regex("""<a[^>]+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
            val link = absoluteUrl(activeBase, rawLink)
            val rawTitle = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: Regex("""<h[23][^>]*>[\s\S]*?<a[^>]*>([^<]+)</a>""").find(content)?.groupValues?.get(1)
                ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: continue

            val cleanTitle = cleanText(rawTitle.removePrefix("Download ").trim(), 140)
            if (cleanTitle.length < 2) continue
            if (!bypassFilter && !ScraperUtils.matchTitleTokens(cleanTitle, query)) continue

            val img = ScraperUtils.extractPosterUrl(content, activeBase)
            val isSeries = cleanTitle.contains("Season", true) || cleanTitle.contains("Series", true) || cleanTitle.contains("Episode", true)
            list += Media(
                id = "moviesmod:${link.hashCode()}",
                title = cleanTitle,
                year = parseYear(cleanTitle),
                rating = 8.0,
                durationMinutes = 0,
                genres = if (isSeries) listOf("Moviesmod", "Web Series") else listOf("Moviesmod", "Dual Audio"),
                synopsis = "Stream directly from Moviesmod server.",
                posterUrl = img,
                backdropUrl = img,
                videoUrl = "",
                source = "Moviesmod",
                providerId = "moviesmod",
                providerItemId = link,
                isSeries = isSeries
            )
        }
        list.distinctBy { it.providerItemId }
    }

    suspend fun loadEpisodes(pageUrl: String): List<Season> = withContext(Dispatchers.IO) {
        runCatching {
            val html = Network.getText(pageUrl, mapOf("Referer" to "$domain/"))
            val epHubs = ScraperUtils.orderCandidatesByQuality(
                ScraperUtils.extractQualityLinks(
                    html,
                    pageUrl,
                    Regex("""href="([^"]*(?:modrefer\.in|modpro\.|episodes\.|driveseed\.|driveleech\.|gdflix\.|hubcloud\.)[^"]*)"""", RegexOption.IGNORE_CASE)
                ),
                "1080p"
            )
            for (chosen in epHubs.take(3)) {
                val decodedUrl = if (chosen.contains("modrefer.in", true) && chosen.contains("url=", true)) {
                    val enc = chosen.substringAfter("url=").substringBefore("&")
                    runCatching {
                        String(Base64.decode(URLDecoder.decode(enc, "UTF-8"), Base64.DEFAULT), Charsets.UTF_8).trim()
                    }.getOrDefault(chosen)
                } else chosen

                val hubHtml = runCatching { Network.getText(decodedUrl, mapOf("Referer" to pageUrl)) }.getOrNull() ?: continue
                val epRegex = Regex("""<a[^>]+href="([^"]*(?:driveseed\.|driveleech\.|gdflix\.|fastdl\.|hubcloud\.|vcloud\.|workers\.dev|pixeldrain\.)[^"]*)"[^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
                val episodes = mutableListOf<Episode>()
                var idx = 1
                for (m in epRegex.findAll(hubHtml)) {
                    val epLink = absoluteUrl(decodedUrl, m.groupValues[1])
                    val txt = cleanText(m.groupValues[2], 90)
                    if (txt.contains("zip", true) || txt.contains("batch", true)) continue
                    val epNum = Regex("""(?:Episode|EP|E)\s*0*(\d+)""", RegexOption.IGNORE_CASE).find(txt)?.groupValues?.get(1)?.toIntOrNull()
                        ?: idx
                    episodes += Episode(
                        id = "moviesmod:s1e${epNum}:${epLink.hashCode()}",
                        episodeNumber = epNum,
                        seasonNumber = 1,
                        title = if (txt.isNotBlank()) txt else "Episode $epNum",
                        data = epLink
                    )
                    idx++
                }
                if (episodes.isNotEmpty()) {
                    return@runCatching listOf(Season(1, "Season 1", episodes.distinctBy { it.episodeNumber }.sortedBy { it.episodeNumber }))
                }
            }
            emptyList()
        }.getOrDefault(emptyList())
    }

    suspend fun resolveStream(pageUrl: String, preferredQuality: String = "1080p"): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = absoluteUrl(domain, pageUrl)
            ScraperUtils.resolveUniversalHost(url, "$domain/", preferredQuality)?.let { return@runCatching it }

            val html = Network.getText(url, mapOf("Referer" to "$domain/"))
            val ordered = ScraperUtils.orderCandidatesByQuality(
                ScraperUtils.extractQualityLinks(
                    html,
                    url,
                    Regex("""href="([^"]*(?:modrefer\.in|modpro\.|driveseed\.|driveleech\.|gdflix\.|fastdl\.|hubcloud\.|vcloud\.|hubdrive\.)[^"]*)"""", RegexOption.IGNORE_CASE)
                ),
                preferredQuality
            ).take(5)
            for (candidate in ordered) {
                ScraperUtils.resolveUniversalHost(candidate, url, preferredQuality)?.let { return@runCatching it }
            }
            ScraperUtils.extractDirectVideoFromHtml(html, url, url)
        }.onFailure { scraperLog("moviesmod", "resolve", "failed for $pageUrl: ${it.message}") }
            .getOrNull()
    }
}

// =========================================================================
// 6. MOVIESDRIVE
// =========================================================================
object MoviesDriveScraper {
    private val mirrors = listOf(
        "https://moviesdrive.lat",
        "https://moviesdrive.cv",
        "https://moviesdrive.one",
        "https://moviesdrive.in",
        "https://new5.moviesdrive.cyou",
        "https://moviesdrives.cfd"
    )
    var domain: String = mirrors.first()

    suspend fun home(): List<Media> = search("", bypassFilter = true)

    suspend fun search(query: String, bypassFilter: Boolean = false): List<Media> = withContext(Dispatchers.IO) {
        val wpPath = if (query.isBlank()) "" else "?s=${URLEncoder.encode(query, "UTF-8")}"
        val mirrorHit = ScraperUtils.fetchWithMirrors("moviesdrive", mirrors, wpPath) {
            it.contains("thumb", true) || it.contains("<article", true) || it.contains("<figure", true) || it.contains("poster-card", true)
        } ?: if (query.isNotBlank()) {
            ScraperUtils.fetchWithMirrors("moviesdrive", mirrors, "search.html?q=${URLEncoder.encode(query, "UTF-8")}") {
                it.contains("thumb", true) || it.contains("<article", true) || it.contains("<figure", true) || it.contains("poster-card", true)
            }
        } else null
        val (activeBase, html) = mirrorHit ?: return@withContext emptyList()
        domain = activeBase

        val blocks = Regex("""<li[^>]*class="[^"]*thumb[^"]*"[^>]*>[\s\S]*?</li>|<figure[\s\S]*?</figure>|<article[\s\S]*?</article>|<div[^>]*class="[^"]*(?:poster-card|movie-item)[^"]*"[^>]*>[\s\S]*?</div>\s*</div>""").findAll(html).toList()
        val list = mutableListOf<Media>()

        for (blk in blocks) {
            val content = blk.value
            val rawLink = Regex("""<a[^>]+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
            val link = absoluteUrl(activeBase, rawLink)
            val rawTitle = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: Regex("""<figcaption[^>]*>([\s\S]*?)</figcaption>""").find(content)?.groupValues?.get(1)
                ?: Regex("""<p[^>]*>([\s\S]*?)</p>""").find(content)?.groupValues?.get(1)
                ?: Regex("""<h[23][^>]*>[\s\S]*?<a[^>]*>([^<]+)</a>""").find(content)?.groupValues?.get(1)
                ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: continue

            val cleanTitle = cleanText(rawTitle, 140)
            if (cleanTitle.length < 2) continue
            if (!bypassFilter && !ScraperUtils.matchTitleTokens(cleanTitle, query)) continue

            val img = ScraperUtils.extractPosterUrl(content, activeBase)
            val isSeries = cleanTitle.contains("Season", true) || cleanTitle.contains("Series", true) || cleanTitle.contains("Episode", true)
            list += Media(
                id = "moviesdrive:${link.hashCode()}",
                title = cleanTitle,
                year = parseYear(cleanTitle),
                rating = 8.1,
                durationMinutes = 0,
                genres = if (isSeries) listOf("MoviesDrive", "Web Series") else listOf("MoviesDrive", "HD"),
                synopsis = "Stream directly from MoviesDrive server.",
                posterUrl = img,
                backdropUrl = img,
                videoUrl = "",
                source = "MoviesDrive",
                providerId = "moviesdrive",
                providerItemId = link,
                isSeries = isSeries
            )
        }
        list.distinctBy { it.providerItemId }
    }

    suspend fun loadEpisodes(pageUrl: String): List<Season> = withContext(Dispatchers.IO) {
        runCatching {
            val html = Network.getText(pageUrl, mapOf("Referer" to "$domain/"))
            val mdriveLinks = ScraperUtils.orderCandidatesByQuality(
                ScraperUtils.extractQualityLinks(html, pageUrl, Regex("""href="([^"]*mdrive\.[^"]+)"""", RegexOption.IGNORE_CASE)),
                "1080p"
            )
            for (chosen in mdriveLinks.take(3)) {
                val mHtml = runCatching { Network.getText(chosen, mapOf("Referer" to pageUrl)) }.getOrNull() ?: continue
                val epRegex = Regex("""<a[^>]+href="([^"]*(?:hubcloud\.|gdflix\.|driveseed\.|driveleech\.|fastdl\.|pixeldrain\.|workers\.dev)[^"]*)"[^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
                val episodes = mutableListOf<Episode>()
                var idx = 1
                for (m in epRegex.findAll(mHtml)) {
                    val epLink = absoluteUrl(chosen, m.groupValues[1])
                    val nearbyStart = maxOf(0, m.range.first - 140)
                    val nearbyText = cleanText(mHtml.substring(nearbyStart, m.range.first), 100)
                    val btnText = cleanText(m.groupValues[2], 80)
                    if (nearbyText.contains("zip", true) || btnText.contains("zip", true)) continue
                    val epNum = Regex("""(?:Ep|Episode|E)\s*0*(\d+)""", RegexOption.IGNORE_CASE).find("$nearbyText $btnText")?.groupValues?.get(1)?.toIntOrNull()
                        ?: idx
                    episodes += Episode(
                        id = "mdrive:s1e${epNum}:${epLink.hashCode()}",
                        episodeNumber = epNum,
                        seasonNumber = 1,
                        title = "Episode $epNum",
                        data = epLink
                    )
                    idx++
                }
                if (episodes.isNotEmpty()) {
                    return@runCatching listOf(Season(1, "Season 1", episodes.distinctBy { it.episodeNumber }.sortedBy { it.episodeNumber }))
                }
            }
            emptyList()
        }.getOrDefault(emptyList())
    }

    suspend fun resolveStream(pageUrl: String, preferredQuality: String = "1080p"): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = absoluteUrl(domain, pageUrl)
            ScraperUtils.resolveUniversalHost(url, "$domain/", preferredQuality)?.let { return@runCatching it }

            val html = Network.getText(url, mapOf("Referer" to "$domain/"))
            val ordered = ScraperUtils.orderCandidatesByQuality(
                ScraperUtils.extractQualityLinks(
                    html,
                    url,
                    Regex("""href="([^"]*(?:mdrive\.|hubcloud\.|vcloud\.|hubdrive\.|gdflix\.|driveseed\.|driveleech\.|fastdl\.|pixeldrain\.)[^"]*)"""", RegexOption.IGNORE_CASE)
                ),
                preferredQuality
            ).take(5)
            for (candidate in ordered) {
                ScraperUtils.resolveUniversalHost(candidate, url, preferredQuality)?.let { return@runCatching it }
            }
            ScraperUtils.extractDirectVideoFromHtml(html, url, url)
        }.onFailure { scraperLog("moviesdrive", "resolve", "failed for $pageUrl: ${it.message}") }
            .getOrNull()
    }
}

// =========================================================================
// 7. NETFLIXMIRROR
// =========================================================================
object NetflixMirrorScraper {
    private val mirrors = listOf(
        "https://netfree.cc",
        "https://net20.cc",
        "https://netmirror.app"
    )
    var domain: String = mirrors.first()

    private suspend fun ensureSession(base: String) {
        if (Network.cookiesForUrl("$base/").contains("t_hash_t")) return
        runCatching {
            Network.postForm(
                "$base/tv/p.php",
                emptyMap(),
                mapOf("Referer" to "$base/home", "Origin" to base, "X-Requested-With" to "XMLHttpRequest")
            )
        }
        if (!Network.cookiesForUrl("$base/").contains("t_hash_t")) {
            runCatching { Network.getText("$base/home", mapOf("Referer" to "$base/")) }
        }
    }

    suspend fun home(): List<Media> = search("Stranger", bypassFilter = true)

    suspend fun search(query: String, bypassFilter: Boolean = false): List<Media> = withContext(Dispatchers.IO) {
        val term = query.trim().ifBlank { "a" }
        val ts = System.currentTimeMillis() / 1000
        for (candidateDomain in mirrors) {
            val res = runCatching {
                ensureSession(candidateDomain)
                val searchUrl = "$candidateDomain/tv/search.php?s=${URLEncoder.encode(term, "UTF-8")}&t=$ts"
                Network.getText(
                    searchUrl,
                    mapOf("Referer" to "$candidateDomain/home", "Origin" to candidateDomain, "X-Requested-With" to "XMLHttpRequest")
                )
            }.onFailure {
                scraperLog("netflixmirror", "search", "$candidateDomain failed for '$query': ${it.message}")
            }.getOrNull() ?: continue

            val json = runCatching { JSONObject(res) }.getOrNull() ?: continue
            val arr = json.optJSONArray("searchResult") ?: continue
            domain = candidateDomain
            val list = mutableListOf<Media>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val title = cleanText(obj.optString("t"), 140)
                if (id.isBlank() || title.isBlank()) continue
                if (!bypassFilter && !ScraperUtils.matchTitleTokens(title, query)) continue

                val poster = "https://imgcdn.media/poster/v/$id.jpg"
                list += Media(
                    id = "netflixmirror:$id",
                    title = title,
                    year = 0,
                    rating = 8.4,
                    durationMinutes = 0,
                    genres = listOf("NetflixMirror", "OTT"),
                    synopsis = "Instant HLS streaming from NetflixMirror.",
                    posterUrl = poster,
                    backdropUrl = "https://imgcdn.media/poster/h/$id.jpg",
                    videoUrl = "",
                    source = "NetflixMirror",
                    providerId = "netflixmirror",
                    providerItemId = "$id|$title",
                    isSeries = false
                )
            }
            if (list.isNotEmpty()) return@withContext list
        }
        emptyList()
    }

    suspend fun loadEpisodes(itemData: String): List<Season> = withContext(Dispatchers.IO) {
        runCatching {
            val contentId = itemData.substringBefore("|").trim()
            if (contentId.isBlank()) return@runCatching emptyList()
            ensureSession(domain)
            val ts = System.currentTimeMillis() / 1000
            val postJsonStr = Network.getText(
                "$domain/tv/post.php?id=$contentId&t=$ts",
                mapOf("Referer" to "$domain/home", "X-Requested-With" to "XMLHttpRequest")
            )
            val root = JSONObject(postJsonStr)
            val epArray = root.optJSONArray("episodes") ?: return@runCatching emptyList()
            val seasonsMap = mutableMapOf<Int, MutableList<Episode>>()
            for (i in 0 until epArray.length()) {
                val ep = epArray.optJSONObject(i) ?: continue
                val epId = ep.optString("id").trim()
                if (epId.isBlank()) continue
                val epTitle = cleanText(ep.optString("t"), 120)
                val sNum = Regex("""\d+""").find(ep.optString("s"))?.value?.toIntOrNull() ?: 1
                val eNum = Regex("""\d+""").find(ep.optString("ep"))?.value?.toIntOrNull() ?: (i + 1)
                seasonsMap.getOrPut(sNum) { mutableListOf() }.add(
                    Episode(
                        id = "nm:$contentId:s${sNum}e$eNum",
                        episodeNumber = eNum,
                        seasonNumber = sNum,
                        title = epTitle.ifBlank { "Episode $eNum" },
                        data = "$epId|$epTitle|ep"
                    )
                )
            }
            seasonsMap.map { (sNum, eps) ->
                Season(sNum, "Season $sNum", eps.sortedBy { it.episodeNumber })
            }.sortedBy { it.seasonNumber }
        }.getOrDefault(emptyList())
    }

    suspend fun resolveStream(itemData: String, preferredQuality: String = "1080p"): String? = withContext(Dispatchers.IO) {
        val parts = itemData.split("|")
        val targetId = parts.getOrNull(0)?.trim().orEmpty()
        val title = parts.getOrNull(1)?.trim().orEmpty()
        val isEpisode = parts.getOrNull(2) == "ep"
        if (targetId.isBlank()) return@withContext null

        val direct = fetchPlaylistUrl(targetId, title, preferredQuality)
        if (!direct.isNullOrBlank()) return@withContext direct

        if (!isEpisode) {
            val seasons = loadEpisodes(itemData)
            val firstEpData = seasons.firstOrNull()?.episodes?.firstOrNull()?.data
            if (!firstEpData.isNullOrBlank()) {
                val epParts = firstEpData.split("|")
                val epId = epParts.getOrNull(0)?.trim().orEmpty()
                val epTitle = epParts.getOrNull(1)?.trim().orEmpty()
                if (epId.isNotBlank()) {
                    return@withContext fetchPlaylistUrl(epId, epTitle, preferredQuality)
                }
            }
        }
        null
    }

    private suspend fun fetchPlaylistUrl(epId: String, title: String, preferredQuality: String): String? =
        runCatching {
            ensureSession(domain)
            val ts = System.currentTimeMillis() / 1000
            val playlistUrl = "$domain/tv/playlist.php?id=$epId&t=${URLEncoder.encode(title, "UTF-8")}&tm=$ts"
            val raw = Network.getText(
                playlistUrl,
                mapOf("Referer" to "$domain/home", "Origin" to domain, "X-Requested-With" to "XMLHttpRequest")
            )
            val arr = JSONArray(raw)
            val sources = arr.optJSONObject(0)?.optJSONArray("sources") ?: return@runCatching null
            val candidates = mutableListOf<Pair<String, String>>()
            for (i in 0 until sources.length()) {
                val srcObj = sources.optJSONObject(i) ?: continue
                val file = srcObj.optString("file").trim()
                if (file.isBlank()) continue
                val label = srcObj.optString("label", "1080p")
                candidates += ScraperUtils.qualityScore(label) to absoluteUrl(domain, file)
            }
            val chosen = ScraperUtils.orderCandidatesByQuality(candidates, preferredQuality).firstOrNull()
                ?: return@runCatching null
            ScraperUtils.registerHeaders(chosen, referer = "$domain/", origin = domain)
        }.getOrNull()
}

// =========================================================================
// 8. HIANIME
// =========================================================================
object HiAnimeScraper {
    private val mirrors = listOf(
        "https://hianime.to",
        "https://hianimez.to",
        "https://hianime.sx",
        "https://hianime.nz",
        "https://aniwatchtv.to"
    )
    var domain: String = mirrors.first()

    suspend fun home(): List<Media> = withContext(Dispatchers.IO) {
        val (activeBase, html) = ScraperUtils.fetchWithMirrors("hianime", mirrors, "most-popular") {
            it.contains("flw-item", true)
        } ?: return@withContext emptyList()
        domain = activeBase
        parseAnimeCards(html, activeBase, "", bypassFilter = true)
    }

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        val path = "search?keyword=${URLEncoder.encode(query, "UTF-8")}"
        val (activeBase, html) = ScraperUtils.fetchWithMirrors("hianime", mirrors, path) {
            it.contains("flw-item", true) || it.contains("film_list", true)
        } ?: return@withContext emptyList()
        domain = activeBase
        parseAnimeCards(html, activeBase, query, bypassFilter = false)
    }

    private fun parseAnimeCards(html: String, baseUrl: String, query: String, bypassFilter: Boolean): List<Media> {
        val chunks = html.split("""<div class="flw-item">""").drop(1)
        val list = mutableListOf<Media>()
        for (chunk in chunks) {
            val block = chunk.substringBefore("""<div class="clearfix"></div>""")
            val href = Regex("""href="(/[^"]+-\d+(?:\?[^"]*)?)"""").find(block)?.groupValues?.get(1)
                ?: Regex("""class="dynamic-name"[^>]*href="([^"]+)"""").find(block)?.groupValues?.get(1)
                ?: continue
            val link = absoluteUrl(baseUrl, href.substringBefore("?").replace("/watch/", "/"))
            val title = Regex("""class="dynamic-name"[^>]*title="([^"]+)"""").find(block)?.groupValues?.get(1)
                ?: Regex("""class="dynamic-name"[^>]*>([^<]+)</a>""").find(block)?.groupValues?.get(1)
                ?: Regex("""title="([^"]+)"""").find(block)?.groupValues?.get(1)
                ?: continue
            val cleanTitle = cleanText(title, 140)
            if (!bypassFilter && !ScraperUtils.matchTitleTokens(cleanTitle, query)) continue

            val poster = ScraperUtils.extractPosterUrl(block, baseUrl)
            val isMovie = block.contains(">Movie<", ignoreCase = true)
            list += Media(
                id = "hianime:${link.hashCode()}",
                title = cleanTitle,
                year = 0,
                rating = 8.6,
                durationMinutes = 24,
                genres = listOf("Anime", if (isMovie) "Movie" else "Sub/Dub"),
                synopsis = "Stream anime in Sub & Dub from HiAnime.",
                posterUrl = poster,
                backdropUrl = poster,
                videoUrl = "",
                source = "HiAnime",
                providerId = "hianime",
                providerItemId = link,
                isSeries = !isMovie
            )
        }
        return list.distinctBy { it.providerItemId }
    }

    suspend fun loadEpisodes(animeUrl: String): List<Season> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = animeUrl.substringBefore("?")
            val animeId = Regex("""-(\d+)$""").find(cleanUrl)?.groupValues?.get(1) ?: return@runCatching emptyList()
            val ajaxUrl = "$domain/ajax/v2/episode/list/$animeId"
            val jsonStr = Network.getText(
                ajaxUrl,
                mapOf("Referer" to cleanUrl, "X-Requested-With" to "XMLHttpRequest")
            )
            val epHtml = JSONObject(jsonStr).optString("html")
            if (epHtml.isBlank()) return@runCatching emptyList()

            val episodes = mutableListOf<Episode>()
            val aRegex = Regex("""<a\b[^>]*class="[^"]*ep-item[^"]*"[^>]*>""", RegexOption.IGNORE_CASE)
            for (m in aRegex.findAll(epHtml)) {
                val tag = m.value
                val epDataId = Regex("""data-id="(\d+)"""").find(tag)?.groupValues?.get(1) ?: continue
                val epNum = Regex("""data-number="(\d+)"""").find(tag)?.groupValues?.get(1)?.toIntOrNull()
                    ?: (episodes.size + 1)
                val title = Regex("""title="([^"]+)"""").find(tag)?.groupValues?.get(1).orEmpty()
                episodes += Episode(
                    id = "hianime:ep:$epDataId",
                    episodeNumber = epNum,
                    seasonNumber = 1,
                    title = cleanText(title, 120).ifBlank { "Episode $epNum" },
                    data = "epId:$epDataId"
                )
            }
            if (episodes.isEmpty()) emptyList()
            else listOf(Season(1, "Episodes", episodes.sortedBy { it.episodeNumber }))
        }.getOrDefault(emptyList())
    }

    suspend fun resolveStream(pageOrEpData: String, preferredQuality: String = "1080p"): String? = withContext(Dispatchers.IO) {
        runCatching {
            val epId = if (pageOrEpData.startsWith("epId:")) {
                pageOrEpData.removePrefix("epId:")
            } else {
                val seasons = loadEpisodes(pageOrEpData)
                val firstEpData = seasons.firstOrNull()?.episodes?.firstOrNull()?.data ?: return@runCatching null
                firstEpData.removePrefix("epId:")
            }

            val serversJson = Network.getText(
                "$domain/ajax/v2/episode/servers?episodeId=$epId",
                mapOf("Referer" to "$domain/", "X-Requested-With" to "XMLHttpRequest")
            )
            val serversHtml = JSONObject(serversJson).optString("html")
            val serverIds = Regex("""data-id="(\d+)"""").findAll(serversHtml).map { it.groupValues[1] }.distinct().take(5).toList()

            for (serverId in serverIds) {
                val sourceJson = runCatching {
                    Network.getText(
                        "$domain/ajax/v2/episode/sources?id=$serverId",
                        mapOf("Referer" to "$domain/", "X-Requested-With" to "XMLHttpRequest")
                    )
                }.getOrNull() ?: continue
                val embedLink = runCatching { JSONObject(sourceJson).optString("link") }.getOrNull().orEmpty()
                if (embedLink.isBlank()) continue

                val resolved = resolveMegaCloudEmbed(embedLink)
                    ?: ScraperUtils.resolveUniversalHost(embedLink, "$domain/", preferredQuality)
                if (!resolved.isNullOrBlank()) return@runCatching resolved
            }
            null
        }.getOrNull()
    }

    private suspend fun resolveMegaCloudEmbed(embedUrl: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val uri = URI(embedUrl)
            val embedHost = "${uri.scheme}://${uri.authority}"
            val embedId = uri.path.trimEnd('/').substringAfterLast('/')
            if (embedId.isBlank()) return@runCatching null

            val ajaxUrls = listOf(
                when {
                    embedUrl.contains("embed-2") -> "$embedHost/embed-2/ajax/e-1/getSources?id=$embedId"
                    embedUrl.contains("embed-1") -> "$embedHost/embed-1/ajax/e-1/getSources?id=$embedId"
                    else -> "$embedHost/ajax/embed-6-v2/getSources?id=$embedId"
                },
                "$embedHost/embed-2/ajax/e-1/getSources?id=$embedId"
            ).distinct()

            for (ajaxPath in ajaxUrls) {
                val resp = runCatching {
                    Network.getText(
                        ajaxPath,
                        mapOf("Referer" to embedUrl, "Origin" to embedHost, "X-Requested-With" to "XMLHttpRequest")
                    )
                }.getOrNull() ?: continue
                val root = runCatching { JSONObject(resp) }.getOrNull() ?: continue
                val sourcesAny = root.opt("sources")
                if (sourcesAny is JSONArray) {
                    for (i in 0 until sourcesAny.length()) {
                        val file = sourcesAny.optJSONObject(i)?.optString("file").orEmpty()
                        if (file.startsWith("http", true)) {
                            return@runCatching ScraperUtils.registerHeaders(file, referer = "$embedHost/", origin = embedHost)
                        }
                    }
                }
            }
            null
        }.getOrNull()
    }
}

// =========================================================================
// 9. YOUTUBE
// =========================================================================
object YouTubeScraper {
    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://www.youtube.com/results?search_query=${URLEncoder.encode(query, "UTF-8")}"
            val html = Network.getText(url, mapOf("Accept-Language" to "en-US,en;q=0.9"))
            val match = Regex("""var ytInitialData\s*=\s*(\{.+?\});</script>""").find(html)?.groupValues?.get(1)
                ?: return@runCatching emptyList()

            val list = mutableListOf<Media>()
            val vidMatches = Regex(""""videoId"\s*:\s*"([a-zA-Z0-9_-]{11})"""").findAll(match)
            val seen = mutableSetOf<String>()

            for (m in vidMatches) {
                val vid = m.groupValues[1]
                if (!seen.add(vid)) continue

                val start = maxOf(0, m.range.first - 400)
                val end = minOf(match.length, m.range.last + 600)
                val snippet = match.substring(start, end)
                val title = Regex(""""title"\s*:\s*\{"runs"\s*:\s*\[\{"text"\s*:\s*"([^"]+)"""").find(snippet)?.groupValues?.get(1)
                    ?: Regex(""""text"\s*:\s*"([^"]+)"""").find(snippet)?.groupValues?.get(1)
                    ?: continue

                val thumb = "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
                list += Media(
                    id = "yt:$vid",
                    title = cleanText(title, 140),
                    year = 2026,
                    rating = 8.5,
                    durationMinutes = 0,
                    genres = listOf("YouTube", "Video"),
                    synopsis = "Watch on YouTube: $title",
                    posterUrl = thumb,
                    backdropUrl = "https://i.ytimg.com/vi/$vid/maxresdefault.jpg",
                    videoUrl = "https://www.youtube.com/watch?v=$vid",
                    source = "YouTube",
                    providerId = "youtube",
                    providerItemId = vid
                )
                if (list.size >= 8) break
            }
            list
        }.getOrDefault(emptyList())
    }
}

// =========================================================================
// SECONDARY SCRAPERS
// =========================================================================
object VidSrcScraper {
    fun getMovieEmbedUrl(imdbId: String): String =
        "https://vidsrc.to/embed/movie/$imdbId"

    fun getTvEmbedUrl(imdbId: String, season: Int = 1, episode: Int = 1): String =
        "https://vidsrc.to/embed/tv/$imdbId/$season/$episode"
}

object AnimePaheScraper {
    var domain = "https://animepahe.ru"

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/api?m=search&q=${URLEncoder.encode(query, "UTF-8")}"
            val json = Network.getText(url)
            val data = JSONObject(json).optJSONArray("data") ?: return@runCatching emptyList()
            val list = mutableListOf<Media>()

            for (i in 0 until data.length()) {
                val anime = data.optJSONObject(i) ?: continue
                val title = anime.optString("title")
                val session = anime.optString("session")
                val poster = anime.optString("poster")
                val year = anime.optInt("year", 0)
                val fullLink = "$domain/anime/$session"
                val img = absoluteUrl(domain, poster)
                list += Media(
                    id = "animepahe:${session.hashCode()}",
                    title = cleanText(title, 140),
                    year = year,
                    rating = 8.3,
                    durationMinutes = 0,
                    genres = listOf("Anime", "Sub/Dub"),
                    synopsis = "Watch on AnimePahe.",
                    posterUrl = img,
                    backdropUrl = img,
                    videoUrl = "",
                    source = "AnimePahe",
                    providerId = "animepahe",
                    providerItemId = fullLink,
                    isSeries = true
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}

object GoojaraScraper {
    var domain = "https://www.goojara.to"

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/search.php?q=${URLEncoder.encode(query, "UTF-8")}"
            val html = Network.getText(url, mapOf("Referer" to domain))
            val items = Regex("""<div class="movie-item"[^>]*>[\s\S]*?</div>\s*</div>""").findAll(html)
            val list = mutableListOf<Media>()

            for (item in items) {
                val content = item.value
                val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
                val titleMatch = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: continue
                if (!ScraperUtils.matchTitleTokens(titleMatch, query)) continue

                val img = ScraperUtils.extractPosterUrl(content, domain)
                val fullLink = absoluteUrl(domain, link)
                val isSeries = titleMatch.contains("Season", true) || titleMatch.contains("Episode", true)
                list += Media(
                    id = "goojara:${fullLink.hashCode()}",
                    title = cleanText(titleMatch, 140),
                    year = parseYear(titleMatch),
                    rating = 7.8,
                    durationMinutes = 0,
                    genres = if (isSeries) listOf("TV Series") else listOf("Movies"),
                    synopsis = "Watch on Goojara.",
                    posterUrl = img,
                    backdropUrl = img,
                    videoUrl = "",
                    source = "Goojara",
                    providerId = "goojara",
                    providerItemId = fullLink,
                    isSeries = isSeries
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}

object CinemacityScraper {
    var domain = "https://cinemacity.to"

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/search/${URLEncoder.encode(query, "UTF-8")}"
            val html = Network.getText(url, mapOf("Referer" to domain))
            val items = Regex("""<div class="ml-item"[^>]*>[\s\S]*?</div>\s*</div>""").findAll(html)
            val list = mutableListOf<Media>()

            for (item in items) {
                val content = item.value
                val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
                val titleMatch = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: continue
                if (!ScraperUtils.matchTitleTokens(titleMatch, query)) continue

                val img = ScraperUtils.extractPosterUrl(content, domain)
                val fullLink = absoluteUrl(domain, link)
                val isSeries = titleMatch.contains("Season", true) || titleMatch.contains("Episode", true)
                list += Media(
                    id = "cinemacity:${fullLink.hashCode()}",
                    title = cleanText(titleMatch, 140),
                    year = parseYear(titleMatch),
                    rating = 7.9,
                    durationMinutes = 0,
                    genres = if (isSeries) listOf("TV Series") else listOf("Movies"),
                    synopsis = "Watch on Cinemacity.",
                    posterUrl = img,
                    backdropUrl = img,
                    videoUrl = "",
                    source = "Cinemacity",
                    providerId = "cinemacity",
                    providerItemId = fullLink,
                    isSeries = isSeries
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}

object TorraStreamScraper {
    var domain = "https://torrastream.com"

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/search?q=${URLEncoder.encode(query, "UTF-8")}"
            val html = Network.getText(url, mapOf("Referer" to domain))
            val items = Regex("""<div class="result-item"[^>]*>[\s\S]*?</div>""").findAll(html)
            val list = mutableListOf<Media>()

            for (item in items) {
                val content = item.value
                val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
                val titleMatch = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: Regex("""<h3[^>]*>([^<]+)</h3>""").find(content)?.groupValues?.get(1)
                    ?: continue
                if (!ScraperUtils.matchTitleTokens(titleMatch, query)) continue

                val img = ScraperUtils.extractPosterUrl(content, domain)
                val fullLink = absoluteUrl(domain, link)
                list += Media(
                    id = "torrastream:${fullLink.hashCode()}",
                    title = cleanText(titleMatch, 140),
                    year = parseYear(titleMatch),
                    rating = 8.0,
                    durationMinutes = 0,
                    genres = listOf("Movies", "4K"),
                    synopsis = "Torrent stream via TorraStream.",
                    posterUrl = img,
                    backdropUrl = img,
                    videoUrl = "",
                    source = "TorraStream",
                    providerId = "torrastream",
                    providerItemId = fullLink,
                    isSeries = false
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}

object YTSScraper {
    var domain = "https://yts.mx"

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/api/v2/list_movies.json?query_term=${URLEncoder.encode(query, "UTF-8")}&limit=20"
            val json = Network.getText(url)
            val data = JSONObject(json).optJSONObject("data") ?: return@runCatching emptyList()
            val movies = data.optJSONArray("movies") ?: return@runCatching emptyList()
            val list = mutableListOf<Media>()

            for (i in 0 until movies.length()) {
                val movie = movies.optJSONObject(i) ?: continue
                val title = movie.optString("title")
                val year = movie.optInt("year", 0)
                val rating = movie.optDouble("rating", 0.0)
                val summary = movie.optString("summary")
                val mediumCover = movie.optString("medium_cover_image")
                val background = movie.optString("background_image")
                val slug = movie.optString("slug")
                val img = absoluteUrl(domain, mediumCover)
                val fullLink = "$domain/movies/$slug"

                list += Media(
                    id = "yts:${slug.hashCode()}",
                    title = cleanText(title, 140),
                    year = year,
                    rating = rating,
                    durationMinutes = 0,
                    genres = listOf("Movies", "YTS"),
                    synopsis = cleanText(summary, 300).ifBlank { "YTS torrent movie." },
                    posterUrl = img,
                    backdropUrl = absoluteUrl(domain, background),
                    videoUrl = "",
                    source = "YTS",
                    providerId = "yts",
                    providerItemId = fullLink,
                    isSeries = false
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}

object StreamPlayScraper {
    var domain = "https://streamplay.to"

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/search?q=${URLEncoder.encode(query, "UTF-8")}"
            val html = Network.getText(url, mapOf("Referer" to domain))
            val items = Regex("""<div class="movie-item"[^>]*>[\s\S]*?</div>\s*</div>""").findAll(html)
            val list = mutableListOf<Media>()

            for (item in items) {
                val content = item.value
                val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
                val titleMatch = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: continue
                if (!ScraperUtils.matchTitleTokens(titleMatch, query)) continue

                val img = ScraperUtils.extractPosterUrl(content, domain)
                val fullLink = absoluteUrl(domain, link)
                val isSeries = titleMatch.contains("Season", true) || titleMatch.contains("Episode", true)
                list += Media(
                    id = "streamplay:${fullLink.hashCode()}",
                    title = cleanText(titleMatch, 140),
                    year = parseYear(titleMatch),
                    rating = 7.7,
                    durationMinutes = 0,
                    genres = if (isSeries) listOf("TV Series") else listOf("Movies"),
                    synopsis = "Watch on StreamPlay.",
                    posterUrl = img,
                    backdropUrl = img,
                    videoUrl = "",
                    source = "StreamPlay",
                    providerId = "streamplay",
                    providerItemId = fullLink,
                    isSeries = isSeries
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}

object AllMovieLandScraper {
    var domain = "https://allmovieland.com"

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/search?q=${URLEncoder.encode(query, "UTF-8")}"
            val html = Network.getText(url, mapOf("Referer" to domain))
            val items = Regex("""<div class="movie-item"[^>]*>[\s\S]*?</div>\s*</div>""").findAll(html)
            val list = mutableListOf<Media>()

            for (item in items) {
                val content = item.value
                val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
                val titleMatch = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: continue
                if (!ScraperUtils.matchTitleTokens(titleMatch, query)) continue

                val img = ScraperUtils.extractPosterUrl(content, domain)
                val fullLink = absoluteUrl(domain, link)
                val isSeries = titleMatch.contains("Season", true) || titleMatch.contains("Episode", true)
                list += Media(
                    id = "allmovieland:${fullLink.hashCode()}",
                    title = cleanText(titleMatch, 140),
                    year = parseYear(titleMatch),
                    rating = 7.6,
                    durationMinutes = 0,
                    genres = if (isSeries) listOf("TV Series") else listOf("Movies"),
                    synopsis = "Watch on AllMovieLand.",
                    posterUrl = img,
                    backdropUrl = img,
                    videoUrl = "",
                    source = "AllMovieLand",
                    providerId = "allmovieland",
                    providerItemId = fullLink,
                    isSeries = isSeries
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}
