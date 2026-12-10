package com.leovonix.core.actions.temp

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.fasterxml.jackson.annotation.JsonProperty
import com.leovonix.core.actions.OpenInAppAction
import com.leovonix.core.BuildConfig
import com.leovonix.core.SkipSerializationTest
import com.leovonix.core.ui.player.ExtractorUri
import com.leovonix.core.ui.player.SubtitleData
import com.leovonix.core.ui.player.SubtitleOrigin
import com.leovonix.core.ui.result.LinkLoadingResult
import com.leovonix.core.ui.result.ResultEpisode
import com.leovonix.core.utils.AppUtils.toJson
import com.leovonix.core.utils.DataStoreHelper.getViewPos
import com.leovonix.core.utils.DrmExtractorLink
import com.leovonix.core.utils.ExtractorLink
import com.leovonix.core.utils.ExtractorLinkPlayList
import com.leovonix.core.utils.ExtractorLinkType
import com.leovonix.core.utils.newExtractorLink
import com.leovonix.core.utils.Qualities
import com.leovonix.core.utils.SubtitleHelper.fromCodeToLangTagIETF
import com.leovonix.core.utils.SubtitleHelper.fromLanguageToTagIETF
import com.leovonix.core.utils.serializers.UriSerializer
import com.leovonix.core.utils.txt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * If you want to support LEOVONIX as an external player, then this shows how to play any video link
 * For basic interactions, just `intent.data = uri` works
 *
 * However for more advanced use, LEOVONIX also supports playlists of MinimalVideoLink and MinimalSubtitleLink with a `String[]` of JSON
 * These are passed as LINKS_EXTRA and SUBTITLE_EXTRA respectively
 */
@Suppress("Unused")
class LeoPackage : OpenInAppAction(
    appName = txt("LEOVONIX"),
    packageName = BuildConfig.APPLICATION_ID,
    intentClass = "com.leovonix.core.ui.player.DownloadedPlayerActivity"
) {
    override val oneSource: Boolean = false

    companion object {
        const val SUBTITLE_EXTRA: String = "subs" // Json of an array of MinimalVideoLink
        const val LINKS_EXTRA: String = "links" // Json of an array of MinimalSubtitleLink
        const val TITLE_EXTRA: String = "title" // Unused (String)
        const val ID_EXTRA: String =
            "id" // Identification number for the video(s), used to store start time (Int)
        const val POSITION_EXTRA: String = "pos" // Start time in MS (Long)
        const val DURATION_EXTRA: String = "dur" // Duration time in MS (Long)
    }

    @Serializable
    @SkipSerializationTest //.Uri has issues with Jackson
    data class MinimalVideoLink(
        @JsonProperty("uri") @SerialName("uri")
        @Serializable(with = UriSerializer::class)
        val uri: Uri?,
        @JsonProperty("url") @SerialName("url") val url: String?,
        @JsonProperty("mimeType") @SerialName("mimeType") val mimeType: String = "video/mp4",
        @JsonProperty("name") @SerialName("name") val name: String?,
        @JsonProperty("headers") @SerialName("headers") var headers: Map<String, String> = mapOf(),
        @JsonProperty("quality") @SerialName("quality") val quality: Int?,
    ) {
        companion object {
            fun fromExtractor(link: ExtractorLink): MinimalVideoLink = MinimalVideoLink(
                uri = null,
                url = link.url,
                name = link.name,
                mimeType = link.type.getMimeType(),
                headers = if (link.referer.isBlank()) emptyMap() else mapOf("referer" to link.referer) + link.headers,
                quality = link.quality
            )
        }

        suspend fun toExtractorLink(): Pair<ExtractorLink?, ExtractorUri?> =
            url?.let { url ->
                newExtractorLink(
                    source = "NONE",
                    name = name ?: "Unknown",
                    url = url,
                    type = ExtractorLinkType.entries.firstOrNull { ty -> ty.getMimeType() == mimeType }
                        ?: ExtractorLinkType.VIDEO) {

                    this@newExtractorLink.headers =
                        this@MinimalVideoLink.headers

                    this@newExtractorLink.quality =
                        this@MinimalVideoLink.quality ?: Qualities.Unknown.value
                }
            } to uri?.let { uri ->
                ExtractorUri(
                    uri = uri,
                    name = name ?: "Unknown",
                )
            }
    }

    @Serializable
    data class MinimalSubtitleLink(
        @JsonProperty("url") @SerialName("url") val url: String,
        @JsonProperty("mimeType") @SerialName("mimeType") val mimeType: String = "text/vtt",
        @JsonProperty("name") @SerialName("name") val name: String?,
        @JsonProperty("headers") @SerialName("headers") var headers: Map<String, String> = mapOf(),
    ) {
        companion object {
            fun fromSubtitle(sub: SubtitleData): MinimalSubtitleLink = MinimalSubtitleLink(
                url = sub.url,
                mimeType = sub.mimeType,
                name = sub.originalName,
                headers = sub.headers,
            )
        }

        fun toSubtitleData(): SubtitleData = SubtitleData(
            url = url,
            nameSuffix = "",
            mimeType = mimeType,
            originalName = name ?: "Unknown",
            headers = headers,
            origin = SubtitleOrigin.URL,
            languageCode = fromCodeToLangTagIETF(name) ?:
                           fromLanguageToTagIETF(name, true) ?:
                           name,
        )
    }

    override suspend fun putExtra(
        context: Context,
        intent: Intent,
        video: ResultEpisode,
        result: LinkLoadingResult,
        index: Int?
    ) {
        intent.apply {
            val position = getViewPos(video.id)?.position
            if (position != null)
                putExtra(POSITION_EXTRA, position)

            putExtra(ID_EXTRA, video.id)
            putExtra(TITLE_EXTRA, video.name)
            putExtra(
                SUBTITLE_EXTRA,
                result.subs.map { MinimalSubtitleLink.fromSubtitle(it).toJson() }.toTypedArray()
            )
            putExtra(
                LINKS_EXTRA,
                result.links.filter { it !is ExtractorLinkPlayList && it !is DrmExtractorLink }
                    .map { MinimalVideoLink.fromExtractor(it).toJson() }.toTypedArray()
            )
        }
    }

    override fun onResult(activity: Activity, intent: Intent?) {
        // No results yet
    }
}