package com.leovonix.app.data

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.leovonix.core.plugins.PluginManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

class ExtensionStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("leovonix_extensions", Context.MODE_PRIVATE)
    private val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var customExtensions by mutableStateOf(loadCustom())
        private set

    private var disabledIds by mutableStateOf(loadDisabled())
    private var enabledOverrides by mutableStateOf(loadEnabled())

    val pluginLoader = PluginLoader(context)

    // Cache for remote plugins with timestamp (observable so the UI recomposes on refresh)
    private var remotePluginsCache by mutableStateOf<List<ExtensionInfo>?>(null)
    private var remotePluginsCacheTime = 0L
    private val REMOTE_CACHE_TTL_MS = 6 * 60 * 60 * 1000L // 6 hours

    /** Pure getter — never triggers network or coroutine work. */
    val extensions: List<ExtensionInfo>
        get() {
            val remoteById = remotePluginsCache.orEmpty().associateBy { it.id.lowercase() }
            val mergedBuiltIns = builtInExtensions.map { builtIn ->
                val remote = remoteById[builtIn.id.lowercase()]
                if (remote != null) {
                    builtIn.copy(
                        url = remote.url ?: builtIn.url,
                        version = remote.version.ifBlank { builtIn.version },
                        fileHash = remote.fileHash ?: builtIn.fileHash
                    )
                } else {
                    builtIn
                }
            }
            return (mergedBuiltIns + remotePluginsCache.orEmpty() + customExtensions)
                .distinctBy { it.id.lowercase() }
                .map { ext ->
                    val enabled = when {
                        ext.id in disabledIds -> false
                        ext.id in enabledOverrides -> true
                        builtInExtensions.any { it.id == ext.id } ->
                            builtInExtensions.first { it.id == ext.id }.enabled
                        else -> ext.enabled // respect stored custom state; unknown defaults OFF
                    }
                    ext.copy(enabled = enabled)
                }
        }

    val remoteExtensions: List<ExtensionInfo>
        get() = extensions.filter { it.enabled }

    /** Whether a specific extension id is currently enabled (mirrors the `extensions` getter). */
    fun isExtensionEnabled(id: String): Boolean = extensionById(id)?.enabled ?: false

    fun extensionById(id: String): ExtensionInfo? =
        extensions.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }

    suspend fun addStremio(url: String): Result<ExtensionInfo> = runCatching {
        val base = StremioProvider.normalizeBase(url)
        if (base.isBlank()) throw IllegalArgumentException("Addon URL is empty")
        if (customExtensions.any { it.url == base }) throw IllegalArgumentException("This addon is already installed")
        val manifest = withContext(Dispatchers.IO) { StremioProvider.fetchManifest(base) }
        if (manifest.catalogs.isEmpty() && manifest.types.isEmpty()) {
            throw IllegalArgumentException("This URL does not expose a Stremio catalog")
        }
        val extension = ExtensionInfo(
            id = "stremio:${base.hashCode()}",
            name = manifest.name,
            description = manifest.description.ifBlank { "Stremio addon for movies and series." },
            source = manifest.name,
            icon = "addon",
            accent = 0xFF38BDF8,
            version = manifest.version,
            author = "Stremio addon",
            kind = ExtensionKind.STREMIO,
            category = "Hollywood 4K",
            url = base,
            enabled = true,
            removable = true
        )
        saveCustom(customExtensions + extension)
        extension
    }

    suspend fun addM3u(url: String, displayName: String? = null): Result<ExtensionInfo> = runCatching {
        val trimmed = url.trim()
        if (trimmed.isBlank()) throw IllegalArgumentException("Playlist URL is empty")
        if (customExtensions.any { it.url == trimmed }) throw IllegalArgumentException("This playlist is already installed")
        val body = withContext(Dispatchers.IO) { Network.getText(trimmed) }
        if (!body.contains("#EXTINF", true) && !body.contains("#EXTM3U", true)) {
            throw IllegalArgumentException("This URL is not a valid M3U playlist")
        }
        val channelCount = Regex("""#EXTINF""", RegexOption.IGNORE_CASE).findAll(body).count()
        val host = runCatching { URI(trimmed).host }.getOrNull().orEmpty()
        val name = displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: host.ifBlank { "My IPTV Playlist" }
        val extension = ExtensionInfo(
            id = "m3u:${trimmed.hashCode()}",
            name = name,
            description = "$channelCount live channels from a custom M3U playlist.",
            source = name,
            icon = "live",
            accent = 0xFFF59E0B,
            version = "1.0.0",
            author = "Custom playlist",
            kind = ExtensionKind.M3U,
            category = "Live TV & Sports",
            url = trimmed,
            enabled = true,
            removable = true
        )
        saveCustom(customExtensions + extension)
        extension
    }

    /** Flip an extension ON/OFF and persist the explicit preference so it survives restarts. */
    fun toggle(id: String) {
        val currentExt = extensionById(id)
        val currentlyEnabled = currentExt?.enabled ?: false
        val nextEnabled = !currentlyEnabled

        val disabled = disabledIds.toMutableSet()
        val enabled = enabledOverrides.toMutableSet()
        if (nextEnabled) {
            disabled.remove(id)
            enabled.add(id)
        } else {
            enabled.remove(id)
            disabled.add(id)
        }
        disabledIds = disabled
        enabledOverrides = enabled
        saveDisabled(disabled)
        saveEnabled(enabled)

        if (nextEnabled && currentExt?.kind == ExtensionKind.PLUGIN_CS3) {
            storeScope.launch {
                val extToLoad = extensionById(id) ?: currentExt
                pluginLoader.loadPlugin(extToLoad)
            }
        }
    }

    /** Download, setReadOnly, and load all currently enabled .cs3 plugins in parallel. */
    suspend fun installEnabledPlugins(): Pair<Int, Int> = supervisorScope {
        val enabledCs3 = remoteExtensions.filter { it.kind == ExtensionKind.PLUGIN_CS3 && !it.url.isNullOrBlank() }
        if (enabledCs3.isEmpty()) return@supervisorScope 0 to 0

        val results = enabledCs3.map { ext ->
            async {
                val loaded = runCatching { pluginLoader.loadPlugin(ext) != null }.getOrDefault(false)
                ext.id to loaded
            }
        }.awaitAll()

        val loadedCount = results.count { it.second }
        val skippedUnavailable = results.count { !it.second && pluginLoader.isUnavailable(it.first) }
        val failed = results
            .filter { !it.second && !pluginLoader.isUnavailable(it.first) }
            .map { (id, _) -> "$id (${pluginLoader.lastError(id) ?: "unknown error"})" }
        LogBuffer.i(
            "LEOVONIX_ExtStore",
            "Enabled .cs3 plugins ready: $loadedCount/${enabledCs3.size} (skipped 404/unpublished=$skippedUnavailable)"
        )
        if (failed.isNotEmpty()) {
            LogBuffer.w("LEOVONIX_ExtStore", "Failed .cs3 plugins: ${failed.joinToString("; ")}")
        }
        loadedCount to (enabledCs3.size - skippedUnavailable)
    }

    /** Fetch and sync remote plugins from GitHub plugins.json with cache-busting. */
    suspend fun refreshRemoteExtensions(forceRefresh: Boolean = false): List<ExtensionInfo> {
        val cached = remotePluginsCache
        if (!forceRefresh && cached != null &&
            System.currentTimeMillis() - remotePluginsCacheTime < REMOTE_CACHE_TTL_MS) {
            installEnabledPlugins()
            return cached
        }

        val url = "https://raw.githubusercontent.com/devanshudara0-cpu/leovonix-extensions/main/plugins.json?v=${System.currentTimeMillis()}"

        val remoteList: List<ExtensionInfo>? = withContext(Dispatchers.IO) {
            try {
                val json = Network.getText(url)
                val array = JSONArray(json)
                buildList {
                    for (index in 0 until array.length()) {
                        val item = array.optJSONObject(index) ?: continue
                        val status = item.optInt("status", 0)
                        if (status != 1) continue // Skip disabled extensions

                        val id = item.optString("internalName", "").lowercase().replace(" ", "")
                        if (id.isBlank()) continue

                        val builtIn = builtInExtensions.firstOrNull { it.id == id }
                        val existing = customExtensions.firstOrNull { it.id == id }

                        val name = item.optString("name", "Extension")
                        val description = item.optString("description", "")
                        val source = item.optString("name", "Extension")
                        val icon = item.optString("iconUrl", "").takeIf { it.isNotBlank() } ?: "movie"
                        val accent = 0xFF38BDF8.toLong()
                        val version = item.optString("version", "200")
                        val author = item.optJSONArray("authors")?.let { arr ->
                            (0 until arr.length()).map { arr.optString(it) }.joinToString(", ")
                        } ?: "LEOVONIX"
                        val category = item.optJSONArray("tvTypes")?.let { arr ->
                            (0 until arr.length()).map { arr.optString(it) }.joinToString(", ")
                        } ?: "Global"
                        val remoteUrl = item.optString("url", "").ifBlank { null }
                        // Phase 1: strip "sha256-" prefix and allow blank / "sha256-placeholder" hashes
                        val rawHash = item.optString("fileHash", "").ifBlank { null }
                        val fileHash = PluginManager.normalizeSha256(rawHash)

                        // Preserve the stored enabled state. Brand-new remote entries default OFF;
                        // explicit user overrides are applied by the `extensions` getter.
                        val enabled = builtIn?.enabled ?: existing?.enabled ?: false

                        add(
                            ExtensionInfo(
                                id = id,
                                name = builtIn?.name ?: name,
                                description = builtIn?.description ?: description,
                                source = builtIn?.source ?: source,
                                icon = builtIn?.icon ?: icon,
                                accent = builtIn?.accent ?: accent,
                                version = builtIn?.version ?: version,
                                author = builtIn?.author ?: author,
                                kind = ExtensionKind.PLUGIN_CS3,
                                category = builtIn?.category ?: category,
                                url = builtIn?.url ?: remoteUrl,
                                enabled = enabled,
                                removable = false,
                                fileHash = fileHash
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                LogBuffer.e("LEOVONIX_ExtStore", "Failed to fetch remote plugins: ${e.message}", e)
                null
            }
        }

        if (remoteList != null) {
            withContext(Dispatchers.Main.immediate) {
                remotePluginsCache = remoteList
                remotePluginsCacheTime = System.currentTimeMillis()
            }
            LogBuffer.d("LEOVONIX_ExtStore", "Fetched ${remoteList.size} remote extensions from plugins.json")
        }

        installEnabledPlugins()
        return remotePluginsCache ?: emptyList()
    }

    private fun loadDisabled(): Set<String> {
        return prefs.getStringSet(KEY_DISABLED, emptySet()) ?: emptySet()
    }

    private fun saveDisabled(set: Set<String>) {
        prefs.edit().putStringSet(KEY_DISABLED, set).apply()
    }

    private fun loadEnabled(): Set<String> {
        return prefs.getStringSet(KEY_ENABLED, emptySet()) ?: emptySet()
    }

    private fun saveEnabled(set: Set<String>) {
        prefs.edit().putStringSet(KEY_ENABLED, set).apply()
    }

    fun remove(id: String) {
        saveCustom(customExtensions.filterNot { it.id == id })
        val disabled = disabledIds.toMutableSet()
        disabled.add(id)
        disabledIds = disabled
        saveDisabled(disabled)
    }

    private fun saveCustom(items: List<ExtensionInfo>) {
        val array = JSONArray()
        items.forEach { extension ->
            array.put(JSONObject().apply {
                put("id", extension.id)
                put("name", extension.name)
                put("description", extension.description)
                put("source", extension.source)
                put("icon", extension.icon)
                put("accent", extension.accent)
                put("version", extension.version)
                put("author", extension.author)
                put("kind", extension.kind.name)
                put("url", extension.url.orEmpty())
                put("enabled", extension.enabled)
                put("removable", extension.removable)
            })
        }
        prefs.edit().putString(KEY_CUSTOM, array.toString()).apply()
        customExtensions = items
    }

    private fun loadCustom(): List<ExtensionInfo> {
        val raw = prefs.getString(KEY_CUSTOM, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val kind = runCatching {
                        ExtensionKind.valueOf(item.optString("kind", ExtensionKind.STREMIO.name))
                    }.getOrDefault(ExtensionKind.STREMIO)
                    if (kind == ExtensionKind.BUILT_IN || kind == ExtensionKind.INTERNET_ARCHIVE) continue
                    val url = item.optString("url").ifBlank { null } ?: continue
                    add(
                        ExtensionInfo(
                            id = item.optString("id"),
                            name = item.optString("name", "Extension"),
                            description = item.optString("description"),
                            source = item.optString("source", item.optString("name", "Extension")),
                            icon = item.optString("icon", "addon"),
                            accent = item.optLong("accent", 0xFF38BDF8),
                            version = item.optString("version", "1.0.0"),
                            author = item.optString("author", "Custom"),
                            kind = kind,
                            url = url,
                            enabled = item.optBoolean("enabled", true),
                            removable = true
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val KEY_CUSTOM = "custom_extensions"
        const val KEY_DISABLED = "disabled_servers"
        const val KEY_ENABLED = "enabled_servers"
    }
}
