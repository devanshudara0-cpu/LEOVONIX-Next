package com.leovonix.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

class ExtensionStore(context: Context) {
    private val prefs = context.getSharedPreferences("leovonix_extensions", Context.MODE_PRIVATE)

    var customExtensions by mutableStateOf(loadCustom())
        private set

    private var disabledIds by mutableStateOf(loadDisabled())

    val pluginLoader = PluginLoader(context)
    val leoVonixBridge = LeoVonixPluginBridge(context)

    val extensions: List<ExtensionInfo>
        get() = builtInExtensions.map { 
            if (it.id in disabledIds) it.copy(enabled = false) else it 
        } + customExtensions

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
