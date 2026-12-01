package com.lagradost.cloudstream3.syncproviders

import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.Score
import com.lagradost.cloudstream3.SearchQuality
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.syncproviders.providers.AniListApi
import com.lagradost.cloudstream3.utils.UiText
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Date

data class AuthUser(
    val id: Int = 0,
    val name: String = "",
    val profilePicture: String? = null,
)

data class AuthData(
    val user: AuthUser? = null,
    val token: String? = null,
)

open class SyncAPI {
    open val idPrefix: String = "sync"
    open var name: String = "Sync"
    open var requireLibraryRefresh: Boolean = true
    open val syncIdName: SyncIdName? = null

    open suspend fun library(auth: AuthData?): LibraryMetadata? = null

    data class LibraryMetadata(
        val allLibraryLists: List<LibraryList> = emptyList(),
    )

    data class LibraryList(
        val name: UiText,
        val items: List<LibraryItem> = emptyList(),
    )

    data class LibraryItem(
        override val name: String,
        override val url: String,
        val syncId: String,
        val episodesCompleted: Int? = null,
        val episodesTotal: Int? = null,
        val personalRating: Score? = null,
        val lastUpdatedUnixTime: Long? = null,
        override val apiName: String,
        override var type: TvType? = null,
        override var posterUrl: String? = null,
        override var posterHeaders: Map<String, String>? = null,
        override var quality: SearchQuality? = null,
        val releaseDate: Date? = null,
        override var id: Int? = null,
        val plot: String? = null,
        override var score: Score? = null,
        val tags: List<String>? = null,
    ) : SearchResponse
}

class SyncRepo(val api: SyncAPI) {
    val idPrefix: String get() = api.idPrefix
    val name: String get() = api.name
    val syncIdName: SyncIdName? get() = api.syncIdName
    var requireLibraryRefresh: Boolean
        get() = api.requireLibraryRefresh
        set(value) {
            api.requireLibraryRefresh = value
        }

    fun authUser(): AuthUser? = null

    suspend fun library(): Result<SyncAPI.LibraryMetadata?> = runCatching {
        api.library(null)
    }
}

abstract class AccountManager {
    companion object {
        val aniListApi = AniListApi()
    }
}
