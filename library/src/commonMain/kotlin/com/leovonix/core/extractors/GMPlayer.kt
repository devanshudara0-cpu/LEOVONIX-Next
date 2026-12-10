package com.leovonix.core.extractors

import com.leovonix.core.SubtitleFile
import com.leovonix.core.USER_AGENT
import com.leovonix.core.app
import com.leovonix.core.extractors.helper.JwPlayerHelper
import com.leovonix.core.utils.ExtractorApi
import com.leovonix.core.utils.ExtractorLink
import com.leovonix.core.utils.M3u8Helper
import com.leovonix.core.utils.getAndUnpack
import com.leovonix.core.utils.getPacked

open class GMPlayer : ExtractorApi() {
    override val name = "GMPlayer"
    override val mainUrl = "https://gmplayer.site"
    override val requiresReferer = true

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val ref = referer ?: "$mainUrl/"
        val headers = mapOf(
            "Referer" to ref,
            "User-Agent" to USER_AGENT,
        )
        val response = app.get(url, headers = headers)
        val text = response.text
        val script = if (!getPacked(text).isNullOrEmpty()) {
            getAndUnpack(text)
        } else {
            response.document.selectFirst("script:containsData(sources:)")?.data() ?: text
        }
        JwPlayerHelper.extractStreamLinks(script, name, mainUrl, callback, subtitleCallback, headers)

        Regex("""https?://[^\s"'<>]+?\.m3u8[^\s"'<>]*""").findAll(script).forEach { match ->
            M3u8Helper.generateM3u8(name, match.value, ref, headers = headers).forEach(callback)
        }
    }
}
