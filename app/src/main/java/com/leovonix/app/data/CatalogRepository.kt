package com.leovonix.app.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException

class CatalogRepository(
    private val store: ExtensionStore
) {

    val activeExtensionCount: Int
        get() = store.remoteExtensions.size

    private val cinemetaProvider = CinemetaSearchProvider()
    private val leoVonixBridge = LeoVonixPluginBridge(store.pluginLoader.context)

    // Top primary servers for global search
    private val primarySearchExtensions = setOf(
        "cinestream",
        "moviesdrive",
        "vegamovies",
        "vegamovies_new",
        "hdhub4u",
        "bollyflix",
        "moviesmod",
        "netflixmirror",
        "hianime",
        "youtube",
        "hindmoviez"
    )

    // ---- Provider-ID helpers: case-insensitive EXACT matching, never substring matching ----
    private fun normalizedId(id: String?): String = id?.trim()?.lowercase().orEmpty()

    private fun sameId(a: String?, b: String?): Boolean =
        a != null && b != null && a.trim().equals(b.trim(), ignoreCase = true)

    private fun isPrimarySearchExtension(id: String): Boolean =
        primarySearchExtensions.any { sameId(it, id) }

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
        val extId = normalizedId(extension.id)
        if (extId in scraperToExtension) {
            val direct = fallbackScraperCatalog(extId)
            if (direct.isNotEmpty()) return direct
        }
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
        val extId = normalizedId(extension.id)
        if (extId in scraperToExtension) {
            // Fast path: run our native DoH-backed scraper directly without blocking on .cs3 plugin download/DEX load
            return fallbackScraperSearch(extId, query)
        }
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

    private suspend fun fallbackScraperCatalog(extensionId: String): List<Media> = when (normalizedId(extensionId)) {
        "hindmoviez" -> runCatching { HindMoviezScraper.home() }.getOrDefault(emptyList())
        "hdhub4u" -> runCatching { HDHub4uScraper.home() }.getOrDefault(emptyList())
        "vegamovies" -> runCatching { VegaMoviesScraper.home() }.getOrDefault(emptyList())
        "bollyflix" -> runCatching { BollyflixScraper.home() }.getOrDefault(emptyList())
        "moviesdrive" -> runCatching { MoviesDriveScraper.home() }.getOrDefault(emptyList())
        "moviesmod" -> runCatching { MoviesmodScraper.home() }.getOrDefault(emptyList())
        "netflixmirror" -> runCatching { NetflixMirrorScraper.home() }.getOrDefault(emptyList())
        "hianime" -> runCatching { HiAnimeScraper.home() }.getOrDefault(emptyList())
        "youtube" -> runCatching { YouTubeScraper.search("New Movie Trailer 2025") }.getOrDefault(emptyList())
        "animepahe" -> runCatching { AnimePaheScraper.search("2024") }.getOrDefault(emptyList())
        "goojara" -> runCatching { GoojaraScraper.search("2024") }.getOrDefault(emptyList())
        "cinemacity" -> runCatching { CinemacityScraper.search("2024") }.getOrDefault(emptyList())
        "torrastream" -> runCatching { TorraStreamScraper.search("2024") }.getOrDefault(emptyList())
        "yts" -> runCatching { YTSScraper.search("2024") }.getOrDefault(emptyList())
        "streamplay" -> runCatching { StreamPlayScraper.search("2024") }.getOrDefault(emptyList())
        "allmovieland" -> runCatching { AllMovieLandScraper.search("2024") }.getOrDefault(emptyList())
        else -> emptyList()
    }

    private suspend fun fallbackScraperSearch(extensionId: String, query: String): List<Media> = when (normalizedId(extensionId)) {
        "hindmoviez" -> runCatching { HindMoviezScraper.search(query) }.getOrDefault(emptyList())
        "hdhub4u" -> runCatching { HDHub4uScraper.search(query) }.getOrDefault(emptyList())
        "vegamovies" -> runCatching { VegaMoviesScraper.search(query) }.getOrDefault(emptyList())
        "bollyflix" -> runCatching { BollyflixScraper.search(query) }.getOrDefault(emptyList())
        "moviesdrive" -> runCatching { MoviesDriveScraper.search(query) }.getOrDefault(emptyList())
        "moviesmod" -> runCatching { MoviesmodScraper.search(query) }.getOrDefault(emptyList())
        "netflixmirror" -> runCatching { NetflixMirrorScraper.search(query) }.getOrDefault(emptyList())
        "hianime" -> runCatching { HiAnimeScraper.search(query) }.getOrDefault(emptyList())
        "youtube" -> runCatching { YouTubeScraper.search(query) }.getOrDefault(emptyList())
        "animepahe" -> runCatching { AnimePaheScraper.search(query) }.getOrDefault(emptyList())
        "goojara" -> runCatching { GoojaraScraper.search(query) }.getOrDefault(emptyList())
        "cinemacity" -> runCatching { CinemacityScraper.search(query) }.getOrDefault(emptyList())
        "torrastream" -> runCatching { TorraStreamScraper.search(query) }.getOrDefault(emptyList())
        "yts" -> runCatching { YTSScraper.search(query) }.getOrDefault(emptyList())
        "streamplay" -> runCatching { StreamPlayScraper.search(query) }.getOrDefault(emptyList())
        "allmovieland" -> runCatching { AllMovieLandScraper.search(query) }.getOrDefault(emptyList())
        else -> emptyList()
    }

    /** Extension-to-scraper mapping — each scraper name maps to its built-in extension id. */
    private val scraperToExtension = mapOf(
        "hindmoviez" to "hindmoviez",
        "hdhub4u" to "hdhub4u",
        "vegamovies" to "vegamovies",
        "bollyflix" to "bollyflix",
        "moviesdrive" to "moviesdrive",
        "moviesmod" to "moviesmod",
        "netflixmirror" to "netflixmirror",
        "hianime" to "hianime",
        "youtube" to "youtube",
        "animepahe" to "animepahe",
        "goojara" to "goojara",
        "cinemacity" to "cinemacity",
        "torrastream" to "torrastream",
        "yts" to "yts",
        "streamplay" to "streamplay",
        "allmovieland" to "allmovieland"
    )

    /** Run only the built-in scrapers whose extensions are currently enabled. */
    private suspend fun runBuiltInScrapers(query: String, enabledIds: Set<String>): List<Media> = supervisorScope {
        val enabled = enabledIds.map { normalizedId(it) }.toSet()
        val deferred = scraperToExtension.entries
            .filter { normalizedId(it.value) in enabled }
            .map { entry ->
                async { runScraperSafe(entry.key, { buildInScraper(entry.key, query) }) }
            }
        deferred.awaitAll().flatten()
    }

    private suspend fun buildInScraper(id: String, query: String): List<Media> = when (id) {
        "hindmoviez" -> HindMoviezScraper.search(query)
        "hdhub4u" -> HDHub4uScraper.search(query)
        "vegamovies" -> VegaMoviesScraper.search(query)
        "bollyflix" -> BollyflixScraper.search(query)
        "moviesdrive" -> MoviesDriveScraper.search(query)
        "moviesmod" -> MoviesmodScraper.search(query)
        "netflixmirror" -> NetflixMirrorScraper.search(query)
        "hianime" -> HiAnimeScraper.search(query)
        "youtube" -> YouTubeScraper.search(query)
        "animepahe" -> AnimePaheScraper.search(query)
        "goojara" -> GoojaraScraper.search(query)
        "cinemacity" -> CinemacityScraper.search(query)
        "torrastream" -> TorraStreamScraper.search(query)
        "yts" -> YTSScraper.search(query)
        "streamplay" -> StreamPlayScraper.search(query)
        "allmovieland" -> AllMovieLandScraper.search(query)
        else -> emptyList()
    }

    private suspend fun runScraperSafe(name: String, scraper: suspend () -> List<Media>): List<Media> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val results = withTimeoutOrNull(10_000L) { scraper() } ?: emptyList()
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
        val cinemetaDeferred = queries.map { q -> async { searchCinemetaSafe(q) } }

        // 2. Built-in scrapers run directly in parallel (no .cs3 plugin wait), only enabled ones
        val enabledIds = store.remoteExtensions.map { it.id }.toSet()
        val builtInDeferred = async { runBuiltInScrapers(normalizedQuery, enabledIds) }

        // 3. Every enabled extension in parallel, each hard-bounded so a slow/blocked one can't stall the rest
        val primaryResults = store.remoteExtensions
            .filter { it.enabled }
            .map { ext -> async { searchExtensionSafe(ext, normalizedQuery) } }
            .awaitAll()
            .flatten()

        // Wait for all parallel searches
        val cinemetaResults = cinemetaDeferred.awaitAll().flatten()
        val builtInResults = builtInDeferred.await()

        // Combine and deduplicate
        val all = (local + cinemetaResults + builtInResults + primaryResults)
            .filter { !it.posterUrl.contains("picsum.photos") }

        // Use all results: no artificial narrowing cap. Prefer high-confidence matches but never drop providers solely due to fuzzy score.
        val workingSet = all

        val deduplicated = workingSet
            // Group on the cleaned title so "Download Loki (Season 1 - 2) Dual Audio…" merges with "Loki"
            .groupBy { titleKey(cleanSearchTitle(it.title)).ifEmpty { it.id } }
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

    /**
     * Streams results progressively. Cinemeta and every enabled extension run as independent
     * children of one channelFlow: each emits the moment it finishes, each is hard-bounded by a
     * timeout, and none waits on another — a slow or blocked provider can't delay or hide the rest.
     * The flow completes once every source has finished (or timed out).
     */
    fun searchStream(query: String): Flow<Media> = channelFlow {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            demoCatalog.forEach { send(it) }
            return@channelFlow
        }
        if (trimmed.length < 2) return@channelFlow

        val normalizedQuery = normalizeQuery(trimmed)
        val queries = expandQuery(normalizedQuery)
        val seenIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

        suspend fun emitFresh(results: List<Media>) {
            val fresh = results.filter { seenIds.add(it.id) }
            if (fresh.isEmpty()) return
            MediaRegistry.register(fresh)
            fresh.forEach { send(it) }
        }

        queries.forEach { q -> launch { emitFresh(searchCinemetaSafe(q)) } }

        // Primary providers are launched first only so they get scheduled first; all run concurrently.
        store.remoteExtensions
            .filter { it.enabled }
            .sortedBy { if (isPrimarySearchExtension(it.id)) 0 else 1 }
            .forEach { ext -> launch { emitFresh(searchExtensionSafe(ext, normalizedQuery)) } }
    }.flowOn(Dispatchers.IO)

    private suspend fun searchCinemetaSafe(query: String): List<Media> = try {
        withTimeoutOrNull(CINEMETA_TIMEOUT_MS) {
            supervisorScope {
                val movies = async { runCatching { cinemetaProvider.searchMovies(query) }.getOrDefault(emptyList()) }
                val series = async { runCatching { cinemetaProvider.searchSeries(query) }.getOrDefault(emptyList()) }
                movies.await() + series.await()
            }
        } ?: emptyList<Media>().also { Log.d(SEARCH_TAG, "cinemeta: timed out after ${CINEMETA_TIMEOUT_MS}ms for '$query'") }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.d(SEARCH_TAG, "cinemeta: failed for '$query': ${e.message}")
        emptyList()
    }

    /**
     * One extension, hard-bounded. Plugin search already falls back to the built-in scraper when it
     * returns nothing; if the plugin itself hangs (e.g. first-time download), the scraper gets its own
     * bounded attempt so the provider still contributes results.
     */
    private suspend fun searchExtensionSafe(ext: ExtensionInfo, query: String): List<Media> {
        val started = System.currentTimeMillis()
        val results = try {
            withTimeoutOrNull(PROVIDER_SEARCH_TIMEOUT_MS) { searchExtension(ext, query) }
                ?: run {
                    Log.d(SEARCH_TAG, "${ext.id}: primary search timed out after ${PROVIDER_SEARCH_TIMEOUT_MS}ms, trying scraper fallback")
                    if (ext.kind == ExtensionKind.PLUGIN_CS3) {
                        withTimeoutOrNull(SCRAPER_FALLBACK_TIMEOUT_MS) { fallbackScraperSearch(ext.id, query) }.orEmpty()
                    } else emptyList()
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(SEARCH_TAG, "${ext.id}: search failed: ${e.message}")
            emptyList()
        }
        Log.d(SEARCH_TAG, "${ext.id}: ${results.size} results in ${System.currentTimeMillis() - started}ms")
        return results
    }

    // Missing methods for DetailScreen
    suspend fun loadEpisodes(media: Media): List<Season> {
        if (media.seasons.isNotEmpty()) return media.seasons

        val providerId = media.providerId?.takeIf { it.isNotBlank() }
        val extension = if (providerId != null) store.extensionById(providerId) else null

        if (extension?.kind == ExtensionKind.PLUGIN_CS3) {
            val plugin = store.pluginLoader.loadPlugin(extension)
            if (plugin != null) {
                val pluginSeasons = withContext(Dispatchers.IO) {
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
                            seasonsMap.map { (sNum, eps) ->
                                Season(seasonNumber = sNum, title = "Season $sNum", episodes = eps.sortedBy { it.episodeNumber })
                            }.sortedBy { it.seasonNumber }
                        } else emptyList()
                    }.getOrDefault(emptyList())
                }
                if (pluginSeasons.isNotEmpty()) {
                    MediaRegistry.updateSeasons(media.id, pluginSeasons)
                    return pluginSeasons
                }
            }
        }

        if (media.providerId == "cinemeta" && !media.providerItemId.isNullOrBlank()) {
            val seasons = runCatching { cinemetaProvider.getSeriesSeasons(media.providerItemId) }.getOrDefault(emptyList())
            if (seasons.isNotEmpty()) {
                MediaRegistry.updateSeasons(media.id, seasons)
                return seasons
            }
        }

        return fallbackScraperEpisodes(media)
    }

    private suspend fun fallbackScraperEpisodes(media: Media): List<Season> {
        val target = media.providerItemId?.takeIf { it.isNotBlank() } ?: return emptyList()
        val seasons = when (normalizedId(media.providerId)) {
            "hindmoviez" -> runCatching { HindMoviezScraper.loadEpisodes(target) }.getOrDefault(emptyList())
            "hdhub4u" -> runCatching { HDHub4uScraper.loadEpisodes(target) }.getOrDefault(emptyList())
            "vegamovies" -> runCatching { VegaMoviesScraper.loadEpisodes(target) }.getOrDefault(emptyList())
            "bollyflix" -> runCatching { BollyflixScraper.loadEpisodes(target) }.getOrDefault(emptyList())
            "moviesmod" -> runCatching { MoviesmodScraper.loadEpisodes(target) }.getOrDefault(emptyList())
            "moviesdrive" -> runCatching { MoviesDriveScraper.loadEpisodes(target) }.getOrDefault(emptyList())
            "netflixmirror" -> runCatching { NetflixMirrorScraper.loadEpisodes(target) }.getOrDefault(emptyList())
            "hianime" -> runCatching { HiAnimeScraper.loadEpisodes(target) }.getOrDefault(emptyList())
            else -> emptyList()
        }
        if (seasons.isNotEmpty()) {
            MediaRegistry.updateSeasons(media.id, seasons)
        }
        return seasons
    }

    suspend fun loadSeasonEpisodes(media: Media, seasonNumber: Int): List<Episode> {
        val existing = media.seasons.firstOrNull { it.seasonNumber == seasonNumber }?.episodes.orEmpty()
        if (existing.isNotEmpty()) return existing

        val providerId = media.providerId?.takeIf { it.isNotBlank() }
        val extension = if (providerId != null) store.extensionById(providerId) else null

        if (extension?.kind == ExtensionKind.PLUGIN_CS3) {
            val plugin = store.pluginLoader.loadPlugin(extension)
            if (plugin != null) {
                val pluginEps = withContext(Dispatchers.IO) {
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
                if (pluginEps.isNotEmpty()) return pluginEps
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
                val pluginUrl = withContext(Dispatchers.IO) {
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
                if (!pluginUrl.isNullOrBlank()) return pluginUrl
                // Plugin returned no streams: fall through to the cross-source fallback instead of failing.
                Log.d("LEOVONIX_Resolve", "Plugin ${extension.id} returned no streams for '${media.title}', trying fallback")
            }
        }

        return fallbackResolve(media, qualityKey)
    }

    /** Scraper providers that expose a direct `resolveStream(link, quality)` implementation. Order = fallback priority. */
    private val directResolverIds = listOf("hindmoviez", "hdhub4u", "vegamovies", "bollyflix", "moviesmod", "moviesdrive", "netflixmirror", "hianime")

    private suspend fun fallbackResolve(media: Media, qualityKey: String): String? {
        val providerId = normalizedId(media.providerId)
        val targetLink = media.providerItemId?.takeIf { it.isNotBlank() }
            ?: media.videoUrl.takeIf { it.isNotBlank() }

        // Step 1: the media's own provider.
        val primaryUrl: String? = when {
            providerId == "cinemeta" -> cinemetaStream(media.providerItemId)
            targetLink != null && providerId in directResolverIds -> resolveVia(providerId, targetLink, qualityKey)
            else -> null
        }
        if (!primaryUrl.isNullOrBlank()) return cacheResolved(media, qualityKey, primaryUrl)

        // Step 2: cross-source fallback — search every other provider by normalized title + year,
        // pick the best confident match from each, then try to resolve them in priority order.
        val searchTitle = cleanSearchTitle(media.title)
        if (searchTitle.isNotBlank()) {
            val enabled = store.remoteExtensions.map { normalizedId(it.id) }.toSet()
            // HindMoviez stays a last resort even when not enabled (pre-regression behaviour).
            val candidateProviders = directResolverIds.filter { pid ->
                pid != providerId && (pid in enabled || pid == "hindmoviez")
            }

            val matches: List<Pair<String, Media?>> = supervisorScope {
                candidateProviders.map { pid ->
                    async { pid to withTimeoutOrNull(9_000) { bestCrossSourceMatch(pid, searchTitle, media.year) } }
                }.awaitAll()
            }

            val targetSeason = media.seasonNumber
            val targetEpisode = media.episodeNumber

            for ((pid, candidate) in matches) {
                val link = candidate?.providerItemId?.takeIf { it.isNotBlank() } ?: continue
                var epDataLink: String? = null
                if (targetSeason != null && targetEpisode != null) {
                    val seasons = withTimeoutOrNull(8_000) { fallbackScraperEpisodes(candidate.copy(providerId = pid)) }.orEmpty()
                    val matchedSeason = seasons.firstOrNull { it.seasonNumber == targetSeason } ?: seasons.firstOrNull()
                    val matchedEps = matchedSeason?.episodes?.ifEmpty {
                        if (pid == "hindmoviez") runCatching { HindMoviezScraper.loadSeasonEpisodes(link, matchedSeason.seasonNumber) }.getOrDefault(emptyList())
                        else emptyList()
                    }.orEmpty()
                    val matchedEp = matchedEps.firstOrNull { it.episodeNumber == targetEpisode }
                        ?: matchedEps.getOrNull((targetEpisode - 1).coerceAtLeast(0))
                    epDataLink = matchedEp?.data?.takeIf { it.isNotBlank() }
                }
                val url = withTimeoutOrNull(18_000) { resolveVia(pid, epDataLink ?: link, qualityKey) }
                if (!url.isNullOrBlank()) {
                    Log.i("LEOVONIX_Resolve", "Cross-source fallback: '${media.title}' (${media.year}) resolved via $pid")
                    return cacheResolved(media, qualityKey, url)
                }
            }
        }

        // Step 3: Cinemeta, only when we actually hold an IMDb id (plugin ids look like "movie|tt1234567").
        if (providerId != "cinemeta") {
            val imdbId = media.providerItemId?.let { IMDB_ID_REGEX.find(it)?.value }
            cinemetaStream(imdbId)?.let { return cacheResolved(media, qualityKey, it) }
        }

        Log.w("LEOVONIX_Resolve", "No stream found for '${media.title}' (${media.year}) on any source")
        return null
    }

    /** Plain suspend dispatch — avoids storing suspend lambdas in generic collections (the original compile error). */
    private suspend fun resolveVia(providerId: String, link: String, qualityKey: String): String? = try {
        when (normalizedId(providerId)) {
            "hindmoviez" -> HindMoviezScraper.resolveStream(link, qualityKey)
            "hdhub4u" -> HDHub4uScraper.resolveStream(link, qualityKey)
            "vegamovies" -> VegaMoviesScraper.resolveStream(link, qualityKey)
            "bollyflix" -> BollyflixScraper.resolveStream(link, qualityKey)
            "moviesmod" -> MoviesmodScraper.resolveStream(link, qualityKey)
            "moviesdrive" -> MoviesDriveScraper.resolveStream(link, qualityKey)
            "netflixmirror" -> NetflixMirrorScraper.resolveStream(link, qualityKey)
            "hianime" -> HiAnimeScraper.resolveStream(link, qualityKey)
            else -> null
        }?.takeIf { it.isNotBlank() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("LEOVONIX_Resolve", "resolveStream failed on $providerId: ${e.message}")
        null
    }

    private suspend fun bestCrossSourceMatch(providerId: String, title: String, year: Int): Media? {
        val results = fallbackScraperSearch(providerId, title)
        if (results.isEmpty()) return null
        val wanted = titleKey(title)
        if (wanted.isEmpty()) return null

        return results
            .asSequence()
            .filter { !it.providerItemId.isNullOrBlank() }
            // Year must agree when both sides know it; unknown (0) on either side is tolerated.
            .filter { year <= 0 || it.year <= 0 || it.year == year }
            .map { it to titleMatchScore(wanted, titleKey(cleanSearchTitle(it.title))) }
            .filter { (_, score) -> score >= 85 }
            .maxByOrNull { (m, score) -> score + if (year > 0 && m.year == year) 10 else 0 }
            ?.first
    }

    private fun titleMatchScore(wanted: String, candidate: String): Int = when {
        candidate.isEmpty() -> 0
        candidate == wanted -> 100
        // Scraper titles often carry suffixes like "hindi1080pwebdl"; a prefix match is still a confident hit.
        candidate.startsWith(wanted) || wanted.startsWith(candidate) -> 90
        else -> fuzzyScore(candidate, wanted)
    }

    /** Normalized comparison key: lowercase, year removed, alphanumerics only. */
    private fun titleKey(title: String): String = title.lowercase()
        .replace(YEAR_REGEX, "")
        .replace(Regex("[^a-z0-9]"), "")

    /**
     * Turns a scraped release title into a clean search query, e.g.
     * "Download Loki (Season 1 - 2) Dual Audio {Hindi-English} Disney+ WEB-DL 480p 720p 1080p" -> "Loki".
     * Strips a leading "Download/Watch", every (…)/[…]/{…} group, and cuts at the first
     * season/quality/audio/source/year token after the first word.
     */
    private fun cleanSearchTitle(raw: String): String {
        var s = raw
            .replace("&amp;", "&").replace("&#8211;", "-").replace("&#8217;", "'")
            .replace(LEADING_NOISE_REGEX, "")
            .replace(BRACKETED_REGEX, " ")
        // Scene-style names with no spaces: "Loki.S01.1080p.WEB-DL" -> "Loki S01 1080p WEB-DL"
        if (!s.trim().contains(' ')) s = s.replace(Regex("[._]+"), " ")
        s = s.substringBefore(":").substringBefore(" | ").substringBefore("|").substringBefore(" – ").substringBefore(" - ")

        val tokens = s.split(Regex("\\s+")).filter { it.isNotBlank() }
        val kept = mutableListOf<String>()
        for ((index, token) in tokens.withIndex()) {
            val bare = token.trim(',', ';', '.', '!', '-', '–')
            if (index > 0 && (STOP_TOKEN_REGEX.matches(bare) || YEAR_REGEX.matches(bare))) break
            kept += token
        }
        return kept.joinToString(" ").trim(' ', '-', '–', ',', '.').ifBlank { tokens.firstOrNull().orEmpty() }
    }

    private suspend fun cinemetaStream(imdbId: String?): String? {
        if (imdbId.isNullOrBlank()) return null
        return try {
            val meta = cinemetaProvider.getMovieMeta(imdbId) ?: cinemetaProvider.getSeriesMeta(imdbId)
            meta?.videoUrl?.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    private fun cacheResolved(media: Media, qualityKey: String, url: String): String {
        MediaRegistry.updateVideoUrl(media.id, url)
        val qMap = MediaRegistry.getQualityStreams(media.id)?.toMutableMap() ?: mutableMapOf()
        qMap[qualityKey] = url
        MediaRegistry.putQualityStreams(media.id, qMap)
        return url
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
        private val YEAR_REGEX = Regex("""\b(19\d\d|20\d\d)\b""")
        private val IMDB_ID_REGEX = Regex("""tt\d{6,10}""")

        private const val SEARCH_TAG = "LEOVONIX_Search"
        private const val CINEMETA_TIMEOUT_MS = 8_000L
        private const val PROVIDER_SEARCH_TIMEOUT_MS = 12_000L
        private const val SCRAPER_FALLBACK_TIMEOUT_MS = 10_000L

        private val LEADING_NOISE_REGEX = Regex("""^\s*(?i:(?:free\s+)?download|watch(?:\s+online)?)\s+(?i:now\s+)?""")
        private val BRACKETED_REGEX = Regex("""\([^)]*\)|\[[^\]]*]|\{[^}]*\}""")
        private val STOP_TOKEN_REGEX = Regex(
            """(?i)s\d{1,2}(?:e\d{1,3})?|seasons?|episodes?|ep\d*|complete|""" +
            """\d{3,4}p|4k|uhd|hdr|10bit|x26[45]|h\.?26[45]|hevc|avc|""" +
            """dual|multi|audio|hindi|english|tamil|telugu|org|e?subs?|msubs?|""" +
            """web-?dl|web-?rip|hdrip|blu-?ray|brrip|dvdrip|hdtc|hdcam|camrip|pre-?dvd|""" +
            """netflix|nf|amzn|disney\+?|hotstar|zee5|jiocinema|sonyliv|""" +
            """dd5\.1|ddp?\d(?:\.\d)?|aac"""
        )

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