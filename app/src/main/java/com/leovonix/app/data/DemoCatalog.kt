package com.leovonix.app.data

val demoCatalog: List<Media> = emptyList()

fun mediaById(id: String): Media? = MediaRegistry.find(id)

val featuredMedia: List<Media> = emptyList()

val continueWatching: List<Media> = emptyList()

val trendingMedia: List<Media> = emptyList()

val newMedia: List<Media> = emptyList()
