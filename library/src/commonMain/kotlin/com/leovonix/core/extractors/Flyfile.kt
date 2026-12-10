package com.leovonix.core.extractors

import com.leovonix.core.Prerelease
import com.leovonix.core.SubtitleFile
import com.leovonix.core.app
import com.leovonix.core.utils.ExtractorApi
import com.leovonix.core.utils.ExtractorLink
import com.leovonix.core.utils.ExtractorLinkType
import com.leovonix.core.utils.newExtractorLink
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

open class Flyfile : ExtractorApi() {
    override val name = "FlyFile"
    override val mainUrl = "https://flyfile.app"
    override val requiresReferer = false
    open val apiUrl: String = "https://api.flyfile.app"

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit,
    ) {
        val videoId = url.substringAfterLast("/")
        val videoInfo = app.get("$apiUrl/api/streaming/assign/$videoId")
            .parsed<StreamInfo>()

        val streamUrl = "${videoInfo.url}/hls/${videoInfo.token}/master.m3u8"
        callback.invoke(
            newExtractorLink(
                source = name,
                name = name,
                url = streamUrl,
                type = ExtractorLinkType.M3U8,
            )
        )
    }

    @Serializable
    private data class StreamInfo(
        @SerialName("url") val url: String,
        @SerialName("token") val token: String,
    )
}