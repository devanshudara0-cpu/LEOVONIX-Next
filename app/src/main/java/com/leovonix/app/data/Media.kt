package com.leovonix.app.data

import androidx.compose.runtime.Immutable

@Immutable
data class Episode(
    val id: String,
    val episodeNumber: Int,
    val seasonNumber: Int = 1,
    val title: String,
    val overview: String = "",
    val thumbnail: String = "",
    val videoUrl: String = "",
    val data: String = ""
)

@Immutable
data class Season(
    val seasonNumber: Int,
    val title: String = "Season $seasonNumber",
    val episodes: List<Episode> = emptyList()
)

@Immutable
data class Media(
    val id: String,
    val title: String,
    val year: Int,
    val rating: Double,
    val durationMinutes: Int,
    val genres: List<String>,
    val synopsis: String,
    val posterUrl: String,
    val backdropUrl: String,
    val videoUrl: String = "",
    val source: String = "LEOVONIX Originals",
    val isNew: Boolean = false,
    val isLive: Boolean = false,
    val providerId: String? = null,
    val providerItemId: String? = null,
    val isSeries: Boolean = false,
    val seasons: List<Season> = emptyList(),
    val episodeNumber: Int? = null,
    val seasonNumber: Int? = null,
    val seriesId: String? = null
) {
    val durationLabel: String
        get() = when {
            isLive -> "Live"
            durationMinutes <= 0 -> "—"
            durationMinutes < 60 -> "${durationMinutes}m"
            else -> "${durationMinutes / 60}h ${durationMinutes % 60}m"
        }

    val metaLine: String
        get() = buildList {
            if (year > 0) add(year.toString())
            if (isSeries || title.contains("Season", true)) add("Series") else add(durationLabel)
            add(genres.firstOrNull().orEmpty())
        }.filter { it.isNotBlank() }.joinToString("  •  ")

    val needsResolution: Boolean
        get() = videoUrl.isBlank() && !providerId.isNullOrBlank()
}
