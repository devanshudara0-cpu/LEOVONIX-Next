package com.leovonix.app.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

class CatalogRepository(private val store: ExtensionStore) {

    suspend fun home(extension: ExtensionInfo): List<Media> = when (extension.kind) {
        ExtensionKind.BUILT_IN -> mediaForExtension(extension)
        ExtensionKind.INTERNET_ARCHIVE -> InternetArchiveProvider.home()
        ExtensionKind.STREMIO -> StremioProvider.home(extension)
        ExtensionKind.M3U -> M3uProvider.load(extension)
    }

    suspend fun loadExtension(extension: ExtensionInfo): List<Media> = home(extension)

    suspend fun searchExtension(extension: ExtensionInfo, query: String): List<Media> = when (extension.kind) {
        ExtensionKind.BUILT_IN -> mediaForExtension(extension).filter { it.matches(query) }
        ExtensionKind.INTERNET_ARCHIVE -> InternetArchiveProvider.search(query)
        ExtensionKind.STREMIO -> StremioProvider.search(extension, query)
        ExtensionKind.M3U -> M3uProvider.search(extension, query)
    }

    suspend fun search(query: String): List<Media> = coroutineScope {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@coroutineScope demoCatalog
        val local = demoCatalog.filter { it.matches(trimmed) }
        val hindDeferred = async { runCatching { HindMoviezScraper.search(trimmed) }.getOrDefault(emptyList()) }
        val hdhubDeferred = async { runCatching { HDHub4uScraper.search(trimmed) }.getOrDefault(emptyList()) }
        val remoteDeferred = store.remoteExtensions.map { extension ->
            async {
                runCatching { searchExtension(extension, trimmed) }.getOrDefault(emptyList())
            }
        }
        val remote = remoteDeferred.awaitAll().flatten()
        val result = (local + hindDeferred.await() + hdhubDeferred.await() + remote).distinctBy { it.id }
        MediaRegistry.register(result)
        result
    }

    suspend fun resolve(media: Media): String? {
        if (media.videoUrl.isNotBlank()) return media.videoUrl

        // 1. If media has HindMoviez page URL, resolve directly
        if (media.providerId == "hindmoviez" && !media.providerItemId.isNullOrBlank()) {
            val stream = HindMoviezScraper.resolveStream(media.providerItemId)
            if (!stream.isNullOrBlank()) {
                MediaRegistry.updateVideoUrl(media.id, stream)
                return stream
            }
        }

        // 2. If media has HDHub4u page URL, resolve directly
        if (media.providerId == "hdhub4u" && !media.providerItemId.isNullOrBlank()) {
            val stream = HDHub4uScraper.resolveStream(media.providerItemId)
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

        // 4. Smart Fallback: Search HindMoviez then HDHub4u by title if stream still empty
        if (url.isNullOrBlank()) {
            val cleanTitle = media.title.substringBefore(":").substringBefore("-").trim()
            val hindMatches = runCatching { HindMoviezScraper.search(cleanTitle) }.getOrDefault(emptyList())
            val hindTarget = hindMatches.firstOrNull { !it.providerItemId.isNullOrBlank() }
            if (hindTarget != null) {
                url = HindMoviezScraper.resolveStream(hindTarget.providerItemId!!)
            }
        }

        if (url.isNullOrBlank()) {
            val cleanTitle = media.title.substringBefore(":").substringBefore("-").trim()
            val hdhubMatches = runCatching { HDHub4uScraper.search(cleanTitle) }.getOrDefault(emptyList())
            val hdhubTarget = hdhubMatches.firstOrNull { !it.providerItemId.isNullOrBlank() }
            if (hdhubTarget != null) {
                url = HDHub4uScraper.resolveStream(hdhubTarget.providerItemId!!)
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
