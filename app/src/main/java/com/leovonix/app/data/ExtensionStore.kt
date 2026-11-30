package com.leovonix.app.data

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder

class ExtensionStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("leovonix_extensions", Context.MODE_PRIVATE)

    var customExtensions by mutableStateOf(loadCustom())
        private set

    private var disabledIds by mutableStateOf(loadDisabled())

    val pluginLoader = PluginLoader(context)
    val leoVonixBridge = LeoVonixPluginBridge(context)

    // Cache for remote plugins with timestamp
    private var remotePluginsCache: List<ExtensionInfo>? = null
    private var remotePluginsCacheTime = 0L
    private val REMOTE_CACHE_TTL_MS = 6 * 60 * 60 * 1000L // 6 hours

    val extensions: List<ExtensionInfo>
        get() = (builtInExtensions + fetchRemoteExtensions() + customExtensions).map { ext ->
            val userDisabled = ext.id in disabledIds
            val builtInDefault = builtInExtensions.firstOrNull { it.id == ext.id }?.enabled ?: true
            val shouldEnable = !userDisabled && (ext.enabled || builtInDefault)
            if (userDisabled || !shouldEnable) ext.copy(enabled = false) else ext
        }

    val remoteExtensions: List<ExtensionInfo>
        get() = extensions.filter { it.enabled }

    fun extensionById(id: String): ExtensionInfo? = extensions.firstOrNull { it.id == id }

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

    fun toggle(id: String) {
        val customIdx = customExtensions.indexOfFirst { it.id == id }
        if (customIdx >= 0) {
            val updated = customExtensions.toMutableList()
            updated[customIdx] = updated[customIdx].copy(enabled = !updated[customIdx].enabled)
            saveCustom(updated)
            return
        }
        val next = disabledIds.toMutableSet()
        if (id in next) next.remove(id) else next.add(id)
        saveDisabled(next)
        disabledIds = next
    }

    /** Fetch and sync remote plugins from GitHub plugins.json with cache-busting */
    suspend fun refreshRemoteExtensions(forceRefresh: Boolean = false): List<ExtensionInfo> {
        return withContext(Dispatchers.IO) {
            if (!forceRefresh && remotePluginsCache != null && 
                System.currentTimeMillis() - remotePluginsCacheTime < REMOTE_CACHE_TTL_MS) {
                return@withContext remotePluginsCache!!
            }
            
            val url = "https://raw.githubusercontent.com/devanshudara0-cpu/leovonix-extensions/main/plugins.json?v=${System.currentTimeMillis()}"
            try {
                val json = Network.getText(url)
                val array = JSONArray(json)
                val remoteList = buildList {
                    for (index in 0 until array.length()) {
                        val item = array.optJSONObject(index) ?: continue
                        val status = item.optInt("status", 0)
                        if (status != 1) continue // Skip disabled extensions
                        
                        val id = item.optString("internalName", "").lowercase().replace(" ", "")
                        if (id.isBlank()) continue
                        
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
                        val url = item.optString("url", "").ifBlank { null }
                        
                        // Add to custom if it's a new remote extension
                        if (!customExtensions.any { it.id == id } && !builtInExtensions.any { it.id == id }) {
                            val newExt = ExtensionInfo(
                                id = id,
                                name = name,
                                description = description,
                                source = source,
                                icon = icon,
                                accent = accent,
                                version = version,
                                author = author,
                                kind = ExtensionKind.PLUGIN_CS3,
                                category = category,
                                url = url,
                                enabled = true,
                                removable = false
                            )
                            saveCustom(customExtensions + newExt)
                            add(newExt)
                        } else if (customExtensions.any { it.id == id }) {
                            // Update existing custom extension
                            val idx = customExtensions.indexOfFirst { it.id == id }
                            if (idx >= 0) {
                                val updated = customExtensions.toMutableList()
                                updated[idx] = updated[idx].copy(
                                    name = name,
                                    description = description,
                                    source = source,
                                    icon = icon,
                                    url = url,
                                    version = version,
                                    category = category
                                )
                                saveCustom(updated)
                            }
                        }
                        add(ExtensionInfo(
                            id = id,
                            name = name,
                            description = description,
                            source = source,
                            icon = icon,
                            accent = accent,
                            version = version,
                            author = author,
                            kind = ExtensionKind.PLUGIN_CS3,
                            category = category,
                            url = url,
                            enabled = true,
                            removable = false
                        ))
                    }
                }
                
                remotePluginsCache = remoteList
                remotePluginsCacheTime = System.currentTimeMillis()
                Log.d("LEOVONIX_ExtStore", "Fetched ${remoteList.size} remote extensions from plugins.json")
                remoteList
            } catch (e: Exception) {
                Log.e("LEOVONIX_ExtStore", "Failed to fetch remote plugins: ${e.message}", e)
                if (remotePluginsCache != null) remotePluginsCache!! else emptyList()
            }
        }
    }

    private fun fetchRemoteExtensions(): List<ExtensionInfo> {
        // Trigger async refresh but return cached data immediately
        CoroutineScope(Dispatchers.IO).launch {
            try {
                refreshRemoteExtensions(false)
            } catch (e: Exception) {
                Log.w("LEOVONIX_ExtStore", "Background refresh failed: ${e.message}")
            }
        }
        return remotePluginsCache ?: emptyList()
    }

    private fun loadDisabled(): Set<String> {
        return prefs.getStringSet(KEY_DISABLED, emptySet()) ?: emptySet()
    }

    private fun saveDisabled(set: Set<String>) {
        prefs.edit().putStringSet(KEY_DISABLED, set).apply()
    }

    fun remove(id: String) {
        saveCustom(customExtensions.filterNot { it.id == id })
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
    }
}