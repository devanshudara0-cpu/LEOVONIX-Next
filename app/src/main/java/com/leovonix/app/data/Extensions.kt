package com.leovonix.app.data

import androidx.compose.runtime.Immutable

enum class ExtensionKind {
    BUILT_IN,
    INTERNET_ARCHIVE,
    STREMIO,
    M3U
}

@Immutable
data class ExtensionInfo(
    val id: String,
    val name: String,
    val description: String,
    val source: String,
    val icon: String,
    val accent: Long,
    val version: String = "1.0.0",
    val author: String = "LEOVONIX Labs",
    val kind: ExtensionKind = ExtensionKind.BUILT_IN,
    val url: String? = null,
    val enabled: Boolean = true,
    val removable: Boolean = false
)

val builtInExtensions: List<ExtensionInfo> = listOf(
    ExtensionInfo(
        id = "cinemeta",
        name = "Movies & Series",
        description = "Live global catalog covering every Hollywood, Bollywood, Netflix, Prime & OTT title with IMDb ratings and cast.",
        source = "Movies & Series",
        icon = "movie",
        accent = 0xFF00E5FF,
        version = "1.0.0",
        author = "LEOVONIX",
        kind = ExtensionKind.STREMIO,
        url = "https://v3-cinemeta.strem.io",
        enabled = true,
        removable = false
    ),
    ExtensionInfo(
        id = "anime-kitsu",
        name = "Anime Universe",
        description = "Live anime catalog covering all classic, ongoing, subbed & dubbed anime series and movies.",
        source = "Anime Universe",
        icon = "public",
        accent = 0xFFFF2E88,
        version = "1.0.0",
        author = "LEOVONIX",
        kind = ExtensionKind.STREMIO,
        url = "https://anime-kitsu.strem.fun",
        enabled = true,
        removable = false
    ),
    ExtensionInfo(
        id = "leovonix-iptv",
        name = "Live TV Channels",
        description = "Live TV broadcasts, news, sports, and entertainment streams.",
        source = "Live TV",
        icon = "live",
        accent = 0xFFF59E0B,
        version = "1.0.0",
        author = "LEOVONIX",
        kind = ExtensionKind.M3U,
        url = "https://iptv-org.github.io/iptv/languages/hin.m3u",
        enabled = true,
        removable = false
    ),
    ExtensionInfo(
        id = "internet-archive",
        name = "Internet Archive",
        description = "Live public-domain movie catalog pulled from archive.org. Search and stream thousands of films.",
        source = "Internet Archive",
        icon = "archive",
        accent = 0xFF22C55E,
        version = "1.0.0",
        author = "Internet Archive",
        kind = ExtensionKind.INTERNET_ARCHIVE,
        enabled = true,
        removable = false
    ),
    ExtensionInfo(
        id = "youtube",
        name = "YouTube Movies & Trailers",
        description = "Stream high-definition movies, trailers, and video content directly from YouTube.",
        source = "YouTube",
        icon = "video",
        accent = 0xFFFF0000,
        version = "1.0.0",
        author = "LEOVONIX",
        kind = ExtensionKind.BUILT_IN,
        enabled = true,
        removable = false
    )
)

fun extensionById(id: String): ExtensionInfo? = builtInExtensions.firstOrNull { it.id == id }

fun mediaForExtension(extension: ExtensionInfo): List<Media> =
    if (extension.kind == ExtensionKind.BUILT_IN) {
        demoCatalog.filter { it.source == extension.source }
    } else {
        emptyList()
    }
