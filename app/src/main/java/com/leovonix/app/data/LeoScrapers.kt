package com.leovonix.app.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.net.URI


private const val SCRAPER_TAG = "LEOVONIX_Scraper"

/** Diagnostic log for scraper failures: HTTP status (from Network's exception message) or selector misses. */
internal fun scraperLog(provider: String, stage: String, message: String) {
    Log.d(SCRAPER_TAG, "[$provider] $stage: $message")
}

/** Matches hubcloud / vcloud / hubdrive host links on a download page (host-anchored, not a loose substring). */
private val HUB_LINK_REGEX = Regex("""https?://(?:[a-z0-9-]+\.)*(?:hubcloud|vcloud|hubdrive)\.[a-z]+/(?:drive|file|packs)/[a-zA-Z0-9]+""")

object HindMoviezScraper {
    var domain = "https://v5.hindmovie.im"
    // Fallback domains: https://hindmoviez.org, https://hindmoviez.pro, https://v4.hindmovie.im

    private fun absUrl(base: String, url: String): String {
        if (url.isBlank()) return url
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
        return runCatching { URI(base).resolve(url).toString() }.getOrDefault(url)
    }

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        val searchUrl = "$domain/?s=${URLEncoder.encode(query, "UTF-8")}"
        val html = runCatching { Network.getText(searchUrl, mapOf("Referer" to domain)) }
            .onFailure { scraperLog("hindmoviez", "search", "request failed for '$query': ${it.message}") }
            .getOrNull() ?: return@withContext emptyList()
        val articles = Regex("""<article[^>]*>[\s\S]*?</article>""").findAll(html).toList()
        if (articles.isEmpty()) scraperLog("hindmoviez", "search", "selector matched 0 items for '$query' (html ${html.length} chars) at $searchUrl")
        val list = mutableListOf<Media>()
        val tokens = query.lowercase().split(Regex("[^a-z0-9]+")).map { it.trim() }.filter { it.length >= 3 }

        for (art in articles) {
            val content = art.value
            val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
            val titleMatch = Regex("""aria-label="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: Regex("""class="entry-title-link"[^>]*>([^<]+)</a>""").find(content)?.groupValues?.get(1)
                ?: Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: continue

            val cleanTitle = titleMatch.lowercase()
            val qLower = query.lowercase().trim()
            val matches = if (cleanTitle.contains(qLower)) {
                true
            } else if (tokens.size >= 2) {
                tokens.all { token -> cleanTitle.contains(token) }
            } else if (tokens.isNotEmpty()) {
                tokens.any { token -> cleanTitle.contains(token) }
            } else {
                true
            }
            if (!matches) continue

            val imgRaw = Regex("""<img[^>]+src="([^"]+)"""").find(content)?.groupValues?.get(1).orEmpty()
            val img = absUrl(domain, imgRaw)
            val fullLink = if (link.startsWith("http")) link else absUrl(domain, link)
            val isSeries = titleMatch.contains("Season", true) || titleMatch.contains("Series", true) || link.contains("season", true)
            list += Media(
                id = "hindmoviez:${fullLink.hashCode()}",
                title = cleanText(titleMatch, 140),
                year = parseYear(titleMatch),
                rating = 8.0,
                durationMinutes = 0,
                genres = if (isSeries) listOf("Web Series", "Hindi") else listOf("Hindi", "Movies"),
                synopsis = "Stream directly from HindMoviez server.",
                posterUrl = img,
                backdropUrl = img,
                videoUrl = "",
                source = "HindMoviez",
                providerId = "hindmoviez",
                providerItemId = fullLink,
                isSeries = isSeries
            )
        }
        if (list.isEmpty() && articles.isNotEmpty()) scraperLog("hindmoviez", "search", "${articles.size} items, 0 passed the title filter for '$query'")
        list
    }

    private val seasonLinksCache = java.util.concurrent.ConcurrentHashMap<String, Map<Int, List<String>>>()

    suspend fun loadEpisodes(pageUrl: String): List<Season> = withContext(Dispatchers.IO) {
        runCatching {
            val html = Network.getText(pageUrl, mapOf("Referer" to domain))
            val seasonMvMap = mutableMapOf<Int, MutableList<String>>()

            // 1. Group links by heading (e.g. Season 1, Season 2, ...)
            val sections = html.split(Regex("(?i)<h[2-4][^>]*>"))
            for (sec in sections) {
                val heading = sec.substringBefore("</").lowercase()
                val sNum = Regex("""season\s*0*(\d+)""").find(heading)?.groupValues?.get(1)?.toIntOrNull()
                if (sNum != null) {
                    val links = Regex("""href="([^"]*(?:mvlink\.blog/web/\d+|mvlink\.blog/\d+|episode\.joshapp\.blog/\d+))"""").findAll(sec).map { it.groupValues[1] }.toList()
                    if (links.isNotEmpty()) {
                        seasonMvMap.getOrPut(sNum) { mutableListOf() }.addAll(links)
                    }
                }
            }

            // Fallback: if no season headings found, gather all mvlinks or joshLinks
            if (seasonMvMap.isEmpty()) {
                val mvlinks = Regex("""href="([^"]*(?:mvlink\.blog/web/\d+|mvlink\.blog/\d+))"""").findAll(html).map { it.groupValues[1] }.toList()
                val joshLinks = Regex("""href="([^"]*(?:episode\.joshapp\.blog/\d+|joshapp\.blog/\d+))"""").findAll(html).map { it.groupValues[1] }.toList()
                if (mvlinks.isNotEmpty()) seasonMvMap[1] = mvlinks.toMutableList()
                else if (joshLinks.isNotEmpty()) seasonMvMap[1] = joshLinks.toMutableList()
            }

            if (seasonMvMap.isEmpty()) return@withContext emptyList()
            seasonLinksCache[pageUrl] = seasonMvMap

            val availableSeasonNumbers = seasonMvMap.keys.sorted()
            val initialSeasonNum = availableSeasonNumbers.first()
            val initialEpisodes = fetchEpisodesForSeason(pageUrl, initialSeasonNum, seasonMvMap[initialSeasonNum].orEmpty())

            // Return all available seasons with initial episodes populated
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

        if (targetLink.contains("joshapp")) {
            val jHtml = runCatching { Network.getText(targetLink, mapOf("Referer" to pageUrl)) }.getOrNull() ?: return emptyList()
            val boldMatches = Regex("""<a[^>]+href="([^"]*boldb\.site/\?id=[^"]+)"[^>]*>([\s\S]*?)</a>""").findAll(jHtml)
            var num = 1
            for (bm in boldMatches) {
                val link = bm.groupValues[1]
                val txt = bm.groupValues[2].replace(Regex("<[^>]+>"), "").trim()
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
        } else {
            val mHtml = runCatching { Network.getText(targetLink, mapOf("Referer" to pageUrl)) }.getOrNull() ?: return emptyList()
            val epMatches = Regex("""<a[^>]+href="([^"]*hshare\.lol/\?id=[^"]+)"[^>]*>([\s\S]*?)</a>""").findAll(mHtml)
            var num = 1
            for (m in epMatches) {
                val link = m.groupValues[1]
                val txt = m.groupValues[2].replace(Regex("<[^>]+>"), "").trim()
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
        }
        return episodes.sortedBy { it.episodeNumber }
    }

    suspend fun resolveStream(pageUrl: String, preferredQuality: String = "1080p"): String? = withContext(Dispatchers.IO) {
        runCatching {
            if (pageUrl.contains("boldb.site")) {
                val boldHtml = Network.getText(pageUrl, mapOf("Referer" to domain))
                val gdshine = Regex("""https?://gdshine\.org/s/[a-zA-Z0-9_-]+""").find(boldHtml)?.value
                if (gdshine != null) {
                    val resolved = resolveGdshine(gdshine)
                    if (!resolved.isNullOrBlank()) return@runCatching resolved
                }
                val direct = Regex("""https?://[^"'\s<>]+\.(?:mp4|mkv)[^"'\s<>]*""").find(boldHtml)?.value
                if (direct != null) return@runCatching direct
            }
            if (pageUrl.contains("hshare.lol")) {
                val hsHtml = Network.getText(pageUrl, mapOf("Referer" to domain))
                val hcloud = Regex("""href="([^"]*hcloud\.ink/redirect\.php\?url=[^"]+)"""").find(hsHtml)?.groupValues?.get(1)
                if (hcloud != null) {
                    val cleanHcloud = hcloud.replace("&amp;", "&")
                    val hcHtml = Network.getText(cleanHcloud, mapOf("Referer" to pageUrl))
                    val worker = Regex("""href="([^"]*workers\.dev/\?[^"]+)"""").find(hcHtml)?.groupValues?.get(1)
                    if (worker != null) {
                        return@runCatching worker.replace("&amp;", "&")
                    }
                }
                val gdshine = Regex("""href="([^"]*gdshine\.org/s/[a-zA-Z0-9_-]+)"""").find(hsHtml)?.groupValues?.get(1)
                if (gdshine != null) {
                    val resolved = resolveGdshine(gdshine)
                    if (!resolved.isNullOrBlank()) return@runCatching resolved
                }
            }

            val postHtml = Network.getText(pageUrl, mapOf("Referer" to domain))

            // 1. Check for mvlink.blog (web series / episode list)
            val mvlinks = Regex("""href="([^"]*(?:mvlink\.blog/web/\d+|mvlink\.blog/\d+))"""").findAll(postHtml).map { it.groupValues[1] }.toList()
            if (mvlinks.isNotEmpty()) {
                var targetMv = mvlinks.first()
                for (mv in mvlinks) {
                    val start = maxOf(0, postHtml.indexOf(mv) - 300)
                    val snip = postHtml.substring(start, postHtml.indexOf(mv)).lowercase()
                    if (preferredQuality.lowercase() in snip) {
                        targetMv = mv
                        break
                    }
                }
                val mvHtml = Network.getText(targetMv, mapOf("Referer" to pageUrl))
                val hshares = Regex("""href="([^"]*hshare\.lol/\?id=[^"]+)"""").findAll(mvHtml).map { it.groupValues[1] }.toList()
                val targetHshare = hshares.firstOrNull { it.contains(preferredQuality, ignoreCase = true) } ?: hshares.firstOrNull()
                if (targetHshare != null) {
                    val hsHtml = Network.getText(targetHshare, mapOf("Referer" to targetMv))
                    val hcloud = Regex("""href="([^"]*hcloud\.ink/redirect\.php\?url=[^"]+)"""").find(hsHtml)?.groupValues?.get(1)
                    if (hcloud != null) {
                        val cleanHcloud = hcloud.replace("&amp;", "&")
                        val hcHtml = Network.getText(cleanHcloud, mapOf("Referer" to targetHshare))
                        val worker = Regex("""href="([^"]*workers\.dev/\?[^"]+)"""").find(hcHtml)?.groupValues?.get(1)
                        if (worker != null) {
                            return@runCatching worker.replace("&amp;", "&")
                        }
                    }
                    val gdshine = Regex("""href="([^"]*gdshine\.org/s/[a-zA-Z0-9_-]+)"""").find(hsHtml)?.groupValues?.get(1)
                    if (gdshine != null) {
                        val resolved = resolveGdshine(gdshine)
                        if (!resolved.isNullOrBlank()) return@runCatching resolved
                    }
                }
            }

            // 2. Check for joshapp (movies)
            val candidates = mutableListOf<Pair<String, String>>()
            val matches = Regex("""href="([^"]*(?:links\.joshapp\.blog/\d+|joshapp\.blog/\d+))"""").findAll(postHtml)
            for (m in matches) {
                val url = m.groupValues[1]
                val start = maxOf(0, m.range.first - 320)
                val snippet = postHtml.substring(start, m.range.first).lowercase()
                val q = when {
                    "2160p" in snippet || "4k" in snippet -> "4K"
                    "1080p" in snippet -> "1080p"
                    "720p" in snippet -> "720p"
                    "480p" in snippet -> "480p"
                    else -> "1080p"
                }
                candidates.add(q to url)
            }

            val targetJosh = candidates.firstOrNull { it.first.equals(preferredQuality, ignoreCase = true) }?.second
                ?: candidates.firstOrNull { it.first == "1080p" }?.second
                ?: candidates.firstOrNull { it.first == "720p" }?.second
                ?: candidates.lastOrNull()?.second
                ?: Regex("""https?://links\.joshapp\.blog/\d+""").find(postHtml)?.value

            if (targetJosh != null) {
                val joshHtml = Network.getText(targetJosh, mapOf("Referer" to pageUrl))
                val boldb = Regex("""https?://boldb\.site/\?id=[^"'\s<>]+""").find(joshHtml)?.value
                if (boldb != null) {
                    val boldHtml = Network.getText(boldb, mapOf("Referer" to targetJosh))
                    val gdshine = Regex("""https?://gdshine\.org/s/[a-zA-Z0-9_-]+""").find(boldHtml)?.value
                    if (gdshine != null) {
                        val resolved = resolveGdshine(gdshine)
                        if (!resolved.isNullOrBlank()) return@runCatching resolved
                    }
                    val directFallback = Regex("""https?://[^"'\s<>]+\.(?:mp4|mkv)[^"'\s<>]*""").find(boldHtml)?.value
                    if (directFallback != null) return@runCatching directFallback
                }
            }

            // 3. Fallback: Any workers.dev or direct stream link in the page
            val anyWorker = Regex("""https?://[^\s"'<>]*workers\.dev/\?[^"'<>]+""").find(postHtml)?.value
            if (anyWorker != null) return@runCatching anyWorker.replace("&amp;", "&")

            null
        }.getOrNull()
    }

    private suspend fun resolveGdshine(gdshineUrl: String): String? {
        val shortId = gdshineUrl.trimEnd('/').substringAfterLast('/')
        val infoJsonStr = runCatching { Network.getText("https://gdshine.org/api/files/s/$shortId", mapOf("Referer" to gdshineUrl)) }.getOrNull() ?: return null
        val fileId = Regex(""""id"\s*:\s*"([^"]+)"""").find(infoJsonStr)?.groupValues?.get(1) ?: return null
        val workerJsonStr = runCatching {
            Network.postJson(
                "https://gdshine.org/api/downloads/$fileId/via-worker",
                "{}",
                mapOf("Referer" to gdshineUrl, "Content-Type" to "application/json")
            )
        }.getOrNull() ?: return null
        val copyUrl = Regex(""""copyUrl"\s*:\s*"([^"]+)"""").find(workerJsonStr)?.groupValues?.get(1)
            ?: Regex(""""streamUrl"\s*:\s*"([^"]+)"""").find(workerJsonStr)?.groupValues?.get(1)
        return copyUrl?.replace("\\/", "/")
    }
}

object HDHub4uScraper {
    var domain = "https://hdhub4u.hot"
    // Fallback: https://hdhub4u.ink, https://hdhub4u.tv, https://hdhub4u.ltd, https://hdhub4u.mx

    private fun absUrl(base: String, url: String): String {
        if (url.isBlank()) return url
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
        return runCatching { URI(base).resolve(url).toString() }.getOrDefault(url)
    }

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        val searchUrl = "$domain/?s=${URLEncoder.encode(query, "UTF-8")}"
        val html = runCatching { Network.getText(searchUrl, mapOf("Referer" to domain)) }
            .onFailure { scraperLog("hdhub4u", "search", "request failed for '$query': ${it.message}") }
            .getOrNull() ?: return@withContext emptyList()
        val figures = Regex("""<figure[\s\S]*?</figure>""").findAll(html).toList()
        if (figures.isEmpty()) scraperLog("hdhub4u", "search", "selector matched 0 items for '$query' (html ${html.length} chars) at $searchUrl")
        val list = mutableListOf<Media>()
        val tokens = query.lowercase().split(Regex("[^a-z0-9]+")).map { it.trim() }.filter { it.length >= 3 }

        for (fig in figures) {
            val content = fig.value
            val linkMatch = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
            val label = Regex("""aria-label="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue

            val cleanTitle = label.lowercase()
            val qLower = query.lowercase().trim()
            val matches = if (cleanTitle.contains(qLower)) {
                true
            } else if (tokens.size >= 2) {
                tokens.all { token -> cleanTitle.contains(token) }
            } else if (tokens.isNotEmpty()) {
                tokens.any { token -> cleanTitle.contains(token) }
            } else {
                true
            }
            if (!matches) continue

            val imgRaw = Regex("""src="([^"]+)"""").find(content)?.groupValues?.get(1).orEmpty()
            val img = absUrl(domain, imgRaw)
            val fullLink = if (linkMatch.startsWith("http")) linkMatch else absUrl(domain, linkMatch)
            list += Media(
                id = "hdhub4u:${fullLink.hashCode()}",
                title = cleanText(label.substringBefore("|").substringBefore("[").trim(), 140),
                year = parseYear(label),
                rating = 8.1,
                durationMinutes = 0,
                genres = listOf("Bollywood", "Series"),
                synopsis = cleanText(label, 300),
                posterUrl = img,
                backdropUrl = img,
                videoUrl = "",
                source = "HDHub4u",
                providerId = "hdhub4u",
                providerItemId = fullLink
            )
        }
        if (list.isEmpty() && figures.isNotEmpty()) scraperLog("hdhub4u", "search", "${figures.size} items, 0 passed the title filter for '$query'")
        list
    }

    suspend fun resolveStream(pageUrl: String, preferredQuality: String = "1080p"): String? = withContext(Dispatchers.IO) {
        runCatching {
            val postHtml = Network.getText(pageUrl, mapOf("Referer" to domain))

            // Extract all hubdrive / hubcloud candidates with quality
            val candidates = mutableListOf<Pair<String, String>>()
            val matches = Regex("""href="([^"]*(?:hubdrive\.blog/file/\d+|hubcloud\.[a-z]+/drive/[a-zA-Z0-9]+))"""").findAll(postHtml)
            for (m in matches) {
                val url = m.groupValues[1]
                val start = maxOf(0, m.range.first - 280)
                val snippet = postHtml.substring(start, m.range.first).lowercase()
                val q = when {
                    "2160p" in snippet || "4k" in snippet -> "4K"
                    "1080p" in snippet -> "1080p"
                    "720p" in snippet -> "720p"
                    "480p" in snippet -> "480p"
                    else -> "1080p"
                }
                candidates.add(q to url)
            }

            var chosenUrl = candidates.firstOrNull { it.first.equals(preferredQuality, ignoreCase = true) }?.second
                ?: candidates.firstOrNull { it.first == "1080p" }?.second
                ?: candidates.firstOrNull { it.first == "720p" }?.second
                ?: candidates.lastOrNull()?.second
                ?: Regex("""https?://hubcloud\.[a-z]+/drive/[a-zA-Z0-9]+""").find(postHtml)?.value

            if (chosenUrl == null) {
                val hubdrive = Regex("""https?://hubdrive\.blog/file/\d+""").find(postHtml)?.value
                    ?: Regex("""https?://hubdrive\.blog/packs/[a-zA-Z0-9]+""").find(postHtml)?.value
                if (hubdrive != null) {
                    val driveHtml = Network.getText(hubdrive, mapOf("Referer" to pageUrl))
                    chosenUrl = Regex("""https?://hubcloud\.[a-z]+/drive/[a-zA-Z0-9]+""").find(driveHtml)?.value
                }
            }

            if (chosenUrl == null) {
                scraperLog("hdhub4u", "resolve", "no hubdrive/hubcloud link on $pageUrl (html ${postHtml.length} chars)")
                return@runCatching null
            }

            resolveCloudLink(chosenUrl, "https://hubdrive.blog/")
        }.onFailure { scraperLog("hdhub4u", "resolve", "failed for $pageUrl: ${it.message}") }
            .getOrNull()
    }

    /**
     * Resolves a hubcloud / vcloud "drive" page -> gamerxyt -> direct file URL.
     * Shared by Bollyflix, Moviesmod and MoviesDrive, which use the same hosting chain.
     * HTTP 301/302 hops are followed by Network's OkHttp client with Referer/User-Agent preserved.
     */
    suspend fun resolveCloudLink(cloudUrl: String, referer: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val cloudHtml = Network.getText(cloudUrl, mapOf("Referer" to referer))
            val gamerUrl = Regex("""https?://gamerxyt\.com/hubcloud\.php\?[^"'\s<>]+""").find(cloudHtml)?.value
                ?.replace("&amp;", "&")
                ?: run {
                    scraperLog("hdhub4u", "cloud", "no gamerxyt link on $cloudUrl (html ${cloudHtml.length} chars)")
                    return@runCatching null
                }

            val gamerHtml = Network.getText(gamerUrl, mapOf("Referer" to cloudUrl))

            val r2Link = Regex("""https?://[^"'\s<>]+\.r2\.cloudflarestorage\.com/[^"'\s<>]+""").find(gamerHtml)?.value
            if (r2Link != null) {
                return@runCatching r2Link.replace("&amp;", "&")
            }

            val pixelLink = Regex("""https?://pixeldrain\.com/u/([a-zA-Z0-9]+)""").find(gamerHtml)?.groupValues?.get(1)
            if (pixelLink != null) {
                return@runCatching "https://pixeldrain.com/api/file/$pixelLink"
            }

            val genericVideo = Regex("""https?://[^"'\s<>]+\.(?:mp4|mkv)[^"'\s<>]*""").find(gamerHtml)?.value
            if (genericVideo == null) scraperLog("hdhub4u", "cloud", "no r2/pixeldrain/mp4/mkv link on $gamerUrl")
            genericVideo?.replace("&amp;", "&")
        }.onFailure { scraperLog("hdhub4u", "cloud", "failed for $cloudUrl: ${it.message}") }
            .getOrNull()
    }
}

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

object VegaMoviesScraper {
    var domain = "https://vegamovies.fail"
    // Fallback: https://vegamovies.li, https://vegamovies.nl, https://vegamovies.skin

    private fun absUrl(base: String, url: String): String {
        if (url.isBlank()) return url
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
        return runCatching { URI(base).resolve(url).toString() }.getOrDefault(url)
    }

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/?s=${URLEncoder.encode(query, "UTF-8")}"
            val html = Network.getText(url, mapOf("Referer" to domain))
            val articles = Regex("""<article[^>]*>[\s\S]*?</article>""").findAll(html).toList()
            if (articles.isEmpty()) scraperLog("vegamovies", "search", "selector <article> matched 0 items for '$query' (html ${html.length} chars) at $url")
            val list = mutableListOf<Media>()
            val tokens = query.lowercase().split(Regex("[^a-z0-9]+")).map { it.trim() }.filter { it.length >= 3 }

            for (art in articles) {
                val content = art.value
                val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
                val titleMatch = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: Regex("""class="entry-title-link"[^>]*>([^<]+)</a>""").find(content)?.groupValues?.get(1)
                    ?: continue

                val cleanTitle = titleMatch.lowercase()
                val qLower = query.lowercase().trim()
                val matches = if (cleanTitle.contains(qLower)) {
                    true
                } else if (tokens.size >= 2) {
                    tokens.all { token -> cleanTitle.contains(token) }
                } else if (tokens.isNotEmpty()) {
                    tokens.any { token -> cleanTitle.contains(token) }
                } else {
                    true
                }
                if (!matches) continue

                val imgRaw = Regex("""<img[^>]+src="([^"]+)"""").find(content)?.groupValues?.get(1).orEmpty()
                val img = absUrl(domain, imgRaw)
                val fullLink = if (link.startsWith("http")) link else absUrl(domain, link)
                list += Media(
                    id = "vegamovies:${fullLink.hashCode()}",
                    title = cleanText(titleMatch, 140),
                    year = parseYear(titleMatch),
                    rating = 8.3,
                    durationMinutes = 0,
                    genres = listOf("VegaMovies", "Dual Audio"),
                    synopsis = "Stream high-speed 4K/1080p release from VegaMovies.",
                    posterUrl = img,
                    backdropUrl = img,
                    videoUrl = "",
                    source = "VegaMovies",
                    providerId = "vegamovies",
                    providerItemId = fullLink,
                    isSeries = titleMatch.contains("Season", true) || titleMatch.contains("Series", true)
                )
            }
            if (list.isEmpty()) scraperLog("vegamovies", "search", "0 results passed the title filter for '$query'")
            list
        }.onFailure { scraperLog("vegamovies", "search", "request failed for '$query': ${it.message}") }
            .getOrDefault(emptyList())
    }

    suspend fun resolveStream(pageUrl: String, preferredQuality: String = "1080p"): String? = withContext(Dispatchers.IO) {
        runCatching {
            val html = Network.getText(pageUrl, mapOf("Referer" to domain))
            val vcloud = Regex("""https?://[^\s"'<>]*vcloud[^\s"'<>]*""").find(html)?.value
                ?: Regex("""https?://[^\s"'<>]*hubcloud[^\s"'<>]*""").find(html)?.value
            if (vcloud != null) {
                return@runCatching HDHub4uScraper.resolveStream(pageUrl, preferredQuality)
            }
            scraperLog("vegamovies", "resolve", "no hubcloud/vcloud/hubdrive/direct link found on $pageUrl (html ${html.length} chars)")
            null
        }.onFailure { scraperLog("vegamovies", "resolve", "failed for $pageUrl: ${it.message}") }
            .getOrNull()
    }
}

object VidSrcScraper {
    fun getMovieEmbedUrl(imdbId: String): String =
        "https://vidsrc.to/embed/movie/$imdbId"

    fun getTvEmbedUrl(imdbId: String, season: Int = 1, episode: Int = 1): String =
        "https://vidsrc.to/embed/tv/$imdbId/$season/$episode"
}

object HiAnimeScraper {
    var domain = "https://hianime.to"
    // Fallback: https://hianime.tv, https://hianime.city, https://aniwatchtv.to

    private fun absUrl(base: String, url: String): String {
        if (url.isBlank()) return url
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
        return runCatching { URI(base).resolve(url).toString() }.getOrDefault(url)
    }

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/search?keyword=${URLEncoder.encode(query, "UTF-8")}"
            val html = Network.getText(url, mapOf("Referer" to domain))
            val items = Regex("""<div class="flw-item"[^>]*>[\s\S]*?</div>\s*</div>\s*</div>""").findAll(html)
            val list = mutableListOf<Media>()
            val tokens = query.lowercase().split(Regex("[^a-z0-9]+")).map { it.trim() }.filter { it.length >= 3 }

            for (item in items) {
                val content = item.value
                val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
                val titleMatch = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: Regex("""<h3[^>]*>([^<]+)</h3>""").find(content)?.groupValues?.get(1)
                    ?: continue

                val cleanTitle = titleMatch.lowercase()
                val qLower = query.lowercase().trim()
                val matches = if (cleanTitle.contains(qLower)) {
                    true
                } else if (tokens.size >= 2) {
                    tokens.all { token -> cleanTitle.contains(token) }
                } else if (tokens.isNotEmpty()) {
                    tokens.any { token -> cleanTitle.contains(token) }
                } else {
                    true
                }
                if (!matches) continue

                val imgRaw = Regex("""<img[^>]+src="([^"]+)"""").find(content)?.groupValues?.get(1).orEmpty()
                val img = absUrl(domain, imgRaw)
                val fullLink = if (link.startsWith("http")) link else absUrl(domain, link)
                list += Media(
                    id = "hianime:${fullLink.hashCode()}",
                    title = cleanText(titleMatch, 140),
                    year = parseYear(titleMatch),
                    rating = 8.5,
                    durationMinutes = 0,
                    genres = listOf("Anime", "Sub/Dub"),
                    synopsis = "Watch on HiAnime.",
                    posterUrl = img,
                    backdropUrl = img,
                    videoUrl = "",
                    source = "HiAnime",
                    providerId = "hianime",
                    providerItemId = fullLink,
                    isSeries = true
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}

object AnimePaheScraper {
    var domain = "https://animepahe.ru"
    // Fallback: https://animepahe.com, https://animepahe.me

    private fun absUrl(base: String, url: String): String {
        if (url.isBlank()) return url
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
        return runCatching { URI(base).resolve(url).toString() }.getOrDefault(url)
    }

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/api?m=search&q=${URLEncoder.encode(query, "UTF-8")}"
            val json = Network.getText(url)
            val data = org.json.JSONObject(json).optJSONArray("data") ?: return@runCatching emptyList()
            val list = mutableListOf<Media>()

            for (i in 0 until data.length()) {
                val anime = data.optJSONObject(i) ?: continue
                val title = anime.optString("title")
                val session = anime.optString("session")
                val poster = anime.optString("poster")
                val year = anime.optInt("year", 0)

                val fullLink = "$domain/anime/$session"
                val img = absUrl(domain, poster)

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
    // Fallback: https://goojara.ch, https://goojara.to, https://goojara.cc

    private fun absUrl(base: String, url: String): String {
        if (url.isBlank()) return url
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
        return runCatching { URI(base).resolve(url).toString() }.getOrDefault(url)
    }

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/search.php?q=${URLEncoder.encode(query, "UTF-8")}"
            val html = Network.getText(url, mapOf("Referer" to domain))
            val items = Regex("""<div class="movie-item"[^>]*>[\s\S]*?</div>\s*</div>""").findAll(html)
            val list = mutableListOf<Media>()
            val tokens = query.lowercase().split(Regex("[^a-z0-9]+")).map { it.trim() }.filter { it.length >= 3 }

            for (item in items) {
                val content = item.value
                val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
                val titleMatch = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: continue

                val cleanTitle = titleMatch.lowercase()
                val qLower = query.lowercase().trim()
                val matches = if (cleanTitle.contains(qLower)) {
                    true
                } else if (tokens.size >= 2) {
                    tokens.all { token -> cleanTitle.contains(token) }
                } else if (tokens.isNotEmpty()) {
                    tokens.any { token -> cleanTitle.contains(token) }
                } else {
                    true
                }
                if (!matches) continue

                val imgRaw = Regex("""<img[^>]+src="([^"]+)"""").find(content)?.groupValues?.get(1).orEmpty()
                val img = absUrl(domain, imgRaw)
                val fullLink = if (link.startsWith("http")) link else absUrl(domain, link)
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
    // Fallback: https://cinemacity.cc, https://cinemacity.tv

    private fun absUrl(base: String, url: String): String {
        if (url.isBlank()) return url
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
        return runCatching { URI(base).resolve(url).toString() }.getOrDefault(url)
    }

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/search/${URLEncoder.encode(query, "UTF-8")}"
            val html = Network.getText(url, mapOf("Referer" to domain))
            val items = Regex("""<div class="ml-item"[^>]*>[\s\S]*?</div>\s*</div>""").findAll(html)
            val list = mutableListOf<Media>()
            val tokens = query.lowercase().split(Regex("[^a-z0-9]+")).map { it.trim() }.filter { it.length >= 3 }

            for (item in items) {
                val content = item.value
                val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
                val titleMatch = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: continue

                val cleanTitle = titleMatch.lowercase()
                val qLower = query.lowercase().trim()
                val matches = if (cleanTitle.contains(qLower)) {
                    true
                } else if (tokens.size >= 2) {
                    tokens.all { token -> cleanTitle.contains(token) }
                } else if (tokens.isNotEmpty()) {
                    tokens.any { token -> cleanTitle.contains(token) }
                } else {
                    true
                }
                if (!matches) continue

                val imgRaw = Regex("""<img[^>]+src="([^"]+)"""").find(content)?.groupValues?.get(1).orEmpty()
                val img = absUrl(domain, imgRaw)
                val fullLink = if (link.startsWith("http")) link else absUrl(domain, link)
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
    // Fallback: https://torrastream.to, https://torrastream.tv

    private fun absUrl(base: String, url: String): String {
        if (url.isBlank()) return url
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
        return runCatching { URI(base).resolve(url).toString() }.getOrDefault(url)
    }

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/search?q=${URLEncoder.encode(query, "UTF-8")}"
            val html = Network.getText(url, mapOf("Referer" to domain))
            val items = Regex("""<div class="result-item"[^>]*>[\s\S]*?</div>""").findAll(html)
            val list = mutableListOf<Media>()
            val tokens = query.lowercase().split(Regex("[^a-z0-9]+")).map { it.trim() }.filter { it.length >= 3 }

            for (item in items) {
                val content = item.value
                val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
                val titleMatch = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: Regex("""<h3[^>]*>([^<]+)</h3>""").find(content)?.groupValues?.get(1)
                    ?: continue

                val cleanTitle = titleMatch.lowercase()
                val qLower = query.lowercase().trim()
                val matches = if (cleanTitle.contains(qLower)) {
                    true
                } else if (tokens.size >= 2) {
                    tokens.all { token -> cleanTitle.contains(token) }
                } else if (tokens.isNotEmpty()) {
                    tokens.any { token -> cleanTitle.contains(token) }
                } else {
                    true
                }
                if (!matches) continue

                val imgRaw = Regex("""<img[^>]+src="([^"]+)"""").find(content)?.groupValues?.get(1).orEmpty()
                val img = absUrl(domain, imgRaw)
                val fullLink = if (link.startsWith("http")) link else absUrl(domain, link)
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
    // Fallback: https://yts.am, https://yts.lt, https://yts.ag

    private fun absUrl(base: String, url: String): String {
        if (url.isBlank()) return url
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
        return runCatching { URI(base).resolve(url).toString() }.getOrDefault(url)
    }

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/api/v2/list_movies.json?query_term=${URLEncoder.encode(query, "UTF-8")}&limit=20"
            val json = Network.getText(url)
            val data = org.json.JSONObject(json).optJSONObject("data") ?: return@runCatching emptyList()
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

                val img = absUrl(domain, mediumCover)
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
                    backdropUrl = absUrl(domain, background),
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
    // Fallback: https://streamplay.cc, https://streamplay.tv

    private fun absUrl(base: String, url: String): String {
        if (url.isBlank()) return url
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
        return runCatching { URI(base).resolve(url).toString() }.getOrDefault(url)
    }

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/search?q=${URLEncoder.encode(query, "UTF-8")}"
            val html = Network.getText(url, mapOf("Referer" to domain))
            val items = Regex("""<div class="movie-item"[^>]*>[\s\S]*?</div>\s*</div>""").findAll(html)
            val list = mutableListOf<Media>()
            val tokens = query.lowercase().split(Regex("[^a-z0-9]+")).map { it.trim() }.filter { it.length >= 3 }

            for (item in items) {
                val content = item.value
                val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
                val titleMatch = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: continue

                val cleanTitle = titleMatch.lowercase()
                val qLower = query.lowercase().trim()
                val matches = if (cleanTitle.contains(qLower)) {
                    true
                } else if (tokens.size >= 2) {
                    tokens.all { token -> cleanTitle.contains(token) }
                } else if (tokens.isNotEmpty()) {
                    tokens.any { token -> cleanTitle.contains(token) }
                } else {
                    true
                }
                if (!matches) continue

                val imgRaw = Regex("""<img[^>]+src="([^"]+)"""").find(content)?.groupValues?.get(1).orEmpty()
                val img = absUrl(domain, imgRaw)
                val fullLink = if (link.startsWith("http")) link else absUrl(domain, link)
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
    // Fallback: https://allmovieland.to, https://allmovieland.cc

    private fun absUrl(base: String, url: String): String {
        if (url.isBlank()) return url
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
        return runCatching { URI(base).resolve(url).toString() }.getOrDefault(url)
    }

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/search?q=${URLEncoder.encode(query, "UTF-8")}"
            val html = Network.getText(url, mapOf("Referer" to domain))
            val items = Regex("""<div class="movie-item"[^>]*>[\s\S]*?</div>\s*</div>""").findAll(html)
            val list = mutableListOf<Media>()
            val tokens = query.lowercase().split(Regex("[^a-z0-9]+")).map { it.trim() }.filter { it.length >= 3 }

            for (item in items) {
                val content = item.value
                val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
                val titleMatch = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: continue

                val cleanTitle = titleMatch.lowercase()
                val qLower = query.lowercase().trim()
                val matches = if (cleanTitle.contains(qLower)) {
                    true
                } else if (tokens.size >= 2) {
                    tokens.all { token -> cleanTitle.contains(token) }
                } else if (tokens.isNotEmpty()) {
                    tokens.any { token -> cleanTitle.contains(token) }
                } else {
                    true
                }
                if (!matches) continue

                val imgRaw = Regex("""<img[^>]+src="([^"]+)"""").find(content)?.groupValues?.get(1).orEmpty()
                val img = absUrl(domain, imgRaw)
                val fullLink = if (link.startsWith("http")) link else absUrl(domain, link)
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

object BollyflixScraper {
    var domain = "https://new1.bollyflix.tours"
    // Fallback: https://bollyflix.to, https://bollyflix.org

    private fun absUrl(base: String, url: String): String {
        if (url.isBlank()) return url
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
        return runCatching { URI(base).resolve(url).toString() }.getOrDefault(url)
    }

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/?s=${URLEncoder.encode(query, "UTF-8")}"
            val html = Network.getText(url, mapOf("Referer" to domain))
            val items = Regex("""<article[^>]*>[\s\S]*?</article>""").findAll(html).toList()
            if (items.isEmpty()) scraperLog("bollyflix", "search", "selector <article> matched 0 items for '$query' (html ${html.length} chars) at $url")
            val list = mutableListOf<Media>()
            val tokens = query.lowercase().split(Regex("[^a-z0-9]+")).map { it.trim() }.filter { it.length >= 3 }

            for (item in items) {
                val content = item.value
                val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
                val titleMatch = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: continue

                val cleanTitle = titleMatch.lowercase()
                val qLower = query.lowercase().trim()
                val matches = if (cleanTitle.contains(qLower)) {
                    true
                } else if (tokens.size >= 2) {
                    tokens.all { token -> cleanTitle.contains(token) }
                } else if (tokens.isNotEmpty()) {
                    tokens.any { token -> cleanTitle.contains(token) }
                } else {
                    true
                }
                if (!matches) continue

                val imgRaw = Regex("""<img[^>]+src="([^"]+)"""").find(content)?.groupValues?.get(1).orEmpty()
                val img = absUrl(domain, imgRaw)
                val fullLink = if (link.startsWith("http")) link else absUrl(domain, link)
                val isSeries = titleMatch.contains("Season", true) || titleMatch.contains("Series", true) || link.contains("season", true)
                list += Media(
                    id = "bollyflix:${fullLink.hashCode()}",
                    title = cleanText(titleMatch, 140),
                    year = parseYear(titleMatch),
                    rating = 8.0,
                    durationMinutes = 0,
                    genres = if (isSeries) listOf("Web Series", "Bollywood") else listOf("Movies", "Bollywood"),
                    synopsis = "Watch on Bollyflix.",
                    posterUrl = img,
                    backdropUrl = img,
                    videoUrl = "",
                    source = "Bollyflix",
                    providerId = "bollyflix",
                    providerItemId = fullLink,
                    isSeries = isSeries
                )
            }
            if (list.isEmpty()) scraperLog("bollyflix", "search", "0 results passed the title filter for '$query'")
            list
        }.onFailure { scraperLog("bollyflix", "search", "request failed for '$query': ${it.message}") }
            .getOrDefault(emptyList())
    }

    suspend fun resolveStream(pageUrl: String, preferredQuality: String = "1080p"): String? = withContext(Dispatchers.IO) {
        runCatching {
            // download page -> hubcloud/vcloud -> gamerxyt -> direct stream
            val html = Network.getText(pageUrl, mapOf("Referer" to domain))
            // 1) hubcloud / vcloud / hubdrive chain via the HDHub4u resolver; fall through on failure
            if (HUB_LINK_REGEX.containsMatchIn(html)) {
                HDHub4uScraper.resolveStream(pageUrl, preferredQuality)?.let { return@runCatching it }
            }
            // 1b) vcloud / hubcloud drive link on the page itself (HDHub4u's resolver doesn't know vcloud)
            Regex("""https?://(?:hubcloud|vcloud)\.[a-z]+/drive/[a-zA-Z0-9]+""").find(html)?.value
                ?.let { cloud -> HDHub4uScraper.resolveCloudLink(cloud, pageUrl) }
                ?.let { return@runCatching it }
            // 2) Direct video file links (mp4, mkv, m3u8)
            val direct = Regex("""https?://[^"'\s<>]+\.(?:mp4|mkv|m3u8)[^"'\s<>]*""").find(html)?.value
            if (direct != null) return@runCatching direct.replace("&amp;", "&")
            // 3) hubdrive file page -> hubcloud drive page -> direct
            val hubdrive = Regex("""https?://hubdrive\.[a-z]+/file/\d+""").find(html)?.value
            if (hubdrive != null) {
                val driveHtml = Network.getText(hubdrive, mapOf("Referer" to pageUrl))
                val cloud = Regex("""https?://(?:hubcloud|vcloud)\.[a-z]+/drive/[a-zA-Z0-9]+""").find(driveHtml)?.value
                if (cloud != null) HDHub4uScraper.resolveCloudLink(cloud, hubdrive)?.let { return@runCatching it }
            }
            scraperLog("bollyflix", "resolve", "no hubcloud/vcloud/hubdrive/direct link found on $pageUrl (html ${html.length} chars)")
            null
        }.onFailure { scraperLog("bollyflix", "resolve", "failed for $pageUrl: ${it.message}") }
            .getOrNull()
    }
}

object MoviesDriveScraper {
    var domain = "https://new5.moviesdrive.cyou"
    // Fallback: https://moviesdrives.bid, https://moviedrive.org, https://moviesdrives.cfd

    private fun absUrl(base: String, url: String): String {
        if (url.isBlank()) return url
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
        return runCatching { URI(base).resolve(url).toString() }.getOrDefault(url)
    }

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/search.html?q=${URLEncoder.encode(query, "UTF-8")}"
            val html = Network.getText(url, mapOf("Referer" to domain))
            val items = Regex("""<article[^>]*>[\s\S]*?</article>""").findAll(html).toList()
            if (items.isEmpty()) scraperLog("moviesdrive", "search", "selector <article> matched 0 items for '$query' (html ${html.length} chars) at $url")
            val list = mutableListOf<Media>()
            val tokens = query.lowercase().split(Regex("[^a-z0-9]+")).map { it.trim() }.filter { it.length >= 3 }

            for (item in items) {
                val content = item.value
                val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
                val titleMatch = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: continue

                val cleanTitle = titleMatch.lowercase()
                val qLower = query.lowercase().trim()
                val matches = if (cleanTitle.contains(qLower)) {
                    true
                } else if (tokens.size >= 2) {
                    tokens.all { token -> cleanTitle.contains(token) }
                } else if (tokens.isNotEmpty()) {
                    tokens.any { token -> cleanTitle.contains(token) }
                } else {
                    true
                }
                if (!matches) continue

                val imgRaw = Regex("""<img[^>]+src="([^"]+)"""").find(content)?.groupValues?.get(1).orEmpty()
                val img = absUrl(domain, imgRaw)
                val fullLink = if (link.startsWith("http")) link else absUrl(domain, link)
                val isSeries = titleMatch.contains("Season", true) || titleMatch.contains("Series", true) || link.contains("season", true)
                list += Media(
                    id = "moviesdrive:${fullLink.hashCode()}",
                    title = cleanText(titleMatch, 140),
                    year = parseYear(titleMatch),
                    rating = 8.2,
                    durationMinutes = 0,
                    genres = if (isSeries) listOf("Web Series") else listOf("Movies"),
                    synopsis = "High quality streaming from MoviesDrive.",
                    posterUrl = img,
                    backdropUrl = img,
                    videoUrl = "",
                    source = "MoviesDrive",
                    providerId = "moviesdrive",
                    providerItemId = fullLink,
                    isSeries = isSeries
                )
            }
            if (list.isEmpty()) scraperLog("moviesdrive", "search", "0 results passed the title filter for '$query'")
            list
        }.onFailure { scraperLog("moviesdrive", "search", "request failed for '$query': ${it.message}") }
            .getOrDefault(emptyList())
    }

    suspend fun resolveStream(pageUrl: String, preferredQuality: String = "1080p"): String? = withContext(Dispatchers.IO) {
        runCatching {
            val html = Network.getText(pageUrl, mapOf("Referer" to domain))
            // 1) hubcloud / vcloud / hubdrive chain via the HDHub4u resolver; fall through on failure
            if (HUB_LINK_REGEX.containsMatchIn(html)) {
                HDHub4uScraper.resolveStream(pageUrl, preferredQuality)?.let { return@runCatching it }
            }
            // 1b) vcloud / hubcloud drive link on the page itself (HDHub4u's resolver doesn't know vcloud)
            Regex("""https?://(?:hubcloud|vcloud)\.[a-z]+/drive/[a-zA-Z0-9]+""").find(html)?.value
                ?.let { cloud -> HDHub4uScraper.resolveCloudLink(cloud, pageUrl) }
                ?.let { return@runCatching it }
            // 2) Direct video file links (mp4, mkv, m3u8)
            val direct = Regex("""https?://[^"'\s<>]+\.(?:mp4|mkv|m3u8)[^"'\s<>]*""").find(html)?.value
            if (direct != null) return@runCatching direct.replace("&amp;", "&")
            // 3) hubdrive file page -> hubcloud drive page -> direct
            val hubdrive = Regex("""https?://hubdrive\.[a-z]+/file/\d+""").find(html)?.value
            if (hubdrive != null) {
                val driveHtml = Network.getText(hubdrive, mapOf("Referer" to pageUrl))
                val cloud = Regex("""https?://(?:hubcloud|vcloud)\.[a-z]+/drive/[a-zA-Z0-9]+""").find(driveHtml)?.value
                if (cloud != null) HDHub4uScraper.resolveCloudLink(cloud, hubdrive)?.let { return@runCatching it }
            }
            scraperLog("moviesdrive", "resolve", "no hubcloud/vcloud/hubdrive/direct link found on $pageUrl (html ${html.length} chars)")
            null
        }.onFailure { scraperLog("moviesdrive", "resolve", "failed for $pageUrl: ${it.message}") }
            .getOrNull()
    }
}

object MoviesmodScraper {
    var domain = "https://moviesmod.free"
    // Fallback: https://moviesmod.org

    private fun absUrl(base: String, url: String): String {
        if (url.isBlank()) return url
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
        return runCatching { URI(base).resolve(url).toString() }.getOrDefault(url)
    }

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$domain/search/${URLEncoder.encode(query, "UTF-8")}"
            val html = Network.getText(url, mapOf("Referer" to domain))
            val items = Regex("""<article[^>]*>[\s\S]*?</article>""").findAll(html).toList()
            if (items.isEmpty()) scraperLog("moviesmod", "search", "selector <article> matched 0 items for '$query' (html ${html.length} chars) at $url")
            val list = mutableListOf<Media>()
            val tokens = query.lowercase().split(Regex("[^a-z0-9]+")).map { it.trim() }.filter { it.length >= 3 }

            for (item in items) {
                val content = item.value
                val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
                val titleMatch = Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: Regex("""alt="([^"]+)"""").find(content)?.groupValues?.get(1)
                    ?: continue

                val cleanTitle = titleMatch.lowercase()
                val qLower = query.lowercase().trim()
                val matches = if (cleanTitle.contains(qLower)) {
                    true
                } else if (tokens.size >= 2) {
                    tokens.all { token -> cleanTitle.contains(token) }
                } else if (tokens.isNotEmpty()) {
                    tokens.any { token -> cleanTitle.contains(token) }
                } else {
                    true
                }
                if (!matches) continue

                val imgRaw = Regex("""<img[^>]+src="([^"]+)"""").find(content)?.groupValues?.get(1).orEmpty()
                val img = absUrl(domain, imgRaw)
                val fullLink = if (link.startsWith("http")) link else absUrl(domain, link)
                val isSeries = titleMatch.contains("Season", true) || titleMatch.contains("Series", true) || link.contains("season", true)
                list += Media(
                    id = "moviesmod:${fullLink.hashCode()}",
                    title = cleanText(titleMatch, 140),
                    year = parseYear(titleMatch),
                    rating = 8.1,
                    durationMinutes = 0,
                    genres = if (isSeries) listOf("Web Series") else listOf("Movies"),
                    synopsis = "Watch on Moviesmod.",
                    posterUrl = img,
                    backdropUrl = img,
                    videoUrl = "",
                    source = "Moviesmod",
                    providerId = "moviesmod",
                    providerItemId = fullLink,
                    isSeries = isSeries
                )
            }
            if (list.isEmpty()) scraperLog("moviesmod", "search", "0 results passed the title filter for '$query'")
            list
        }.onFailure { scraperLog("moviesmod", "search", "request failed for '$query': ${it.message}") }
            .getOrDefault(emptyList())
    }

    suspend fun resolveStream(pageUrl: String, preferredQuality: String = "1080p"): String? = withContext(Dispatchers.IO) {
        runCatching {
            val html = Network.getText(pageUrl, mapOf("Referer" to domain))
            // 1) hubcloud / vcloud / hubdrive chain via the HDHub4u resolver; fall through on failure
            if (HUB_LINK_REGEX.containsMatchIn(html)) {
                HDHub4uScraper.resolveStream(pageUrl, preferredQuality)?.let { return@runCatching it }
            }
            // 1b) vcloud / hubcloud drive link on the page itself (HDHub4u's resolver doesn't know vcloud)
            Regex("""https?://(?:hubcloud|vcloud)\.[a-z]+/drive/[a-zA-Z0-9]+""").find(html)?.value
                ?.let { cloud -> HDHub4uScraper.resolveCloudLink(cloud, pageUrl) }
                ?.let { return@runCatching it }
            // 2) Direct video file links (mp4, mkv, m3u8)
            val direct = Regex("""https?://[^"'\s<>]+\.(?:mp4|mkv|m3u8)[^"'\s<>]*""").find(html)?.value
            if (direct != null) return@runCatching direct.replace("&amp;", "&")
            // 3) hubdrive file page -> hubcloud drive page -> direct
            val hubdrive = Regex("""https?://hubdrive\.[a-z]+/file/\d+""").find(html)?.value
            if (hubdrive != null) {
                val driveHtml = Network.getText(hubdrive, mapOf("Referer" to pageUrl))
                val cloud = Regex("""https?://(?:hubcloud|vcloud)\.[a-z]+/drive/[a-zA-Z0-9]+""").find(driveHtml)?.value
                if (cloud != null) HDHub4uScraper.resolveCloudLink(cloud, hubdrive)?.let { return@runCatching it }
            }
            scraperLog("moviesmod", "resolve", "no hubcloud/vcloud/hubdrive/direct link found on $pageUrl (html ${html.length} chars)")
            null
        }.onFailure { scraperLog("moviesmod", "resolve", "failed for $pageUrl: ${it.message}") }
            .getOrNull()
    }
}

