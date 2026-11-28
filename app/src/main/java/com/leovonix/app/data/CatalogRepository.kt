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

    suspend fun search(query: String): List<Media> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return demoCatalog
        val local = demoCatalog.filter { it.matches(trimmed) }
        val remote = coroutineScope {
            store.remoteExtensions.map { extension ->
                async {
                    runCatching { searchExtension(extension, trimmed) }.getOrDefault(emptyList())
                }
            }.awaitAll().flatten()
        }
        val result = (local + remote).distinctBy { it.id }
        MediaRegistry.register(result)
        return result
    }

    suspend fun resolve(media: Media): String? {
        if (media.videoUrl.isNotBlank()) return media.videoUrl
        val providerId = media.providerId?.takeIf { it.isNotBlank() } ?: return null
        val extension = store.extensionById(providerId) ?: return null
        val url = when (extension.kind) {
            ExtensionKind.BUILT_IN -> media.videoUrl.takeIf { it.isNotBlank() }
            ExtensionKind.INTERNET_ARCHIVE -> InternetArchiveProvider.resolve(media)
            ExtensionKind.STREMIO -> StremioProvider.resolve(extension, media)
            ExtensionKind.M3U -> media.videoUrl.takeIf { it.isNotBlank() }
        }
        if (!url.isNullOrBlank()) MediaRegistry.updateVideoUrl(media.id, url)
        return url
    }

    private fun Media.matches(query: String): Boolean =
        title.contains(query, ignoreCase = true) ||
            genres.any { it.contains(query, ignoreCase = true) } ||
            synopsis.contains(query, ignoreCase = true)
}
