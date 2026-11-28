package com.leovonix.app.data

import java.util.concurrent.ConcurrentHashMap

object MediaRegistry {
    private val items = ConcurrentHashMap<String, Media>()

    fun register(media: Media) {
        items[media.id] = media
    }

    fun register(all: Iterable<Media>) {
        all.forEach(::register)
    }

    fun find(id: String): Media? = items[id]

    fun bySource(source: String): List<Media> =
        items.values.filter { it.source == source }.sortedBy { it.title }

    fun updateVideoUrl(id: String, url: String): Media? {
        val current = items[id] ?: return null
        val updated = current.copy(videoUrl = url)
        items[id] = updated
        return updated
    }
}
