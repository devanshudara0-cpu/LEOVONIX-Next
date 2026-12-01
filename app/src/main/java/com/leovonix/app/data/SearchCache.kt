package com.leovonix.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn

object SearchCache {
    private val _results = MutableStateFlow<SearchResult?>(null)
    val results = _results.asStateFlow()

    data class SearchResult(val query: String, val items: List<Media>)

    fun set(query: String, items: List<Media>) {
        _results.value = SearchResult(query, items)
    }

    fun getFor(query: String): List<Media>? {
        val current = _results.value
        return if (current != null && current.query.equals(query, ignoreCase = true)) current.items else null
    }

    fun clear() {
        _results.value = null
    }
}
