package com.leovonix.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

class CatalogRepository(private val store: ExtensionStore) {

    suspend fun home(extension: ExtensionInfo): List<Media> = when (extension.kind) {
        ExtensionKind.PLUGIN_CS3 -> loadPluginCatalog(extension, "movie", extension.id)
        ExtensionKind.INTERNET_ARCHIVE -> InternetArchiveProvider.home()
        ExtensionKind.STREMIO -> StremioProvider.home(extension)
        ExtensionKind.M3U -> M3uProvider.load(extension)
        else -> emptyList()
    }

    suspend fun loadExtension(extension: ExtensionInfo): List<Media> = home(extension)

    suspend fun searchExtension(extension: ExtensionInfo, query: String): List<Media> = when (extension.kind) {
        ExtensionKind.PLUGIN_CS3 -> searchPlugin(extension, query)
        ExtensionKind.INTERNET_ARCHIVE -> InternetArchiveProvider.search(query)
        ExtensionKind.STREMIO -> StremioProvider.search(extension, query)
        ExtensionKind.M3U -> M3uProvider.search(extension, query)
        else -> emptyList()
    }

    private suspend fun loadPluginCatalog(extension: ExtensionInfo, type: String, catalogId: String): List<Media> {
        val plugin = store.pluginLoader.loadPlugin(extension)
        val pluginResults = if (plugin != null) {
            val manifest = plugin.getManifest()
            val catalog = manifest.catalogs.firstOrNull { it.type == type && it.id == catalogId }
            if (catalog != null) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val result = plugin.getCatalog(type, catalogId, null)
                        result.metas.map { meta -> metaToMedia(meta, extension) }
                    }.getOrDefault(emptyList())
                }
            } else {
                emptyList()
            }
        } else {
            emptyList()
        }
        if (pluginResults.isEmpty()) {
            // Fallback to built-in scrapers when plugin fails to load or returns no results
            return when (extension.id) {
                "hindmoviez" -> runCatching { HindMoviezScraper.search("2024") }.getOrDefault(emptyList())
                "hdhub4u" -> runCatching { HDHub4uScraper.search("2024") }.getOrDefault(emptyList())
                "vegamovies" -> runCatching { VegaMoviesScraper.search("2024") }.getOrDefault(emptyList())
                "youtube" -> runCatching { YouTubeScraper.search("New Movie Trailer 2024") }.getOrDefault(emptyList())
                "hianime" -> runCatching { HiAnimeScraper.search("2024") }.getOrDefault(emptyList())
                "animepahe" -> runCatching { AnimePaheScraper.search("2024") }.getOrDefault(emptyList())
                "goojara" -> runCatching { GoojaraScraper.search("2024") }.getOrDefault(emptyList())
                "cinemacity" -> runCatching { CinemacityScraper.search("2024") }.getOrDefault(emptyList())
                "torrastream" -> runCatching { TorraStreamScraper.search("2024") }.getOrDefault(emptyList())
                "yts" -> runCatching { YTSScraper.search("2024") }.getOrDefault(emptyList())
                "streamplay" -> runCatching { StreamPlayScraper.search("2024") }.getOrDefault(emptyList())
                "allmovieland" -> runCatching { AllMovieLandScraper.search("2024") }.getOrDefault(emptyList())
                else -> emptyList()
            }
        }
        return pluginResults
    }

    private suspend fun searchPlugin(extension: ExtensionInfo, query: String): List<Media> {
        val plugin = store.pluginLoader.loadPlugin(extension)
        val pluginResults = if (plugin != null) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val result = plugin.search(query, null)
                    result.metas.map { meta -> metaToMedia(meta, extension) }
                }.getOrDefault(emptyList())
            }
        } else {
            emptyList()
        }
        if (pluginResults.isEmpty()) {
            // Fallback to built-in scrapers when plugin fails to load or returns no results
            return when (extension.id) {
                "hindmoviez" -> runCatching { HindMoviezScraper.search(query) }.getOrDefault(emptyList())
                "hdhub4u" -> runCatching { HDHub4uScraper.search(query) }.getOrDefault(emptyList())
                "vegamovies" -> runCatching { VegaMoviesScraper.search(query) }.getOrDefault(emptyList())
                "youtube" -> runCatching { YouTubeScraper.search(query) }.getOrDefault(emptyList())
                "hianime" -> runCatching { HiAnimeScraper.search(query) }.getOrDefault(emptyList())
                "animepahe" -> runCatching { AnimePaheScraper.search(query) }.getOrDefault(emptyList())
                "goojara" -> runCatching { GoojaraScraper.search(query) }.getOrDefault(emptyList())
                "cinemacity" -> runCatching { CinemacityScraper.search(query) }.getOrDefault(emptyList())
                "torrastream" -> runCatching { TorraStreamScraper.search(query) }.getOrDefault(emptyList())
                "yts" -> runCatching { YTSScraper.search(query) }.getOrDefault(emptyList())
                "streamplay" -> runCatching { StreamPlayScraper.search(query) }.getOrDefault(emptyList())
                "allmovieland" -> runCatching { AllMovieLandScraper.search(query) }.getOrDefault(emptyList())
                else -> emptyList()
            }
        }
        return pluginResults
    }

    private fun metaToMedia(meta: PluginLoader.PluginMeta, extension: ExtensionInfo): Media {
        val posterUrl = meta.poster?.let { absoluteUrl(extension.url.orEmpty(), it) } ?: ""
        val backdropUrl = meta.background?.let { absoluteUrl(extension.url.orEmpty(), it) } ?: posterUrl
        return Media(
            id = "plugin:${extension.id}:${meta.type}:${meta.id}",
            title = cleanText(meta.name, 140),
            year = parseYear(meta.releaseInfo),
            rating = meta.imdbRating.takeIf { it > 0.0 } ?: 7.5,
            durationMinutes = parseDurationMinutes(meta.runtime),
            genres = meta.genres.distinct().take(3).ifEmpty { listOf(when (meta.type) { "series" -> "Series"; "anime" -> "Anime"; else -> "Movie" }) },
            synopsis = cleanText(meta.description.orEmpty(), 700).ifBlank { "From ${extension.name}." },
            posterUrl = posterUrl,
            backdropUrl = backdropUrl,
            videoUrl = "",
            source = extension.source,
            providerId = extension.id,
            providerItemId = "${meta.type}|${meta.id}",
            isSeries = meta.type == "series"
        )
    }

    private fun expandQuery(raw: String): List<String> {
        val q = raw.trim()
        val list = mutableListOf(q)
        val lower = q.lowercase()
        if (lower.contains("avanger")) {
            list += q.replace("avanger", "avenger", ignoreCase = true)
            list += q.replace("avanger", "avengers", ignoreCase = true)
        }
        if (lower == "avenger") {
            list += "Avengers"
        }
        if (lower.contains("spiderman")) {
            list += q.replace("spiderman", "spider-man", ignoreCase = true)
        }
        if (lower.contains("ironman")) {
            list += q.replace("ironman", "iron man", ignoreCase = true)
        }
        return list.distinct()
    }

    suspend fun search(query: String): List<Media> = coroutineScope {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@coroutineScope demoCatalog
val local = demoCatalog.filter { it.matches(trimmed) }
        val queries = expandQuery(trimmed)

        // Only search working scrapers directly - skip slow plugin system
        val scraperDeferred = queries.map { q ->
            async {
                searchAllScrapers(q)
            }
        }

        val scraperResults = scraperDeferred.awaitAll().flatten()

        val all = (local + scraperResults)
            .filter { !it.posterUrl.contains("picsum.photos") }

        val deduplicated = all
            .groupBy { it.title.lowercase().replace(Regex("""\b(19\d\d|20\d\d)\b"""), "").replace(Regex("[^a-z0-9]"), "").trim() }
            .mapValues { (_, group) ->
                group.maxByOrNull {
                    (if (it.videoUrl.isNotBlank()) 30 else 0) +
                    it.year +
                    (if (it.rating > 8.0) 20 else 0)
                } ?: group.first()
            }
            .values
            .toList()

        val sorted = deduplicated.sortedByDescending { media ->
            var score = 0
            val lowerTitle = media.title.lowercase()
            val lowerQ = trimmed.lowercase()
            if (lowerTitle == lowerQ) score += 100
            else if (lowerTitle.startsWith(lowerQ)) score += 50
            else if (lowerTitle.contains(lowerQ)) score += 30
            queries.forEach { q ->
                if (lowerTitle.contains(q.lowercase())) score += 20
            }
            score += (media.rating * 2).toInt()
            score
        }

        MediaRegistry.register(sorted)
        sorted
    }

    private suspend fun searchAllScrapers(query: String): List<Media> {
        val results = mutableListOf<Media>()
        
        val scraperCalls = listOf<Pair<String, suspend () -> List<Media>>>(
            "HindMoviez" to { HindMoviezScraper.search(query) },
            "HDHub4u" to { HDHub4uScraper.search(query) },
            "VegaMovies" to { VegaMoviesScraper.search(query) },
            "YouTube" to { YouTubeScraper.search(query) },
            "HiAnime" to { HiAnimeScraper.search(query) },
            "AnimePahe" to { AnimePaheScraper.search(query) },
            "Goojara" to { GoojaraScraper.search(query) },
            "Cinemacity" to { CinemacityScraper.search(query) },
            "TorraStream" to { TorraStreamScraper.search(query) },
            "YTS" to { YTSScraper.search(query) },
            "StreamPlay" to { StreamPlayScraper.search(query) },
            "AllMovieLand" to { AllMovieLandScraper.search(query) }
        )

        for ((name, scraper) in scraperCalls) {
            try {
                val startTime = System.currentTimeMillis()
                val scrapedResults = scraper()
                val elapsed = System.currentTimeMillis() - startTime
                android.util.Log.d("LEOVONIX_Search", "$name: ${scrapedResults.size} results in ${elapsed}ms")
                results.addAll(scrapedResults)
            } catch (e: Exception) {
                android.util.Log.e("LEOVONIX_Search", "$name failed: ${e.message}", e)
            }
        }
        return results
    }

    suspend fun loadEpisodes(media: Media): List<Season> {
        if (media.seasons.isNotEmpty()) return media.seasons

        val providerId = media.providerId?.takeIf { it.isNotBlank() }
        val extension = if (providerId != null) store.extensionById(providerId) else null

        if (extension?.kind == ExtensionKind.PLUGIN_CS3) {
            val plugin = store.pluginLoader.loadPlugin(extension)
            if (plugin != null) {
                return withContext(Dispatchers.IO) {
                    runCatching<List<Season>> {
                        val providerItemId = media.providerItemId?.split('|', limit = 2)
                        val type = providerItemId?.get(0) ?: "series"
                        val id = providerItemId?.get(1) ?: media.providerItemId.orEmpty()
                        val result = plugin.getCatalog(type, id, mapOf("meta" to "true"))
                        val seasonsMap = mutableMapOf<Int, MutableList<Episode>>()
                        for (meta in result.metas) {
                            val seasonNum = meta.releaseInfo?.let { parseYear(it) } ?: 1
                            val epNum = meta.runtime?.let { parseDurationMinutes(it) } ?: 1
                            val ep = Episode(
                                id = "plugin:${extension.id}:$type:${meta.id}:s${seasonNum}e$epNum",
                                episodeNumber = epNum,
                                seasonNumber = seasonNum,
                                title = meta.name.ifBlank { "Episode $epNum" },
                                data = "${type}|${meta.id}|$epNum"
                            )
                            seasonsMap.getOrPut(seasonNum) { mutableListOf() }.add(ep)
                        }
                        if (seasonsMap.isNotEmpty()) {
                            val seasons = seasonsMap.map { (sNum, eps) ->
                                Season(seasonNumber = sNum, title = "Season $sNum", episodes = eps.sortedBy { it.episodeNumber })
                            }.sortedBy { it.seasonNumber }
                            MediaRegistry.updateSeasons(media.id, seasons)
                            return@runCatching seasons
                        }
                        emptyList()
                    }.getOrDefault(emptyList())
                }
            }
        }

        if (media.providerId == "hindmoviez" && !media.providerItemId.isNullOrBlank()) {
            val seasons = HindMoviezScraper.loadEpisodes(media.providerItemId)
            if (seasons.isNotEmpty()) {
                MediaRegistry.updateSeasons(media.id, seasons)
                return seasons
            }
        }

        if (media.providerId == "vegamovies" && !media.providerItemId.isNullOrBlank()) {
            val seasons = HindMoviezScraper.loadEpisodes(media.providerItemId)
            if (seasons.isNotEmpty()) {
                MediaRegistry.updateSeasons(media.id, seasons)
                return seasons
            }
        }

        if (media.providerId == "hdhub4u" && !media.providerItemId.isNullOrBlank()) {
            val seasons = HindMoviezScraper.loadEpisodes(media.providerItemId)
            if (seasons.isNotEmpty()) {
                MediaRegistry.updateSeasons(media.id, seasons)
                return seasons
            }
        }

        if (media.providerId == "cinemeta" && !media.providerItemId.isNullOrBlank()) {
            val imdbId = media.providerItemId
            val metaUrl = "https://v3-cinemeta.strem.io/meta/series/$imdbId.json"
            val metaJson = runCatching { Network.getText(metaUrl) }.getOrNull()
            if (metaJson != null) {
                val vidMatches = Regex("""\{"season":(\d+),"number":(\d+),"id":"([^"]+)"(?:,"title":"([^"]*)")?""").findAll(metaJson)
                val seasonsMap = mutableMapOf<Int, MutableList<Episode>>()
                for (vm in vidMatches) {
                    val sNum = vm.groupValues[1].toIntOrNull() ?: 1
                    val epNum = vm.groupValues[2].toIntOrNull() ?: 1
                    val epId = vm.groupValues[3]
                    val epTitle = vm.groupValues[4].ifBlank { "Episode $epNum" }
                    val ep = Episode(
                        id = "cinemeta:$imdbId:s${sNum}e$epNum",
                        episodeNumber = epNum,
                        seasonNumber = sNum,
                        title = epTitle,
                        data = epId
                    )
                    seasonsMap.getOrPut(sNum) { mutableListOf() }.add(ep)
                }
                if (seasonsMap.isNotEmpty()) {
                    val seasons = seasonsMap.map { (sNum, eps) ->
                        Season(seasonNumber = sNum, title = "Season $sNum", episodes = eps.sortedBy { it.episodeNumber })
                    }.sortedBy { it.seasonNumber }
                    MediaRegistry.updateSeasons(media.id, seasons)
                    return seasons
                }
            }
        }

        return emptyList()
    }

    suspend fun loadSeasonEpisodes(media: Media, seasonNumber: Int): List<Episode> {
        val existing = media.seasons.firstOrNull { it.seasonNumber == seasonNumber }?.episodes.orEmpty()
        if (existing.isNotEmpty()) return existing

        val providerId = media.providerId?.takeIf { it.isNotBlank() }
        val extension = if (providerId != null) store.extensionById(providerId) else null

        if (extension?.kind == ExtensionKind.PLUGIN_CS3) {
            val plugin = store.pluginLoader.loadPlugin(extension)
            if (plugin != null) {
                return withContext(Dispatchers.IO) {
                    runCatching {
                        val providerItemId = media.providerItemId?.split('|', limit = 2)
                        val type = providerItemId?.get(0) ?: "series"
                        val id = providerItemId?.get(1) ?: media.providerItemId.orEmpty()
                        val result = plugin.getCatalog(type, id, mapOf("season" to seasonNumber.toString()))
                        result.metas.map { meta ->
                            val epNum = meta.runtime?.let { parseDurationMinutes(it) } ?: 1
                            Episode(
                                id = "plugin:${extension.id}:$type:${meta.id}:s${seasonNumber}e$epNum",
                                episodeNumber = epNum,
                                seasonNumber = seasonNumber,
                                title = meta.name.ifBlank { "Episode $epNum" },
                                data = "${type}|${meta.id}|$epNum"
                            )
                        }.sortedBy { it.episodeNumber }
                    }.getOrDefault(emptyList())
                }
            }
        }

        if (media.providerId == "hindmoviez" && !media.providerItemId.isNullOrBlank()) {
            val episodes = HindMoviezScraper.loadSeasonEpisodes(media.providerItemId, seasonNumber)
            if (episodes.isNotEmpty()) {
                val updated = media.seasons.map { s ->
                    if (s.seasonNumber == seasonNumber) s.copy(episodes = episodes) else s
                }
                MediaRegistry.updateSeasons(media.id, updated)
                return episodes
            }
        }
        return emptyList()
    }

    suspend fun resolve(media: Media, preferredQuality: String = "1080p"): String? {
        val qualityKey = if (preferredQuality == "Auto" || preferredQuality.isBlank()) "1080p" else preferredQuality

        MediaRegistry.getQualityStreams(media.id)?.get(qualityKey)?.let { return it }

        if (preferredQuality == "Auto" && media.videoUrl.isNotBlank() && !media.videoUrl.startsWith("http://temp", true)) {
            return media.videoUrl
        }

        val providerId = media.providerId?.takeIf { it.isNotBlank() }
        val extension = if (providerId != null) store.extensionById(providerId) else null

        if (extension?.kind == ExtensionKind.PLUGIN_CS3) {
            val plugin = store.pluginLoader.loadPlugin(extension)
            if (plugin != null) {
                return withContext(Dispatchers.IO) {
                    runCatching {
                        val providerItemId = media.providerItemId?.split('|', limit = 2)
                        val type = providerItemId?.get(0) ?: "movie"
                        val id = providerItemId?.get(1) ?: media.providerItemId.orEmpty()
                        val result = plugin.getStreams(type, id)
                        val stream = result.streams
                            .firstOrNull { it.quality?.equals(qualityKey, ignoreCase = true) == true }
                            ?: result.streams.firstOrNull { it.quality == "1080p" }
                            ?: result.streams.firstOrNull()
                        stream?.url?.let { url ->
                            MediaRegistry.updateVideoUrl(media.id, url)
                            val qMap = MediaRegistry.getQualityStreams(media.id)?.toMutableMap() ?: mutableMapOf()
                            qMap[qualityKey] = url
                            MediaRegistry.putQualityStreams(media.id, qMap)
                            url
                        }
                    }.getOrNull()
                }
            }
        }

        val targetLink = media.providerItemId?.takeIf { it.isNotBlank() } ?: media.videoUrl

        if (media.providerId == "hindmoviez" || targetLink.contains("hindmovie") || targetLink.contains("hshare") || targetLink.contains("boldb") || targetLink.contains("mvlink")) {
            val stream = HindMoviezScraper.resolveStream(targetLink, qualityKey)
            if (!stream.isNullOrBlank()) {
                MediaRegistry.updateVideoUrl(media.id, stream)
                val qMap = MediaRegistry.getQualityStreams(media.id)?.toMutableMap() ?: mutableMapOf()
                qMap[qualityKey] = stream
                MediaRegistry.putQualityStreams(media.id, qMap)
                return stream
            }
        }

        if (media.providerId == "hdhub4u" || targetLink.contains("hdhub4u") || targetLink.contains("hubcloud") || targetLink.contains("hubdrive")) {
            val stream = HDHub4uScraper.resolveStream(targetLink, qualityKey)
            if (!stream.isNullOrBlank()) {
                MediaRegistry.updateVideoUrl(media.id, stream)
                val qMap = MediaRegistry.getQualityStreams(media.id)?.toMutableMap() ?: mutableMapOf()
                qMap[qualityKey] = stream
                MediaRegistry.putQualityStreams(media.id, qMap)
                return stream
            }
        }

        if (media.providerId == "vegamovies" || targetLink.contains("vegamovies")) {
            val stream = VegaMoviesScraper.resolveStream(targetLink, qualityKey)
            if (!stream.isNullOrBlank()) {
                MediaRegistry.updateVideoUrl(media.id, stream)
                val qMap = MediaRegistry.getQualityStreams(media.id)?.toMutableMap() ?: mutableMapOf()
                qMap[qualityKey] = stream
                MediaRegistry.putQualityStreams(media.id, qMap)
                return stream
            }
        }

        var url: String? = null
        if (extension != null) {
            url = when (extension.kind) {
                ExtensionKind.INTERNET_ARCHIVE -> InternetArchiveProvider.resolve(media)
                ExtensionKind.STREMIO -> StremioProvider.resolve(extension, media)
                ExtensionKind.M3U -> media.videoUrl.takeIf { it.isNotBlank() }
                else -> null
            }
        }

        if (url.isNullOrBlank()) {
            val cleanTitle = media.title
                .substringBefore(":")
                .substringBefore("-")
                .substringBefore("Season")
                .substringBefore("Episode")
                .replace(Regex("""\b(19\d\d|20\d\d)\b"""), "")
                .trim()
            val hindMatches = runCatching { HindMoviezScraper.search(cleanTitle) }.getOrDefault(emptyList())
            val hindTarget = hindMatches.firstOrNull { !it.providerItemId.isNullOrBlank() }
            if (hindTarget != null) {
                url = HindMoviezScraper.resolveStream(hindTarget.providerItemId!!, qualityKey)
            }
        }

        if (url.isNullOrBlank()) {
            val cleanTitle = media.title
                .substringBefore(":")
                .substringBefore("-")
                .substringBefore("Season")
                .substringBefore("Episode")
                .replace(Regex("""\b(19\d\d|20\d\d)\b"""), "")
                .trim()
            val vegaMatches = runCatching { VegaMoviesScraper.search(cleanTitle) }.getOrDefault(emptyList())
            val vegaTarget = vegaMatches.firstOrNull { !it.providerItemId.isNullOrBlank() }
            if (vegaTarget != null) {
                url = VegaMoviesScraper.resolveStream(vegaTarget.providerItemId!!, qualityKey)
            }
        }

        if (url.isNullOrBlank()) {
            val cleanTitle = media.title
                .substringBefore(":")
                .substringBefore("-")
                .substringBefore("Season")
                .substringBefore("Episode")
                .replace(Regex("""\b(19\d\d|20\d\d)\b"""), "")
                .trim()
            val hdhubMatches = runCatching { HDHub4uScraper.search(cleanTitle) }.getOrDefault(emptyList())
            val hdhubTarget = hdhubMatches.firstOrNull { !it.providerItemId.isNullOrBlank() }
            if (hdhubTarget != null) {
                url = HDHub4uScraper.resolveStream(hdhubTarget.providerItemId!!, qualityKey)
            }
        }

        if (!url.isNullOrBlank()) {
            MediaRegistry.updateVideoUrl(media.id, url)
            val qMap = MediaRegistry.getQualityStreams(media.id)?.toMutableMap() ?: mutableMapOf()
            qMap[qualityKey] = url
            MediaRegistry.putQualityStreams(media.id, qMap)
        }
        return url ?: media.videoUrl.takeIf { it.isNotBlank() }
    }

    private fun Media.matches(query: String): Boolean =
        title.contains(query, ignoreCase = true) ||
            genres.any { it.contains(query, ignoreCase = true) } ||
            synopsis.contains(query, ignoreCase = true)
}