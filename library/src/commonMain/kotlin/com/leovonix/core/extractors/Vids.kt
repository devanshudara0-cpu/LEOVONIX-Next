package com.leovonix.core.extractors

import com.leovonix.core.Prerelease
import com.leovonix.core.SubtitleFile
import com.leovonix.core.app
import com.leovonix.core.utils.ExtractorApi
import com.leovonix.core.utils.ExtractorLink
import com.leovonix.core.utils.newExtractorLink

open class Vids : ExtractorApi() {
    override val name: String = "Vids"
    override val mainUrl: String = "https://vids.st"
    override val requiresReferer: Boolean = false

    private val streamUrlRegex = Regex("""const url = "(.*?)";""")

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val doc = app.get(url).text
        val streamUrlMatch =
            streamUrlRegex.find(doc) ?: throw RuntimeException("vids: failed to find stream link")
        val streamUrl = streamUrlMatch.groupValues[1].replace("\\", "")

        callback.invoke(
            newExtractorLink(
                source = name,
                name = name,
                url = streamUrl
            )
        )
    }
}