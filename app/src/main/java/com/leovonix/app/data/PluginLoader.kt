package com.leovonix.app.data

import android.content.Context
import android.util.Log
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.AnimeSearchResponse
import com.lagradost.cloudstream3.DubStatus
import com.lagradost.cloudstream3.LiveSearchResponse
import com.lagradost.cloudstream3.LiveStreamLoadResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.MovieSearchResponse
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.TvSeriesSearchResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.plugins.LoadedPluginRecord
import com.lagradost.cloudstream3.plugins.PluginManager
import com.lagradost.cloudstream3.utils.DrmExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkPlayList
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import kotlin.uuid.toJavaUuid

class PluginLoader(
    val context: Context,
    private val client: OkHttpClient = Network.client
) {
    class PluginNotPublishedException(message: String) : Exception(message)

    private val pluginCache = ConcurrentHashMap<String, CloudStreamPluginApi>()
    private val loadErrors = ConcurrentHashMap<String, String>()
    private val unavailableIds = ConcurrentHashMap.newKeySet<String>()
    private val downloadLocks = ConcurrentHashMap<String, Mutex>()
    private val pluginDir: File = File(context.filesDir, "plugins").apply { mkdirs() }

    data class PluginManifest(
        val name: String,
        val version: Int,
        val types: List<String>,
        val catalogs: List<PluginCatalog>
    )

    data class PluginCatalog(
        val type: String,
        val id: String,
        val name: String,
        val extras: List<String> = emptyList()
    )

    data class PluginCatalogResult(
        val metas: List<PluginMeta>,
        val nextPage: String? = null
    )

    data class PluginMeta(
        val id: String,
        val type: String,
        val name: String,
        val poster: String? = null,
        val background: String? = null,
        val genres: List<String> = emptyList(),
        val releaseInfo: String? = null,
        val imdbRating: Double = 0.0,
        val runtime: String? = null,
        val description: String? = null,
        val posterHeaders: Map<String, String>? = null
    )

    data class PluginSearchResult(
        val metas: List<PluginMeta>
    )

    data class PluginLoadedDetails(
        val title: String,
        val url: String,
        val dataUrl: String? = null,
        val posterUrl: String? = null,
        val backdropUrl: String? = null,
        val plot: String? = null,
        val year: Int = 0,
        val rating: Double = 0.0,
        val durationMinutes: Int = 0,
        val genres: List<String> = emptyList(),
        val isSeries: Boolean = false,
        val seasons: List<Season> = emptyList()
    )

    interface PluginApi {
        suspend fun getManifest(): PluginManifest
        suspend fun getCatalog(type: String, id: String, extras: Map<String, String>?): PluginCatalogResult
        suspend fun search(query: String, type: String?): PluginSearchResult
        suspend fun loadDetails(url: String): PluginLoadedDetails?
        suspend fun loadStreams(itemIdOrUrl: String, preferredQuality: String): ResolvedStreams
    }

    fun lastError(extensionId: String): String? = loadErrors[extensionId.lowercase()]

    fun isUnavailable(extensionId: String): Boolean = unavailableIds.contains(extensionId.lowercase())

    fun loadedPluginCount(): Int = PluginManager.plugins.size

    fun getLoadedPlugin(extensionId: String): CloudStreamPluginApi? =
        pluginCache[extensionId.lowercase()]

    suspend fun loadPlugin(extension: ExtensionInfo): PluginApi? {
        val key = extension.id.lowercase()
        pluginCache[key]?.let { return it }
        if (unavailableIds.contains(key)) return null

        val mutex = downloadLocks.getOrPut(key) { Mutex() }
        return mutex.withLock {
            pluginCache[key]?.let { return@withLock it }
            if (unavailableIds.contains(key)) return@withLock null

            withContext(Dispatchers.IO) {
                try {
                    Network.initCloudStreamClients(context)
                    val pluginFile = downloadPlugin(extension)
                    val record = PluginManager.loadSinglePlugin(
                        context = context,
                        file = pluginFile,
                        internalName = extension.name,
                        url = extension.url,
                        expectedSha256 = extension.fileHash
                    ) ?: run {
                        val detail = PluginManager.lastError(pluginFile)
                            ?: "PluginManager returned null for ${extension.id} (${pluginFile.name})"
                        loadErrors[key] = detail
                        Log.e(TAG, "loadPlugin(${extension.id}) failed: $detail")
                        return@withContext null
                    }

                    val primaryApi = selectPrimaryApi(record, extension)
                    if (primaryApi == null) {
                        val msg = "${extension.name} loaded (${record.manifest.pluginClassName}) but registered 0 MainAPIs"
                        loadErrors[key] = msg
                        Log.e(TAG, msg)
                        return@withContext null
                    }

                    val apiWrapper = CloudStreamPluginApi(extension, primaryApi, record)
                    loadErrors.remove(key)
                    unavailableIds.remove(key)
                    pluginCache[key] = apiWrapper
                    Log.i(TAG, "Ready plugin ${extension.id} -> MainAPI='${primaryApi.name}' (${primaryApi.mainUrl})")
                    apiWrapper
                } catch (e: PluginNotPublishedException) {
                    unavailableIds.add(key)
                    loadErrors.remove(key)
                    Log.i(TAG, "Skipping ${extension.id}: ${e.message}")
                    null
                } catch (t: Throwable) {
                    val root = t.cause?.let { " (cause: ${it.javaClass.simpleName}: ${it.message})" }.orEmpty()
                    val msg = "${t.javaClass.simpleName}: ${t.message ?: "unknown error"}$root"
                    loadErrors[key] = msg
                    Log.e(TAG, "loadPlugin(${extension.id}) threw: $msg", t)
                    null
                }
            }
        }
    }

    private fun selectPrimaryApi(record: LoadedPluginRecord, extension: ExtensionInfo): MainAPI? {
        val apis = record.registeredApis
        if (apis.isEmpty()) return null
        return apis.firstOrNull {
            it.name.equals(extension.name, ignoreCase = true) ||
                it.name.equals(extension.source, ignoreCase = true) ||
                it.name.replace(" ", "").equals(extension.id, ignoreCase = true)
        } ?: apis.first()
    }

    private suspend fun downloadPlugin(extension: ExtensionInfo): File = withContext(Dispatchers.IO) {
        val url = extension.url?.takeIf { it.isNotBlank() }
            ?: throw PluginNotPublishedException("Extension ${extension.id} has no download URL")
        val sanitizedId = extension.id.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val fileName = "$sanitizedId.cs3"
        pluginDir.mkdirs()
        val targetFile = File(pluginDir, fileName)

        val expectedHash = PluginManager.normalizeSha256(extension.fileHash)

        if (targetFile.exists() && targetFile.length() > 256L) {
            if (expectedHash == null) {
                runCatching { targetFile.setWritable(false, false); targetFile.setReadOnly() }
                return@withContext targetFile
            }
            val actualHash = runCatching { PluginManager.sha256Hex(targetFile) }.getOrNull()
            if (actualHash != null && actualHash.equals(expectedHash, ignoreCase = true)) {
                runCatching { targetFile.setWritable(false, false); targetFile.setReadOnly() }
                return@withContext targetFile
            }
            // Stale version or hash mismatch: delete old read-only file before downloading new one
            runCatching { targetFile.setWritable(true, false) }
            targetFile.delete()
        }

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", Network.USER_AGENT)
            .build()

        client.newCall(request).execute().use { response ->
            if (response.code == 404 || response.code == 410) {
                throw PluginNotPublishedException("Remote archive not published (HTTP ${response.code}) for ${targetFile.name}")
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} downloading ${targetFile.name}")
            }
            val bytes = response.body?.bytes()
                ?: throw IllegalStateException("Empty response body downloading ${targetFile.name}")
            if (bytes.size < 64 || bytes[0] != 'P'.code.toByte() || bytes[1] != 'K'.code.toByte()) {
                throw IllegalStateException("Invalid .cs3 zip payload (${bytes.size} bytes) for ${targetFile.name}")
            }
            if (targetFile.exists()) {
                runCatching { targetFile.setWritable(true, false) }
                targetFile.delete()
            }
            val tempFile = File(pluginDir, "$fileName.tmp")
            if (tempFile.exists()) {
                runCatching { tempFile.setWritable(true, false) }
                tempFile.delete()
            }
            tempFile.writeBytes(bytes)
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            val computedHash = runCatching { PluginManager.sha256Hex(targetFile) }.getOrNull()
            if (expectedHash == null) {
                Log.i(TAG, "Installed ${targetFile.name} (Phase 1 trust, sha256=${computedHash?.take(12)}...)")
            } else if (computedHash == null || !computedHash.equals(expectedHash, ignoreCase = true)) {
                // Never keep a download that fails its plugins.json SHA-256 — delete it so the next attempt re-downloads.
                runCatching { targetFile.setWritable(true, false) }
                targetFile.delete()
                throw IllegalStateException("SHA-256 mismatch for ${targetFile.name}: expected $expectedHash, got $computedHash")
            }
            // Android 14/15/16+ requires dynamically loaded DEX/CS3 files to be read-only inside filesDir/plugins/
            runCatching { targetFile.setWritable(false, false) }
            runCatching { targetFile.setReadOnly() }
            targetFile
        }
    }

    inner class CloudStreamPluginApi(
        private val extension: ExtensionInfo,
        val mainAPI: MainAPI,
        val record: LoadedPluginRecord
    ) : PluginApi {

        override suspend fun getManifest(): PluginManifest {
            return PluginManifest(
                name = mainAPI.name,
                version = record.manifest.version ?: 1,
                types = mainAPI.supportedTypes.map { mapTvType(it) }.distinct(),
                catalogs = mainAPI.mainPage.map { page ->
                    PluginCatalog(
                        type = mapTvType(mainAPI.supportedTypes.firstOrNull()),
                        id = page.data,
                        name = page.name
                    )
                }
            )
        }

        override suspend fun getCatalog(
            type: String,
            id: String,
            extras: Map<String, String>?
        ): PluginCatalogResult {
            val pageData = mainAPI.mainPage.firstOrNull { it.data == id || it.name == id }
                ?: mainAPI.mainPage.firstOrNull()
                ?: return PluginCatalogResult(emptyList())
            val req = MainPageRequest(
                name = pageData.name,
                data = pageData.data,
                horizontalImages = pageData.horizontalImages
            )
            val response = mainAPI.getMainPage(1, req) ?: return PluginCatalogResult(emptyList())
            val metas = response.items.flatMap { it.list }.map { searchResponseToMeta(it) }
            return PluginCatalogResult(
                metas = metas,
                nextPage = if (response.hasNext) "2" else null
            )
        }

        override suspend fun search(query: String, type: String?): PluginSearchResult {
            val results = try {
                mainAPI.search(query, 1)?.items ?: emptyList()
            } catch (_: NotImplementedError) {
                mainAPI.search(query) ?: emptyList()
            }
            Log.i(TAG, "${mainAPI.name}.search('$query') -> ${results.size} items")
            val metas = results.map { searchResponseToMeta(it) }
            return PluginSearchResult(metas = metas)
        }

        override suspend fun loadDetails(url: String): PluginLoadedDetails? {
            val cleanUrl = cleanItemUrl(url)
            val loadResp = mainAPI.load(cleanUrl) ?: return null
            return mapLoadResponse(loadResp)
        }

        override suspend fun loadStreams(itemIdOrUrl: String, preferredQuality: String): ResolvedStreams {
            val subtitleList = Collections.synchronizedList(mutableListOf<SubtitleCandidate>())
            val linkList = Collections.synchronizedList(mutableListOf<StreamCandidate>())
            val errors = mutableListOf<String>()

            val subCallback: (SubtitleFile) -> Unit = { sub ->
                if (sub.url.isNotBlank()) {
                    subtitleList.add(
                        SubtitleCandidate(
                            lang = sub.lang,
                            url = sub.url,
                            headers = sub.headers.orEmpty()
                        )
                    )
                }
            }

            val linkCallback: (ExtractorLink) -> Unit = { link ->
                if (link.url.isNotBlank() || link is ExtractorLinkPlayList) {
                    linkList.add(extractorLinkToCandidate(link, mainAPI.name))
                }
            }

            val targetData = when {
                itemIdOrUrl.startsWith(PREFIX_EP_DATA) -> itemIdOrUrl.removePrefix(PREFIX_EP_DATA)
                itemIdOrUrl.startsWith(PREFIX_URL) -> {
                    val detailUrl = itemIdOrUrl.removePrefix(PREFIX_URL)
                    resolveDataUrlFromLoad(detailUrl, errors) ?: detailUrl
                }
                else -> {
                    val stripped = cleanItemUrl(itemIdOrUrl)
                    resolveDataUrlFromLoad(stripped, errors) ?: stripped
                }
            }

            runCatching {
                mainAPI.loadLinks(targetData, false, subCallback, linkCallback)
            }.onFailure { err ->
                errors += "loadLinks(${mainAPI.name}): ${err.message}"
                Log.w(TAG, "loadLinks error on ${mainAPI.name}: ${err.message}", err)
            }

            // Fallback: if dataUrl yielded nothing and differs from detail URL, retry directly with detail URL
            val fallbackUrl = cleanItemUrl(itemIdOrUrl)
            if (linkList.isEmpty() && targetData != fallbackUrl && fallbackUrl.isNotBlank()) {
                runCatching {
                    mainAPI.loadLinks(fallbackUrl, false, subCallback, linkCallback)
                }.onFailure { err ->
                    errors += "fallback loadLinks(${mainAPI.name}): ${err.message}"
                }
            }

            val ranked = rankCandidates(linkList.distinctBy { "${it.url}|${it.quality}" }, preferredQuality)
            return ResolvedStreams(
                candidates = ranked,
                subtitles = subtitleList.distinctBy { it.url },
                providerUsed = extension.source.ifBlank { mainAPI.name },
                errors = errors
            )
        }

        private suspend fun resolveDataUrlFromLoad(detailUrl: String, errors: MutableList<String>): String? {
            return runCatching {
                when (val resp = mainAPI.load(detailUrl)) {
                    is MovieLoadResponse -> resp.dataUrl
                    is LiveStreamLoadResponse -> resp.dataUrl
                    is TvSeriesLoadResponse -> resp.episodes.firstOrNull()?.data
                    is AnimeLoadResponse -> {
                        val eps = resp.episodes[DubStatus.Subbed]
                            ?: resp.episodes[DubStatus.Dubbed]
                            ?: resp.episodes.values.firstOrNull()
                        eps?.firstOrNull()?.data
                    }
                    else -> null
                }
            }.onFailure { err ->
                errors += "load(${mainAPI.name}): ${err.message}"
            }.getOrNull()
        }

        private fun mapLoadResponse(resp: LoadResponse): PluginLoadedDetails {
            val genres = resp.tags.orEmpty().distinct().take(3)
            val year = resp.year ?: 0
            val rating = resp.score?.toDouble(10) ?: 7.5
            val duration = resp.duration ?: 0
            val seasons = mutableListOf<Season>()
            var dataUrl: String? = null
            var isSeries = false

            when (resp) {
                is MovieLoadResponse -> {
                    dataUrl = resp.dataUrl
                }
                is LiveStreamLoadResponse -> {
                    dataUrl = resp.dataUrl
                }
                is TvSeriesLoadResponse -> {
                    isSeries = true
                    seasons += groupEpisodesBySeason(resp.episodes, resp.url)
                }
                is AnimeLoadResponse -> {
                    isSeries = true
                    val eps = resp.episodes[DubStatus.Subbed]
                        ?: resp.episodes[DubStatus.Dubbed]
                        ?: resp.episodes.values.firstOrNull().orEmpty()
                    seasons += groupEpisodesBySeason(eps, resp.url)
                }
            }

            return PluginLoadedDetails(
                title = resp.name,
                url = resp.url,
                dataUrl = dataUrl,
                posterUrl = resp.posterUrl,
                backdropUrl = resp.backgroundPosterUrl ?: resp.posterUrl,
                plot = resp.plot,
                year = year,
                rating = rating,
                durationMinutes = duration,
                genres = genres,
                isSeries = isSeries,
                seasons = seasons
            )
        }

        private fun groupEpisodesBySeason(
            episodes: List<com.lagradost.cloudstream3.Episode>,
            seriesUrl: String
        ): List<Season> {
            if (episodes.isEmpty()) return emptyList()
            val bySeason = linkedMapOf<Int, MutableList<Episode>>()
            episodes.forEachIndexed { idx, ep ->
                val sNum = ep.season ?: 1
                val eNum = ep.episode ?: (idx + 1)
                val mapped = Episode(
                    id = "cs3:${extension.id}:s${sNum}e${eNum}:${ep.data.hashCode()}",
                    episodeNumber = eNum,
                    seasonNumber = sNum,
                    title = ep.name?.takeIf { it.isNotBlank() } ?: "Episode $eNum",
                    overview = ep.description.orEmpty(),
                    thumbnail = ep.posterUrl.orEmpty(),
                    videoUrl = "",
                    data = "$PREFIX_EP_DATA${ep.data}"
                )
                bySeason.getOrPut(sNum) { mutableListOf() }.add(mapped)
            }
            return bySeason.map { (sNum, eps) ->
                Season(
                    seasonNumber = sNum,
                    title = "Season $sNum",
                    episodes = eps.sortedBy { it.episodeNumber }
                )
            }.sortedBy { it.seasonNumber }
        }

        private fun searchResponseToMeta(sr: SearchResponse): PluginMeta {
            val year = when (sr) {
                is MovieSearchResponse -> sr.year
                is TvSeriesSearchResponse -> sr.year
                is AnimeSearchResponse -> sr.year
                else -> null
            }
            val typeStr = mapTvType(sr.type)
            return PluginMeta(
                id = "$PREFIX_URL${sr.url}",
                type = typeStr,
                name = sr.name,
                poster = sr.posterUrl,
                background = sr.posterUrl,
                genres = listOfNotNull(sr.quality?.name).ifEmpty {
                    listOf(
                        when (typeStr) {
                            "series" -> "Series"
                            "anime" -> "Anime"
                            "live" -> "Live"
                            else -> "Movie"
                        }
                    )
                },
                releaseInfo = year?.toString(),
                imdbRating = sr.score?.toDouble(10) ?: 0.0,
                runtime = null,
                description = "${sr.name} (${mainAPI.name})",
                posterHeaders = sr.posterHeaders
            )
        }

        private fun mapTvType(tvType: TvType?): String = when (tvType) {
            TvType.TvSeries, TvType.AsianDrama -> "series"
            TvType.Anime, TvType.AnimeMovie, TvType.OVA -> "anime"
            TvType.Live -> "live"
            else -> "movie"
        }

        private fun cleanItemUrl(raw: String): String {
            return when {
                raw.startsWith(PREFIX_URL) -> raw.removePrefix(PREFIX_URL)
                raw.startsWith(PREFIX_EP_DATA) -> raw.removePrefix(PREFIX_EP_DATA)
                raw.contains('|') -> raw.substringAfter('|')
                else -> raw
            }
        }
    }

    fun clearCache() {
        pluginCache.clear()
        loadErrors.clear()
        unavailableIds.clear()
        PluginManager.plugins.keys.toList().forEach { PluginManager.unloadPlugin(it) }
        pluginDir.listFiles()?.forEach { file ->
            runCatching { file.setWritable(true, false) }
            file.delete()
        }
    }

    companion object {
        private const val TAG = "LEOVONIX_PluginLoader"
        const val PREFIX_URL = "cs3url|"
        const val PREFIX_EP_DATA = "cs3ep|"

        /**
         * True when [url] is a direct media/container endpoint ExoPlayer can open.
         * Intermediate HTML/PHP/ASP embed pages (text/html) are rejected up front so they
         * never reach the player as "unsupported format (Source error)". Extensionless CDN
         * links are kept — sniffStreamKind() in the player confirms their real type.
         */
        fun isLikelyStreamUrl(url: String): Boolean {
            val path = url.substringBefore('?').substringBefore('#').lowercase()
            val webpageExts = listOf(
                ".html", ".htm", ".xhtml", ".shtml", ".php", ".php3", ".php4",
                ".asp", ".aspx", ".jsp", ".jspx", ".cgi", ".pl"
            )
            return webpageExts.none { path.endsWith(it) }
        }

        fun extractorLinkToCandidate(link: ExtractorLink, providerApiName: String? = null): StreamCandidate {
            val kind = when (link.type) {
                ExtractorLinkType.M3U8 -> StreamKind.M3U8
                ExtractorLinkType.DASH -> StreamKind.DASH
                else -> StreamKind.VIDEO
            }
            val drm = (link as? DrmExtractorLink)?.let { d ->
                StreamDrmInfo(
                    uuid = d.uuid.toJavaUuid(),
                    kid = d.kid,
                    key = d.key,
                    kty = d.kty,
                    licenseUrl = d.licenseUrl,
                    keyRequestParameters = d.keyRequestParameters
                )
            }
            val slices = (link as? ExtractorLinkPlayList)?.playlist?.map {
                it.url to it.durationUs
            }.orEmpty()
            val qLabel = Qualities.getStringByInt(link.quality).ifBlank {
                if (link.quality > 0) "${link.quality}p" else ""
            }
            return StreamCandidate(
                url = link.url,
                name = link.name.ifBlank { link.source },
                source = link.source,
                quality = link.quality,
                qualityLabel = qLabel,
                referer = link.referer,
                headers = link.headers,
                kind = kind,
                extractorData = link.extractorData,
                providerApiName = providerApiName ?: link.source,
                drm = drm,
                audioTracks = link.audioTracks.map {
                    AudioTrackCandidate(url = it.url, headers = it.headers.orEmpty())
                },
                playlistSlices = slices
            )
        }

        fun rankCandidates(candidates: List<StreamCandidate>, preferredQuality: String): List<StreamCandidate> {
            val targetP = when {
                preferredQuality.contains("4k", true) || preferredQuality.contains("2160") -> 2160
                preferredQuality.contains("1440") -> 1440
                preferredQuality.contains("1080") -> 1080
                preferredQuality.contains("720") -> 720
                preferredQuality.contains("480") -> 480
                preferredQuality.contains("360") -> 360
                else -> 1080
            }
            return candidates
                .filter { it.playlistSlices.isNotEmpty() || (it.url.isNotBlank() && isLikelyStreamUrl(it.url)) }
                .sortedWith(
                    compareByDescending<StreamCandidate> { c ->
                        if (preferredQuality.equals("Auto", ignoreCase = true)) {
                            c.quality
                        } else if (c.quality == targetP) {
                            10_000 + c.quality
                        } else if (c.quality in 1..targetP) {
                            5_000 + c.quality
                        } else {
                            c.quality
                        }
                    }.thenByDescending { c ->
                        when (c.kind) {
                            StreamKind.M3U8 -> 3
                            StreamKind.DASH -> 2
                            StreamKind.VIDEO -> 1
                        }
                    }
                )
        }
    }
}
