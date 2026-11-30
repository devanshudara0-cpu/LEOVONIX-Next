package com.leovonix.app.data

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.OnLifecycleEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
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

class PluginLoader(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) : LifecycleObserver {

    private val pluginCache = ConcurrentHashMap<String, WeakReference<Any>>()
    private val loadJobs = ConcurrentHashMap<String, Job>()
    private val pluginDir: File = File(context.cacheDir, "plugins").apply { mkdirs() }

    interface PluginApi {
        fun getManifest(): PluginManifest
        fun getCatalog(type: String, id: String, extras: Map<String, String>?): PluginCatalogResult
        fun search(query: String, type: String?): PluginSearchResult
        fun getStreams(type: String, id: String): PluginStreamsResult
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
        pluginCache[cacheKey]?.get()?.let { return it as PluginApi }

        val existingJob = loadJobs[cacheKey]
        if (existingJob != null && existingJob.isActive) {
            try {
                existingJob.join()
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
            }
            return pluginCache[cacheKey]?.get() as PluginApi?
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
                loadJobs[cacheKey] = kotlinx.coroutines.Job() // placeholder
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

    private fun loadPluginClass(pluginFile: File, extension: ExtensionInfo): PluginApi {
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

        return object : PluginApi {
            override fun getManifest(): PluginManifest {
                val manifestMethod = pluginClass.getMethod("getManifest")
                val result = manifestMethod.invoke(pluginInstance)
                return parseManifest(result as String)
            }

            override fun getCatalog(type: String, id: String, extras: Map<String, String>?): PluginCatalogResult {
                val method = pluginClass.getMethod("getCatalog", String::class.java, String::class.java, Map::class.java)
                val result = method.invoke(pluginInstance, type, id, extras ?: emptyMap<String, String>())
                return parseCatalogResult(result as String)
            }

            override fun search(query: String, type: String?): PluginSearchResult {
                val method = pluginClass.getMethod("search", String::class.java, String::class.java)
                val result = method.invoke(pluginInstance, query, type ?: "")
                return parseSearchResult(result as String)
            }

            override fun getStreams(type: String, id: String): PluginStreamsResult {
                val method = pluginClass.getMethod("getStreams", String::class.java, String::class.java)
                val result = method.invoke(pluginInstance, type, id)
                return parseStreamsResult(result as String)
            }
        }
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

    private fun parseManifest(json: String): PluginManifest {
        val obj = org.json.JSONObject(json)
        val catalogs = mutableListOf<PluginCatalog>()
        val catalogsArray = obj.optJSONArray("catalogs") ?: org.json.JSONArray()
        for (i in 0 until catalogsArray.length()) {
            val c = catalogsArray.optJSONObject(i) ?: continue
            val extras = mutableListOf<String>()
            val extrasArray = c.optJSONArray("extra") ?: org.json.JSONArray()
            for (j in 0 until extrasArray.length()) {
                val e = extrasArray.optJSONObject(j) ?: continue
                e.optString("name").takeIf { it.isNotBlank() }?.let(extras::add)
            }
            catalogs += PluginCatalog(
                type = c.optString("type"),
                id = c.optString("id"),
                name = c.optString("name", c.optString("id")),
                extras = extras
            )
        }
        return PluginManifest(
            name = obj.optString("name", "Unknown"),
            version = obj.optInt("version", 1),
            types = obj.optJSONArray("types")?.let { arr ->
                (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
            } ?: emptyList(),
            catalogs = catalogs
        )
    }

    private fun parseCatalogResult(json: String): PluginCatalogResult {
        val obj = org.json.JSONObject(json)
        val metas = mutableListOf<PluginMeta>()
        val metasArray = obj.optJSONArray("metas") ?: org.json.JSONArray()
        for (i in 0 until metasArray.length()) {
            val m = metasArray.optJSONObject(i) ?: continue
            metas += PluginMeta(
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
        return PluginCatalogResult(metas = metas, nextPage = obj.optString("nextPage").takeIf { it.isNotBlank() })
    }

    private fun parseSearchResult(json: String): PluginSearchResult {
        val obj = org.json.JSONObject(json)
        val metas = mutableListOf<PluginMeta>()
        val metasArray = obj.optJSONArray("metas") ?: org.json.JSONArray()
        for (i in 0 until metasArray.length()) {
            val m = metasArray.optJSONObject(i) ?: continue
            metas += PluginMeta(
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
        return PluginSearchResult(metas = metas)
    }

    private fun parseStreamsResult(json: String): PluginStreamsResult {
        val obj = org.json.JSONObject(json)
        val streams = mutableListOf<PluginStream>()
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
            streams += PluginStream(
                url = s.optString("url"),
                name = s.optString("name").takeIf { it.isNotBlank() },
                quality = s.optString("quality").takeIf { it.isNotBlank() },
                behaviorHints = behaviorHints
            )
        }
        return PluginStreamsResult(streams = streams)
    }

    fun clearCache() {
        pluginCache.clear()
        pluginDir.listFiles()?.forEach { it.delete() }
    }
}