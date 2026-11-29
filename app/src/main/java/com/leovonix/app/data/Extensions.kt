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
        id = "hindmoviez",
        name = "HindMoviez",
        description = "Stream Bollywood, Hindi Dubbed Movies & Web Series in 4K, 1080p, and 720p with multi-audio support.",
        source = "HindMoviez",
        icon = "movie",
        accent = 0xFF00E5FF,
        version = "1.0.0",
        author = "LEOVONIX",
        kind = ExtensionKind.BUILT_IN,
        enabled = true,
        removable = false
    ),
    ExtensionInfo(
        id = "hdhub4u",
        name = "HDHub4u",
        description = "Ultra HD 4K, 1080p Hollywood and Bollywood movies with dual-audio tracks and fast cloud servers.",
        source = "HDHub4u",
        icon = "cloud",
        accent = 0xFFFF9900,
        version = "1.0.0",
        author = "LEOVONIX",
        kind = ExtensionKind.BUILT_IN,
        enabled = true,
        removable = false
    ),
    ExtensionInfo(
        id = "vegamovies",
        name = "VegaMovies",
        description = "4K Ultra HD & 1080p Hollywood and Bollywood releases with multi-audio & high-speed cloud streams.",
        source = "VegaMovies",
        icon = "movie_filter",
        accent = 0xFF10B981,
        version = "1.0.0",
        author = "LEOVONIX",
        kind = ExtensionKind.BUILT_IN,
        enabled = true,
        removable = false
    ),
    ExtensionInfo(
        id = "youtube",
        name = "YouTube Movies & Trailers",
        description = "Stream high-definition movies, trailers, and video content directly inside LEOVONIX.",
        source = "YouTube",
        icon = "video",
        accent = 0xFFFF0000,
        version = "1.0.0",
        author = "LEOVONIX",
        kind = ExtensionKind.BUILT_IN,
        enabled = true,
        removable = false
    ),
    ExtensionInfo(
        id = "cinemeta",
        name = "Movies & Series",
        description = "Live global catalog covering every Hollywood, Bollywood, Netflix, Prime & OTT title with IMDb ratings and cast.",
        source = "Movies & Series",
        icon = "public",
        accent = 0xFF8B5CF6,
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
        icon = "auto_awesome",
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
    )
)

fun extensionById(id: String): ExtensionInfo? = builtInExtensions.firstOrNull { it.id == id }

fun mediaForExtension(extension: ExtensionInfo): List<Media> =
    when (extension.id) {
        "hindmoviez" -> demoCatalog.filter { it.source == "HindMoviez" }
        "hdhub4u" -> demoCatalog.filter { it.source == "HDHub4u" }
        "vegamovies" -> demoCatalog.filter { it.source == "VegaMovies" }
        "youtube" -> demoCatalog.filter { it.source == "YouTube" }
        else -> emptyList()
    }
