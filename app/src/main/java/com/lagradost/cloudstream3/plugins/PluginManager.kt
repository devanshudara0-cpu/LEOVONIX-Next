package com.lagradost.cloudstream3.plugins

import android.content.Context
import android.content.res.AssetManager
import android.content.res.Resources
import android.util.Log
import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.APIHolder.removePluginMapping
import com.lagradost.cloudstream3.MainActivity.Companion.afterPluginsLoadedEvent
import com.lagradost.cloudstream3.utils.AppUtils.parseJson
import com.lagradost.cloudstream3.utils.extractorApis
import dalvik.system.PathClassLoader
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File
import java.io.InputStreamReader
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class PluginData(
    @JsonProperty("internalName") @SerialName("internalName") val internalName: String,
    @JsonProperty("url") @SerialName("url") val url: String?,
    @JsonProperty("isOnline") @SerialName("isOnline") val isOnline: Boolean,
    @JsonProperty("filePath") @SerialName("filePath") val filePath: String,
    @JsonProperty("version") @SerialName("version") val version: Int,
)

data class LoadedPluginRecord(
    val data: PluginData,
    val instance: BasePlugin,
    val classLoader: PathClassLoader,
    val manifest: BasePlugin.Manifest,
    val registeredApis: List<com.lagradost.cloudstream3.MainAPI>,
    val registeredExtractors: List<com.lagradost.cloudstream3.utils.ExtractorApi>,
)

object PluginManager {
    val lock = Mutex()
    const val TAG = "PluginManager"

    @Volatile
    var currentlyLoading: String? = null

    val plugins: ConcurrentHashMap<String, LoadedPluginRecord> = ConcurrentHashMap()

    fun getPluginsOnline(): Array<PluginData> =
        plugins.values.map { it.data }.toTypedArray()

    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    suspend fun loadSinglePlugin(
        context: Context,
        file: File,
        internalName: String = file.nameWithoutExtension,
        url: String? = null,
        expectedSha256: String? = null,
    ): LoadedPluginRecord? = lock.withLock {
        val canonicalPath = file.absolutePath
        plugins[canonicalPath]?.let { return@withLock it }

        currentlyLoading = file.name
        try {
            if (!file.exists() || file.length() < 64L) {
                Log.w(TAG, "Plugin file missing or empty: $canonicalPath")
                return@withLock null
            }

            if (!expectedSha256.isNullOrBlank() &&
                !expectedSha256.contains("placeholder", ignoreCase = true) &&
                expectedSha256.length == 64
            ) {
                val actual = sha256Hex(file)
                if (!actual.equals(expectedSha256, ignoreCase = true)) {
                    Log.e(TAG, "SHA-256 mismatch for ${file.name}: expected $expectedSha256, got $actual")
                    return@withLock null
                }
            }

            // Android 14+ requires dynamically loaded DEX/APK/ZIP archives to be non-writable
            runCatching { file.setReadOnly() }

            val loader = PathClassLoader(canonicalPath, context.classLoader)
            val manifest: BasePlugin.Manifest = loader.getResourceAsStream("manifest.json")?.use { stream ->
                InputStreamReader(stream).use { reader ->
                    parseJson<BasePlugin.Manifest>(reader.readText())
                }
            } ?: run {
                Log.w(TAG, "No manifest.json in ${file.name}")
                return@withLock null
            }

            val pluginClassName = manifest.pluginClassName?.takeIf { it.isNotBlank() } ?: run {
                Log.w(TAG, "manifest.json missing pluginClassName in ${file.name}")
                return@withLock null
            }

            val loadedClass = loader.loadClass(pluginClassName)
            val pluginInstance = loadedClass.getDeclaredConstructor().newInstance() as? BasePlugin
                ?: throw IllegalStateException("$pluginClassName does not extend BasePlugin")

            pluginInstance.filename = canonicalPath

            if (manifest.requiresResources && pluginInstance is Plugin) {
                runCatching {
                    val assets = AssetManager::class.java.getDeclaredConstructor().newInstance()
                    val addAssetPath = AssetManager::class.java.getMethod("addAssetPath", String::class.java)
                    addAssetPath.invoke(assets, canonicalPath)
                    @Suppress("DEPRECATION")
                    pluginInstance.resources = Resources(
                        assets,
                        context.resources.displayMetrics,
                        context.resources.configuration
                    )
                }.onFailure { err ->
                    Log.w(TAG, "Failed to load plugin resources for ${file.name}: ${err.message}")
                }
            }

            val apisBefore = APIHolder.allProviders.withLock { APIHolder.allProviders.toSet() }
            val extractorsBefore = extractorApis.withLock { extractorApis.toSet() }

            if (pluginInstance is Plugin) {
                pluginInstance.load(context)
            } else {
                pluginInstance.load()
            }

            val apisAfter = APIHolder.allProviders.withLock {
                APIHolder.allProviders.filter { it !in apisBefore }
            }
            val extractorsAfter = extractorApis.withLock {
                extractorApis.filter { it !in extractorsBefore }
            }

            apisAfter.forEach { it.init() }
            afterPluginsLoadedEvent.invoke(false)

            val data = PluginData(
                internalName = internalName.ifBlank { manifest.name ?: file.nameWithoutExtension },
                url = url,
                isOnline = url != null,
                filePath = canonicalPath,
                version = manifest.version ?: 1,
            )

            val record = LoadedPluginRecord(
                data = data,
                instance = pluginInstance,
                classLoader = loader,
                manifest = manifest,
                registeredApis = apisAfter,
                registeredExtractors = extractorsAfter,
            )
            plugins[canonicalPath] = record
            Log.i(
                TAG,
                "Loaded .cs3 plugin '${data.internalName}' (${apisAfter.size} MainAPIs, ${extractorsAfter.size} Extractors)"
            )
            record
        } catch (t: Throwable) {
            Log.e(TAG, "Error loading plugin ${file.name}: ${t.javaClass.simpleName}: ${t.message}", t)
            null
        } finally {
            currentlyLoading = null
        }
    }

    fun unloadPlugin(filePath: String) {
        val record = plugins.remove(filePath) ?: return
        runCatching { record.instance.beforeUnload() }
        record.registeredApis.forEach { api ->
            APIHolder.allProviders.withLock { APIHolder.allProviders.remove(api) }
            removePluginMapping(api)
        }
        record.registeredExtractors.forEach { ext ->
            extractorApis.withLock { extractorApis.remove(ext) }
        }
        Log.i(TAG, "Unloaded plugin $filePath")
    }
}
