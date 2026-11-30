package com.leovonix.app.data

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.OnLifecycleEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.ByteString
import okio.Okio
import java.io.File
import java.io.FileOutputStream
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.jar.JarFile

// Top-level parsing functions
fun parsePluginManifest(json: String): PluginLoader.PluginManifest {
    return runCatching {
        val obj = org.json.JSONObject(json)
        val catalogs = mutableListOf<PluginLoader.PluginCatalog>()
        val catalogsArray = obj.optJSONArray("catalogs") ?: org.json.JSONArray()
        for (i in 0 until catalogsArray.length()) {
            val c = catalogsArray.optJSONObject(i) ?: continue
            val extras = mutableListOf<String>()
            val extrasArray = c.optJSONArray("extra") ?: org.json.JSONArray()
            for (j in 0 until extrasArray.length()) {
                val e = extrasArray.optJSONObject(j) ?: continue
                e.optString("name").takeIf { it.isNotBlank() }?.let(extras::add)
            }
            catalogs += PluginLoader.PluginCatalog(
                type = c.optString("type"),
                id = c.optString("id"),
                name = c.optString("name", c.optString("id")),
                extras = extras
            )
        }
        PluginLoader.PluginManifest(
            name = obj.optString("name", "Unknown"),
            version = obj.optInt("version", 1),
            types = obj.optJSONArray("types")?.let { arr ->
                (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
            } ?: emptyList(),
            catalogs = catalogs
        )
    }.getOrDefault(PluginLoader.PluginManifest("Unknown", 1, emptyList(), emptyList()))
}

fun parsePluginCatalogResult(json: String): PluginLoader.PluginCatalogResult {
    return runCatching {
        val obj = org.json.JSONObject(json)
        val metas = mutableListOf<PluginLoader.PluginMeta>()
        val metasArray = obj.optJSONArray("metas") ?: org.json.JSONArray()
        for (i in 0 until metasArray.length()) {
            val m = metasArray.optJSONObject(i) ?: continue
            metas += PluginLoader.PluginMeta(
                id = m.optString("id"),
                type = m.optString("type"),
                name = m.optString("name"),
                poster = m.optString("poster").takeIf { it.isNotBlank() },
                background = m.optString("background").takeIf { it.isNotBlank() },
                genres = m.optJSONArray("genres")?.let { arr ->
                    (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
                } ?: emptyList(),
                releaseInfo = m.optString("releaseInfo").takeIf { it.isNotBlank() },
                imdbRating = m.optDouble("imdbRating", 0.0),
                runtime = m.optString("runtime").takeIf { it.isNotBlank() },
                description = m.optString("description").takeIf { it.isNotBlank() }
            )
        }
        PluginLoader.PluginCatalogResult(metas = metas, nextPage = obj.optString("nextPage").takeIf { it.isNotBlank() })
    }.getOrDefault(PluginLoader.PluginCatalogResult(emptyList()))
}

fun parsePluginSearchResult(json: String): PluginLoader.PluginSearchResult {
    return runCatching {
        val obj = org.json.JSONObject(json)
        val metas = mutableListOf<PluginLoader.PluginMeta>()
        val metasArray = obj.optJSONArray("metas") ?: org.json.JSONArray()
        for (i in 0 until metasArray.length()) {
            val m = metasArray.optJSONObject(i) ?: continue
            metas += PluginLoader.PluginMeta(
                id = m.optString("id"),
                type = m.optString("type"),
                name = m.optString("name"),
                poster = m.optString("poster").takeIf { it.isNotBlank() },
                background = m.optString("background").takeIf { it.isNotBlank() },
                genres = m.optJSONArray("genres")?.let { arr ->
                    (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
                } ?: emptyList(),
                releaseInfo = m.optString("releaseInfo").takeIf { it.isNotBlank() },
                imdbRating = m.optDouble("imdbRating", 0.0),
                runtime = m.optString("runtime").takeIf { it.isNotBlank() },
                description = m.optString("description").takeIf { it.isNotBlank() }
            )
        }
        PluginLoader.PluginSearchResult(metas = metas)
    }.getOrDefault(PluginLoader.PluginSearchResult(emptyList()))
}

fun parsePluginStreamsResult(json: String): PluginLoader.PluginStreamsResult {
    return runCatching {
        val obj = org.json.JSONObject(json)
        val streams = mutableListOf<PluginLoader.PluginStream>()
        val streamsArray = obj.optJSONArray("streams") ?: org.json.JSONArray()
        for (i in 0 until streamsArray.length()) {
            val s = streamsArray.optJSONObject(i) ?: continue
            val behaviorHints = s.optJSONObject("behaviorHints")?.let { hintsObj ->
                mutableMapOf<String, Any>().apply {
                    val keys = mutableListOf<String>()
                    val iter = hintsObj.keys()
                    while (iter.hasNext()) {
                        keys.add(iter.next())
                    }
                    keys.forEach { name ->
                        put(name, hintsObj.opt(name))
                    }
                }
            }
            streams += PluginLoader.PluginStream(
                url = s.optString("url"),
                name = s.optString("name").takeIf { it.isNotBlank() },
                quality = s.optString("quality").takeIf { it.isNotBlank() },
                behaviorHints = behaviorHints
            )
        }
        PluginLoader.PluginStreamsResult(streams = streams)
    }.getOrDefault(PluginLoader.PluginStreamsResult(emptyList()))
}

fun extractPluginManifest(pluginFile: File): org.json.JSONObject {
    return runCatching {
        val jarFile = JarFile(pluginFile)
        val entry = jarFile.getEntry("manifest.json")
            ?: throw RuntimeException("manifest.json not found in ${pluginFile.name}")
        val inputStream = jarFile.getInputStream(entry)
        val json = inputStream.readBytes().decodeToString()
        jarFile.close()
        org.json.JSONObject(json)
    }.getOrDefault(org.json.JSONObject().apply {
        put("name", "Unknown")
        put("version", 1)
    })
}

class PluginLoader(
    val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) : LifecycleObserver {

    private val pluginCache = ConcurrentHashMap<String, WeakReference<PluginApi>>()
    private val loadJobs = ConcurrentHashMap<String, Job>()
    private val pluginDir: File = File(context.cacheDir, "plugins").apply { mkdirs() }
    private val leoVonixBridge = LeoVonixPluginBridge(context)

    interface PluginApi {
        suspend fun getManifest(): PluginManifest
        suspend fun getCatalog(type: String, id: String, extras: Map<String, String>?): PluginCatalogResult
        suspend fun search(query: String, type: String?): PluginSearchResult
        suspend fun getStreams(type: String, id: String): PluginStreamsResult
    }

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
        val description: String? = null
    )

    data class PluginSearchResult(
        val metas: List<PluginMeta>
    )

    data class PluginStreamsResult(
        val streams: List<PluginStream>
    )

    data class PluginStream(
        val url: String,
        val name: String? = null,
        val quality: String? = null,
        val behaviorHints: Map<String, Any>? = null
    )

    @OnLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    fun cleanup() {
        loadJobs.values.forEach { it.cancel() }
        pluginCache.clear()
    }

    suspend fun loadPlugin(extension: ExtensionInfo): PluginApi? {
        val cacheKey = extension.id
        pluginCache[cacheKey]?.get()?.let { return it }

        val existingJob = loadJobs[cacheKey]
        if (existingJob != null && existingJob.isActive) {
            try {
                existingJob.join()
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
            }
            return pluginCache[cacheKey]?.get()
        }

        return withContext(Dispatchers.IO) {
            try {
                val pluginFile = downloadPlugin(extension)
                val plugin = loadPluginClass(pluginFile, extension)
                pluginCache[cacheKey] = WeakReference(plugin)
                plugin
            } catch (e: Exception) {
                e.printStackTrace()
                null
            } finally {
                loadJobs.remove(cacheKey)
            }
        }.also { plugin ->
            if (plugin != null) {
                loadJobs[cacheKey] = kotlinx.coroutines.Job()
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

        val request = Request.Builder()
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

    private suspend fun loadPluginClass(pluginFile: File, extension: ExtensionInfo): PluginApi {
        val classLoader = dalvik.system.DexClassLoader(
            pluginFile.absolutePath,
            pluginDir.absolutePath,
            null,
            context.classLoader
        )

        val manifestJson = extractPluginManifest(pluginFile)
        val pluginClassName = manifestJson.optString("pluginClassName")
            ?: throw RuntimeException("No pluginClassName in manifest")

        val pluginClass = classLoader.loadClass(pluginClassName)
        val pluginInstance = pluginClass.getDeclaredConstructor().newInstance()

        val loadedPlugin = leoVonixBridge.loadPlugin(extension)
        if (loadedPlugin != null && loadedPlugin.mainAPIs.isNotEmpty()) {
            return LeoVonixPluginAdapter(loadedPlugin.mainAPIs.first(), extension)
        }

        return LegacyPluginAdapter(pluginClass, pluginInstance)
    }

    private inner class LegacyPluginAdapter(
        private val pluginClass: Class<*>,
        private val pluginInstance: Any
    ) : PluginApi {

        override suspend fun getManifest(): PluginManifest = runCatching {
            val manifestMethod = pluginClass.getMethod("getManifest")
            val result = manifestMethod.invoke(pluginInstance)
            parsePluginManifest(result as String)
        }.getOrDefault(PluginManifest("Unknown", 1, emptyList(), emptyList()))

        override suspend fun getCatalog(type: String, id: String, extras: Map<String, String>?): PluginCatalogResult = runCatching {
            val method = pluginClass.getMethod("getCatalog", String::class.java, String::class.java, Map::class.java)
            val result = method.invoke(pluginInstance, type, id, extras ?: emptyMap<String, String>())
            parsePluginCatalogResult(result as String)
        }.getOrDefault(PluginCatalogResult(emptyList()))

        override suspend fun search(query: String, type: String?): PluginSearchResult = runCatching {
            val method = pluginClass.getMethod("search", String::class.java, String::class.java)
            val result = method.invoke(pluginInstance, query, type ?: "")
            parsePluginSearchResult(result as String)
        }.getOrDefault(PluginSearchResult(emptyList()))

        override suspend fun getStreams(type: String, id: String): PluginStreamsResult = runCatching {
            val method = pluginClass.getMethod("getStreams", String::class.java, String::class.java)
            val result = method.invoke(pluginInstance, type, id)
            parsePluginStreamsResult(result as String)
        }.getOrDefault(PluginStreamsResult(emptyList()))
    }

    private inner class LeoVonixPluginAdapter(
        private val mainAPI: LeoVonixPluginBridge.MainAPI,
        private val extension: ExtensionInfo
    ) : PluginApi {

        override suspend fun getManifest(): PluginManifest {
            return PluginManifest(
                name = mainAPI.name,
                version = 1,
                types = mainAPI.supportedTypes.toList(),
                catalogs = mainAPI.mainPage.map { page ->
                    PluginCatalog(
                        type = page.name,
                        id = page.data,
                        name = page.name,
                        extras = emptyList()
                    )
                }
            )
        }

        override suspend fun getCatalog(type: String, id: String, extras: Map<String, String>?): PluginCatalogResult {
            val request = LeoVonixPluginBridge.MainPageRequest(
                name = type,
                data = id,
                horizontalImages = false
            )
            val response = mainAPI.getMainPage(1, request)
            val metas = response?.items?.flatMap { it.list }?.map { sr ->
                LeoVonixPluginBridge.parseSearchResponseToMeta(sr)
            } ?: emptyList()
            return PluginCatalogResult(metas = metas)
        }

        override suspend fun search(query: String, type: String?): PluginSearchResult {
            val results = mainAPI.search(query)
            val metas = results?.map { sr ->
                LeoVonixPluginBridge.parseSearchResponseToMeta(sr)
            } ?: emptyList()
            return PluginSearchResult(metas = metas)
        }

        override suspend fun getStreams(type: String, id: String): PluginStreamsResult {
            // LeoVonix plugins use loadLinks with callbacks which is complex to implement via reflection
            // For now, return empty streams - stream resolution will be handled by fallback scrapers
            return PluginStreamsResult(streams = emptyList())
        }
    }

    fun clearCache() {
        pluginCache.clear()
        pluginDir.listFiles()?.forEach { it.delete() }
    }
}
