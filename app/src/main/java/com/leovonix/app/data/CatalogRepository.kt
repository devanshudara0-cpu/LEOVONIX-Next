package com.leovonix.app.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

class CatalogRepository(private val store: ExtensionStore) {

    suspend fun home(extension: ExtensionInfo): List<Media> = when (extension.id) {
        "hindmoviez" -> runCatching { HindMoviezScraper.search("2024") }.getOrDefault(emptyList()).ifEmpty { mediaForExtension(extension) }
        "hdhub4u" -> runCatching { HDHub4uScraper.search("2024") }.getOrDefault(emptyList()).ifEmpty { mediaForExtension(extension) }
        "youtube" -> runCatching { YouTubeScraper.search("New Movie Trailer 2024") }.getOrDefault(emptyList()).ifEmpty { mediaForExtension(extension) }
        else -> when (extension.kind) {
            ExtensionKind.BUILT_IN -> mediaForExtension(extension)
            ExtensionKind.INTERNET_ARCHIVE -> InternetArchiveProvider.home()
            ExtensionKind.STREMIO -> StremioProvider.home(extension)
            ExtensionKind.M3U -> M3uProvider.load(extension)
        }
    }

    suspend fun loadExtension(extension: ExtensionInfo): List<Media> = home(extension)

    suspend fun searchExtension(extension: ExtensionInfo, query: String): List<Media> = when (extension.kind) {
        ExtensionKind.BUILT_IN -> mediaForExtension(extension).filter { it.matches(query) }
        ExtensionKind.INTERNET_ARCHIVE -> InternetArchiveProvider.search(query)
        ExtensionKind.STREMIO -> StremioProvider.search(extension, query)
        ExtensionKind.M3U -> M3uProvider.search(extension, query)
    }

    private fun expandQuery(raw: String): List<String> {
        val q = raw.trim()
        val list = mutableListOf(q)
        val lower = q.lowercase()
        if (lower.contains("avanger")) {
            list += q.replace("avanger", "avenger", ignoreCase = true)
            list += q.replace("avanger", "avengers", ignoreCase = true)
        }
        if (lower == "avenger") {
            list += "Avengers"
        }
        if (lower.contains("spiderman")) {
            list += q.replace("spiderman", "spider-man", ignoreCase = true)
        }
        if (lower.contains("ironman")) {
            list += q.replace("ironman", "iron man", ignoreCase = true)
        }
        return list.distinct()
    }

    suspend fun search(query: String): List<Media> = coroutineScope {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@coroutineScope demoCatalog
        val local = demoCatalog.filter { it.matches(trimmed) }
        val queries = expandQuery(trimmed)

        val hindDeferred = queries.map { q ->
            async { runCatching { HindMoviezScraper.search(q) }.getOrDefault(emptyList()) }
        }
        val hdhubDeferred = queries.map { q ->
            async { runCatching { HDHub4uScraper.search(q) }.getOrDefault(emptyList()) }
        }
        val ytDeferred = async { runCatching { YouTubeScraper.search(trimmed) }.getOrDefault(emptyList()) }

        val remoteDeferred = store.remoteExtensions
            .filter { it.id != "internet-archive" && it.id != "leovonix-iptv" && it.id != "hindmoviez" && it.id != "hdhub4u" && it.id != "youtube" }
            .flatMap { extension ->
                queries.map { q ->
                    async { runCatching { searchExtension(extension, q) }.getOrDefault(emptyList()) }
                }
            }

        val hindResults = hindDeferred.awaitAll().flatten()
        val hdhubResults = hdhubDeferred.awaitAll().flatten()
        val ytResults = ytDeferred.await()
        val remoteResults = remoteDeferred.awaitAll().flatten()

        val all = (local + hindResults + hdhubResults + remoteResults + ytResults)
            .filter { it.posterUrl.isNotBlank() && !it.posterUrl.contains("picsum.photos") }

        // Deduplicate similar titles across sources (e.g. 5 identical releases from Cinemeta)
        val deduplicated = all
            .groupBy { it.title.lowercase().replace(Regex("""\b(19\d\d|20\d\d)\b"""), "").replace(Regex("[^a-z0-9]"), "").trim() }
            .mapValues { (_, group) ->
                group.maxByOrNull {
                    (if (it.source == "HindMoviez" || it.source == "HDHub4u") 50 else 0) +
                    (if (it.videoUrl.isNotBlank()) 30 else 0) +
                    it.year
                } ?: group.first()
            }
            .values
            .toList()

        // Rank results: exact match / contains query title first
        val sorted = deduplicated.sortedByDescending { media ->
            var score = 0
            val lowerTitle = media.title.lowercase()
            val lowerQ = trimmed.lowercase()
            if (lowerTitle == lowerQ) score += 100
            else if (lowerTitle.startsWith(lowerQ)) score += 50
            else if (lowerTitle.contains(lowerQ)) score += 30
            queries.forEach { q ->
                if (lowerTitle.contains(q.lowercase())) score += 20
            }
            if (media.source == "HindMoviez" || media.source == "HDHub4u") score += 10
            score
        }

        MediaRegistry.register(sorted)
        sorted
    }

    suspend fun resolve(media: Media, preferredQuality: String = "1080p"): String? {
        if (media.videoUrl.isNotBlank() && !media.videoUrl.startsWith("http://temp", true)) return media.videoUrl

        // 1. If media has HindMoviez page URL, resolve directly with preferred quality
        if (media.providerId == "hindmoviez" && !media.providerItemId.isNullOrBlank()) {
            val stream = HindMoviezScraper.resolveStream(media.providerItemId, preferredQuality)
            if (!stream.isNullOrBlank()) {
                MediaRegistry.updateVideoUrl(media.id, stream)
                return stream
            }
        }

        // 2. If media has HDHub4u page URL, resolve directly with preferred quality
        if (media.providerId == "hdhub4u" && !media.providerItemId.isNullOrBlank()) {
            val stream = HDHub4uScraper.resolveStream(media.providerItemId, preferredQuality)
            if (!stream.isNullOrBlank()) {
                MediaRegistry.updateVideoUrl(media.id, stream)
                return stream
            }
        }

        // 3. Query extension if configured
        val providerId = media.providerId?.takeIf { it.isNotBlank() }
        val extension = if (providerId != null) store.extensionById(providerId) else null
        var url: String? = null
        if (extension != null) {
            url = when (extension.kind) {
                ExtensionKind.BUILT_IN -> media.videoUrl.takeIf { it.isNotBlank() }
                ExtensionKind.INTERNET_ARCHIVE -> InternetArchiveProvider.resolve(media)
                ExtensionKind.STREMIO -> StremioProvider.resolve(extension, media)
                ExtensionKind.M3U -> media.videoUrl.takeIf { it.isNotBlank() }
            }
        }

        // 4. Smart Fallback: Search HindMoviez then HDHub4u by clean title
        if (url.isNullOrBlank()) {
            val cleanTitle = media.title
                .substringBefore(":")
                .substringBefore("-")
                .substringBefore("Season")
                .substringBefore("Episode")
                .replace(Regex("""\b(19\d\d|20\d\d)\b"""), "")
                .trim()
            val hindMatches = runCatching { HindMoviezScraper.search(cleanTitle) }.getOrDefault(emptyList())
            val hindTarget = hindMatches.firstOrNull { !it.providerItemId.isNullOrBlank() }
            if (hindTarget != null) {
                url = HindMoviezScraper.resolveStream(hindTarget.providerItemId!!, preferredQuality)
            }
        }

        if (url.isNullOrBlank()) {
            val cleanTitle = media.title
                .substringBefore(":")
                .substringBefore("-")
                .substringBefore("Season")
                .substringBefore("Episode")
                .replace(Regex("""\b(19\d\d|20\d\d)\b"""), "")
                .trim()
            val hdhubMatches = runCatching { HDHub4uScraper.search(cleanTitle) }.getOrDefault(emptyList())
            val hdhubTarget = hdhubMatches.firstOrNull { !it.providerItemId.isNullOrBlank() }
            if (hdhubTarget != null) {
                url = HDHub4uScraper.resolveStream(hdhubTarget.providerItemId!!, preferredQuality)
            }
        }

        if (!url.isNullOrBlank()) MediaRegistry.updateVideoUrl(media.id, url)
        return url
    }

    private fun Media.matches(query: String): Boolean =
        title.contains(query, ignoreCase = true) ||
            genres.any { it.contains(query, ignoreCase = true) } ||
            synopsis.contains(query, ignoreCase = true)
}
