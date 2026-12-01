package com.lagradost.cloudstream3.syncproviders.providers

import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.syncproviders.SyncAPI
import com.lagradost.cloudstream3.syncproviders.SyncIdName
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

class AniListApi : SyncAPI() {
    override var name: String = "AniList"
    override val idPrefix: String = "anilist"
    override val syncIdName: SyncIdName = SyncIdName.Anilist

    @Serializable
    data class Title(
        @JsonProperty("english") @SerialName("english") var english: String? = null,
        @JsonProperty("romaji") @SerialName("romaji") var romaji: String? = null,
    )

    @Serializable
    data class CoverImage(
        @JsonProperty("extraLarge") @SerialName("extraLarge") var extraLarge: String? = null,
        @JsonProperty("large") @SerialName("large") var large: String? = null,
        @JsonProperty("medium") @SerialName("medium") var medium: String? = null,
    )

    @Serializable
    data class LikePageInfo(
        @JsonProperty("hasNextPage") @SerialName("hasNextPage") var hasNextPage: Boolean? = null,
    )

    @Serializable
    data class MediaCoverImage(
        @JsonProperty("large") @SerialName("large") var large: String? = null,
    )

    @Serializable
    data class MediaTitle(
        @JsonProperty("english") @SerialName("english") var english: String? = null,
        @JsonProperty("romaji") @SerialName("romaji") var romaji: String? = null,
    )

    @Serializable
    data class RecommendedMedia(
        @JsonProperty("id") @SerialName("id") var id: Int? = null,
        @JsonProperty("title") @SerialName("title") var title: MediaTitle? = null,
        @JsonProperty("coverImage") @SerialName("coverImage") var coverImage: MediaCoverImage? = null,
    )

    @Serializable
    data class Recommendation(
        @JsonProperty("mediaRecommendation") @SerialName("mediaRecommendation") var mediaRecommendation: RecommendedMedia? = null,
    )

    @Serializable
    data class RecommendationEdge(
        @JsonProperty("node") @SerialName("node") var node: Recommendation? = null,
    )

    @Serializable
    data class RecommendationConnection(
        @JsonProperty("edges") @SerialName("edges") var edges: List<RecommendationEdge>? = null,
    )

    @Serializable
    data class SeasonNextAiringEpisode(
        @JsonProperty("episode") @SerialName("episode") var episode: Int? = null,
    )
}
