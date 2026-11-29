package com.leovonix.app.data

import java.util.concurrent.ConcurrentHashMap

object MediaRegistry {
    private val items = ConcurrentHashMap<String, Media>()
    private val qualityStreams = ConcurrentHashMap<String, Map<String, String>>()

    fun register(media: Media) {
        items[media.id] = media
    }

    fun register(all: Iterable<Media>) {
        all.forEach(::register)
    }

    fun find(id: String): Media? = items[id]

    fun byProvider(providerId: String): List<Media> =
        items.values.filter { it.providerId == providerId }

    fun bySource(source: String): List<Media> =
        items.values.filter { it.source == source }.sortedBy { it.title }

    fun updateVideoUrl(id: String, url: String): Media? {
        val current = items[id] ?: return null
        val updated = current.copy(videoUrl = url)
        items[id] = updated
        return updated
    }

    fun updateSeasons(id: String, seasons: List<Season>): Media? {
        val current = items[id] ?: return null
        val updated = current.copy(isSeries = true, seasons = seasons)
        items[id] = updated
        return updated
    }

    fun putQualityStreams(mediaId: String, streams: Map<String, String>) {
        qualityStreams[mediaId] = streams
    }

    fun getQualityStreams(mediaId: String): Map<String, String>? = qualityStreams[mediaId]
}
