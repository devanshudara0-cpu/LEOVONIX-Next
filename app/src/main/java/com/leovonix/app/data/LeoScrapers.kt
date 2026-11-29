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
        for (art in articles) {
            val content = art.value
            val link = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
            val titleMatch = Regex("""class="entry-title-link"[^>]*>([^<]+)</a>""").find(content)?.groupValues?.get(1)
                ?: Regex("""title="([^"]+)"""").find(content)?.groupValues?.get(1)
                ?: continue
            val img = Regex("""<img[^>]+src="([^"]+)"""").find(content)?.groupValues?.get(1).orEmpty()
            list += Media(
                id = "hindmoviez:${link.hashCode()}",
                title = cleanText(titleMatch, 140),
                year = parseYear(titleMatch),
                rating = 7.8,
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

    suspend fun resolveStream(pageUrl: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val postHtml = Network.getText(pageUrl, mapOf("Referer" to domain))
            val joshApp = Regex("""https?://links\.joshapp\.blog/\d+""").find(postHtml)?.value
                ?: Regex("""https?://[^"']*(?:joshapp|links)[^"']*""").find(postHtml)?.value
                ?: return@runCatching null

            val joshHtml = Network.getText(joshApp, mapOf("Referer" to pageUrl))
            val boldb = Regex("""https?://boldb\.site/\?id=[^"'\s<>]+""").find(joshHtml)?.value
                ?: return@runCatching null

            val boldHtml = Network.getText(boldb, mapOf("Referer" to joshApp))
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
        for (fig in figures) {
            val content = fig.value
            val linkMatch = Regex("""<a\s+href="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
            val label = Regex("""aria-label="([^"]+)"""").find(content)?.groupValues?.get(1) ?: continue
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

    suspend fun resolveStream(pageUrl: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val postHtml = Network.getText(pageUrl, mapOf("Referer" to domain))
            var hubcloudUrl = Regex("""https?://hubcloud\.mov/drive/[a-zA-Z0-9]+""").find(postHtml)?.value

            if (hubcloudUrl == null) {
                val hubdrive = Regex("""https?://hubdrive\.blog/file/\d+""").find(postHtml)?.value
                    ?: Regex("""https?://hubdrive\.blog/packs/[a-zA-Z0-9]+""").find(postHtml)?.value
                if (hubdrive != null) {
                    val driveHtml = Network.getText(hubdrive, mapOf("Referer" to pageUrl))
                    hubcloudUrl = Regex("""https?://hubcloud\.mov/drive/[a-zA-Z0-9]+""").find(driveHtml)?.value
                }
            }

            if (hubcloudUrl == null) return@runCatching null

            val cloudHtml = Network.getText(hubcloudUrl, mapOf("Referer" to "https://hubdrive.blog/"))
            val gamerUrl = Regex("""https?://gamerxyt\.com/hubcloud\.php\?[^"'\s<>]+""").find(cloudHtml)?.value
                ?: return@runCatching null

            val gamerHtml = Network.getText(gamerUrl, mapOf("Referer" to hubcloudUrl))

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
