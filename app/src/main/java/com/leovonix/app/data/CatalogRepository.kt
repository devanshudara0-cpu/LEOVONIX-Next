package com.leovonix.app.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class CatalogRepository(
    private val store: ExtensionStore
) {

    val activeExtensionCount: Int
        get() = store.remoteExtensions.size

    private val cinemetaProvider = CinemetaSearchProvider()
    private val leoVonixBridge = LeoVonixPluginBridge(store.pluginLoader.context)

    // Top 8-10 fast, reliable primary servers for global search
    private val primarySearchExtensions = setOf(
        "cinestream",
        "moviesdrive",
        "vegamovies",
        "vegamovies_new",
        "hdhub4u",
        "bollyflix",
        "netflixmirror",
        "hianime",
        "youtube",
        "hindmoviez"
    )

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
            return fallbackScraperCatalog(extension.id)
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
            return fallbackScraperSearch(extension.id, query)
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

    private suspend fun fallbackScraperCatalog(extensionId: String): List<Media> = when (extensionId) {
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
        "bollyflix" -> runCatching { BollyflixScraper.search("2024") }.getOrDefault(emptyList())
        "moviesdrive" -> runCatching { MoviesDriveScraper.search("2024") }.getOrDefault(emptyList())
        "moviesmod" -> runCatching { MoviesmodScraper.search("2024") }.getOrDefault(emptyList())
        else -> emptyList()
    }

    private suspend fun fallbackScraperSearch(extensionId: String, query: String): List<Media> = when (extensionId) {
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
        "bollyflix" -> runCatching { BollyflixScraper.search(query) }.getOrDefault(emptyList())
        "moviesdrive" -> runCatching { MoviesDriveScraper.search(query) }.getOrDefault(emptyList())
        "moviesmod" -> runCatching { MoviesmodScraper.search(query) }.getOrDefault(emptyList())
        else -> emptyList()
    }

    /** Extension-to-scraper mapping — each scraper name maps to its built-in extension id. */
    private val scraperToExtension = mapOf(
        "hindmoviez" to "hindmoviez",
        "hdhub4u" to "hdhub4u",
        "vegamovies" to "vegamovies",
        "youtube" to "youtube",
        "hianime" to "hianime",
        "animepahe" to "animepahe",
        "goojara" to "goojara",
        "cinemacity" to "cinemacity",
        "torrastream" to "torrastream",
        "yts" to "yts",
        "streamplay" to "streamplay",
        "allmovieland" to "allmovieland",
        "bollyflix" to "bollyflix",
        "moviesdrive" to "moviesdrive",
        "moviesmod" to "moviesmod"
    )

    /** Run only the built-in scrapers whose extensions are currently enabled. */
    private suspend fun runBuiltInScrapers(query: String, enabledIds: Set<String>): List<Media> = supervisorScope {
        val deferred = scraperToExtension.entries
            .filter { it.value in enabledIds }
            .map { entry ->
                async { runScraperSafe(entry.key, { buildInScraper(entry.key, query) }) }
            }
        deferred.awaitAll().flatten()
    }

    private suspend fun buildInScraper(id: String, query: String): List<Media> = when (id) {
        "hindmoviez" -> HindMoviezScraper.search(query)
        "hdhub4u" -> HDHub4uScraper.search(query)
        "vegamovies" -> VegaMoviesScraper.search(query)
        "youtube" -> YouTubeScraper.search(query)
        "hianime" -> HiAnimeScraper.search(query)
        "animepahe" -> AnimePaheScraper.search(query)
        "goojara" -> GoojaraScraper.search(query)
        "cinemacity" -> CinemacityScraper.search(query)
        "torrastream" -> TorraStreamScraper.search(query)
        "yts" -> YTSScraper.search(query)
        "streamplay" -> StreamPlayScraper.search(query)
        "allmovieland" -> AllMovieLandScraper.search(query)
        "bollyflix" -> BollyflixScraper.search(query)
        "moviesdrive" -> MoviesDriveScraper.search(query)
        "moviesmod" -> MoviesmodScraper.search(query)
        else -> emptyList()
    }

    private suspend fun runScraperSafe(name: String, scraper: suspend () -> List<Media>): List<Media> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val results = withTimeoutOrNull(6000) { scraper() } ?: emptyList()
                Log.d("LEOVONIX_Search", "$name -> ${results.size} results")
                results
            }.getOrElse { e ->
                Log.w("LEOVONIX_Search", "$name failed/timeout: ${e.message}")
                emptyList()
            }
        }
    }

    /** Main synchronous search with hard timeout - runs on IO dispatcher */
    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        val results = runCatching {
            doSearch(query)
        }.getOrDefault(demoCatalog)

        // Ensure results are registered for playback
        MediaRegistry.register(results)
        results
    }

    private suspend fun doSearch(query: String): List<Media> = coroutineScope {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@coroutineScope demoCatalog
        if (trimmed.length < 2) return@coroutineScope demoCatalog.filter { it.matches(trimmed) }

        val local = demoCatalog.filter { it.matches(trimmed) }
        val normalizedQuery = normalizeQuery(trimmed)
        val queries = expandQuery(trimmed)

        // 1. Cinemeta search (primary, fast) - runs in parallel
        val cinemetaDeferred = queries.map { q ->
            async {
                try {
                    cinemetaProvider.searchMovies(q) + cinemetaProvider.searchSeries(q)
                } catch (e: Exception) {
                    Log.w("LEOVONIX_Search", "Cinemeta search failed for '$q': ${e.message}")
                    emptyList<Media>()
                }
            }
        }

        // 2. Built-in scrapers run directly in parallel (no .cs3 plugin wait), only enabled ones
        val enabledIds = store.remoteExtensions.map { it.id }.toSet()
        val builtInDeferred = async { runBuiltInScrapers(normalizedQuery, enabledIds) }

        // 3. Primary extensions search with timeout (all enabled primary providers)
        val primaryExtensions = store.remoteExtensions
            .filter { it.kind == ExtensionKind.PLUGIN_CS3 && primarySearchExtensions.any { p -> p.equals(it.id, ignoreCase = true) } && it.enabled }

        val primaryResults = supervisorScope {
            primaryExtensions.map { ext -> async {
                runCatching {
                    withTimeoutOrNull(6000) {
                        searchExtension(ext, normalizedQuery)
                    } ?: fallbackScraperSearch(ext.id, normalizedQuery)
                }.getOrDefault(emptyList())
            } }.awaitAll().flatten()
        }

        // Wait for all parallel searches
        val cinemetaResults = cinemetaDeferred.awaitAll().flatten()
        val builtInResults = builtInDeferred.await()

        // Combine and deduplicate
        val all = (local + cinemetaResults + builtInResults + primaryResults)
            .filter { !it.posterUrl.contains("picsum.photos") }

        // Use all results: no artificial narrowing cap. Prefer high-confidence matches but never drop providers solely due to fuzzy score.
        val workingSet = all

        val deduplicated = workingSet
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

        // Enhanced scoring with fuzzy matching
        val sorted = deduplicated.sortedByDescending { media ->
            var score = 0
            val lowerTitle = media.title.lowercase()
            val lowerQ = trimmed.lowercase()

            // Exact match bonuses
            if (lowerTitle == lowerQ) score += 1000
            else if (lowerTitle.startsWith(lowerQ)) score += 500
            else if (lowerTitle.contains(lowerQ)) score += 300

            // Fuzzy match score (Levenshtein-based)
            val fuzzy = fuzzyScore(lowerTitle, lowerQ)
            if (fuzzy >= 95) score += 200
            else if (fuzzy >= 85) score += 150
            else if (fuzzy >= 75) score += 100
            else if (fuzzy >= 65) score += 50

            // Query expansion bonuses
            queries.forEach { q ->
                if (lowerTitle.contains(q.lowercase())) score += 50
            }

            // Quality bonuses
            score += (media.rating * 10).toInt()
            score += media.year

            score
        }

        Log.d("LEOVONIX_Search", "Search '$trimmed' -> ${sorted.size} results (Cinemeta: ${cinemetaResults.size}, Built-in: ${builtInResults.size}, Primary: ${primaryResults.size})")
        MediaRegistry.register(sorted)
        sorted
    }

    /** Returns a streaming Flow that emits results progressively as they arrive from fast providers */
    suspend fun searchStream(query: String): kotlinx.coroutines.flow.SharedFlow<Media> = withContext(Dispatchers.IO) {
        kotlinx.coroutines.flow.channelFlow {
            val trimmed = query.trim()
            if (trimmed.isBlank()) {
                demoCatalog.forEach { send(it) }
                return@channelFlow
            }
            if (trimmed.length < 2) return@channelFlow

            val normalizedQuery = normalizeQuery(trimmed)
            val queries = expandQuery(normalizedQuery)

            // Cinemeta search (primary, fast)
            coroutineScope {
                val cinemetaDeferred = queries.map { q ->
                    async {
                        try {
                            cinemetaProvider.searchMovies(q) + cinemetaProvider.searchSeries(q)
                        } catch (e: Exception) {
                            Log.w("LEOVONIX_Search", "Cinemeta search failed for '$q': ${e.message}")
                            emptyList<Media>()
                        }
                    }
                }
                val cinemetaResults = cinemetaDeferred.awaitAll().flatten()
                MediaRegistry.register(cinemetaResults)
                cinemetaResults.forEach { send(it) }
            }

            // Primary extensions search (all enabled primary providers)
            supervisorScope {
                val primaryExtensions = store.remoteExtensions
                    .filter { it.kind == ExtensionKind.PLUGIN_CS3 && primarySearchExtensions.any { p -> p.equals(it.id, ignoreCase = true) } && it.enabled }

                val deferred = primaryExtensions.map { extension -> async {
                    val results = runCatching {
                        withTimeoutOrNull(6000) {
                            searchExtension(extension, normalizedQuery)
                        } ?: try {
                            fallbackScraperSearch(extension.id, normalizedQuery)
                        } catch (e: Exception) {
                            Log.w("LEOVONIX_Search", "Fallback scraper failed for ${extension.id}: ${e.message}")
                            emptyList()
                        }
                    }.getOrDefault(emptyList())
                    MediaRegistry.register(results)
                    results.forEach { send(it) }
                } }
                deferred.awaitAll()
            }

            // Remaining extensions (non-primary) - optional, slower
            supervisorScope {
                val remainingExtensions = store.remoteExtensions
                    .filter { it.kind == ExtensionKind.PLUGIN_CS3 && !primarySearchExtensions.any { p -> p.equals(it.id, ignoreCase = true) } && it.enabled }

                val deferred = remainingExtensions.map { extension -> async {
                    val results = runCatching {
                        withTimeoutOrNull(6000) {
                            searchExtension(extension, normalizedQuery)
                        } ?: emptyList()
                    }.getOrDefault(emptyList())
                    MediaRegistry.register(results)
                    results.forEach { send(it) }
                } }
                deferred.awaitAll()
            }
        }
        .distinctUntilChanged { a, b -> a.id == b.id }
        .shareIn(
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO),
            kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(),
            replay = 1
        ) as kotlinx.coroutines.flow.SharedFlow<Media>
    }

    // Missing methods for DetailScreen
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

        if (media.providerId == "cinemeta" && !media.providerItemId.isNullOrBlank()) {
            return cinemetaProvider.getSeriesSeasons(media.providerItemId)
        }

        return fallbackScraperEpisodes(media)
    }

    private suspend fun fallbackScraperEpisodes(media: Media): List<Season> {
        return when (media.providerId) {
            "hindmoviez" -> {
                if (!media.providerItemId.isNullOrBlank()) {
                    val seasons = HindMoviezScraper.loadEpisodes(media.providerItemId)
                    if (seasons.isNotEmpty()) {
                        MediaRegistry.updateSeasons(media.id, seasons)
                        seasons
                    } else emptyList()
                } else emptyList()
            }
            "vegamovies" -> {
                if (!media.providerItemId.isNullOrBlank()) {
                    val seasons = HindMoviezScraper.loadEpisodes(media.providerItemId)
                    if (seasons.isNotEmpty()) {
                        MediaRegistry.updateSeasons(media.id, seasons)
                        seasons
                    } else emptyList()
                } else emptyList()
            }
            "hdhub4u" -> {
                if (!media.providerItemId.isNullOrBlank()) {
                    val seasons = HindMoviezScraper.loadEpisodes(media.providerItemId)
                    if (seasons.isNotEmpty()) {
                        MediaRegistry.updateSeasons(media.id, seasons)
                        seasons
                    } else emptyList()
                } else emptyList()
            }
            else -> emptyList()
        }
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
            return HindMoviezScraper.loadSeasonEpisodes(media.providerItemId, seasonNumber)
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

        return fallbackResolve(media, qualityKey)
    }

    private suspend fun fallbackResolve(media: Media, qualityKey: String): String? {
        val targetLink = media.providerItemId?.takeIf { it.isNotBlank() } ?: media.videoUrl

        // Step 1: Try the normal provider-specific resolution
        val primaryUrl = when (media.providerId) {
            "hindmoviez" -> targetLink?.let { HindMoviezScraper.resolveStream(it, qualityKey) }
                ?.also { url ->
                    MediaRegistry.updateVideoUrl(media.id, url)
                    MediaRegistry.putQualityStreams(media.id, mapOf(qualityKey to url))
                }
            "hdhub4u" -> targetLink?.let { HDHub4uScraper.resolveStream(it, qualityKey) }
                ?.also { url ->
                    MediaRegistry.updateVideoUrl(media.id, url)
                    MediaRegistry.putQualityStreams(media.id, mapOf(qualityKey to url))
                }
            "vegamovies" -> targetLink?.let { VegaMoviesScraper.resolveStream(it, qualityKey) }
                ?.also { url ->
                    MediaRegistry.updateVideoUrl(media.id, url)
                    MediaRegistry.putQualityStreams(media.id, mapOf(qualityKey to url))
                }
            "bollyflix" -> targetLink?.let { BollyflixScraper.resolveStream(it, qualityKey) }
                ?.also { url ->
                    MediaRegistry.updateVideoUrl(media.id, url)
                    MediaRegistry.putQualityStreams(media.id, mapOf(qualityKey to url))
                }
            "moviesmod" -> targetLink?.let { MoviesmodScraper.resolveStream(it, qualityKey) }
                ?.also { url ->
                    MediaRegistry.updateVideoUrl(media.id, url)
                    MediaRegistry.putQualityStreams(media.id, mapOf(qualityKey to url))
                }
            "cinemeta" -> {
                media.providerItemId?.let { id ->
                    val cinemetaMeta = cinemetaProvider.getMovieMeta(id) ?: cinemetaProvider.getSeriesMeta(id)
                    cinemetaMeta?.videoUrl
                }
            }
            else -> null
        }

        // If primary provider yielded a URL, use it
        if (primaryUrl != null && primaryUrl.isNotBlank()) return primaryUrl

        // Step 2: Cross-provider auto-fallback — try remaining active providers
        val enabledIds = store.remoteExtensions.map { it.id }.toSet()
        val cleanTitle = media.title
            .substringBefore(":")
            .substringBefore("-")
            .substringBefore("Season")
            .substringBefore("Episode")
            .replace(Regex("""\b(19\d\d|20\d\d)\b"""), "")
            .trim()

        // Build a mapping of provider ID -> resolver function
        val resolvers = mutableMapOf<String, suspend () -> String?>()

        for (pid in enabledIds) {
            val idLower = pid.lowercase()
            when (idLower) {
                "hindmoviez" -> resolvers[pid] = {
                    HindMoviezScraper.resolveStream(targetLink ?: HindMoviezScraper
                        .search(cleanTitle).firstOrNull { it.providerItemId.isNotBlank() }?.providerItemId ?: "", qualityKey)
                }
                "hdhub4u" -> resolvers[pid] = {
                    HDHub4uScraper.resolveStream(targetLink ?: HDHub4uScraper
                        .search(cleanTitle).firstOrNull { it.providerItemId.isNotBlank() }?.providerItemId ?: "", qualityKey)
                }
                "vegamovies" -> resolvers[pid] = {
                    VegaMoviesScraper.resolveStream(targetLink ?: VegaMoviesScraper
                        .search(cleanTitle).firstOrNull { it.providerItemId.isNotBlank() }?.providerItemId ?: "", qualityKey)
                }
                "bollyflix" -> resolvers[pid] = {
                    BollyflixScraper.resolveStream(targetLink ?: BollyflixScraper
                        .search(cleanTitle).firstOrNull { it.providerItemId.isNotBlank() }?.providerItemId ?: "", qualityKey)
                }
                "moviesmod" -> resolvers[pid] = {
                    MoviesmodScraper.resolveStream(targetLink ?: MoviesmodScraper
                        .search(cleanTitle).firstOrNull { it.providerItemId.isNotBlank() }?.providerItemId ?: "", qualityKey)
                }
                "moviesdrive" -> resolvers[pid] = {
                    MoviesDriveScraper.resolveStream(targetLink ?: MoviesDriveScraper
                        .search(cleanTitle).firstOrNull { it.providerItemId.isNotBlank() }?.providerItemId ?: "", qualityKey)
                }
                "netflixmirror" -> resolvers[pid] = {
                    // NetflixMirror .cs3 plugin resolution via plugin.getStreams; if not available, HindMoviez fallback
                    val pid2 = pid.lowercase()
                    if (pid2 == "netflixmirror") {
                        // Try HindMoviez fallback
                        HindMoviezScraper.resolveStream(
                            HindMoviezScraper.search(cleanTitle)
                                .firstOrNull { it.providerItemId.isNotBlank() }?.providerItemId
                                ?: "", qualityKey)
                    } else null
                }
                "hianime" -> resolvers[pid] = {
                    // HiAnime: try HindMoviez fallback (as proxy for anime title search)
                    HindMoviezScraper.resolveStream(
                        HindMoviezScraper.search(cleanTitle)
                            .firstOrNull { it.providerItemId.isNotBlank() }?.providerItemId
                            ?: "", qualityKey)
                }
                "youtube" -> resolvers[pid] = {
                    // YouTube: videoUrl already set during search; for Auto quality it's returned directly
                    // For non-Auto, try to get a direct stream or fall back
                    media.videoUrl?.takeIf { it.startsWith("https://www.youtube.com/watch") }?.takeIf { _ != null } ?: null
                }
                else -> resolvers[pid] = null
            }
        }

        // Try each enabled provider in order, skipping the current one
        for (pid in enabledIds) {
            if (pid == media.providerId) continue
            resolvers[pid]?.invoke()?.let { url ->
                if (url != null && url.isNotBlank()) {
                    MediaRegistry.updateVideoUrl(media.id, url)
                    MediaRegistry.putQualityStreams(media.id, mapOf(qualityKey to url))
                    return url
                }
            }
        }

        // Final fallback: HindMoviez search on clean title
        runCatching { HindMoviezScraper.search(cleanTitle) }.getOrDefault(emptyList())
            .firstOrNull { !it.providerItemId.isNullOrBlank() }
            ?.providerItemId
            ?.let { HindMoviezScraper.resolveStream(it, qualityKey) }
            ?.also { url ->
                MediaRegistry.updateVideoUrl(media.id, url)
                MediaRegistry.putQualityStreams(media.id, mapOf(qualityKey to url))
            }

        null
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

    private fun normalizeQuery(query: String): String {
        return query
            .trim()
            .lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    // Levenshtein distance with fuzzy scoring
    private fun fuzzyScore(a: String, b: String): Int {
        if (a == b) return 100
        if (a.isEmpty() || b.isEmpty()) return 0

        val lenA = a.length
        val lenB = b.length
        val dp = Array(lenA + 1) { IntArray(lenB + 1) }

        for (i in 0..lenA) dp[i][0] = i
        for (j in 0..lenB) dp[0][j] = j

        for (i in 1..lenA) {
            for (j in 1..lenB) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,      // deletion
                    dp[i][j - 1] + 1,      // insertion
                    dp[i - 1][j - 1] + cost // substitution
                )
            }
        }

        val distance = dp[lenA][lenB]
        val maxLen = maxOf(lenA, lenB)
        val similarity = (1 - distance.toDouble() / maxLen) * 100
        return similarity.toInt()
    }

    private fun Media.matches(query: String): Boolean =
        title.contains(query, ignoreCase = true) ||
            genres.any { it.contains(query, ignoreCase = true) } ||
            synopsis.contains(query, ignoreCase = true)

    companion object {
        private fun cleanText(text: String, maxLen: Int): String = text
            .replace(Regex("\\s+"), " ")
            .trim()
            .takeIf { it.isNotBlank() }
            ?.let { if (it.length > maxLen) it.substring(0, maxLen - 1) + "…" else it }
            ?: ""

        private fun parseYear(text: String?): Int {
            return try {
                val match = Regex("\\b(19|20)\\d{2}\\b").find(text.orEmpty())
                match?.value?.toInt() ?: 0
            } catch (e: Exception) {
                0
            }
        }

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

        private fun absoluteUrl(base: String, url: String): String {
            if (url.isBlank()) return url
            if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
            return try {
                java.net.URI(base).resolve(url).toString()
            } catch (e: Exception) {
                url
            }
        }
    }
}