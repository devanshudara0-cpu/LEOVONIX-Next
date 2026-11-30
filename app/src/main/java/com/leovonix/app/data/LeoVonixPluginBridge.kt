package com.leovonix.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap
import java.util.jar.JarFile

class LeoVonixPluginBridge(
    private val context: Context
) {

    private val pluginCache = ConcurrentHashMap<String, WeakReference<LoadedPlugin>>()
    private val pluginDir: File = File(context.cacheDir, "cs3_plugins").apply { mkdirs() }

    interface MainAPI {
        val name: String
        val mainUrl: String
        val supportedTypes: Set<String>
        val hasMainPage: Boolean
        val mainPage: List<MainPageData>

        suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse?
        suspend fun search(query: String): List<SearchResponse>?
        suspend fun search(query: String, page: Int): SearchResponseList?
        suspend fun quickSearch(query: String): List<SearchResponse>?
        suspend fun load(url: String): LoadResponse?
        suspend fun loadLinks(
            data: String,
            isCasting: Boolean,
            subtitleCallback: (SubtitleFile) -> Unit,
            callback: (ExtractorLink) -> Unit
        ): Boolean
        suspend fun getLoadUrl(name: String, id: String): String?
        suspend fun extractorVerifierJob(extractorData: String?)
        fun getVideoInterceptor(extractorLink: ExtractorLink): Any?
    }

    interface ExtractorApi {
        val name: String
        val mainUrl: String
        val requiresReferer: Boolean
        suspend fun getUrl(
            url: String,
            referer: String?,
            subtitleCallback: (SubtitleFile) -> Unit,
            callback: (ExtractorLink) -> Unit
        )
        suspend fun getUrl(url: String, referer: String?): List<ExtractorLink>?
        fun getExtractorUrl(id: String): String
    }

    data class LoadedPlugin(
        val mainAPIs: List<MainAPI>,
        val extractorAPIs: List<ExtractorApi>
    )

    data class MainPageData(
        val name: String,
        val data: String,
        val horizontalImages: Boolean = false
    )

    data class MainPageRequest(
        val name: String,
        val data: String,
        val horizontalImages: Boolean
    )

    data class HomePageResponse(
        val items: List<HomePageList>,
        val hasNext: Boolean = false
    )

    data class HomePageList(
        val name: String,
        val list: List<SearchResponse>,
        val isHorizontalImages: Boolean = false
    )

    data class SearchResponseList(
        val items: List<SearchResponse>,
        val hasNext: Boolean = false
    )

    interface SearchResponse {
        val name: String
        val url: String
        val apiName: String
        var type: String?
        var posterUrl: String?
        var posterHeaders: Map<String, String>?
        var id: Int?
        var quality: Int?
        var score: Double?
    }

    data class MovieSearchResponse(
        override val name: String,
        override val url: String,
        override val apiName: String,
        override var type: String? = "movie",
        override var posterUrl: String? = null,
        var year: Int? = null,
        var dubStatus: Set<String>? = null,
        var otherName: String? = null,
        var episodes: Map<String, Int> = emptyMap(),
        override var id: Int? = null,
        override var quality: Int? = null,
        override var posterHeaders: Map<String, String>? = null,
        override var score: Double? = null
    ) : SearchResponse

    data class TvSeriesSearchResponse(
        override val name: String,
        override val url: String,
        override val apiName: String,
        override var type: String? = "series",
        override var posterUrl: String? = null,
        var year: Int? = null,
        var dubStatus: Set<String>? = null,
        var otherName: String? = null,
        var episodes: Map<String, Int> = emptyMap(),
        override var id: Int? = null,
        override var quality: Int? = null,
        override var posterHeaders: Map<String, String>? = null,
        override var score: Double? = null
    ) : SearchResponse

    data class AnimeSearchResponse(
        override val name: String,
        override val url: String,
        override val apiName: String,
        override var type: String? = "anime",
        override var posterUrl: String? = null,
        var year: Int? = null,
        var dubStatus: Set<String>? = null,
        var otherName: String? = null,
        var episodes: Map<String, Int> = emptyMap(),
        override var id: Int? = null,
        override var quality: Int? = null,
        override var posterHeaders: Map<String, String>? = null,
        override var score: Double? = null
    ) : SearchResponse

    data class TorrentSearchResponse(
        override val name: String,
        override val url: String,
        override val apiName: String,
        override var type: String? = "torrent",
        override var posterUrl: String? = null,
        override var id: Int? = null,
        override var quality: Int? = null,
        override var posterHeaders: Map<String, String>? = null,
        override var score: Double? = null
    ) : SearchResponse

    data class LiveSearchResponse(
        override val name: String,
        override val url: String,
        override val apiName: String,
        override var type: String? = "live",
        override var posterUrl: String? = null,
        override var id: Int? = null,
        override var quality: Int? = null,
        override var posterHeaders: Map<String, String>? = null,
        override var score: Double? = null
    ) : SearchResponse

    data class LoadResponse(
        val name: String,
        val url: String,
        val type: String,
        val posterUrl: String? = null,
        val posterHeaders: Map<String, String>? = null,
        var description: String? = null,
        var releaseDate: String? = null,
        var trailerUrl: String? = null,
        var genres: List<String> = emptyList(),
        var cast: List<String> = emptyList(),
        var director: String? = null,
        var imdbId: String? = null,
        var tmdbId: String? = null,
        var episodes: List<EpisodeData> = emptyList(),
        var related: List<SearchResponse> = emptyList()
    )

    data class EpisodeData(
        val number: Int,
        val name: String,
        val url: String,
        val airDate: String? = null,
        val overview: String? = null
    )

    interface ExtractorLink {
        val source: String
        val name: String
        val url: String
        val referer: String
        val quality: Int
        val headers: Map<String, String>
        val extractorData: String?
        val type: Int
        val audioTracks: List<AudioTrack>
    }

    data class DefaultExtractorLink(
        override val source: String,
        override val name: String,
        override val url: String,
        override val referer: String = "",
        override val quality: Int = 400,
        override val headers: Map<String, String> = emptyMap(),
        override val extractorData: String? = null,
        override val type: Int = 0,
        override val audioTracks: List<AudioTrack> = emptyList()
    ) : ExtractorLink

    data class AudioTrack(
        val lang: String,
        val url: String,
        val label: String? = null
    )

    data class SubtitleFile(
        val lang: String,
        val url: String,
        val headers: Map<String, String>? = null
    )

    enum class Qualities(var value: Int) {
        Unknown(400),
        P144(144),
        P240(240),
        P360(360),
        P480(480),
        P720(720),
        P1080(1080),
        P1440(1440),
        P2160(2160)
    }

    suspend fun loadPlugin(extension: ExtensionInfo): LoadedPlugin? {
        val cacheKey = extension.id
        pluginCache[cacheKey]?.get()?.let { return it }

        return withContext(Dispatchers.IO) {
            try {
                val pluginFile = downloadPlugin(extension)
                val loadedPlugin = loadPluginClass(pluginFile)
                pluginCache[cacheKey] = WeakReference(loadedPlugin)
                loadedPlugin
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    private suspend fun downloadPlugin(extension: ExtensionInfo): File = withContext(Dispatchers.IO) {
        val url = extension.url
            ?: throw IllegalArgumentException("Extension ${extension.id} has no URL")
        val fileName = "${extension.id}.cs3"
        val targetFile = File(pluginDir, fileName)

        if (targetFile.exists() && targetFile.length() > 1000) {
            return@withContext targetFile
        }

        val client = Network.client

        val request = okhttp3.Request.Builder()
            .url(url)
            .header("User-Agent", Network.USER_AGENT)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw RuntimeException("Failed to download plugin: HTTP ${response.code}")
            }
            val body = response.body ?: throw RuntimeException("Empty response body")
            val tempFile = File(pluginDir, "$fileName.tmp")
            tempFile.outputStream().use { out ->
                out.write(body.source().readByteArray())
            }
            if (tempFile.renameTo(targetFile)) {
                return@withContext targetFile
            } else {
                throw RuntimeException("Failed to move plugin file")
            }
        }
    }

    private fun loadPluginClass(pluginFile: File): LoadedPlugin {
        val classLoader = dalvik.system.DexClassLoader(
            pluginFile.absolutePath,
            pluginDir.absolutePath,
            null,
            context.classLoader
        )

        val manifestJson = extractManifest(pluginFile)
        val pluginClassName = manifestJson.optString("pluginClassName")
            ?: throw RuntimeException("No pluginClassName in manifest")

        val pluginClass = classLoader.loadClass(pluginClassName)
        val pluginInstance = pluginClass.getDeclaredConstructor().newInstance()

        val loadMethod = pluginClass.getMethod("load")
        loadMethod.invoke(pluginInstance)

        val mainAPIs = extractMainAPIs(pluginInstance, pluginClass)
        val extractorAPIs = extractExtractorAPIs(pluginInstance, pluginClass)

        return LoadedPlugin(mainAPIs, extractorAPIs)
    }

    private fun extractMainAPIs(pluginInstance: Any, pluginClass: Class<*>): List<MainAPI> {
        val results = mutableListOf<MainAPI>()
        try {
            val providersField = pluginClass.getDeclaredField("providers")
            providersField.isAccessible = true
            val providers = providersField.get(pluginInstance) as? Iterable<*>
            providers?.forEach { provider ->
                if (provider != null) {
                    val mainAPI = createMainAPIWrapper(provider)
                    if (mainAPI != null) results.add(mainAPI)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return results
    }

    private fun extractExtractorAPIs(pluginInstance: Any, pluginClass: Class<*>): List<ExtractorApi> {
        val results = mutableListOf<ExtractorApi>()
        try {
            val extractorsField = pluginClass.getDeclaredField("extractors")
            extractorsField.isAccessible = true
            val extractors = extractorsField.get(pluginInstance) as? Iterable<*>
            extractors?.forEach { extractor ->
                if (extractor != null) {
                    val extractorApi = createExtractorApiWrapper(extractor)
                    if (extractorApi != null) results.add(extractorApi)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return results
    }

    private fun createMainAPIWrapper(provider: Any): MainAPI? {
        try {
            val providerClass = provider.javaClass
            val name = providerClass.getField("name").get(provider) as String
            val mainUrl = providerClass.getField("mainUrl").get(provider) as String
            val supportedTypesField = providerClass.getField("supportedTypes")
            val supportedTypes = (supportedTypesField.get(provider) as? Set<*>)?.map { it.toString() } ?: emptySet()

            val hasMainPageField = providerClass.getField("hasMainPage")
            val hasMainPage = hasMainPageField.getBoolean(provider!!)

            val mainPageField = providerClass.getField("mainPage")
            val mainPage = (mainPageField.get(provider) as? List<*>)?.mapNotNull { item ->
                val itemClass = item?.javaClass ?: return@mapNotNull null
                val itemName = itemClass.getField("name").get(item) as? String ?: return@mapNotNull null
                val itemData = itemClass.getField("data").get(item) as? String ?: return@mapNotNull null
                val itemHorizontal = itemClass.getField("horizontalImages").getBoolean(item)
                MainPageData(itemName, itemData, itemHorizontal)
            } ?: emptyList()

            return object : MainAPI {
                override val name: String = name
                override val mainUrl: String = mainUrl
                override val supportedTypes: Set<String> = supportedTypes.toSet()
                override val hasMainPage: Boolean = hasMainPage
                override val mainPage: List<MainPageData> = mainPage

                override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse? {
                    return runCatching {
                        val method = providerClass.getMethod("getMainPage", Int::class.java, MainPageRequest::class.java)
                        val result = method.invoke(provider, page, request)
                        parseHomePageResponse(result)
                    }.getOrNull()
                }

                override suspend fun search(query: String): List<SearchResponse>? {
                    return runCatching {
                        val method = providerClass.getMethod("search", String::class.java)
                        val result = method.invoke(provider, query)
                        parseSearchResponseList(result)
                    }.getOrNull()
                }

                override suspend fun search(query: String, page: Int): SearchResponseList? {
                    return runCatching {
                        val method = providerClass.getMethod("search", String::class.java, Int::class.java)
                        val result = method.invoke(provider, query, page)
                        parseSearchResponseListPaged(result)
                    }.getOrNull()
                }

                override suspend fun quickSearch(query: String): List<SearchResponse>? {
                    return runCatching {
                        val method = providerClass.getMethod("quickSearch", String::class.java)
                        val result = method.invoke(provider, query)
                        parseSearchResponseList(result)
                    }.getOrNull()
                }

                override suspend fun load(url: String): LoadResponse? {
                    return runCatching {
                        val method = providerClass.getMethod("load", String::class.java)
                        val result = method.invoke(provider, url)
                        parseLoadResponse(result)
                    }.getOrNull()
                }

                override suspend fun loadLinks(
                    data: String,
                    isCasting: Boolean,
                    subtitleCallback: (SubtitleFile) -> Unit,
                    callback: (ExtractorLink) -> Unit
                ): Boolean {
                    return runCatching {
                        val method = providerClass.getMethod(
                            "loadLinks",
                            String::class.java,
                            Boolean::class.java,
                            kotlin.Function1::class.java,
                            kotlin.Function1::class.java
                        )
                        val result = method.invoke(provider, data, isCasting, subtitleCallback, callback)
                        result as? Boolean ?: false
                    }.getOrDefault(false)
                }

                override suspend fun getLoadUrl(name: String, id: String): String? {
                    return runCatching {
                        val method = providerClass.getMethod("getLoadUrl", String::class.java, String::class.java)
                        val result = method.invoke(provider, name, id)
                        result as? String
                    }.getOrNull()
                }

                override suspend fun extractorVerifierJob(extractorData: String?) {
                    runCatching {
                        val method = providerClass.getMethod("extractorVerifierJob", String::class.java)
                        method.invoke(provider, extractorData)
                    }
                }

                override fun getVideoInterceptor(extractorLink: ExtractorLink): Any? {
                    return runCatching {
                        val method = providerClass.getMethod("getVideoInterceptor", ExtractorLink::class.java)
                        method.invoke(provider, extractorLink)
                    }.getOrNull()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    private fun createExtractorApiWrapper(extractor: Any): ExtractorApi? {
        try {
            val extractorClass = extractor.javaClass
            val name = extractorClass.getField("name").get(extractor) as String
            val mainUrl = extractorClass.getField("mainUrl").get(extractor) as String
            val requiresRefererField = extractorClass.getField("requiresReferer")
            val requiresReferer = requiresRefererField.getBoolean(extractor)

            return object : ExtractorApi {
                override val name: String = name
                override val mainUrl: String = mainUrl
                override val requiresReferer: Boolean = requiresReferer

                override suspend fun getUrl(
                    url: String,
                    referer: String?,
                    subtitleCallback: (SubtitleFile) -> Unit,
                    callback: (ExtractorLink) -> Unit
                ) {
                    runCatching {
                        val method = extractorClass.getMethod(
                            "getUrl",
                            String::class.java,
                            String::class.java,
                            kotlin.Function1::class.java,
                            kotlin.Function1::class.java
                        )
                        method.invoke(extractor, url, referer.orEmpty(), subtitleCallback, callback)
                    }
                }

                override suspend fun getUrl(url: String, referer: String?): List<ExtractorLink>? {
                    return runCatching {
                        val method = extractorClass.getMethod("getUrl", String::class.java, String::class.java)
                        val result = method.invoke(extractor, url, referer.orEmpty())
                        parseExtractorLinks(result)
                    }.getOrNull()
                }

                override fun getExtractorUrl(id: String): String {
                    return runCatching {
                        val method = extractorClass.getMethod("getExtractorUrl", String::class.java)
                        val result = method.invoke(extractor, id)
                        result as? String ?: id
                    }.getOrDefault(id)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    private fun parseHomePageResponse(obj: Any?): HomePageResponse? {
        return try {
            if (obj == null) return null
            val json = obj as String
            val jobj = org.json.JSONObject(json)
            val items = mutableListOf<HomePageList>()
            val itemsArray = jobj.optJSONArray("items") ?: org.json.JSONArray()
            for (i in 0 until itemsArray.length()) {
                val item = itemsArray.optJSONObject(i) ?: continue
                val name = item.optString("name")
                val listArray = item.optJSONArray("list") ?: org.json.JSONArray()
                val list = mutableListOf<SearchResponse>()
                for (j in 0 until listArray.length()) {
                    val s = listArray.optJSONObject(j) ?: continue
                    list.add(parseSearchResponse(s))
                }
                val horizontal = item.optBoolean("isHorizontalImages", false)
                items.add(HomePageList(name, list, horizontal))
            }
            val hasNext = jobj.optBoolean("hasNext", false)
            HomePageResponse(items, hasNext)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun parseSearchResponseList(obj: Any?): List<SearchResponse>? {
        return try {
            if (obj == null) return emptyList()
            val json = obj as String
            val array = org.json.JSONArray(json)
            val results = mutableListOf<SearchResponse>()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                results.add(parseSearchResponse(item))
            }
            results
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    private fun parseSearchResponseListPaged(obj: Any?): SearchResponseList? {
        return try {
            if (obj == null) return SearchResponseList(emptyList(), false)
            val json = obj as String
            val jobj = org.json.JSONObject(json)
            val itemsArray = jobj.optJSONArray("items") ?: org.json.JSONArray()
            val results = mutableListOf<SearchResponse>()
            for (i in 0 until itemsArray.length()) {
                val item = itemsArray.optJSONObject(i) ?: continue
                results.add(parseSearchResponse(item))
            }
            val hasNext = jobj.optBoolean("hasNext", false)
            SearchResponseList(results, hasNext)
        } catch (e: Exception) {
            e.printStackTrace()
            SearchResponseList(emptyList(), false)
        }
    }

    private fun parseSearchResponse(obj: org.json.JSONObject): SearchResponse {
        val name = obj.optString("name")
        val url = obj.optString("url")
        val apiName = obj.optString("apiName")
        val type = obj.optString("type").takeIf { it.isNotBlank() }
        val posterUrl = obj.optString("posterUrl").takeIf { it.isNotBlank() }
        val posterHeaders = parseHeaders(obj.optJSONObject("posterHeaders"))
        val id = obj.optInt("id", 0).takeIf { it > 0 }
        val quality = obj.optInt("quality", 0).takeIf { it > 0 }
        val score = obj.optDouble("score", 0.0).takeIf { it > 0.0 }

        return when (type) {
            "movie" -> MovieSearchResponse(name, url, apiName, type, posterUrl,
                year = obj.optInt("year", 0).takeIf { it > 0 },
                dubStatus = parseStringSet(obj.optJSONArray("dubStatus")),
                otherName = obj.optString("otherName").takeIf { it.isNotBlank() },
                episodes = parseEpisodeMap(obj.optJSONObject("episodes")),
                id = id, quality = quality, posterHeaders = posterHeaders, score = score)
            "series", "tv" -> TvSeriesSearchResponse(name, url, apiName, type, posterUrl,
                year = obj.optInt("year", 0).takeIf { it > 0 },
                dubStatus = parseStringSet(obj.optJSONArray("dubStatus")),
                otherName = obj.optString("otherName").takeIf { it.isNotBlank() },
                episodes = parseEpisodeMap(obj.optJSONObject("episodes")),
                id = id, quality = quality, posterHeaders = posterHeaders, score = score)
            "anime" -> AnimeSearchResponse(name, url, apiName, type, posterUrl,
                year = obj.optInt("year", 0).takeIf { it > 0 },
                dubStatus = parseStringSet(obj.optJSONArray("dubStatus")),
                otherName = obj.optString("otherName").takeIf { it.isNotBlank() },
                episodes = parseEpisodeMap(obj.optJSONObject("episodes")),
                id = id, quality = quality, posterHeaders = posterHeaders, score = score)
            "torrent" -> TorrentSearchResponse(name, url, apiName, type, posterUrl,
                id = id, quality = quality, posterHeaders = posterHeaders, score = score)
            "live" -> LiveSearchResponse(name, url, apiName, type, posterUrl,
                id = id, quality = quality, posterHeaders = posterHeaders, score = score)
            else -> MovieSearchResponse(name, url, apiName, type, posterUrl,
                id = id, quality = quality, posterHeaders = posterHeaders, score = score)
        }
    }

    private fun parseStringSet(arr: org.json.JSONArray?): Set<String>? {
        return arr?.let { jsonArray ->
            mutableSetOf<String>().apply {
                for (i in 0 until jsonArray.length()) {
                    val s = jsonArray.optString(i)
                    if (s.isNotBlank()) add(s)
                }
            }.takeIf { it.isNotEmpty() }
        }
    }

    private fun parseEpisodeMap(obj: org.json.JSONObject?): Map<String, Int> {
        return obj?.let { jsonObj ->
            mutableMapOf<String, Int>().apply {
                val keys = mutableListOf<String>()
                val iter = jsonObj.keys()
                while (iter.hasNext()) {
                    keys.add(iter.next())
                }
                keys.forEach { key ->
                    val value = jsonObj.optInt(key, 0)
                    if (value > 0) put(key, value)
                }
            }.takeIf { it.isNotEmpty() }
        } ?: emptyMap()
    }

    private fun parseHeaders(obj: org.json.JSONObject?): Map<String, String> {
        return obj?.let { jsonObj ->
            mutableMapOf<String, String>().apply {
                val keys = mutableListOf<String>()
                val iter = jsonObj.keys()
                while (iter.hasNext()) {
                    keys.add(iter.next())
                }
                keys.forEach { key ->
                    val value = jsonObj.optString(key)
                    if (value.isNotBlank()) put(key, value)
                }
            }
        } ?: emptyMap()
    }

    private fun parseLoadResponse(obj: Any?): LoadResponse? {
        return try {
            if (obj == null) return null
            val json = obj as String
            val jobj = org.json.JSONObject(json)
            val name = jobj.optString("name")
            val url = jobj.optString("url")
            val type = jobj.optString("type")
            val posterUrl = jobj.optString("posterUrl").takeIf { it.isNotBlank() }
            val posterHeaders = parseHeaders(jobj.optJSONObject("posterHeaders"))
            val description = jobj.optString("description").takeIf { it.isNotBlank() }
            val releaseDate = jobj.optString("releaseDate").takeIf { it.isNotBlank() }
            val trailerUrl = jobj.optString("trailerUrl").takeIf { it.isNotBlank() }
            val genres = parseStringList(jobj.optJSONArray("genres"))
            val cast = parseStringList(jobj.optJSONArray("cast"))
            val director = jobj.optString("director").takeIf { it.isNotBlank() }
            val imdbId = jobj.optString("imdbId").takeIf { it.isNotBlank() }
            val tmdbId = jobj.optString("tmdbId").takeIf { it.isNotBlank() }
            val episodes = parseEpisodes(jobj.optJSONArray("episodes"))
            val related = parseRelated(jobj.optJSONArray("related"))

            LoadResponse(name, url, type, posterUrl, posterHeaders, description,
                releaseDate, trailerUrl, genres, cast, director, imdbId, tmdbId, episodes, related)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun parseStringList(arr: org.json.JSONArray?): List<String> {
        return arr?.let { jsonArray ->
            mutableListOf<String>().apply {
                for (i in 0 until jsonArray.length()) {
                    val s = jsonArray.optString(i)
                    if (s.isNotBlank()) add(s)
                }
            }
        } ?: emptyList()
    }

    private fun parseEpisodes(arr: org.json.JSONArray?): List<EpisodeData> {
        return arr?.let { jsonArray ->
            mutableListOf<EpisodeData>().apply {
                for (i in 0 until jsonArray.length()) {
                    val ep = jsonArray.optJSONObject(i) ?: continue
                    val number = ep.optInt("number", 1)
                    val name = ep.optString("name").takeIf { it.isNotBlank() } ?: "Episode $number"
                    val url = ep.optString("url").takeIf { it.isNotBlank() } ?: ""
                    val airDate = ep.optString("airDate").takeIf { it.isNotBlank() }
                    val overview = ep.optString("overview").takeIf { it.isNotBlank() }
                    add(EpisodeData(number, name, url, airDate, overview))
                }
            }
        } ?: emptyList()
    }

    private fun parseRelated(arr: org.json.JSONArray?): List<SearchResponse> {
        return arr?.let { jsonArray ->
            mutableListOf<SearchResponse>().apply {
                for (i in 0 until jsonArray.length()) {
                    val item = jsonArray.optJSONObject(i) ?: continue
                    add(parseSearchResponse(item))
                }
            }
        } ?: emptyList()
    }

    private fun parseExtractorLinks(obj: Any?): List<ExtractorLink>? {
        return try {
            if (obj == null) return emptyList()
            val json = obj as String
            val array = org.json.JSONArray(json)
            val results = mutableListOf<ExtractorLink>()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                results.add(parseExtractorLink(item))
            }
            results
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    private fun parseExtractorLink(obj: org.json.JSONObject): ExtractorLink {
        val source = obj.optString("source")
        val name = obj.optString("name")
        val url = obj.optString("url")
        val referer = obj.optString("referer")
        val quality = obj.optInt("quality", 400)
        val headers = parseHeaders(obj.optJSONObject("headers"))
        val extractorData = obj.optString("extractorData").takeIf { it.isNotBlank() }
        val type = obj.optInt("type", 0)
        val audioTracks = parseAudioTracks(obj.optJSONArray("audioTracks"))

        return DefaultExtractorLink(source, name, url, referer, quality, headers, extractorData, type, audioTracks)
    }

    private fun parseAudioTracks(arr: org.json.JSONArray?): List<AudioTrack> {
        return arr?.let { jsonArray ->
            mutableListOf<AudioTrack>().apply {
                for (i in 0 until jsonArray.length()) {
                    val track = jsonArray.optJSONObject(i) ?: continue
                    val lang = track.optString("lang")
                    val url = track.optString("url")
                    val label = track.optString("label").takeIf { it.isNotBlank() }
                    if (lang.isNotBlank() && url.isNotBlank()) {
                        add(AudioTrack(lang, url, label))
                    }
                }
            }
        } ?: emptyList()
    }

    private fun extractManifest(pluginFile: File): org.json.JSONObject {
        val jarFile = JarFile(pluginFile)
        val entry = jarFile.getEntry("manifest.json")
            ?: throw RuntimeException("manifest.json not found in ${pluginFile.name}")
        val inputStream = jarFile.getInputStream(entry)
        val json = inputStream.readBytes().decodeToString()
        jarFile.close()
        return org.json.JSONObject(json)
    }

    companion object {
        fun parseSearchResponseToMeta(sr: SearchResponse): PluginLoader.PluginMeta {
            val year = when (sr) {
                is MovieSearchResponse -> sr.year
                is TvSeriesSearchResponse -> sr.year
                is AnimeSearchResponse -> sr.year
                else -> null
            }
            return PluginLoader.PluginMeta(
                id = sr.url,
                type = sr.type?.takeIf { it.isNotBlank() } ?: "movie",
                name = sr.name,
                poster = sr.posterUrl,
                background = sr.posterUrl,
                genres = emptyList(),
                releaseInfo = year?.toString(),
                imdbRating = sr.score ?: 0.0,
                runtime = null,
                description = sr.name
            )
        }
    }
}