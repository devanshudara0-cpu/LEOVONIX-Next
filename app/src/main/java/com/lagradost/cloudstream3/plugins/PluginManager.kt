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
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile
import org.json.JSONObject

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
            var dexPluginCandidates: List<String> = emptyList()
            ZipFile(safeFile).use { zip ->
                val entries = zip.entries().asSequence().toList()
                hasDex = entries.any { it.name.startsWith("classes") && it.name.endsWith(".dex") }
                val manifestEntry = zip.getEntry("manifest.json")
                if (manifestEntry != null) {
                    val rawManifest = zip.getInputStream(manifestEntry).bufferedReader().use { it.readText() }
                    manifestFromZip = parseManifestSafe(rawManifest)
                }
                if (hasDex && (manifestFromZip == null || manifestFromZip?.pluginClassName.isNullOrBlank())) {
                    dexPluginCandidates = findPluginClassesInDex(zip)
                }
            }
            if (!hasDex) {
                val msg = "Invalid .cs3 archive ${safeFile.name}: missing classes.dex"
                lastLoadErrors[file.absolutePath] = msg
                Log.e(TAG, msg)
                return@withLock null
            }

            // Re-assert read-only right before initializing PathClassLoader (Android 14/15/16+)
            runCatching { safeFile.setWritable(false, false) }
            runCatching { safeFile.setReadOnly() }

            val loader = PathClassLoader(canonicalPath, context.classLoader)
            val manifest: BasePlugin.Manifest = manifestFromZip
                ?: loader.getResourceAsStream("manifest.json")?.use { stream ->
                    parseManifestSafe(InputStreamReader(stream).use { it.readText() })
                }
                ?: BasePlugin.Manifest().apply { name = internalName.ifBlank { safeFile.nameWithoutExtension } }

            val candidateClasses = linkedSetOf<String>().apply {
                manifest.pluginClassName?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
                if (isEmpty() || manifestFromZip == null) {
                    if (dexPluginCandidates.isEmpty()) {
                        ZipFile(safeFile).use { zip -> dexPluginCandidates = findPluginClassesInDex(zip) }
                    }
                    addAll(dexPluginCandidates)
                }
            }

            var loadedPlugin: BasePlugin? = null
            var resolvedClassName: String? = null
            var firstFailure: Throwable? = null
            val failureNotes = mutableListOf<String>()

            for (className in candidateClasses) {
                try {
                    val loadedClass = loader.loadClass(className)
                    val instance = loadedClass.getDeclaredConstructor().newInstance() as? BasePlugin
                    if (instance != null) {
                        loadedPlugin = instance
                        resolvedClassName = className
                        break
                    }
                } catch (t: Throwable) {
                    if (firstFailure == null) firstFailure = t
                    failureNotes += describeLoadFailure(className, t)
                    Log.w(TAG, "Entry class '$className' failed in ${safeFile.name}: ${describeLoadFailure(className, t)}", t)
                }
            }

            // If manifest.json's pluginClassName failed, inspect DEX classes inside .cs3 for any Plugin/BasePlugin subclass
            if (loadedPlugin == null) {
                val discovered = if (dexPluginCandidates.isNotEmpty()) {
                    dexPluginCandidates
                } else {
                    ZipFile(safeFile).use { zip -> findPluginClassesInDex(zip) }
                }
                Log.i(TAG, "DEX scan for ${safeFile.name}: manifest class='${manifest.pluginClassName}', candidates=$discovered")
                for (className in discovered) {
                    if (className in candidateClasses) continue
                    try {
                        val loadedClass = loader.loadClass(className)
                        val instance = loadedClass.getDeclaredConstructor().newInstance() as? BasePlugin
                        if (instance != null) {
                            loadedPlugin = instance
                            resolvedClassName = className
                            Log.i(TAG, "Recovered plugin class '$className' via DEX scan for ${safeFile.name}")
                            break
                        }
                    } catch (t: Throwable) {
                        if (firstFailure == null) firstFailure = t
                        failureNotes += describeLoadFailure(className, t)
                        Log.w(TAG, "DEX-scanned class '$className' failed in ${safeFile.name}: ${describeLoadFailure(className, t)}", t)
                    }
                }
            }

            val pluginInstance = loadedPlugin ?: throw (
                if (failureNotes.isEmpty()) {
                    ClassNotFoundException(
                        "No Plugin/BasePlugin entry class found in ${safeFile.name} (manifest class='${manifest.pluginClassName}')"
                    )
                } else {
                    ClassNotFoundException(
                        "No loadable entry class in ${safeFile.name}: ${failureNotes.joinToString(" | ")}",
                        firstFailure
                    )
                }
            )
            if (manifest.pluginClassName.isNullOrBlank() && !resolvedClassName.isNullOrBlank()) {
                manifest.pluginClassName = resolvedClassName
            }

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
                "Loaded .cs3 plugin '${data.internalName}' via '${resolvedClassName}' (${apisAfter.size} MainAPIs, ${extractorsAfter.size} Extractors)"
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

    /**
     * ART reports a missing/unresolvable class as a bare "Didn't find class ..." ClassNotFoundException and
     * hides the real reason (e.g. NoClassDefFoundError for a class R8 stripped from the host) in its
     * suppressed exceptions, so include suppressed exceptions and the cause chain in the message.
     */
    private fun describeLoadFailure(className: String, t: Throwable): String {
        fun one(x: Throwable) = "${x.javaClass.simpleName}: ${x.message?.take(200) ?: "no message"}"
        val parts = mutableListOf(one(t))
        t.suppressedExceptions.take(4).forEach { parts += "suppressed ${one(it)}" }
        var cause = t.cause
        var depth = 0
        while (cause != null && depth < 3) {
            parts += "cause ${one(cause)}"
            cause = cause.cause
            depth++
        }
        return "$className -> ${parts.joinToString("; ")}"
    }

    private fun parseManifestSafe(raw: String): BasePlugin.Manifest? {
        return runCatching {
            val obj = JSONObject(raw)
            BasePlugin.Manifest().apply {
                name = obj.optString("name", "").ifBlank { null }
                pluginClassName = obj.optString("pluginClassName", "").ifBlank { null }
                requiresResources = obj.optBoolean("requiresResources", false)
                version = if (obj.has("version") && !obj.isNull("version")) obj.optInt("version") else null
            }
        }.recoverCatching {
            parseJson<BasePlugin.Manifest>(raw)
        }.getOrNull()
    }

    /**
     * Inspects classes*.dex inside a .cs3 zip archive to find any classes directly extending
     * com.lagradost.cloudstream3.plugins.Plugin or BasePlugin.
     */
    private fun findPluginClassesInDex(zip: ZipFile): List<String> {
        val found = linkedSetOf<String>()
        val targetSuperDescriptors = setOf(
            "Lcom/lagradost/cloudstream3/plugins/Plugin;",
            "Lcom/lagradost/cloudstream3/plugins/BasePlugin;"
        )
        val dexEntries = zip.entries().asSequence()
            .filter { it.name.startsWith("classes") && it.name.endsWith(".dex") }
            .sortedBy { it.name }
            .toList()

        for (entry in dexEntries) {
            runCatching {
                val bytes = zip.getInputStream(entry).use { it.readBytes() }
                if (bytes.size < 112) return@runCatching
                val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                val stringIdsSize = buf.getInt(56)
                val stringIdsOff = buf.getInt(60)
                val typeIdsSize = buf.getInt(64)
                val typeIdsOff = buf.getInt(68)
                val classDefsSize = buf.getInt(96)
                val classDefsOff = buf.getInt(100)

                fun readString(idx: Int): String? {
                    if (idx !in 0 until stringIdsSize) return null
                    var pos = buf.getInt(stringIdsOff + idx * 4)
                    if (pos < 0 || pos >= bytes.size) return null
                    // Skip ULEB128 utf16 length
                    while (pos < bytes.size && (bytes[pos].toInt() and 0x80) != 0) pos++
                    pos++
                    var end = pos
                    while (end < bytes.size && bytes[end] != 0.toByte()) end++
                    return if (pos <= bytes.size) String(bytes, pos, end - pos, Charsets.UTF_8) else null
                }

                fun readType(typeIdx: Int): String? {
                    if (typeIdx !in 0 until typeIdsSize) return null
                    val strIdx = buf.getInt(typeIdsOff + typeIdx * 4)
                    return readString(strIdx)
                }

                for (i in 0 until classDefsSize) {
                    val base = classDefsOff + i * 32
                    if (base + 12 > bytes.size) break
                    val classIdx = buf.getInt(base)
                    val superIdx = buf.getInt(base + 8)
                    val superDesc = readType(superIdx) ?: continue
                    if (superDesc in targetSuperDescriptors) {
                        val clsDesc = readType(classIdx) ?: continue
                        if (clsDesc.startsWith("L") && clsDesc.endsWith(";")) {
                            found.add(clsDesc.substring(1, clsDesc.length - 1).replace('/', '.'))
                        }
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "DEX inspection failed for ${entry.name}: ${err.message}")
            }
        }
        return found.toList()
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
