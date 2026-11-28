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
        id = "originals",
        name = "LEOVONIX Originals",
        description = "Hand-picked in-house films, trailers, and demo titles with full subtitle and audio controls.",
        source = "LEOVONIX Originals",
        icon = "movie",
        accent = 0xFF00E5FF
    ),
    ExtensionInfo(
        id = "open-movies",
        name = "Open Movies",
        description = "Public open-movie classics from Blender and friends. Great for testing playback and seeking.",
        source = "Open Movies",
        icon = "public",
        accent = 0xFFFF2E88
    ),
    ExtensionInfo(
        id = "hls-lab",
        name = "HLS Test Lab",
        description = "Adaptive HLS streams from Mux and Apple for quality switching, live playback, and ABR testing.",
        source = "HLS Test Lab",
        icon = "live",
        accent = 0xFF8B5CF6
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
        kind = ExtensionKind.INTERNET_ARCHIVE
    )
)

fun extensionById(id: String): ExtensionInfo? = builtInExtensions.firstOrNull { it.id == id }

fun mediaForExtension(extension: ExtensionInfo): List<Media> =
    if (extension.kind == ExtensionKind.BUILT_IN) {
        demoCatalog.filter { it.source == extension.source }
    } else {
        emptyList()
    }
