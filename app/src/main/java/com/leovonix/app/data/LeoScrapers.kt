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
        val postHtml = runCatching { Network.getText(pageUrl, mapOf("Referer" to domain)) }.getOrNull() ?: return@withContext null
        val joshApp = Regex("""https://links\.joshapp\.blog/\d+""").find(postHtml)?.value ?: return@withContext null
        val joshHtml = runCatching { Network.getText(joshApp, mapOf("Referer" to pageUrl)) }.getOrNull() ?: return@withContext null
        val boldb = Regex("""https://boldb\.site/\?id=[^"'\s<>]+""").find(joshHtml)?.value ?: return@withContext null
        val boldHtml = runCatching { Network.getText(boldb, mapOf("Referer" to joshApp)) }.getOrNull() ?: return@withContext null
        val directLink = Regex("""href="([^"]*gdshine\.org/s/[^"']+)"""").find(boldHtml)?.groupValues?.get(1)
            ?: Regex("""https://gdshine\.org/s/[a-zA-Z0-9]+""").find(boldHtml)?.value
        directLink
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
}
