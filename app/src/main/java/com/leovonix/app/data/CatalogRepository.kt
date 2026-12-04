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

    val lastSearchDiagnostics = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun lastPluginError(id: String): String? = store.pluginLoader.lastError(id)

    fun lastDiagnosticSummary(): String {
        val loaded = store.pluginLoader.loadedPluginCount()
        val entries = lastSearchDiagnostics.entries.toList()
        val okCount = entries.count { !it.value.startsWith("Failed") && !it.value.startsWith("0 ") }
        val failures = entries.filter { it.value.startsWith("Failed") }.take(3)
            .joinToString("; ") { "${it.key}: ${it.value.removePrefix("Failed: ")}" }
        return buildString {
            append("Sources: $activeExtensionCount active • $loaded .cs3 DEX loaded • $okCount matched")
            if (failures.isNotBlank()) {
                append("\nErrors: $failures")
            }
        }
    }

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
        val plugin = store.pluginLoader.loadPlugin(extension)
        val pluginResults = if (plugin != null) {
            val manifest = runCatching { plugin.getManifest() }
                .onFailure { err -> LogBuffer.e(SEARCH_TAG, "${extension.id} .cs3 getManifest failed: ${err.message}", err) }
                .getOrNull()
            val catalog = manifest?.catalogs?.firstOrNull { it.id == catalogId }
                ?: manifest?.catalogs?.firstOrNull { it.type == type }
                ?: manifest?.catalogs?.firstOrNull()
            if (catalog != null) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val result = plugin.getCatalog(catalog.type, catalog.id, null)
                        result.metas.map { meta -> metaToMedia(meta, extension) }
                    }.onFailure { err ->
                        LogBuffer.e(SEARCH_TAG, "${extension.id} .cs3 home failed: ${err.message}", err)
                    }.getOrDefault(emptyList())
                }
            } else {
                emptyList()
            }
        } else {
            val err = store.pluginLoader.lastError(extId)
            if (!err.isNullOrBlank()) {
                LogBuffer.e(SEARCH_TAG, "${extension.id} .cs3 load failed for home(): $err")
            }
            emptyList()
        }
        if (pluginResults.isNotEmpty()) {
            return pluginResults
        }
        if (store.pluginLoader.loadedPluginCount() == 0) {
            return fallbackScraperCatalog(extId)
        }
        return emptyList()
    }

    private suspend fun searchPlugin(extension: ExtensionInfo, query: String): List<Media> {
        val extId = normalizedId(extension.id)
        var pluginError: String? = null
        val plugin = store.pluginLoader.loadPlugin(extension) as? PluginLoader.LeoPluginApi
        val pluginResults = if (plugin != null) {
            withContext(Dispatchers.IO) {
                try {
                    val result = plugin.search(query, null)
                    result.metas.map { meta -> metaToMedia(meta, extension) }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (err: Throwable) {
                    val root = err.cause?.let { " (cause: ${it.javaClass.simpleName}: ${it.message})" }.orEmpty()
                    pluginError = "${err.javaClass.simpleName}: ${err.message ?: "unknown error"}$root"
                    LogBuffer.e(SEARCH_TAG, "${extension.id} (${plugin.mainAPI.name}) .cs3 search failed: $pluginError", err)
                    emptyList()
                }
            }
        } else {
            pluginError = store.pluginLoader.lastError(extId) ?: "Plugin failed to load"
            LogBuffer.e(SEARCH_TAG, "${extension.id} .cs3 load failed before search: $pluginError")
            emptyList()
        }

        lastSearchDiagnostics[extension.source] = when {
            pluginResults.isNotEmpty() -> "OK (${pluginResults.size} via .cs3)"
            !pluginError.isNullOrBlank() -> "Failed: $pluginError"
            else -> "0 results (.cs3)"
        }
        return pluginResults
    }

    private fun metaToMedia(meta: PluginLoader.PluginMeta, extension: ExtensionInfo): Media {
        val posterUrl = meta.poster?.let { absoluteUrl(extension.url.orEmpty(), it) } ?: ""
        val backdropUrl = meta.background?.let { absoluteUrl(extension.url.orEmpty(), it) } ?: posterUrl
        if (posterUrl.isNotBlank() && !meta.posterHeaders.isNullOrEmpty()) {
            MediaRegistry.putStreamHeaders(posterUrl, meta.posterHeaders)
        }
        val cleanKey = meta.id.hashCode().toUInt().toString(16)
        val storedItemId = if (
            meta.id.startsWith(PluginLoader.PREFIX_URL) ||
            meta.id.startsWith(PluginLoader.PREFIX_EP_DATA)
        ) {
            meta.id
        } else {
            "${meta.type}|${meta.id}"
        }
        return Media(
            id = "plugin:${extension.id}:${meta.type}:$cleanKey",
            title = cleanText(meta.name, 140),
            year = parseYear(meta.releaseInfo),
            rating = meta.imdbRating.takeIf { it > 0.0 } ?: 7.5,
            durationMinutes = parseDurationMinutes(meta.runtime),
            genres = meta.genres.distinct().take(3).ifEmpty {
                listOf(
                    when (meta.type) {
                        "series" -> "Series"
                        "anime" -> "Anime"
                        "live" -> "Live"
                        else -> "Movie"
                    }
                )
            },
            synopsis = cleanText(meta.description.orEmpty(), 700).ifBlank { "From ${extension.name}." },
            posterUrl = posterUrl,
            backdropUrl = backdropUrl,
            videoUrl = "",
            source = extension.source,
            providerId = extension.id,
            providerItemId = storedItemId,
            isSeries = meta.type == "series" || meta.type == "anime",
            isLive = meta.type == "live"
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
        // LEOVONIX content-type virtual servers -> Cinemeta catalog (resolve via universal).
        "leo-movies", "leo-4k" -> runCatching { cinemetaProvider.searchMovies(query) }.getOrDefault(emptyList())
        "leo-series" -> runCatching { cinemetaProvider.searchSeries(query) }.getOrDefault(emptyList())
        "leo-anime" -> runCatching { cinemetaProvider.searchSeries(query) }.getOrDefault(emptyList())
        else -> emptyList()
    }

    /** Extension-to-scraper mapping — each fallback scraper name maps to its built-in extension id. */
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
                LogBuffer.d("LEOVONIX_Search", "$name -> ${results.size} results")
                results
            }.getOrElse { e ->
                LogBuffer.w("LEOVONIX_Search", "$name failed/timeout: ${e.message}")
                emptyList()
            }
        }
    }

    /** Main synchronous search with hard timeout - runs on IO dispatcher */
    suspend fun search(query: String): List<Media> = withContext(Dispatchers.IO) {
        lastSearchDiagnostics.clear()
        val results = runCatching {
            withTimeoutOrNull(SEARCH_OVERALL_TIMEOUT_MS) { doSearch(query) }
        }.onFailure { err ->
            LogBuffer.e(SEARCH_TAG, "search('$query') failed: ${err.message}", err)
        }.getOrNull() ?: demoCatalog.also {
            LogBuffer.w(SEARCH_TAG, "search('$query') exceeded ${SEARCH_OVERALL_TIMEOUT_MS}ms — falling back to demo catalog")
        }

        MediaRegistry.register(results)
        results
    }

    private suspend fun doSearch(query: String): List<Media> = coroutineScope {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@coroutineScope demoCatalog
        if (trimmed.length < 2) return@coroutineScope demoCatalog.filter { it.matches(trimmed) }

        searchCache[trimmed.lowercase()]?.let { cached ->
            if (System.currentTimeMillis() - cached.first < SEARCH_CACHE_TTL_MS) {
                LogBuffer.d(SEARCH_TAG, "search cache hit: '$trimmed' (${cached.second.size} results)")
                return@coroutineScope cached.second
            }
        }

        val local = demoCatalog.filter { it.matches(trimmed) }
        val normalizedQuery = normalizeQuery(trimmed)
        val queries = expandQuery(trimmed)

        val enabledExtensions = store.remoteExtensions.filter { it.enabled }
        val enabledCs3 = enabledExtensions.filter { it.kind == ExtensionKind.PLUGIN_CS3 }
        val otherExtensions = enabledExtensions.filter { it.kind != ExtensionKind.PLUGIN_CS3 }

        // 1. Query all enabled .cs3 MainAPI providers (and non-CS3 custom extensions).
        //    Run in BATCHES (not all 37 at once) — 37 parallel searches spike memory and
        //    OOM-crash the app when every extension is enabled. 8 at a time caps peak memory
        //    while still searching every provider.
        val sortedCs3 = enabledCs3.sortedBy { if (isPrimarySearchExtension(it.id)) 0 else 1 }
        val cs3Results = mutableListOf<Media>()
        for (batch in sortedCs3.chunked(SEARCH_BATCH_SIZE)) {
            cs3Results += batch
                .map { ext -> async { searchExtensionSafe(ext, normalizedQuery) } }
                .awaitAll()
                .flatten()
        }
        val otherResults = mutableListOf<Media>()
        for (batch in otherExtensions.chunked(SEARCH_BATCH_SIZE)) {
            otherResults += batch
                .map { ext -> async { searchExtensionSafe(ext, normalizedQuery) } }
                .awaitAll()
                .flatten()
        }

        // 2. Only fall back to legacy scrapers if 0 .cs3 plugins are installed/loaded
        val loadedCs3Count = store.pluginLoader.loadedPluginCount()
        val legacyFallbackResults = if (loadedCs3Count == 0) {
            LogBuffer.w(SEARCH_TAG, "0 .cs3 plugins installed/loaded — falling back to legacy scrapers for '$trimmed'")
            val enabledIds = enabledExtensions.map { normalizedId(it.id) }.toSet()
            withTimeoutOrNull(SCRAPER_FALLBACK_TIMEOUT_MS) {
                runBuiltInScrapers(normalizedQuery, enabledIds)
            }.orEmpty()
        } else {
            emptyList()
        }

        // 3. Emergency Cinemeta fallback ONLY when providers return 0 results
        val rawProviderResults = cs3Results + otherResults + legacyFallbackResults
        val providerResults = if (Network.hideDeadResults) {
            val filtered = rawProviderResults.filterNot { m ->
                m.providerId != null && Network.deadProviders.contains(m.providerId)
            }
            probeResults(filtered)
        } else {
            rawProviderResults
        }
        val cinemetaResults = if (providerResults.isEmpty()) {
            LogBuffer.i(SEARCH_TAG, "Providers returned 0 results for '$trimmed' — using emergency Cinemeta fallback")
            queries.map { q -> async { searchCinemetaSafe(q) } }.awaitAll().flatten()
        } else {
            emptyList()
        }

        val workingSet = (local + providerResults + cinemetaResults)
            .filter { !it.posterUrl.contains("picsum.photos") }

        val deduplicated = workingSet
            .groupBy { "${it.source.lowercase()}|${titleKey(cleanSearchTitle(it.title)).ifEmpty { it.id }}" }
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
            relevanceScore(media.title, trimmed, media.year, media.rating)
        }

        LogBuffer.i(
            SEARCH_TAG,
            "Search '$trimmed' -> ${sorted.size} results (cs3Loaded=$loadedCs3Count, cs3Results=${cs3Results.size}, fallback=${legacyFallbackResults.size}, cinemeta=${cinemetaResults.size})"
        )
        MediaRegistry.register(sorted)
        searchCache[trimmed.lowercase()] = System.currentTimeMillis() to sorted
        sorted
    }

    /**
     * Streams results progressively: enabled .cs3 MainAPI providers run in parallel first,
     * legacy scrapers only run if 0 .cs3 plugins are loaded, and Cinemeta only runs as an
     * emergency fallback when all providers return 0 results.
     */
    fun searchStream(query: String): Flow<Media> = channelFlow {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            demoCatalog.forEach { send(it) }
            return@channelFlow
        }
        if (trimmed.length < 2) return@channelFlow

        lastSearchDiagnostics.clear()

        val normalizedQuery = normalizeQuery(trimmed)
        val queries = expandQuery(normalizedQuery)
        val seenIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        val providerHitCount = java.util.concurrent.atomic.AtomicInteger(0)

        suspend fun emitFresh(results: List<Media>, fromProvider: Boolean = true) {
            val fresh = results.filter { seenIds.add(it.id) }
            if (fresh.isEmpty()) return
            if (fromProvider) providerHitCount.addAndGet(fresh.size)
            MediaRegistry.register(fresh)
            fresh.forEach { send(it) }
        }

        val enabledExtensions = store.remoteExtensions.filter { it.enabled }
        val enabledCs3 = enabledExtensions
            .filter { it.kind == ExtensionKind.PLUGIN_CS3 }
            .sortedBy { if (isPrimarySearchExtension(it.id)) 0 else 1 }
        val otherExtensions = enabledExtensions.filter { it.kind != ExtensionKind.PLUGIN_CS3 }

        val cs3Jobs = enabledCs3.map { ext ->
            launch { emitFresh(searchExtensionSafe(ext, normalizedQuery), fromProvider = true) }
        }
        val otherJobs = otherExtensions.map { ext ->
            launch { emitFresh(searchExtensionSafe(ext, normalizedQuery), fromProvider = true) }
        }

        launch {
            cs3Jobs.forEach { it.join() }
            otherJobs.forEach { it.join() }

            if (store.pluginLoader.loadedPluginCount() == 0) {
                LogBuffer.w(SEARCH_TAG, "0 .cs3 plugins installed/loaded — falling back to legacy scrapers for '$trimmed'")
                val enabledIds = enabledExtensions.map { normalizedId(it.id) }.toSet()
                val fallback = withTimeoutOrNull(SCRAPER_FALLBACK_TIMEOUT_MS) {
                    runBuiltInScrapers(normalizedQuery, enabledIds)
                }.orEmpty()
                emitFresh(fallback, fromProvider = true)
            }

            if (providerHitCount.get() == 0) {
                LogBuffer.i(SEARCH_TAG, "All active providers returned 0 results for '$trimmed' — running emergency Cinemeta fallback")
                supervisorScope {
                    queries.forEach { q ->
                        launch { emitFresh(searchCinemetaSafe(q), fromProvider = false) }
                    }
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun searchCinemetaSafe(query: String): List<Media> = try {
        withTimeoutOrNull(CINEMETA_TIMEOUT_MS) {
            supervisorScope {
                val movies = async { runCatching { cinemetaProvider.searchMovies(query) }.getOrDefault(emptyList()) }
                val series = async { runCatching { cinemetaProvider.searchSeries(query) }.getOrDefault(emptyList()) }
                val combined = movies.await() + series.await()
                lastSearchDiagnostics["Cinemeta"] = if (combined.isNotEmpty()) "OK (${combined.size})" else "0 results"
                combined
            }
        } ?: emptyList<Media>().also {
            lastSearchDiagnostics["Cinemeta"] = "Timed out"
            LogBuffer.d(SEARCH_TAG, "cinemeta: timed out after ${CINEMETA_TIMEOUT_MS}ms for '$query'")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        lastSearchDiagnostics["Cinemeta"] = "Failed: ${e.message}"
        LogBuffer.d(SEARCH_TAG, "cinemeta: failed for '$query': ${e.message}")
        emptyList()
    }

    private suspend fun searchExtensionSafe(ext: ExtensionInfo, query: String): List<Media> {
        val started = System.currentTimeMillis()
            val results = try {
            withTimeoutOrNull(PROVIDER_SEARCH_TIMEOUT_MS) { searchExtension(ext, query) }
                ?: run {
                    LogBuffer.w(SEARCH_TAG, "${ext.id}: search timed out after ${PROVIDER_SEARCH_TIMEOUT_MS}ms")
                    lastSearchDiagnostics[ext.source] = "Failed: Timed out"
                    Network.deadProviders.add(ext.id)
                    emptyList()
                }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            val root = t.cause?.let { " (cause: ${it.javaClass.simpleName}: ${it.message})" }.orEmpty()
            val msg = "${t.javaClass.simpleName}: ${t.message ?: "unknown"}$root"
            lastSearchDiagnostics[ext.source] = "Failed: $msg"
            Network.deadProviders.add(ext.id)
            LogBuffer.e(SEARCH_TAG, "${ext.id}: search failed: $msg", t)
            emptyList()
        }
        LogBuffer.d(SEARCH_TAG, "${ext.id}: ${results.size} results in ${System.currentTimeMillis() - started}ms")
        return results
    }

    /** Load full details & seasons via Leo .cs3 `load()` first, falling back to Cinemeta/LeoScrapers. */
    suspend fun loadEpisodes(media: Media): List<Season> {
        if (media.seasons.isNotEmpty()) return media.seasons
        episodeCache[media.id]?.takeIf { it.isNotEmpty() }?.let { return it }

        val providerId = media.providerId?.takeIf { it.isNotBlank() }
        val extension = if (providerId != null) store.extensionById(providerId) else null

        if (extension?.kind == ExtensionKind.PLUGIN_CS3 && !media.providerItemId.isNullOrBlank()) {
            val plugin = store.pluginLoader.loadPlugin(extension)
            if (plugin != null) {
                val details = withContext(Dispatchers.IO) {
                    withTimeoutOrNull(DETAILS_TIMEOUT_MS) {
                        runCatching { plugin.loadDetails(media.providerItemId) }
                            .onFailure { err -> LogBuffer.w("LEOVONIX_Detail", "loadDetails failed on ${extension.id}: ${err.message}") }
                            .getOrNull()
                    } ?: run {
                        LogBuffer.w("LEOVONIX_Detail", "loadDetails timed out after ${DETAILS_TIMEOUT_MS}ms on ${extension.id}")
                        null
                    }
                }
                if (details != null && details.seasons.isNotEmpty()) {
                    MediaRegistry.updateSeasons(media.id, details.seasons)
                    episodeCache[media.id] = details.seasons
                    return details.seasons
                }
            }
        }

        if (media.providerId == "cinemeta" && !media.providerItemId.isNullOrBlank()) {
            val seasons = runCatching { cinemetaProvider.getSeriesSeasons(media.providerItemId) }.getOrDefault(emptyList())
            if (seasons.isNotEmpty()) {
                MediaRegistry.updateSeasons(media.id, seasons)
                episodeCache[media.id] = seasons
                return seasons
            }
        }

        val result = fallbackScraperEpisodes(media)
        if (result.isNotEmpty()) episodeCache[media.id] = result
        return result
    }

    suspend fun loadRichDetails(media: Media): PluginLoader.PluginLoadedDetails? {
        val providerId = media.providerId?.takeIf { it.isNotBlank() } ?: return null
        val extension = store.extensionById(providerId) ?: return null
        if (extension.kind != ExtensionKind.PLUGIN_CS3) return null
        val rawUrl = media.providerItemId ?: return null
        val plugin = store.pluginLoader.loadPlugin(extension) ?: return null
        return withContext(Dispatchers.IO) {
            withTimeoutOrNull(DETAILS_TIMEOUT_MS) {
                runCatching { plugin.loadDetails(rawUrl) }.getOrNull()
            }
        }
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

        val loadedSeasons = loadEpisodes(media)
        loadedSeasons.firstOrNull { it.seasonNumber == seasonNumber }?.episodes?.takeIf { it.isNotEmpty() }?.let {
            return it
        }

        if (media.providerId == "hindmoviez" && !media.providerItemId.isNullOrBlank()) {
            return HindMoviezScraper.loadSeasonEpisodes(media.providerItemId, seasonNumber)
        }
        return emptyList()
    }

    /**
     * Multi-candidate resolver returning ranked StreamCandidates + SubtitleCandidates + provider diagnostics.
     */
    suspend fun resolveStreams(media: Media, preferredQuality: String = "Auto"): ResolvedStreams {
        val raw = withTimeoutOrNull(RESOLVE_OVERALL_TIMEOUT_MS) {
            resolveStreamsUnsorted(media, preferredQuality)
        } ?: run {
            LogBuffer.w("LEOVONIX_Resolve", "resolveStreams('${media.title}') exceeded ${RESOLVE_OVERALL_TIMEOUT_MS}ms")
            return ResolvedStreams(candidates = emptyList(), errors = listOf("Timed out after ${RESOLVE_OVERALL_TIMEOUT_MS}ms"))
        }
        if (raw.candidates.isEmpty()) return raw
        return ResolvedStreams(
            candidates = organizeCandidates(raw.candidates, preferredQuality),
            subtitles = raw.subtitles,
            providerUsed = raw.providerUsed,
            errors = raw.errors
        )
    }

    private suspend fun resolveStreamsUnsorted(media: Media, preferredQuality: String): ResolvedStreams {
        val qualityKey = if (preferredQuality == "Auto" || preferredQuality.isBlank()) "Auto" else preferredQuality

        MediaRegistry.getResolvedStreams(media.id, qualityKey)?.takeIf { it.candidates.isNotEmpty() }?.let {
            return it
        }

        if (qualityKey == "Auto" &&
            media.videoUrl.isNotBlank() &&
            !media.videoUrl.startsWith("http://temp", true) &&
            media.providerId != "youtube"
        ) {
            return ResolvedStreams(
                candidates = listOf(
                    StreamCandidate(
                        url = media.videoUrl,
                        name = media.source,
                        source = media.source,
                        kind = inferKind(media.videoUrl)
                    )
                ),
                providerUsed = media.source
            )
        }

        val providerId = media.providerId?.takeIf { it.isNotBlank() }
        val extension = if (providerId != null) store.extensionById(providerId) else null
        val errors = mutableListOf<String>()

        if (extension?.kind == ExtensionKind.INTERNET_ARCHIVE) {
            val url = runCatching { InternetArchiveProvider.resolve(media) }.getOrNull()
            if (!url.isNullOrBlank()) {
                return cacheResolvedStreams(
                    media,
                    qualityKey,
                    ResolvedStreams(
                        candidates = listOf(StreamCandidate(url = url, name = "Internet Archive", source = "Internet Archive")),
                        providerUsed = "Internet Archive"
                    )
                )
            }
        }

        if (extension?.kind == ExtensionKind.STREMIO) {
            val url = runCatching { StremioProvider.resolve(extension, media) }.getOrNull()
            if (!url.isNullOrBlank()) {
                return cacheResolvedStreams(
                    media,
                    qualityKey,
                    ResolvedStreams(
                        candidates = listOf(StreamCandidate(url = url, name = extension.name, source = extension.source, kind = inferKind(url))),
                        providerUsed = extension.source
                    )
                )
            }
        }

        if (extension?.kind == ExtensionKind.PLUGIN_CS3) {
            val plugin = store.pluginLoader.loadPlugin(extension)
            if (plugin != null) {
                val resolved = withContext(Dispatchers.IO) {
                    withTimeoutOrNull(PRIMARY_RESOLVE_TIMEOUT_MS) {
                        runCatching {
                            val target = media.providerItemId?.takeIf { it.isNotBlank() } ?: media.videoUrl
                            plugin.loadStreams(target, preferredQuality)
                        }.onFailure { err ->
                            errors += "${extension.name} (.cs3): ${err.message}"
                            LogBuffer.w("LEOVONIX_Resolve", "Plugin ${extension.id} loadStreams error: ${err.message}")
                        }.getOrNull()
                    } ?: run {
                        errors += "${extension.name} (.cs3): timed out after ${PRIMARY_RESOLVE_TIMEOUT_MS}ms"
                        LogBuffer.w("LEOVONIX_Resolve", "Plugin ${extension.id} loadStreams timed out after ${PRIMARY_RESOLVE_TIMEOUT_MS}ms")
                        null
                    }
                }
                if (resolved != null && resolved.candidates.isNotEmpty()) {
                    return cacheResolvedStreams(media, qualityKey, resolved)
                }
                if (resolved != null) errors += resolved.errors
            } else {
                store.pluginLoader.lastError(extension.id)?.let { errors += "${extension.name}: $it" }
            }
        }

        // Fall back to direct YouTube extractor if item is YouTube
        if (normalizedId(providerId) == "youtube" ||
            media.id.startsWith("yt:") ||
            media.videoUrl.contains("youtube.com", true) ||
            media.videoUrl.contains("youtu.be", true)
        ) {
            val ytUrl = media.videoUrl.ifBlank {
                val vid = media.providerItemId?.takeIf { it.isNotBlank() } ?: media.id.removePrefix("yt:")
                if (vid.startsWith("http")) vid else "https://www.youtube.com/watch?v=$vid"
            }
            val ytResolved = extractViaBuiltInExtractors(ytUrl, "YouTube", preferredQuality)
            if (ytResolved.candidates.isNotEmpty()) {
                return cacheResolvedStreams(media, qualityKey, ytResolved)
            }
        }

        return fallbackResolveStreams(media, qualityKey, errors)
    }

    suspend fun resolve(media: Media, preferredQuality: String = "1080p"): String? {
        return resolveStreams(media, preferredQuality).candidates.firstOrNull()?.url
    }

    /**
     * Probe search results: quickly test each result's stream (6s) and keep only
     * results that actually resolve. Filters out dead providers (e.g. a movie that
     * only plays on VegaMovies but also shows an HDHub4u result that times out).
     */
    private suspend fun probeResults(results: List<Media>): List<Media> {
        if (results.isEmpty()) return results
        val top = results.take(8)
        val probed = coroutineScope {
            top.map { media ->
                async {
                    val ok = withTimeoutOrNull(6_000L) {
                        runCatching { resolveStreams(media, "1080p") }
                            .getOrNull()?.candidates?.isNotEmpty() == true
                    } ?: false
                    if (ok) media else null
                }
            }.awaitAll().filterNotNull()
        }
        // Keep probed-working results first, then the unprobed remainder.
        return probed + results.drop(top.size)
    }

    /**
     * Resolve a DOWNLOAD url. Prefers a progressive .mp4/.mkv over an .m3u8 HLS playlist —
     * downloading an .m3u8 yields a 300-400 KB playlist file (not the video), which fails with
     * "Source error" on open. Falls back to the first candidate if only HLS is available.
     */
    suspend fun resolveDownloadUrl(media: Media, preferredQuality: String = "1080p"): String? {
        val candidates = resolveStreams(media, preferredQuality).candidates
        // Candidates are already quality-ranked (preferredQuality first). Pick the exact
        // quality match (by label) so a 1080p download doesn't silently grab the 4K stream.
        val target = preferredQuality.lowercase().removeSuffix("p").trim()
        return candidates.firstOrNull { it.qualityLabel.contains(target, true) }?.url
            ?: candidates.firstOrNull()?.url
    }

    private suspend fun extractViaBuiltInExtractors(
        url: String,
        sourceName: String,
        preferredQuality: String
    ): ResolvedStreams {
        val subs = java.util.Collections.synchronizedList(mutableListOf<SubtitleCandidate>())
        val links = java.util.Collections.synchronizedList(mutableListOf<StreamCandidate>())
        withContext(Dispatchers.IO) {
            runCatching {
                com.leovonix.core.utils.loadExtractor(
                    url = url,
                    referer = null,
                    subtitleCallback = { s ->
                        if (s.url.isNotBlank()) subs.add(SubtitleCandidate(s.lang, s.url, s.headers.orEmpty()))
                    },
                    callback = { link ->
                        if (link.url.isNotBlank()) links.add(PluginLoader.extractorLinkToCandidate(link, sourceName))
                    }
                )
            }
        }
        return ResolvedStreams(
            candidates = PluginLoader.rankCandidates(links.toList(), preferredQuality),
            subtitles = subs.distinctBy { it.url },
            providerUsed = sourceName
        )
    }

    /** Scraper providers that expose a direct `resolveStream(link, quality)` implementation. Order = fallback priority. */
    private val directResolverIds = listOf("hindmoviez", "hdhub4u", "vegamovies", "bollyflix", "moviesmod", "moviesdrive", "netflixmirror", "hianime")

    private suspend fun fallbackResolveStreams(
        media: Media,
        qualityKey: String,
        priorErrors: MutableList<String> = mutableListOf()
    ): ResolvedStreams {
        val providerId = normalizedId(media.providerId)
        val rawItemId = media.providerItemId?.takeIf { it.isNotBlank() }
        val targetLink = rawItemId?.removePrefix(PluginLoader.PREFIX_URL)?.removePrefix(PluginLoader.PREFIX_EP_DATA)
            ?: media.videoUrl.takeIf { it.isNotBlank() }
        val effectiveQuality = if (qualityKey == "Auto") "1080p" else qualityKey

        // Every resolver below that turns up a candidate gets kept — one resolver succeeding, failing,
        // or throwing never stops the rest from being tried, so the Sources menu lists every link that
        // is actually up instead of whichever resolver happened to answer first.
        val aggregated = mutableListOf<StreamCandidate>()
        val providersUsed = linkedSetOf<String>()

        // Step 1: own fallback scraper
        val primaryUrl: String? = when {
            providerId == "cinemeta" -> cinemetaStream(media.providerItemId)
            targetLink != null && providerId in directResolverIds -> resolveVia(providerId, targetLink, effectiveQuality)
            else -> null
        }
        if (!primaryUrl.isNullOrBlank()) {
            aggregated += StreamCandidate(url = primaryUrl, name = media.source, source = media.source, kind = inferKind(primaryUrl))
            providersUsed += "${media.source} (fallback)"
        }

        // Step 2: cross-source fallback across enabled extensions (.cs3 plugins first, then direct scrapers)
        val searchTitle = cleanSearchTitle(media.title)
        if (searchTitle.isNotBlank()) {
            val enabledExtensions = store.remoteExtensions.filter { !sameId(it.id, providerId) }
            val targetSeason = media.seasonNumber
            val targetEpisode = media.episodeNumber

            // Try loaded/enabled primary .cs3 plugins in parallel for confident title matches
            val cs3Candidates = supervisorScope {
                enabledExtensions
                    .filter { it.kind == ExtensionKind.PLUGIN_CS3 }
                    .sortedBy { if (isPrimarySearchExtension(it.id)) 0 else 1 }
                    .take(8)
                    .map { ext ->
                        async {
                            ext to withTimeoutOrNull(10_000L) {
                                val plugin = store.pluginLoader.loadPlugin(ext) ?: return@withTimeoutOrNull null
                                val sr = runCatching { plugin.search(searchTitle, null) }.getOrNull()?.metas.orEmpty()
                                val mapped = sr.map { metaToMedia(it, ext) }
                                bestMatchFromList(mapped, searchTitle, media.year)
                            }
                        }
                    }.awaitAll()
            }

            for ((ext, matchedMedia) in cs3Candidates) {
                val candidate = matchedMedia ?: continue
                val plugin = store.pluginLoader.loadPlugin(ext) ?: continue
                var epTarget = candidate.providerItemId ?: continue
                if (targetSeason != null && targetEpisode != null) {
                    val details = withTimeoutOrNull(8_000L) { runCatching { plugin.loadDetails(epTarget) }.getOrNull() }
                    val matchedSeason = details?.seasons?.firstOrNull { it.seasonNumber == targetSeason }
                        ?: details?.seasons?.firstOrNull()
                    val matchedEp = matchedSeason?.episodes?.firstOrNull { it.episodeNumber == targetEpisode }
                        ?: matchedSeason?.episodes?.getOrNull((targetEpisode - 1).coerceAtLeast(0))
                    if (matchedEp != null && matchedEp.data.isNotBlank()) {
                        epTarget = matchedEp.data
                    }
                }
                val resolved = withTimeoutOrNull(18_000L) {
                    runCatching { plugin.loadStreams(epTarget, qualityKey) }
                        .onFailure { err -> priorErrors += "${ext.name} (.cs3 cross-source): ${err.message}" }
                        .getOrNull()
                } ?: run {
                    priorErrors += "${ext.name} (.cs3 cross-source): timed out after 18000ms"
                    null
                }
                if (resolved != null && resolved.candidates.isNotEmpty()) {
                    LogBuffer.i("LEOVONIX_Resolve", "Cross-source .cs3 fallback: '${media.title}' resolved via ${ext.name}")
                    aggregated += resolved.candidates
                    providersUsed += ext.source
                }
            }

            // Fallback across built-in LeoScrapers
            val enabledIds = store.remoteExtensions.map { normalizedId(it.id) }.toSet()
            val candidateProviders = directResolverIds.filter { pid ->
                pid != providerId && (pid in enabledIds || pid == "hindmoviez")
            }

            val matches: List<Pair<String, Media?>> = supervisorScope {
                candidateProviders.map { pid ->
                    async { pid to withTimeoutOrNull(9_000) { bestCrossSourceMatch(pid, searchTitle, media.year) } }
                }.awaitAll()
            }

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
                val url = withTimeoutOrNull(18_000) { resolveVia(pid, epDataLink ?: link, effectiveQuality) }
                if (!url.isNullOrBlank()) {
                    LogBuffer.i("LEOVONIX_Resolve", "Cross-source scraper fallback: '${media.title}' (${media.year}) resolved via $pid")
                    aggregated += StreamCandidate(url = url, name = pid, source = pid, kind = inferKind(url))
                    providersUsed += "$pid (fallback)"
                }
            }
        }

        // Step 3: Cinemeta IMDb id stream
        if (providerId != "cinemeta") {
            val imdbId = media.providerItemId?.let { IMDB_ID_REGEX.find(it)?.value }
            cinemetaStream(imdbId)?.let { url ->
                aggregated += StreamCandidate(url = url, name = "Cinemeta", source = "Cinemeta", kind = inferKind(url))
                providersUsed += "Cinemeta"
            }
        }

        // Step 4: Universal IMDB embed resolver — for the ~67 extensions without a dedicated
        // scraper (everything not in directResolverIds and not cinemeta). Only runs when the
        // steps above found nothing, so successful resolves are never slowed down.
        if (providerId !in directResolverIds && providerId != "cinemeta" && aggregated.isEmpty()) {
            resolveUniversal(media)?.let { url ->
                aggregated += StreamCandidate(url = url, name = "Universal", source = media.source, kind = inferKind(url))
                providersUsed += "${media.source} (universal)"
            }
        }

        if (aggregated.isEmpty()) {
            LogBuffer.w("LEOVONIX_Resolve", "No stream found for '${media.title}' (${media.year}) on any source. Errors: $priorErrors")
            return ResolvedStreams(candidates = emptyList(), errors = priorErrors)
        }

        return cacheResolvedStreams(
            media,
            qualityKey,
            ResolvedStreams(
                candidates = aggregated.distinctBy { it.url },
                providerUsed = providersUsed.joinToString(" + "),
                errors = priorErrors
            )
        )
    }

    private fun inferKind(url: String): StreamKind = when {
        url.contains(".m3u8", true) -> StreamKind.M3U8
        url.contains(".mpd", true) -> StreamKind.DASH
        else -> StreamKind.VIDEO
    }

    private suspend fun cacheResolvedStreams(media: Media, qualityKey: String, resolved: ResolvedStreams): ResolvedStreams {
        val primary = resolved.candidates.firstOrNull()?.takeIf { it.url.isNotBlank() }
        // Only the primary candidate gets the redirect probe — it's the one about to be requested;
        // probing every aggregated candidate would multiply network calls and reintroduce the spinner.
        val primaryFinalUrl = primary?.let { cand ->
            runCatching { Network.resolveFinalLocation(cand.url, cand.headers) }.getOrDefault(cand.url)
        }
        resolved.candidates.forEach { cand ->
            if (cand.url.isNotBlank()) {
                val hdrs = Network.finalStreamHeaders(cand.url, cand.referer.takeIf { it.isNotBlank() }, cand.headers)
                MediaRegistry.putStreamHeaders(cand.url, hdrs)
                if (cand === primary && primaryFinalUrl != null && primaryFinalUrl != cand.url) {
                    MediaRegistry.putStreamHeaders(primaryFinalUrl, hdrs)
                }
            }
        }
        primary?.url?.let { firstUrl ->
            cacheResolved(media, qualityKey, firstUrl)
        }
        MediaRegistry.putResolvedStreams(media.id, qualityKey, resolved)
        return resolved
    }

    private fun bestMatchFromList(results: List<Media>, title: String, year: Int): Media? {
        if (results.isEmpty()) return null
        val wanted = titleKey(title)
        if (wanted.isEmpty()) return null
        return results
            .asSequence()
            .filter { !it.providerItemId.isNullOrBlank() }
            .filter { year <= 0 || it.year <= 0 || it.year == year }
            .map { it to titleMatchScore(wanted, titleKey(cleanSearchTitle(it.title))) }
            .filter { (_, score) -> score >= 85 }
            .maxByOrNull { (m, score) -> score + if (year > 0 && m.year == year) 10 else 0 }
            ?.first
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
        LogBuffer.w("LEOVONIX_Resolve", "resolveStream failed on $providerId: ${e.message}")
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

    /**
     * Universal IMDB-based embed resolver for the ~67 extensions that have no dedicated
     * scraper. It resolves the title's IMDB id (reusing providerItemId when present, else
     * a Cinemeta title search), then walks a chain of public embed hosts (vidsrc.to,
     * vidsrc.cc, multiembed.mov). For each host it extracts a direct .m3u8/.mp4 URL or
     * follows one nested iframe; every attempt is time-boxed (12s) so a dead host never
     * blocks the chain. Provider-agnostic — identical for every extension id.
     */
    private suspend fun resolveUniversal(media: Media): String? {
        val imdbId = media.providerItemId?.let { IMDB_ID_REGEX.find(it)?.value }
            ?: runCatching {
                val clean = cleanSearchTitle(media.title)
                val found = if (media.isSeries) {
                    cinemetaProvider.searchSeries(clean).firstOrNull { !it.providerItemId.isNullOrBlank() }
                } else {
                    cinemetaProvider.searchMovies(clean).firstOrNull { !it.providerItemId.isNullOrBlank() }
                }
                found?.providerItemId?.let { IMDB_ID_REGEX.find(it)?.value }
            }.getOrNull()
        if (imdbId.isNullOrBlank()) return null

        val season = media.seasonNumber ?: 1
        val episode = media.episodeNumber ?: 1
        val embeds = if (media.isSeries) {
            listOf(
                "https://vidsrc.to/embed/tv/$imdbId/$season/$episode",
                "https://vidsrc.cc/v2/embed/tv/$imdbId/$season/$episode",
                "https://multiembed.mov/?video_id=$imdbId&s=$season&e=$episode"
            )
        } else {
            listOf(
                "https://vidsrc.to/embed/movie/$imdbId",
                "https://vidsrc.cc/v2/embed/movie/$imdbId",
                "https://multiembed.mov/?video_id=$imdbId"
            )
        }

        val streamRegex = Regex("""https?://[^"'\s<>]+\.(?:m3u8|mp4)[^"'\s<>]*""")
        val iframeRegex = Regex("""<iframe[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)

        for (embed in embeds) {
            val url = withTimeoutOrNull(12_000L) {
                runCatching {
                    val html = Network.getText(embed, mapOf("Referer" to embed))
                    streamRegex.find(html)?.value?.let { return@runCatching it }
                    val iframe = iframeRegex.find(html)?.groupValues?.get(1) ?: return@runCatching null
                    val iframeHtml = Network.getText(iframe, mapOf("Referer" to embed))
                    streamRegex.find(iframeHtml)?.value
                }.getOrNull()
            } ?: continue
            if (!url.isNullOrBlank()) {
                LogBuffer.i("LEOVONIX_Resolve", "Universal resolver: '${media.title}' -> $url")
                return url
            }
        }
        return null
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

    private fun Media.matches(query: String): Boolean =
        title.contains(query, ignoreCase = true) ||
            genres.any { it.contains(query, ignoreCase = true) } ||
            synopsis.contains(query, ignoreCase = true)

    companion object {
        private val RES_2160 = Regex("(?<![a-z0-9])(2160p?|4k|uhd)(?![a-z0-9])")
        private val RES_1440 = Regex("(?<![a-z0-9])1440p?(?![a-z0-9])")
        private val RES_1080 = Regex("(?<![a-z0-9])1080p?(?![a-z0-9])")
        private val RES_720 = Regex("(?<![a-z0-9])720p?(?![a-z0-9])")
        private val RES_480 = Regex("(?<![a-z0-9])480p?(?![a-z0-9])")
        private val RES_360 = Regex("(?<![a-z0-9])360p?(?![a-z0-9])")

        /** Resolution bucket (2160/1440/1080/720/480/360) of a source, or 0 when unknown. */
        fun resolutionOf(c: StreamCandidate): Int {
            fun bucket(h: Int): Int = when {
                h >= 2000 -> 2160
                h >= 1300 -> 1440
                h >= 1000 -> 1080
                h >= 650 -> 720
                h >= 420 -> 480
                h > 0 -> 360
                else -> 0
            }
            // 400 is Leo's Qualities.Unknown, not a real 400p.
            if (c.quality > 0 && c.quality != 400) return bucket(c.quality)
            val text = "${c.name} ${c.qualityLabel} ${c.url}".lowercase()
            return when {
                RES_2160.containsMatchIn(text) -> 2160
                RES_1440.containsMatchIn(text) -> 1440
                RES_1080.containsMatchIn(text) -> 1080
                RES_720.containsMatchIn(text) -> 720
                RES_480.containsMatchIn(text) -> 480
                RES_360.containsMatchIn(text) -> 360
                else -> 0
            }
        }

        fun resolutionLabel(height: Int): String = when (height) {
            2160 -> "4K / 2160p"
            1440 -> "1440p"
            1080 -> "1080p"
            720 -> "720p"
            480 -> "480p"
            360 -> "360p"
            else -> ""
        }

        /**
         * Labels every source clearly (4K / 2160p, 1440p, 1080p, 720p, 480p) and sorts highest resolution first.
         * A specific preference ("1080p"...) pins that resolution to the top; "Auto" / "4K" is pure highest-first.
         * HLS/DASH masters with unknown resolution are labelled "Adaptive" and ranked like 1080p.
         */
        fun organizeCandidates(candidates: List<StreamCandidate>, preferredQuality: String): List<StreamCandidate> {
            val target = when {
                preferredQuality.contains("1440") -> 1440
                preferredQuality.contains("1080") -> 1080
                preferredQuality.contains("720") -> 720
                preferredQuality.contains("480") -> 480
                preferredQuality.contains("360") -> 360
                else -> 0
            }
            fun kindRank(c: StreamCandidate): Int = when (c.kind) {
                StreamKind.M3U8 -> 3
                StreamKind.DASH -> 2
                StreamKind.VIDEO -> 1
            }
            val labeled = candidates.map { c ->
                val h = resolutionOf(c)
                val label = when {
                    h > 0 -> resolutionLabel(h)
                    c.kind != StreamKind.VIDEO -> "Adaptive"
                    else -> c.qualityLabel
                }
                c.copy(quality = if (h > 0) h else c.quality, qualityLabel = label) to h
            }
            return labeled.sortedWith(
                compareByDescending<Pair<StreamCandidate, Int>> { (c, h) ->
                    val key = if (h == 0 && c.kind != StreamKind.VIDEO) 1080 else h
                    if (target != 0 && key == target) 10_000 + key else key
                }.thenByDescending { (c, _) -> kindRank(c) }
            ).map { it.first }
        }

        private val YEAR_REGEX = Regex("""\b(19\d\d|20\d\d)\b""")
        private val IMDB_ID_REGEX = Regex("""tt\d{6,10}""")

        private const val SEARCH_TAG = "LEOVONIX_Search"
        // Cache search results (per normalized query) so going back from a detail page
        // doesn't re-run all 37 providers (that re-search was the back-button lag).
        private val searchCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<Media>>>()
        private const val SEARCH_CACHE_TTL_MS = 5 * 60_000L
        // Cache loaded episodes/seasons per media id — so returning to a detail page
        // (back from player) restores instantly instead of re-showing the spinner.
        private val episodeCache = java.util.concurrent.ConcurrentHashMap<String, List<Season>>()
        // Max providers searched in parallel — caps peak memory (all-at-once OOM-crashes
        // when every extension is enabled).
        private const val SEARCH_BATCH_SIZE = 8
        private const val CINEMETA_TIMEOUT_MS = 6_000L
        private const val PROVIDER_SEARCH_TIMEOUT_MS = 8_000L
        private const val SCRAPER_FALLBACK_TIMEOUT_MS = 8_000L
        private const val DETAILS_TIMEOUT_MS = 15_000L
        // A provider's loadLinks often does a page fetch (up to the 15s OkHttp
        // callTimeout) plus an embed resolve (another 15s). 15s killed slow-but-live
        // sites (e.g. VegaMovies) mid-resolve, so allow a full 2-call budget (30s).
        private const val PRIMARY_RESOLVE_TIMEOUT_MS = 30_000L

        // Outer safety nets: individual stages below this are already time-capped, but a hung
        // plugin call that slips past one of those caps must still not spin the loader forever.
        // 45s lets a slow live provider finish while still bounding dead ones.
        private const val SEARCH_OVERALL_TIMEOUT_MS = 20_000L
        private const val RESOLVE_OVERALL_TIMEOUT_MS = 45_000L

        /**
         * Turns a scraped release title into a clean search query, e.g.
         * "Download Loki (Season 1 - 2) Dual Audio {Hindi-English} Disney+ WEB-DL 480p 720p 1080p" -> "Loki".
         * Strips a leading "Download/Watch", every (…)/[…]/{…} group, and cuts at the first
         * season/quality/audio/source/year token after the first word.
         */
        fun cleanSearchTitle(raw: String): String {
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

        /** Levenshtein similarity score in 0..100 */
        fun fuzzyScore(a: String, b: String): Int {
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
                        dp[i - 1][j] + 1,
                        dp[i][j - 1] + 1,
                        dp[i - 1][j - 1] + cost
                    )
                }
            }

            val distance = dp[lenA][lenB]
            val maxLen = maxOf(lenA, lenB)
            return ((1.0 - distance.toDouble() / maxLen) * 100.0).toInt()
        }

        private fun isOrderedSubsequence(needle: String, haystack: String): Boolean {
            if (needle.isEmpty()) return false
            var ni = 0
            for (ch in haystack) {
                if (ch == needle[ni]) {
                    ni++
                    if (ni == needle.length) return true
                }
            }
            return false
        }

        /**
         * Typo-tolerant title relevance score so minor spelling mistakes still surface
         * the closest matching titles at the top.
         */
        fun relevanceScore(title: String, query: String, year: Int = 0, rating: Double = 0.0): Int {
            val cleanTitle = cleanSearchTitle(title).lowercase()
            val rawLower = title.trim().lowercase()
            val cleanQuery = query.trim().lowercase().replace(Regex("[^a-z0-9\\s]"), " ").replace(Regex("\\s+"), " ").trim()
            if (cleanQuery.isEmpty()) return year

            var score = 0
            when {
                cleanTitle == cleanQuery || rawLower == cleanQuery -> score += 10_000
                cleanTitle.startsWith(cleanQuery) || rawLower.startsWith(cleanQuery) -> score += 6_000
                cleanTitle.contains(cleanQuery) || rawLower.contains(cleanQuery) -> score += 3_500
            }

            val qTokens = cleanQuery.split(' ').filter { it.length >= 2 }
            val tTokens = cleanTitle.split(' ').filter { it.isNotEmpty() }
            if (qTokens.isNotEmpty() && tTokens.isNotEmpty()) {
                var tokenMatches = 0
                var bestTokenSim = 0
                for (qt in qTokens) {
                    val best = tTokens.maxOf { tt ->
                        when {
                            tt == qt -> 100
                            tt.startsWith(qt) -> 92
                            else -> fuzzyScore(tt, qt)
                        }
                    }
                    if (best >= 68) tokenMatches++
                    bestTokenSim += best
                }
                score += tokenMatches * 600 + (bestTokenSim / qTokens.size) * 12
            }

            val titleCompact = cleanTitle.replace(" ", "")
            val queryCompact = cleanQuery.replace(" ", "")
            val overallFuzzy = maxOf(
                fuzzyScore(cleanTitle, cleanQuery),
                fuzzyScore(titleCompact, queryCompact)
            )
            score += when {
                overallFuzzy >= 90 -> 2_000
                overallFuzzy >= 78 -> 1_400
                overallFuzzy >= 65 -> 900
                overallFuzzy >= 52 -> 450
                else -> overallFuzzy * 4
            }

            if (queryCompact.length >= 3 && isOrderedSubsequence(queryCompact, titleCompact)) {
                score += 350
            }

            score += (rating * 10).toInt().coerceIn(0, 100)
            score += year.coerceIn(0, 2100) / 10
            return score
        }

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