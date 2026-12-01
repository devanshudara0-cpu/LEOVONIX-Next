package com.leovonix.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder

internal fun cleanText(raw: String, maxLength: Int = 600): String {
    var text = raw
        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("<[^>]+>"), " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&nbsp;", " ")
        .replace("&#8211;", "–")
        .replace("&#8212;", "—")
        .replace("&#8216;", "‘")
        .replace("&#8217;", "’")
        .replace("&#8220;", "“")
        .replace("&#8221;", "”")
        .replace("&#038;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&hellip;", "…")
        .replace("&rsquo;", "’")
        .replace("&lsquo;", "‘")
        .replace("&ldquo;", "“")
        .replace("&rdquo;", "”")
        .replace("&ndash;", "–")
        .replace("&mdash;", "—")

    // Decode hex HTML entities &#x1F;
    text = Regex("""&#x([0-9a-fA-F]+);""").replace(text) { match ->
        val code = match.groupValues[1].toIntOrNull(16) ?: return@replace match.value
        runCatching { Char(code).toString() }.getOrDefault(match.value)
    }

    // Decode any numeric HTML entities &#123;
    text = Regex("""&#(\d+);""").replace(text) { match ->
        val code = match.groupValues[1].toIntOrNull() ?: return@replace match.value
        runCatching { Char(code).toString() }.getOrDefault(match.value)
    }

    val noTags = text.replace(Regex("\\s+"), " ").trim()
    return if (noTags.length <= maxLength) noTags else noTags.take(maxLength).trimEnd() + "…"
}

internal fun parseYear(raw: String?): Int =
    Regex("""\b(18\d\d|19\d\d|20[0-4]\d)\b""").find(raw.orEmpty())
        ?.groupValues?.get(1)?.toIntOrNull() ?: 0

internal fun parseDurationMinutes(raw: String?): Int {
    val value = raw.orEmpty()
    val hours = Regex("""(\d+)\s*h""", RegexOption.IGNORE_CASE).find(value)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val minutes = Regex("""(\d+)\s*m""", RegexOption.IGNORE_CASE).find(value)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    if (hours > 0 || minutes > 0) return hours * 60 + minutes
    return Regex("""(\d+)\s*min""", RegexOption.IGNORE_CASE).find(value)?.groupValues?.get(1)?.toIntOrNull() ?: 0
}

internal fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

internal fun absoluteUrl(base: String, value: String): String {
    val v = value.trim()
    if (v.isBlank()) return v
    if (v.startsWith("http://", true) || v.startsWith("https://", true)) return v
    if (v.startsWith("//")) {
        val scheme = runCatching { URI(base).scheme }.getOrNull()?.takeIf { it.isNotBlank() } ?: "https"
        return "$scheme:$v"
    }
    return runCatching { URI(base).resolve(v).toString() }.getOrElse {
        val b = base.trimEnd('/')
        if (v.startsWith("/")) {
            val origin = Regex("""^(https?://[^/]+)""").find(b)?.groupValues?.get(1) ?: b
            "$origin$v"
        } else {
            "$b/$v"
        }
    }
}

internal fun encodePath(path: String): String =
    path.split('/').joinToString("/") { encode(it).replace("+", "%20") }

object InternetArchiveProvider {
    const val PROVIDER_ID = "internet-archive"
    private const val SEARCH = "https://archive.org/advancedsearch.php"
    private const val METADATA = "https://archive.org/metadata"
    private const val DOWNLOAD = "https://archive.org/download"
    private const val IMAGE = "https://archive.org/services/img"

    suspend fun home(): List<Media> = query(
        q = "collection:feature_films AND mediatype:movies AND (format:(MPEG4) OR format:(h.264) OR format:(WebM))",
        sort = "downloads desc",
        rows = 30
    )

    suspend fun search(query: String): List<Media> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return home()
        val safe = trimmed
            .replace(Regex("""[()":\\]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (safe.isBlank()) return home()
        return this.query(
            q = "(title:($safe) OR description:($safe)) AND mediatype:movies AND (format:(MPEG4) OR format:(h.264) OR format:(WebM))",
            sort = "downloads desc",
            rows = 24
        )
    }

    private suspend fun query(q: String, sort: String, rows: Int): List<Media> {
        val url = buildString {
            append(SEARCH)
            append("?q=").append(encode(q))
            append("&fl%5B%5D=identifier")
            append("&fl%5B%5D=title")
            append("&fl%5B%5D=year")
            append("&fl%5B%5D=description")
            append("&fl%5B%5D=subject")
            append("&fl%5B%5D=downloads")
            append("&sort%5B%5D=").append(encode(sort))
            append("&rows=").append(rows)
            append("&page=1&output=json")
        }
        val root = JSONObject(Network.getText(url))
        val docs = root.optJSONObject("response")?.optJSONArray("docs") ?: JSONArray()
        val result = buildList {
            for (index in 0 until docs.length()) {
                val item = docs.optJSONObject(index) ?: continue
                toMedia(item)?.let(::add)
            }
        }
        MediaRegistry.register(result)
        return result
    }

    private fun toMedia(item: JSONObject): Media? {
        val identifier = item.optString("identifier").trim()
        if (identifier.isBlank()) return null
        val title = cleanText(item.optString("title"), 140).ifBlank { identifier }
        val subjects = mutableListOf<String>()
        when (val subject = item.opt("subject")) {
            is JSONArray -> for (index in 0 until subject.length()) {
                cleanText(subject.optString(index), 40).takeIf { it.isNotBlank() }?.let(subjects::add)
            }
            is String -> subjects += cleanText(subject, 40).split(';', ',').map { it.trim() }.filter { it.isNotBlank() }
        }
        val genres = subjects.distinct().take(3).ifEmpty { listOf("Public Domain") }
        val downloads = item.optLong("downloads", 0L)
        val rating = (7.0 + ((downloads % 20) / 10.0)).coerceAtMost(9.0)
        return Media(
            id = "ia:$identifier",
            title = title,
            year = item.optInt("year", 0).takeIf { it > 1800 } ?: parseYear(item.optString("date")),
            rating = rating,
            durationMinutes = 0,
            genres = genres,
            synopsis = cleanText(item.optString("description"), 700)
                .ifBlank { "Public-domain film from the Internet Archive." },
            posterUrl = "$IMAGE/$identifier",
            backdropUrl = "$IMAGE/$identifier",
            videoUrl = "",
            source = "Internet Archive",
            providerId = PROVIDER_ID,
            providerItemId = identifier
        )
    }

    suspend fun resolve(media: Media): String? {
        val identifier = media.providerItemId?.takeIf { it.isNotBlank() } ?: return null
        val root = JSONObject(Network.getText("$METADATA/$identifier"))
        val files = root.optJSONArray("files") ?: return null
        val candidates = buildList {
            for (index in 0 until files.length()) {
                val file = files.optJSONObject(index) ?: continue
                val name = file.optString("name")
                val lower = name.lowercase()
                if (lower.contains("thumbs/") || lower.startsWith("__ia_thumb")) continue
                if (!lower.endsWith(".mp4") && !lower.endsWith(".m4v") && !lower.endsWith(".webm")) continue
                val size = file.optString("size").toLongOrNull() ?: 0L
                val format = file.optString("format").lowercase()
                val score = when {
                    lower.endsWith(".mp4") && (format.contains("mpeg4") || format.contains("h.264")) -> 3
                    lower.endsWith(".mp4") -> 2
                    lower.endsWith(".m4v") -> 2
                    else -> 1
                }
                add(Triple(name, size, score))
            }
        }
        if (candidates.isEmpty()) return null
        val chosen = candidates
            .sortedWith(compareByDescending<Triple<String, Long, Int>> { it.third }
                .thenByDescending { it.second })
            .firstOrNull { it.second in 1..1_800_000_000L }
            ?: candidates.maxByOrNull { it.second }
            ?: return null
        return "$DOWNLOAD/$identifier/${encodePath(chosen.first)}"
    }
}

data class StremioCatalog(
    val type: String,
    val id: String,
    val name: String,
    val extras: List<String>
)

data class StremioManifest(
    val id: String,
    val name: String,
    val description: String,
    val version: String,
    val types: List<String>,
    val catalogs: List<StremioCatalog>
)

object StremioProvider {
    fun normalizeBase(url: String): String {
        var base = url.trim().trimEnd('/')
        if (base.endsWith("/manifest.json", true)) base = base.dropLast("/manifest.json".length)
        return base.trimEnd('/')
    }

    suspend fun fetchManifest(url: String): StremioManifest {
        val base = normalizeBase(url)
        if (!base.startsWith("http://", true) && !base.startsWith("https://", true)) {
            throw IllegalArgumentException("Addon URL must start with http:// or https://")
        }
        val root = JSONObject(Network.getText("$base/manifest.json"))
        val catalogs = mutableListOf<StremioCatalog>()
        val array = root.optJSONArray("catalogs") ?: JSONArray()
        for (index in 0 until array.length()) {
            val catalog = array.optJSONObject(index) ?: continue
            val extras = mutableListOf<String>()
            val extrasArray = catalog.optJSONArray("extra") ?: JSONArray()
            for (extraIndex in 0 until extrasArray.length()) {
                val extra = extrasArray.optJSONObject(extraIndex) ?: continue
                extra.optString("name").takeIf { it.isNotBlank() }?.let(extras::add)
            }
            catalogs += StremioCatalog(
                type = catalog.optString("type"),
                id = catalog.optString("id"),
                name = catalog.optString("name", catalog.optString("id")),
                extras = extras
            )
        }
        val types = mutableListOf<String>()
        val typesArray = root.optJSONArray("types") ?: JSONArray()
        for (index in 0 until typesArray.length()) {
            typesArray.optString(index).takeIf { it.isNotBlank() }?.let(types::add)
        }
        return StremioManifest(
            id = root.optString("id", base),
            name = root.optString("name", "Stremio Addon"),
            description = cleanText(root.optString("description"), 240),
            version = root.optString("version", "1.0.0"),
            types = types,
            catalogs = catalogs
        )
    }

    suspend fun home(extension: ExtensionInfo): List<Media> {
        val base = normalizeBase(extension.url.orEmpty())
        val manifest = fetchManifest(base)
        val catalogs = manifest.catalogs
            .filter { it.type == "movie" || it.type == "series" || it.type == "anime" }
            .sortedBy { when (it.type) { "movie" -> 0; "series" -> 1; "anime" -> 2; else -> 3 } }
        val result = mutableListOf<Media>()
        for (catalog in catalogs.take(3)) {
            if (catalog.id.isBlank()) continue
            runCatching {
                val root = JSONObject(Network.getText("$base/catalog/${catalog.type}/${catalog.id}.json"))
                val metas = root.optJSONArray("metas") ?: JSONArray()
                for (index in 0 until metas.length()) {
                    val meta = metas.optJSONObject(index) ?: continue
                    toMedia(meta, extension, catalog.type)?.let(result::add)
                }
            }
            if (result.size >= 24) break
        }
        val distinct = result.distinctBy { it.id }
        MediaRegistry.register(distinct)
        return distinct
    }

    suspend fun search(extension: ExtensionInfo, query: String): List<Media> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return emptyList()
        val base = normalizeBase(extension.url.orEmpty())
        val manifest = fetchManifest(base)
        val catalogs = manifest.catalogs
            .filter { (it.type == "movie" || it.type == "series" || it.type == "anime") && it.extras.any { extra -> extra.equals("search", true) } }
        val result = mutableListOf<Media>()
        // Query every search-capable catalog; results are deduplicated below, not truncated.
        for (catalog in catalogs) {
            runCatching {
                val root = JSONObject(
                    Network.getText("$base/catalog/${catalog.type}/${catalog.id}/search=${encode(trimmed).replace("+", "%20")}.json")
                )
                val metas = root.optJSONArray("metas") ?: JSONArray()
                for (index in 0 until metas.length()) {
                    val meta = metas.optJSONObject(index) ?: continue
                    toMedia(meta, extension, catalog.type)?.let(result::add)
                }
            }
        }
        val distinct = result.distinctBy { it.id }
        MediaRegistry.register(distinct)
        return distinct
    }

    private fun toMedia(meta: JSONObject, extension: ExtensionInfo, fallbackType: String): Media? {
        val itemId = meta.optString("id").trim()
        if (itemId.isBlank()) return null
        val type = meta.optString("type", fallbackType).ifBlank { fallbackType }
        val title = cleanText(meta.optString("name"), 160).ifBlank { itemId }
        val genres = mutableListOf<String>()
        val genresArray = meta.optJSONArray("genres") ?: JSONArray()
        for (index in 0 until genresArray.length()) {
            genresArray.optString(index).takeIf { it.isNotBlank() }?.let(genres::add)
        }
        val rating = meta.optDouble("imdbRating", 0.0).takeIf { it > 0.0 } ?: 7.0
        val poster = meta.optString("poster").trim()
        if (poster.isBlank() || poster.contains("picsum.photos")) return null
        val background = meta.optString("background").ifBlank { poster }
        val release = meta.optString("releaseInfo")
        return Media(
            id = "stremio:${extension.id}:$type:$itemId",
            title = title,
            year = parseYear(release),
            rating = rating,
            durationMinutes = parseDurationMinutes(meta.optString("runtime")),
            genres = genres.distinct().take(3).ifEmpty { listOf(when (type) { "series" -> "Series"; "anime" -> "Anime"; else -> "Movie" }) },
            synopsis = cleanText(meta.optString("description"), 700).ifBlank { "From ${extension.name}." },
            posterUrl = poster,
            backdropUrl = background,
            videoUrl = "",
            source = extension.name,
            providerId = extension.id,
            providerItemId = "$type|$itemId",
            isSeries = type == "series" || type == "anime"
        )
    }

    suspend fun resolve(extension: ExtensionInfo, media: Media): String? {
        val item = media.providerItemId?.split('|', limit = 2)?.takeIf { it.size == 2 } ?: return null
        val type = item[0]
        val id = item[1]
        val base = normalizeBase(extension.url.orEmpty())
        val root = JSONObject(Network.getText("$base/stream/$type/${encodePath(id)}.json"))
        val streams = root.optJSONArray("streams") ?: return null
        val urls = mutableListOf<String>()
        for (index in 0 until streams.length()) {
            val stream = streams.optJSONObject(index) ?: continue
            val url = stream.optString("url").trim()
            if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
                val headersObj = stream.optJSONObject("behaviorHints")
                    ?.optJSONObject("proxyHeaders")
                    ?.optJSONObject("request")
                if (headersObj != null) {
                    val hdrMap = mutableMapOf<String, String>()
                    headersObj.keys().forEach { k ->
                        val v = headersObj.optString(k)
                        if (v.isNotBlank()) hdrMap[k] = v
                    }
                    if (hdrMap.isNotEmpty()) MediaRegistry.putStreamHeaders(url, hdrMap)
                }
                urls += url
            }
        }
        return urls.firstOrNull {
            it.contains(".m3u8", true) || it.contains(".mp4", true) || it.contains(".mkv", true) || it.contains(".mpd", true)
        } ?: urls.firstOrNull()
    }
}

object M3uProvider {
    suspend fun load(extension: ExtensionInfo): List<Media> {
        val playlistUrl = extension.url?.takeIf { it.isNotBlank() } ?: return emptyList()
        val text = Network.getText(playlistUrl)
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val result = mutableListOf<Media>()
        var pendingInfo: String? = null
        var index = 0
        for (line in lines) {
            if (line.startsWith("#EXTINF", true)) {
                pendingInfo = line
                continue
            }
            if (line.startsWith("#")) continue
            val info = pendingInfo ?: continue
            pendingInfo = null
            val title = info.substringAfterLast(',', "").trim()
                .ifBlank { attribute(info, "tvg-name") }
                .ifBlank { "Channel ${index + 1}" }
            val logo = attribute(info, "tvg-logo")
            val group = attribute(info, "group-title").ifBlank { "Live TV" }
            val streamUrl = absoluteUrl(playlistUrl, line)
            val isLive = streamUrl.contains(".m3u8", true) || group.contains("live", true)
            result += Media(
                id = "m3u:${extension.id}:$index:${streamUrl.hashCode()}",
                title = title,
                year = 0,
                rating = 7.0,
                durationMinutes = 0,
                genres = group.split(';', ',').map { it.trim() }.filter { it.isNotBlank() }.take(3),
                synopsis = "Live channel from ${extension.name}.",
                posterUrl = logo.ifBlank { "https://picsum.photos/seed/${streamUrl.hashCode()}/600/900" },
                backdropUrl = logo.ifBlank { "https://picsum.photos/seed/${streamUrl.hashCode()}/1600/900" },
                videoUrl = streamUrl,
                source = extension.name,
                isLive = isLive,
                providerId = extension.id,
                providerItemId = streamUrl
            )
            index++
        }
        MediaRegistry.register(result)
        return result
    }

    suspend fun search(extension: ExtensionInfo, query: String): List<Media> {
        val all = load(extension)
        val trimmed = query.trim()
        if (trimmed.isBlank()) return all
        return all.filter {
            it.title.contains(trimmed, true) || it.genres.any { genre -> genre.contains(trimmed, true) }
        }
    }

    private fun attribute(info: String, name: String): String =
        Regex("$name=\"([^\"]*)\"", RegexOption.IGNORE_CASE)
            .find(info)?.groupValues?.get(1)?.trim().orEmpty()
}
