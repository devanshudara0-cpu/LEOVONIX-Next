package com.leovonix.app.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

class CatalogRepository(private val store: ExtensionStore) {

    suspend fun home(extension: ExtensionInfo): List<Media> = when (extension.id) {
        "hindmoviez" -> runCatching { HindMoviezScraper.search("2024") }.getOrDefault(emptyList())
        "hdhub4u" -> runCatching { HDHub4uScraper.search("2024") }.getOrDefault(emptyList())
        "vegamovies" -> runCatching { VegaMoviesScraper.search("2024") }.getOrDefault(emptyList())
        "youtube" -> runCatching { YouTubeScraper.search("New Movie Trailer 2024") }.getOrDefault(emptyList())
        else -> when (extension.kind) {
            ExtensionKind.BUILT_IN -> emptyList()
            ExtensionKind.INTERNET_ARCHIVE -> InternetArchiveProvider.home()
            ExtensionKind.STREMIO -> StremioProvider.home(extension)
            ExtensionKind.M3U -> M3uProvider.load(extension)
        }
    }

    suspend fun loadExtension(extension: ExtensionInfo): List<Media> = home(extension)

    suspend fun searchExtension(extension: ExtensionInfo, query: String): List<Media> = when {
        extension.id == "hindmoviez" || extension.source.equals("HindMoviez", true) ->
            runCatching { HindMoviezScraper.search(query) }.getOrDefault(emptyList())
        extension.id == "vegamovies" || extension.source.equals("VegaMovies", true) ->
            runCatching { VegaMoviesScraper.search(query) }.getOrDefault(emptyList())
        extension.id == "hdhub4u" || extension.source.equals("HDhub4u", true) ->
            runCatching { HDHub4uScraper.search(query) }.getOrDefault(emptyList())
        extension.id == "youtube" || extension.source.equals("YouTube", true) ->
            runCatching { YouTubeScraper.search(query) }.getOrDefault(emptyList())
        extension.kind == ExtensionKind.INTERNET_ARCHIVE -> InternetArchiveProvider.search(query)
        extension.kind == ExtensionKind.STREMIO -> StremioProvider.search(extension, query)
        extension.kind == ExtensionKind.M3U -> M3uProvider.search(extension, query)
        else -> emptyList()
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

        val hindDeferred = queries.map { q ->
            async { runCatching { HindMoviezScraper.search(q) }.getOrDefault(emptyList()) }
        }
        val hdhubDeferred = queries.map { q ->
            async { runCatching { HDHub4uScraper.search(q) }.getOrDefault(emptyList()) }
        }
        val vegaDeferred = queries.map { q ->
            async { runCatching { VegaMoviesScraper.search(q) }.getOrDefault(emptyList()) }
        }
        val ytDeferred = async { runCatching { YouTubeScraper.search(trimmed) }.getOrDefault(emptyList()) }

        val remoteDeferred = store.remoteExtensions
            .filter { it.id != "internet-archive" && it.id != "leovonix-iptv" && it.id != "hindmoviez" && it.id != "hdhub4u" && it.id != "vegamovies" && it.id != "youtube" }
            .flatMap { extension ->
                queries.map { q ->
                    async { runCatching { searchExtension(extension, q) }.getOrDefault(emptyList()) }
                }
            }

        val hindResults = hindDeferred.awaitAll().flatten()
        val hdhubResults = hdhubDeferred.awaitAll().flatten()
        val vegaResults = vegaDeferred.awaitAll().flatten()
        val ytResults = ytDeferred.await()
        val remoteResults = remoteDeferred.awaitAll().flatten()

        val all = (local + hindResults + vegaResults + hdhubResults + remoteResults + ytResults)
            .filter { it.posterUrl.isNotBlank() && !it.posterUrl.contains("picsum.photos") }

        // Deduplicate similar titles across sources
        val deduplicated = all
            .groupBy { it.title.lowercase().replace(Regex("""\b(19\d\d|20\d\d)\b"""), "").replace(Regex("[^a-z0-9]"), "").trim() }
            .mapValues { (_, group) ->
                group.maxByOrNull {
                    (if (it.source == "HindMoviez" || it.source == "VegaMovies" || it.source == "HDHub4u") 50 else 0) +
                    (if (it.videoUrl.isNotBlank()) 30 else 0) +
                    it.year
                } ?: group.first()
            }
            .values
            .toList()

        // Rank results: exact match / contains query title first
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
            if (media.source == "HindMoviez" || media.source == "VegaMovies" || media.source == "HDHub4u") score += 10
            score
        }

        MediaRegistry.register(sorted)
        sorted
    }

    suspend fun loadEpisodes(media: Media): List<Season> {
        if (media.seasons.isNotEmpty()) return media.seasons

        // HindMoviez
        if (media.providerId == "hindmoviez" && !media.providerItemId.isNullOrBlank()) {
            val seasons = HindMoviezScraper.loadEpisodes(media.providerItemId)
            if (seasons.isNotEmpty()) {
                MediaRegistry.updateSeasons(media.id, seasons)
                return seasons
            }
        }

        // VegaMovies
        if (media.providerId == "vegamovies" && !media.providerItemId.isNullOrBlank()) {
            val seasons = HindMoviezScraper.loadEpisodes(media.providerItemId)
            if (seasons.isNotEmpty()) {
                MediaRegistry.updateSeasons(media.id, seasons)
                return seasons
            }
        }

        // HDHub4u
        if (media.providerId == "hdhub4u" && !media.providerItemId.isNullOrBlank()) {
            val seasons = HindMoviezScraper.loadEpisodes(media.providerItemId)
            if (seasons.isNotEmpty()) {
                MediaRegistry.updateSeasons(media.id, seasons)
                return seasons
            }
        }

        // Cinemeta / Stremio series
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

        // Check if stream for this specific quality was already resolved and cached
        MediaRegistry.getQualityStreams(media.id)?.get(qualityKey)?.let { return it }

        // If media already has direct videoUrl and Auto quality is requested, return directly
        if (preferredQuality == "Auto" && media.videoUrl.isNotBlank() && !media.videoUrl.startsWith("http://temp", true)) {
            return media.videoUrl
        }

        val targetLink = media.providerItemId?.takeIf { it.isNotBlank() } ?: media.videoUrl

        // 1. If media has HindMoviez page or episode URL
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

        // 2. If media has HDHub4u page URL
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

        // 3. If media has VegaMovies page URL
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

        // 4. Stremio or built-in resolution
        val providerId = media.providerId?.takeIf { it.isNotBlank() }
        val extension = if (providerId != null) store.extensionById(providerId) else null
        var url: String? = null
        if (extension != null) {
            url = when (extension.kind) {
                ExtensionKind.BUILT_IN -> media.videoUrl.takeIf { it.isNotBlank() }
                ExtensionKind.INTERNET_ARCHIVE -> InternetArchiveProvider.resolve(media)
                ExtensionKind.STREMIO -> StremioProvider.resolve(extension, media)
                ExtensionKind.M3U -> media.videoUrl.takeIf { it.isNotBlank() }
            }
        }

        // 5. Smart Fallback: Search HindMoviez, VegaMovies, then HDHub4u by clean title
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
