package com.leovonix.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder

object HindMoviezScraper {
    var domain = "https://v5.hindmovie.im"

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        val searchUrl = "$domain/?s=${URLEncoder.encode(query, "UTF-8")}"
        val html = runCatching { Network.getText(searchUrl, mapOf("Referer" to domain)) }.getOrNull() ?: return@withContext emptyList()
        val articles = Regex("""<article[^>]*>[\s\S]*?</article>""").findAll(html)
        val list = mutableListOf<Media>()
        val tokens = query.lowercase().split(" ", "-", "_", "+").map { it.trim() }.filter { it.length >= 3 }

        for (art in articles) {
            val content = art.value
            val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
            val titleMatch = Regex("""class="entry-title-link"[^>]*>([^<]+)</a>""").find(content)?.groupValues?.get(1)
                ?: Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: continue
            
            // Relevance filter: must match at least one token if query is long enough
            if (tokens.isNotEmpty() && !tokens.any { token -> titleMatch.contains(token, ignoreCase = true) }) {
                continue
            }

            val img = Regex("""<img[^>]+src="([^"]+)"""").find(content)?.groupValues?.get(1).orEmpty()
            list += Media(
                id = "hindmoviez:${link.hashCode()}",
                title = cleanText(titleMatch, 140),
                year = parseYear(titleMatch),
                rating = 8.0,
                durationMinutes = 0,
                genres = listOf("Hindi", "Movies"),
                synopsis = "Stream directly from HindMoviez server.",
                posterUrl = img.ifBlank { "https://images.metahub.space/poster/medium/tt27510174/img" },
                backdropUrl = img,
                videoUrl = "",
                source = "HindMoviez",
                providerId = "hindmoviez",
                providerItemId = link
            )
        }
        list
    }

    suspend fun resolveStream(pageUrl: String, preferredQuality: String = "1080p"): String? = withContext(Dispatchers.IO) {
        runCatching {
            val postHtml = Network.getText(pageUrl, mapOf("Referer" to domain))
            
            // Find all candidate links and parse quality labels before them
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
                ?: return@runCatching null

            val joshHtml = Network.getText(targetJosh, mapOf("Referer" to pageUrl))
            val boldb = Regex("""https?://boldb\.site/\?id=[^"'\s<>]+""").find(joshHtml)?.value
                ?: return@runCatching null

            val boldHtml = Network.getText(boldb, mapOf("Referer" to targetJosh))
            val gdshine = Regex("""https?://gdshine\.org/s/[a-zA-Z0-9_-]+""").find(boldHtml)?.value
            if (gdshine != null) {
                val shortId = gdshine.trimEnd('/').substringAfterLast('/')
                val infoJsonStr = Network.getText("https://gdshine.org/api/files/s/$shortId", mapOf("Referer" to gdshine))
                val fileId = Regex(""""id"\s*:\s*"([^"]+)"""").find(infoJsonStr)?.groupValues?.get(1)
                if (!fileId.isNullOrBlank()) {
                    val workerJsonStr = Network.postJson(
                        "https://gdshine.org/api/downloads/$fileId/via-worker",
                        "{}",
                        mapOf("Referer" to gdshine, "Content-Type" to "application/json")
                    )
                    val copyUrl = Regex(""""copyUrl"\s*:\s*"([^"]+)"""").find(workerJsonStr)?.groupValues?.get(1)
                        ?: Regex(""""streamUrl"\s*:\s*"([^"]+)"""").find(workerJsonStr)?.groupValues?.get(1)
                    if (!copyUrl.isNullOrBlank()) {
                        return@runCatching copyUrl.replace("\\/", "/")
                    }
                }
            }

            val directFallback = Regex("""https?://[^"'\s<>]+\.(?:mp4|mkv)[^"'\s<>]*""").find(boldHtml)?.value
            directFallback
        }.getOrNull()
    }
}

object HDHub4uScraper {
    var domain = "https://new17.hdhub4u.cl"

    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        val searchUrl = "$domain/?s=${URLEncoder.encode(query, "UTF-8")}"
        val html = runCatching { Network.getText(searchUrl, mapOf("Referer" to domain)) }.getOrNull() ?: return@withContext emptyList()
        val figures = Regex("""<figure[\s\S]*?</figure>""").findAll(html)
        val list = mutableListOf<Media>()
        val tokens = query.lowercase().split(" ", "-", "_", "+").map { it.trim() }.filter { it.length >= 3 }

        for (fig in figures) {
            val content = fig.value
            val linkMatch = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
            val label = Regex("""aria-label="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
            
            // Critical filter: do not allow unrelated frontpage items when search is empty
            if (tokens.isNotEmpty() && !tokens.any { token -> label.contains(token, ignoreCase = true) }) {
                continue
            }

            val img = Regex("""src="([^"]+)"""").find(content)?.groupValues?.get(1).orEmpty()
            val fullLink = if (linkMatch.startsWith("http")) linkMatch else domain + linkMatch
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
        list
    }

    suspend fun resolveStream(pageUrl: String, preferredQuality: String = "1080p"): String? = withContext(Dispatchers.IO) {
        runCatching {
            val postHtml = Network.getText(pageUrl, mapOf("Referer" to domain))
            
            // Extract all hubdrive / hubcloud candidates with quality
            val candidates = mutableListOf<Pair<String, String>>()
            val matches = Regex("""href="([^"]*(?:hubdrive\.blog/file/\d+|hubcloud\.mov/drive/[a-zA-Z0-9]+))"""").findAll(postHtml)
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
                ?: Regex("""https?://hubcloud\.mov/drive/[a-zA-Z0-9]+""").find(postHtml)?.value

            if (chosenUrl == null) {
                val hubdrive = Regex("""https?://hubdrive\.blog/file/\d+""").find(postHtml)?.value
                    ?: Regex("""https?://hubdrive\.blog/packs/[a-zA-Z0-9]+""").find(postHtml)?.value
                if (hubdrive != null) {
                    val driveHtml = Network.getText(hubdrive, mapOf("Referer" to pageUrl))
                    chosenUrl = Regex("""https?://hubcloud\.mov/drive/[a-zA-Z0-9]+""").find(driveHtml)?.value
                }
            }

            if (chosenUrl == null) return@runCatching null

            val cloudHtml = Network.getText(chosenUrl, mapOf("Referer" to "https://hubdrive.blog/"))
            val gamerUrl = Regex("""https?://gamerxyt\.com/hubcloud\.php\?[^"'\s<>]+""").find(cloudHtml)?.value
                ?: return@runCatching null

            val gamerHtml = Network.getText(gamerUrl, mapOf("Referer" to chosenUrl))

            val r2Link = Regex("""https?://[^"'\s<>]+\.r2\.cloudflarestorage\.com/[^"'\s<>]+""").find(gamerHtml)?.value
            if (r2Link != null) {
                return@runCatching r2Link.replace("&amp;", "&")
            }

            val pixelLink = Regex("""https?://pixeldrain\.com/u/([a-zA-Z0-9]+)""").find(gamerHtml)?.groupValues?.get(1)
            if (pixelLink != null) {
                return@runCatching "https://pixeldrain.com/api/file/$pixelLink"
            }

            val genericVideo = Regex("""https?://[^"'\s<>]+\.(?:mp4|mkv)[^"'\s<>]*""").find(gamerHtml)?.value
            genericVideo?.replace("&amp;", "&")
        }.getOrNull()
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
