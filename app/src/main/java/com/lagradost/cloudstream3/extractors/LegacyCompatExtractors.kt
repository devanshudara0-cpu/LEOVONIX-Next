package com.lagradost.cloudstream3.extractors

import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.INFER_TYPE
import com.lagradost.cloudstream3.utils.M3u8Helper
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.getAndUnpack
import com.lagradost.cloudstream3.utils.newExtractorLink

open class Chillx : ExtractorApi() {
    override val name = "Chillx"
    override val mainUrl = "https://chillx.top"
    override val requiresReferer = true

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val res = app.get(url, referer = referer ?: "$mainUrl/").text
        val unpacked = getAndUnpack(res)
        val source = Regex("""file\s*:\s*["']([^"']+\.(?:m3u8|mp4)[^"']*)["']""", RegexOption.IGNORE_CASE)
            .find(unpacked)?.groupValues?.get(1)
            ?: Regex("""sources\s*:\s*\[\s*\{\s*file\s*:\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(res)?.groupValues?.get(1)
            ?: return

        if (source.contains(".m3u8", ignoreCase = true)) {
            M3u8Helper.generateM3u8(name, source, referer ?: "$mainUrl/").forEach(callback)
        } else {
            callback.invoke(
                newExtractorLink(
                    source = name,
                    name = name,
                    url = source,
                    type = INFER_TYPE
                ) {
                    this.referer = referer ?: "$mainUrl/"
                    this.quality = Qualities.Unknown.value
                }
            )
        }
    }
}

open class GMPlayer : ExtractorApi() {
    override val name = "GMPlayer"
    override val mainUrl = "https://gmplayer.xyz"
    override val requiresReferer = true

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val docText = app.get(url, referer = referer ?: "$mainUrl/").text
        val unpacked = getAndUnpack(docText)
        val source = Regex("""(?:file|src)\s*[:=]\s*["'](https?://[^"']+\.(?:m3u8|mp4)[^"']*)["']""", RegexOption.IGNORE_CASE)
            .find(unpacked)?.groupValues?.get(1)
            ?: return

        if (source.contains(".m3u8", ignoreCase = true)) {
            M3u8Helper.generateM3u8(name, source, referer ?: "$mainUrl/").forEach(callback)
        } else {
            callback.invoke(
                newExtractorLink(
                    source = name,
                    name = name,
                    url = source,
                    type = ExtractorLinkType.VIDEO
                ) {
                    this.referer = referer ?: "$mainUrl/"
                    this.quality = Qualities.Unknown.value
                }
            )
        }
    }
}
