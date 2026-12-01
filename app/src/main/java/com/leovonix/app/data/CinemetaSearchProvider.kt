package com.leovonix.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

class CinemetaSearchProvider(private val network: Network = Network) {

    private val searchCache = mutableMapOf<String, CacheEntry<List<Media>>>()
    private val metaCache = mutableMapOf<String, CacheEntry<Media>>()

    private data class CacheEntry<T>(
        val value: T,
        val timestamp: Long = System.currentTimeMillis()
    ) {
        fun isExpired(): Boolean = System.currentTimeMillis() - timestamp > CACHE_TTL_MS
    }

    suspend fun searchMovies(query: String): List<Media> = search("movie", query)

    suspend fun searchSeries(query: String): List<Media> = search("series", query)

    suspend fun search(type: String, query: String): List<Media> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()

        val cacheKey = "$type:${trimmed.lowercase()}"
        searchCache[cacheKey]?.let { entry ->
            if (!entry.isExpired()) return@withContext entry.value
        }

        val encodedQuery = URLEncoder.encode(trimmed, "UTF-8")
        val url = "$BASE_URL/catalog/$type/top/search=$encodedQuery.json"

        try {
            val json = network.getText(url)
            val results = parseCatalogResponse(json, type)
            searchCache[cacheKey] = CacheEntry(results)
            results
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    private fun parseCatalogResponse(json: String, type: String): List<Media> {
        val results = mutableListOf<Media>()
        try {
            val obj = JSONObject(json)
            val metasArray = obj.optJSONArray("metas") ?: return results

            for (i in 0 until metasArray.length()) {
                val meta = metasArray.optJSONObject(i) ?: continue
                val media = parseMeta(meta, type)
                if (media != null) results.add(media)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return results
    }

    private fun parseMeta(meta: JSONObject, type: String): Media? {
        val id = meta.optString("id").takeIf { it.isNotBlank() } ?: return null
        val name = meta.optString("name").takeIf { it.isNotBlank() } ?: return null
        val poster = meta.optString("poster").takeIf { it.isNotBlank() }
        val background = meta.optString("background").takeIf { it.isNotBlank() }
        val description = meta.optString("description").takeIf { it.isNotBlank() }
        val genresArray = meta.optJSONArray("genres")
        val genres = mutableListOf<String>()
        if (genresArray != null) {
            for (i in 0 until genresArray.length()) {
                val g = genresArray.optString(i)
                if (g.isNotBlank()) genres.add(g)
            }
        }
        val year = meta.optInt("year", 0)
        val imdbRating = meta.optDouble("imdbRating", 0.0)
        val runtime = meta.optString("runtime").takeIf { it.isNotBlank() }

        val posterUrl = poster ?: ""
        val backdropUrl = background ?: posterUrl

        return Media(
            id = "cinemeta:$type:$id",
            title = cleanText(name, 140),
            year = year,
            rating = if (imdbRating > 0.0) imdbRating else 7.5,
            durationMinutes = parseDurationMinutes(runtime),
            genres = genres.distinct().take(3).ifEmpty { listOf(when (type) { "series" -> "Series"; "anime" -> "Anime"; else -> "Movie" }) },
            synopsis = cleanText(description.orEmpty(), 700).ifBlank { "From Cinemeta." },
            posterUrl = posterUrl,
            backdropUrl = backdropUrl,
            videoUrl = "",
            source = "Cinemeta",
            providerId = "cinemeta",
            providerItemId = id,
            isSeries = type == "series"
        )
    }

    suspend fun getMovieMeta(imdbId: String): Media? = withContext(Dispatchers.IO) {
        val cacheKey = "meta:movie:$imdbId"
        metaCache[cacheKey]?.let { entry ->
            if (!entry.isExpired()) return@withContext entry.value
        }

        val url = "$BASE_URL/meta/movie/$imdbId.json"
        try {
            val json = network.getText(url)
            val media = parseMetaDetail(json, "movie", imdbId)
            if (media != null) metaCache[cacheKey] = CacheEntry(media)
            media
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun getSeriesMeta(imdbId: String): Media? = withContext(Dispatchers.IO) {
        val cacheKey = "meta:series:$imdbId"
        metaCache[cacheKey]?.let { entry ->
            if (!entry.isExpired()) return@withContext entry.value
        }

        val url = "$BASE_URL/meta/series/$imdbId.json"
        try {
            val json = network.getText(url)
            val media = parseMetaDetail(json, "series", imdbId)
            if (media != null) metaCache[cacheKey] = CacheEntry(media)
            media
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun parseMetaDetail(json: String, type: String, imdbId: String): Media? {
        try {
            val obj = JSONObject(json)
            val meta = obj.optJSONObject("meta") ?: return null

            val name = meta.optString("name").takeIf { it.isNotBlank() } ?: return null
            val poster = meta.optString("poster").takeIf { it.isNotBlank() }
            val background = meta.optString("background").takeIf { it.isNotBlank() }
            val description = meta.optString("description").takeIf { it.isNotBlank() }
            val genresArray = meta.optJSONArray("genres")
            val genres = mutableListOf<String>()
            if (genresArray != null) {
                for (i in 0 until genresArray.length()) {
                    val g = genresArray.optString(i)
                    if (g.isNotBlank()) genres.add(g)
                }
            }
            val year = meta.optInt("year", 0)
            val imdbRating = meta.optDouble("imdbRating", 0.0)
            val runtime = meta.optString("runtime").takeIf { it.isNotBlank() }
            val releaseInfo = meta.optString("releaseInfo").takeIf { it.isNotBlank() }

        val posterUrl = poster ?: ""
        val backdropUrl = background ?: posterUrl

        // Extract playable video source URL from meta.videos array
        val videoUrl = meta.optJSONArray("videos")?.let { videos ->
            for (i in 0 until videos.length()) {
                val video = videos.optJSONObject(i) ?: continue
                val source = video.optString("source").takeIf { it.isNotBlank() }
                if (source != null) return@let source
            }
            null
        } ?: ""

        return Media(
            id = "cinemeta:$type:$imdbId",
            title = cleanText(name, 140),
            year = year,
            rating = if (imdbRating > 0.0) imdbRating else 7.5,
            durationMinutes = parseDurationMinutes(runtime),
            genres = genres.distinct().take(3).ifEmpty { listOf(when (type) { "series" -> "Series"; "anime" -> "Anime"; else -> "Movie" }) },
            synopsis = cleanText(description.orEmpty(), 700).ifBlank { "From Cinemeta." },
            posterUrl = posterUrl,
            backdropUrl = backdropUrl,
            videoUrl = videoUrl,
            source = "Cinemeta",
            providerId = "cinemeta",
            providerItemId = imdbId,
            isSeries = type == "series"
        )
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    suspend fun getSeriesSeasons(imdbId: String): List<Season> = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/meta/series/$imdbId.json"
        try {
            val json = network.getText(url)
            val obj = JSONObject(json)
            val meta = obj.optJSONObject("meta")
            val videosArray = meta?.optJSONArray("videos")
            if (meta == null || videosArray == null) return@withContext emptyList()

            val seasonsMap = mutableMapOf<Int, MutableList<Episode>>()
            for (i in 0 until videosArray.length()) {
                val video = videosArray.optJSONObject(i) ?: continue
                val season = video.optInt("season", 1)
                val episode = video.optInt("episode", 1)
                val id = video.optString("id").takeIf { it.isNotBlank() } ?: continue
                val title = video.optString("title").takeIf { it.isNotBlank() } ?: "Episode $episode"
                val overview = video.optString("overview").takeIf { it.isNotBlank() } ?: ""
                val thumbnail = video.optString("thumbnail").takeIf { it.isNotBlank() } ?: ""

                val ep = Episode(
                    id = "cinemeta:$imdbId:s${season}e$episode",
                    episodeNumber = episode,
                    seasonNumber = season,
                    title = title,
                    overview = overview,
                    thumbnail = thumbnail,
                    data = id
                )
                seasonsMap.getOrPut(season) { mutableListOf() }.add(ep)
            }
            return@withContext seasonsMap.map { (sNum, eps) ->
                Season(seasonNumber = sNum, title = "Season $sNum", episodes = eps.sortedBy { it.episodeNumber })
            }.sortedBy { it.seasonNumber }
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext emptyList()
        }
    }

    companion object {
        private const val BASE_URL = "https://v3-cinemeta.strem.io"
        private const val CACHE_TTL_MS = 6 * 60 * 60 * 1000L // 6 hours

        private fun cleanText(text: String, maxLen: Int): String = text
            .replace(Regex("\\s+"), " ")
            .trim()
            .takeIf { it.isNotBlank() }
            ?.let { if (it.length > maxLen) it.substring(0, maxLen - 1) + "…" else it }
            ?: ""

        private fun parseDurationMinutes(runtime: String?): Int {
            return try {
                val nums = Regex("\\d+").findAll(runtime.orEmpty()).map { it.value.toInt() }.toList()
                when (nums.size) {
                    2 -> nums[0] * 60 + nums[1]
                    1 -> nums[0]
                    else -> 0
                }
            } catch (e: Exception) {
                0
            }
        }
    }
}