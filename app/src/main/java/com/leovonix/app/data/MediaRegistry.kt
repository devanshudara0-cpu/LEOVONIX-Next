package com.leovonix.app.data

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

object MediaRegistry {
    private val MAX_ITEMS = 2000
    private val MAX_QUALITY_STREAMS = 500
    private val ITEM_TTL_MS = 24 * 60 * 60 * 1000L
    private val QUALITY_TTL_MS = 6 * 60 * 60 * 1000L

    private val items = ConcurrentHashMap<String, CacheEntry<Media>>()
    private val qualityStreams = ConcurrentHashMap<String, CacheEntry<Map<String, String>>>()
    private val accessOrder = ConcurrentLinkedQueue<String>()
    private val qualityAccessOrder = ConcurrentLinkedQueue<String>()
    private val cleanupIntervalMs = TimeUnit.MINUTES.toMillis(10)
    private val lastCleanup = AtomicLong(System.currentTimeMillis())

    private data class CacheEntry<T>(
        val value: T,
        val timestamp: Long = System.currentTimeMillis()
    ) {
        fun isExpired(ttlMs: Long): Boolean = System.currentTimeMillis() - timestamp > ttlMs
    }

    fun register(media: Media) {
        maybeCleanup()
        items[media.id] = CacheEntry(media)
        accessOrder.add(media.id)
        enforceSizeLimit()
    }

    fun register(all: Iterable<Media>) {
        maybeCleanup()
        all.forEach { media ->
            items[media.id] = CacheEntry(media)
            accessOrder.add(media.id)
        }
        enforceSizeLimit()
    }

    fun find(id: String): Media? {
        val entry = items[id]
        if (entry == null || entry.isExpired(ITEM_TTL_MS)) {
            items.remove(id)
            return null
        }
        accessOrder.add(id)
        return entry.value
    }

    fun byProvider(providerId: String): List<Media> =
        items.values
            .filter { !it.isExpired(ITEM_TTL_MS) }
            .map { it.value }
            .filter { it.providerId == providerId }

    fun bySource(source: String): List<Media> =
        items.values
            .filter { !it.isExpired(ITEM_TTL_MS) }
            .map { it.value }
            .filter { it.source == source }
            .sortedBy { it.title }

    fun updateVideoUrl(id: String, url: String): Media? {
        val entry = items[id] ?: return null
        if (entry.isExpired(ITEM_TTL_MS)) {
            items.remove(id)
            return null
        }
        val updated = entry.value.copy(videoUrl = url)
        items[id] = CacheEntry(updated)
        accessOrder.add(id)
        return updated
    }

    fun updateSeasons(id: String, seasons: List<Season>): Media? {
        val entry = items[id] ?: return null
        if (entry.isExpired(ITEM_TTL_MS)) {
            items.remove(id)
            return null
        }
        val updated = entry.value.copy(isSeries = true, seasons = seasons)
        items[id] = CacheEntry(updated)
        accessOrder.add(id)
        return updated
    }

    fun putQualityStreams(mediaId: String, streams: Map<String, String>) {
        maybeCleanup()
        qualityStreams[mediaId] = CacheEntry(streams)
        qualityAccessOrder.add(mediaId)
        enforceQualitySizeLimit()
    }

    fun getQualityStreams(mediaId: String): Map<String, String>? {
        val entry = qualityStreams[mediaId]
        if (entry == null || entry.isExpired(QUALITY_TTL_MS)) {
            qualityStreams.remove(mediaId)
            return null
        }
        qualityAccessOrder.add(mediaId)
        return entry.value
    }

    private fun maybeCleanup() {
        val now = System.currentTimeMillis()
        if (now - lastCleanup.get() > cleanupIntervalMs) {
            if (lastCleanup.compareAndSet(lastCleanup.get(), now)) {
                cleanup()
            }
        }
    }

    private fun cleanup() {
        val keysToRemove = mutableListOf<String>()
        items.forEach { (key, entry) ->
            if (entry.isExpired(ITEM_TTL_MS)) keysToRemove.add(key)
        }
        keysToRemove.forEach { items.remove(it) }

        val qualityKeysToRemove = mutableListOf<String>()
        qualityStreams.forEach { (key, entry) ->
            if (entry.isExpired(QUALITY_TTL_MS)) qualityKeysToRemove.add(key)
        }
        qualityKeysToRemove.forEach { qualityStreams.remove(it) }

        val validIds = items.keys.toSet()
        val iterator = accessOrder.iterator()
        while (iterator.hasNext()) {
            if (!validIds.contains(iterator.next())) {
                iterator.remove()
            }
        }

        val validQualityIds = qualityStreams.keys.toSet()
        val qIterator = qualityAccessOrder.iterator()
        while (qIterator.hasNext()) {
            if (!validQualityIds.contains(qIterator.next())) {
                qIterator.remove()
            }
        }
    }

    private fun enforceSizeLimit() {
        while (items.size > MAX_ITEMS) {
            val oldest = accessOrder.poll() ?: break
            items.remove(oldest)
        }
    }

    private fun enforceQualitySizeLimit() {
        while (qualityStreams.size > MAX_QUALITY_STREAMS) {
            val oldest = qualityAccessOrder.poll() ?: break
            qualityStreams.remove(oldest)
        }
    }

    private val streamHeaders = ConcurrentHashMap<String, Map<String, String>>()
    private val resolvedStreamsCache = ConcurrentHashMap<String, CacheEntry<ResolvedStreams>>()

    fun putStreamHeaders(url: String, headers: Map<String, String>) {
        if (url.isBlank() || headers.isEmpty()) return
        if (streamHeaders.size > 400) {
            streamHeaders.clear()
        }
        streamHeaders[url] = headers.toMap()
    }

    fun getStreamHeaders(url: String): Map<String, String> =
        streamHeaders[url] ?: emptyMap()

    fun putResolvedStreams(mediaId: String, qualityKey: String, resolved: ResolvedStreams) {
        if (resolvedStreamsCache.size > MAX_QUALITY_STREAMS) {
            resolvedStreamsCache.clear()
        }
        resolvedStreamsCache["$mediaId|$qualityKey"] = CacheEntry(resolved)
        resolvedStreamsCache[mediaId] = CacheEntry(resolved)
    }

    fun getResolvedStreams(mediaId: String, qualityKey: String): ResolvedStreams? {
        val entry = resolvedStreamsCache["$mediaId|$qualityKey"] ?: resolvedStreamsCache[mediaId]
        if (entry == null || entry.isExpired(QUALITY_TTL_MS)) {
            resolvedStreamsCache.remove("$mediaId|$qualityKey")
            return null
        }
        return entry.value
    }

    fun clear() {
        items.clear()
        qualityStreams.clear()
        accessOrder.clear()
        qualityAccessOrder.clear()
        streamHeaders.clear()
        resolvedStreamsCache.clear()
    }

    fun stats(): String = "Items: ${items.size}/${MAX_ITEMS}, Quality: ${qualityStreams.size}/${MAX_QUALITY_STREAMS}"
}