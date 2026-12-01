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
import java.util.zip.ZipFile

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
    private val HEX_64_REGEX = Regex("^[0-9a-fA-F]{64}$")

    @Volatile
    var currentlyLoading: String? = null

    val plugins: ConcurrentHashMap<String, LoadedPluginRecord> = ConcurrentHashMap()
    val lastLoadErrors: ConcurrentHashMap<String, String> = ConcurrentHashMap()

    fun getPluginsOnline(): Array<PluginData> =
        plugins.values.map { it.data }.toTypedArray()

    fun lastError(file: File): String? =
        lastLoadErrors[file.absolutePath] ?: lastLoadErrors[file.name]

    /**
     * Normalizes hashes from plugins.json (e.g. "sha256-<64hex>").
     * Returns null when hash is blank, placeholder, or non-64-hex so Phase 1 installs proceed cleanly.
     */
    fun normalizeSha256(raw: String?): String? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty() || cleaned.contains("placeholder", ignoreCase = true)) {
            return null
        }
        val hex = cleaned
            .removePrefix("sha256-")
            .removePrefix("SHA256-")
            .removePrefix("sha256:")
            .removePrefix("SHA256:")
            .trim()
        return hex.takeIf { HEX_64_REGEX.matches(it) }?.lowercase()
    }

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

    private fun isInsideInternalStorage(context: Context, file: File): Boolean {
        val path = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
        val filesRoot = runCatching { context.filesDir.canonicalPath }.getOrDefault(context.filesDir.absolutePath)
        val codeCacheRoot = runCatching { context.codeCacheDir.canonicalPath }.getOrDefault(context.codeCacheDir.absolutePath)
        return path.startsWith("$filesRoot/") || path == filesRoot ||
            path.startsWith("$codeCacheRoot/") || path == codeCacheRoot
    }

    private fun ensureInternalReadOnlyFile(context: Context, source: File): File {
        val target = if (isInsideInternalStorage(context, source)) {
            source
        } else {
            val safeDir = File(context.codeCacheDir, "plugins").apply { mkdirs() }
            val dest = File(safeDir, source.name)
            if (dest.exists()) {
                runCatching { dest.setWritable(true, false) }
                dest.delete()
            }
            source.copyTo(dest, overwrite = true)
            dest
        }
        // Android 14+ (API 34+) requires dynamically loaded DEX/ZIP/CS3 archives in internal storage to be read-only
        runCatching { target.setWritable(false, false) }
        val readOnlyOk = runCatching { target.setReadOnly() }.getOrDefault(false)
        if (!readOnlyOk || target.canWrite()) {
            Log.w(TAG, "setReadOnly(${target.name}) returned $readOnlyOk, canWrite=${target.canWrite()}")
        }
        return target
    }

    suspend fun loadSinglePlugin(
        context: Context,
        file: File,
        internalName: String = file.nameWithoutExtension,
        url: String? = null,
        expectedSha256: String? = null,
    ): LoadedPluginRecord? = lock.withLock {
        lastLoadErrors.remove(file.absolutePath)
        lastLoadErrors.remove(file.name)

        currentlyLoading = file.name
        try {
            if (!file.exists() || file.length() < 64L) {
                val msg = "Plugin file missing or empty: ${file.absolutePath}"
                lastLoadErrors[file.absolutePath] = msg
                Log.w(TAG, msg)
                return@withLock null
            }

            val normalizedExpected = normalizeSha256(expectedSha256)
            val actualHash = runCatching { sha256Hex(file) }.getOrNull()
            if (normalizedExpected != null && actualHash != null) {
                if (!actualHash.equals(normalizedExpected, ignoreCase = true)) {
                    val msg = "SHA-256 mismatch for ${file.name}: expected $normalizedExpected, got $actualHash"
                    lastLoadErrors[file.absolutePath] = msg
                    Log.e(TAG, msg)
                    return@withLock null
                }
            } else if (actualHash != null) {
                Log.i(TAG, "Skipping strict hash check for ${file.name} (computed sha256=${actualHash.take(12)}...)")
            }

            val safeFile = ensureInternalReadOnlyFile(context, file)
            val canonicalPath = runCatching { safeFile.canonicalPath }.getOrDefault(safeFile.absolutePath)
            plugins[canonicalPath]?.let { return@withLock it }

            var manifestFromZip: BasePlugin.Manifest? = null
            var hasDex = false
            ZipFile(safeFile).use { zip ->
                hasDex = zip.getEntry("classes.dex") != null
                val manifestEntry = zip.getEntry("manifest.json")
                if (manifestEntry != null) {
                    zip.getInputStream(manifestEntry).use { stream ->
                        InputStreamReader(stream).use { reader ->
                            manifestFromZip = parseJson<BasePlugin.Manifest>(reader.readText())
                        }
                    }
                }
            }
            if (!hasDex) {
                val msg = "Invalid .cs3 archive ${safeFile.name}: missing classes.dex"
                lastLoadErrors[file.absolutePath] = msg
                Log.e(TAG, msg)
                return@withLock null
            }

            val loader = PathClassLoader(canonicalPath, context.classLoader)
            val manifest: BasePlugin.Manifest = manifestFromZip ?: loader.getResourceAsStream("manifest.json")?.use { stream ->
                InputStreamReader(stream).use { reader ->
                    parseJson<BasePlugin.Manifest>(reader.readText())
                }
            } ?: run {
                val msg = "No manifest.json in ${safeFile.name}"
                lastLoadErrors[file.absolutePath] = msg
                Log.w(TAG, msg)
                return@withLock null
            }

            val pluginClassName = manifest.pluginClassName?.takeIf { it.isNotBlank() } ?: run {
                val msg = "manifest.json missing pluginClassName in ${safeFile.name}"
                lastLoadErrors[file.absolutePath] = msg
                Log.w(TAG, msg)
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
                    Log.w(TAG, "Failed to load plugin resources for ${safeFile.name}: ${err.message}")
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
                internalName = internalName.ifBlank { manifest.name ?: safeFile.nameWithoutExtension },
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
            val root = t.cause?.let { "${it.javaClass.simpleName}: ${it.message}" }
            val msg = buildString {
                append("${t.javaClass.simpleName}: ${t.message ?: "unknown"}")
                if (root != null) append(" (cause: $root)")
            }
            lastLoadErrors[file.absolutePath] = msg
            lastLoadErrors[file.name] = msg
            Log.e(TAG, "Error loading plugin ${file.name}: $msg", t)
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
