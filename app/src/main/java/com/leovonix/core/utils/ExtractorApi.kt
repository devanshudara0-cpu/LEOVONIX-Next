package com.leovonix.core.utils

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fleeksoft.ksoup.Ksoup
import com.leovonix.core.AudioFile
import com.leovonix.core.IDownloadableMinimum
import com.leovonix.core.SubtitleFile
import com.leovonix.core.USER_AGENT
import com.leovonix.core.app
import com.leovonix.core.extractors.Acefile
import com.leovonix.core.extractors.Chillx
import com.leovonix.core.extractors.Filegram
import com.leovonix.core.extractors.GMPlayer
import com.leovonix.core.extractors.Slmaxed
import com.leovonix.core.extractors.Ahvsh
import com.leovonix.core.extractors.Aico
import com.leovonix.core.extractors.Antarcticadocs
import com.leovonix.core.extractors.Asnwish
import com.leovonix.core.extractors.Auvexiug
import com.leovonix.core.extractors.Awish
import com.leovonix.core.extractors.BgwpCC
import com.leovonix.core.extractors.BigwarpArt
import com.leovonix.core.extractors.BigwarpIO
import com.leovonix.core.extractors.Blogger
import com.leovonix.core.extractors.ByseSX
import com.leovonix.core.extractors.Bysezejataos
import com.leovonix.core.extractors.ByseBuho
import com.leovonix.core.extractors.ByseVepoin
import com.leovonix.core.extractors.ByseQekaho
import com.leovonix.core.extractors.Cavanhabg
import com.leovonix.core.extractors.Cda
import com.leovonix.core.extractors.Cdnplayer
import com.leovonix.core.extractors.CdnwishCom
import com.leovonix.core.extractors.CloudMailRu
import com.leovonix.core.extractors.ContentX
import com.leovonix.core.extractors.CsstOnline
import com.leovonix.core.extractors.D0000d
import com.leovonix.core.extractors.D000dCom
import com.leovonix.core.extractors.DBfilm
import com.leovonix.core.extractors.Dailymotion
import com.leovonix.core.extractors.DatabaseGdrive
import com.leovonix.core.extractors.DatabaseGdrive2
import com.leovonix.core.extractors.DesuArcg
import com.leovonix.core.extractors.DesuDrive
import com.leovonix.core.extractors.DesuOdchan
import com.leovonix.core.extractors.DesuOdvip
import com.leovonix.core.extractors.Dhcplay
import com.leovonix.core.extractors.Dhtpre
import com.leovonix.core.extractors.Dokicloud
import com.leovonix.core.extractors.DoodCxExtractor
import com.leovonix.core.extractors.DoodLaExtractor
import com.leovonix.core.extractors.DoodPmExtractor
import com.leovonix.core.extractors.DoodShExtractor
import com.leovonix.core.extractors.DoodSoExtractor
import com.leovonix.core.extractors.DoodToExtractor
import com.leovonix.core.extractors.DoodWatchExtractor
import com.leovonix.core.extractors.DoodWfExtractor
import com.leovonix.core.extractors.DoodWsExtractor
import com.leovonix.core.extractors.DoodYtExtractor
import com.leovonix.core.extractors.Doodspro
import com.leovonix.core.extractors.Dsvplay
import com.leovonix.core.extractors.Doodporn
import com.leovonix.core.extractors.DoodstreamCom
import com.leovonix.core.extractors.Dooood
import com.leovonix.core.extractors.Ds2play
import com.leovonix.core.extractors.Ds2video
import com.leovonix.core.extractors.DsstOnline
import com.leovonix.core.extractors.Dumbalag
import com.leovonix.core.extractors.Dwish
import com.leovonix.core.extractors.Embedgram
import com.leovonix.core.extractors.EmturbovidExtractor
import com.leovonix.core.extractors.Evoload
import com.leovonix.core.extractors.Evoload1
import com.leovonix.core.extractors.Ewish
import com.leovonix.core.extractors.FEmbed
import com.leovonix.core.extractors.FEnet
import com.leovonix.core.extractors.Fastream
import com.leovonix.core.extractors.FeHD
import com.leovonix.core.extractors.Fembed9hd
import com.leovonix.core.extractors.FileMoon
import com.leovonix.core.extractors.FileMoonIn
import com.leovonix.core.extractors.FileMoonSx
import com.leovonix.core.extractors.FilemoonV2
import com.leovonix.core.extractors.Filesim
import com.leovonix.core.extractors.Firestream
import com.leovonix.core.extractors.FirestreamSite
import com.leovonix.core.extractors.Multimoviesshg
import com.leovonix.core.extractors.FlaswishCom
import com.leovonix.core.extractors.Flyfile
import com.leovonix.core.extractors.FourCX
import com.leovonix.core.extractors.FourPichive
import com.leovonix.core.extractors.FourPlayRu
import com.leovonix.core.extractors.Fplayer
import com.leovonix.core.extractors.FsstOnline
import com.leovonix.core.extractors.GDMirrorbot
import com.leovonix.core.extractors.GUpload
import com.leovonix.core.extractors.GamoVideo
import com.leovonix.core.extractors.Gdriveplayer
import com.leovonix.core.extractors.Gdriveplayerapi
import com.leovonix.core.extractors.Gdriveplayerapp
import com.leovonix.core.extractors.Gdriveplayerbiz
import com.leovonix.core.extractors.Gdriveplayerco
import com.leovonix.core.extractors.Gdriveplayerfun
import com.leovonix.core.extractors.Gdriveplayerio
import com.leovonix.core.extractors.Gdriveplayerme
import com.leovonix.core.extractors.Gdriveplayerorg
import com.leovonix.core.extractors.Gdriveplayerus
import com.leovonix.core.extractors.Geodailymotion
import com.leovonix.core.extractors.Gofile
import com.leovonix.core.extractors.GoodstreamExtractor
import com.leovonix.core.extractors.Guccihide
import com.leovonix.core.extractors.Guxhag
import com.leovonix.core.extractors.HDMomPlayer
import com.leovonix.core.extractors.HDPlayerSystem
import com.leovonix.core.extractors.HDStreamAble
import com.leovonix.core.extractors.Habetar
import com.leovonix.core.extractors.Handfacesnap
import com.leovonix.core.extractors.Haxloppd
import com.leovonix.core.extractors.Hexload
import com.leovonix.core.extractors.Hgcloudto
import com.leovonix.core.extractors.HglinkTo
import com.leovonix.core.extractors.HgplayCDN
import com.leovonix.core.extractors.Hotlinger
import com.leovonix.core.extractors.HubCloud
import com.leovonix.core.extractors.Hxfile
import com.leovonix.core.extractors.HlsWish
import com.leovonix.core.extractors.HubuCloud
import com.leovonix.core.extractors.InternetArchive
import com.leovonix.core.extractors.JWPlayer
import com.leovonix.core.extractors.Jeniusplay
import com.leovonix.core.extractors.Jodwish
import com.leovonix.core.extractors.Keephealth
import com.leovonix.core.extractors.KotakAnimeid
import com.leovonix.core.extractors.Kotakajair
import com.leovonix.core.extractors.Krakenfiles
import com.leovonix.core.extractors.Kswplayer
import com.leovonix.core.extractors.LayarKaca
import com.leovonix.core.extractors.Linkbox
import com.leovonix.core.extractors.LuluStream
import com.leovonix.core.extractors.Lulustream1
import com.leovonix.core.extractors.Lulustream2
import com.leovonix.core.extractors.Luluvdoo
import com.leovonix.core.extractors.Luxubu
import com.leovonix.core.extractors.Lvturbo
import com.leovonix.core.extractors.MailRu
import com.leovonix.core.extractors.Maxstream
import com.leovonix.core.extractors.Mediafire
import com.leovonix.core.extractors.Megacloud
import com.leovonix.core.extractors.Meownime
import com.leovonix.core.extractors.MetaGnathTuggers
import com.leovonix.core.extractors.MixDrop
import com.leovonix.core.extractors.MixDropAg
import com.leovonix.core.extractors.MixDropBz
import com.leovonix.core.extractors.MixDropCh
import com.leovonix.core.extractors.MixDropTo
import com.leovonix.core.extractors.MixDropPs
import com.leovonix.core.extractors.Mdy
import com.leovonix.core.extractors.MixDropSi
import com.leovonix.core.extractors.MxDropTo
import com.leovonix.core.extractors.Movhide
import com.leovonix.core.extractors.Moviehab
import com.leovonix.core.extractors.MoviehabNet
import com.leovonix.core.extractors.Moviesm4u
import com.leovonix.core.extractors.Mp4Upload
import com.leovonix.core.extractors.Multimovies
import com.leovonix.core.extractors.Mvidoo
import com.leovonix.core.extractors.MyVidPlay
import com.leovonix.core.extractors.Mwish
import com.leovonix.core.extractors.Namefacesnap
import com.leovonix.core.extractors.Nameitweb
import com.leovonix.core.extractors.NathanFromSubject
import com.leovonix.core.extractors.Nekostream
import com.leovonix.core.extractors.Nekowish
import com.leovonix.core.extractors.Neonime7n
import com.leovonix.core.extractors.Neonime8n
import com.leovonix.core.extractors.Obeywish
import com.leovonix.core.extractors.Odnoklassniki
import com.leovonix.core.extractors.Odysseusa
import com.leovonix.core.extractors.OkRuHTTP
import com.leovonix.core.extractors.OkRuHTTPMobile
import com.leovonix.core.extractors.OkRuSSL
import com.leovonix.core.extractors.OkRuSSLMobile
import com.leovonix.core.extractors.PeaceMakerst
import com.leovonix.core.extractors.Peytonepre
import com.leovonix.core.extractors.Pichive
import com.leovonix.core.extractors.PixelDrain
import com.leovonix.core.extractors.PixelDrainDev
import com.leovonix.core.extractors.PlayLtXyz
import com.leovonix.core.extractors.PlayRu
import com.leovonix.core.extractors.PlayerVoxzer
import com.leovonix.core.extractors.Playerwish
import com.leovonix.core.extractors.Playmate
import com.leovonix.core.extractors.Playmogo
import com.leovonix.core.extractors.Rabbitstream
import com.leovonix.core.extractors.RapidVid
import com.leovonix.core.extractors.Rasacintaku
import com.leovonix.core.extractors.SBfull
import com.leovonix.core.extractors.Sbasian
import com.leovonix.core.extractors.Sbface
import com.leovonix.core.extractors.Sbflix
import com.leovonix.core.extractors.Sblona
import com.leovonix.core.extractors.Sblongvu
import com.leovonix.core.extractors.Sbnet
import com.leovonix.core.extractors.Sbrapid
import com.leovonix.core.extractors.Sbsonic
import com.leovonix.core.extractors.Sbspeed
import com.leovonix.core.extractors.Sbthe
import com.leovonix.core.extractors.SecvideoOnline
import com.leovonix.core.extractors.Sendvid
import com.leovonix.core.extractors.Server1uns
import com.leovonix.core.extractors.SfastwishCom
import com.leovonix.core.extractors.ShaveTape
import com.leovonix.core.extractors.SibNet
import com.leovonix.core.extractors.Simpulumlamerop
import com.leovonix.core.extractors.Smoothpre
import com.leovonix.core.extractors.Sobreatsesuyp
import com.leovonix.core.extractors.Ssbstream
import com.leovonix.core.extractors.StreamEmbed
import com.leovonix.core.extractors.StreamHLS
import com.leovonix.core.extractors.StreamM4u
import com.leovonix.core.extractors.StreamSB
import com.leovonix.core.extractors.StreamSB1
import com.leovonix.core.extractors.StreamSB10
import com.leovonix.core.extractors.StreamSB11
import com.leovonix.core.extractors.StreamSB2
import com.leovonix.core.extractors.StreamSB3
import com.leovonix.core.extractors.StreamSB4
import com.leovonix.core.extractors.StreamSB5
import com.leovonix.core.extractors.StreamSB6
import com.leovonix.core.extractors.StreamSB7
import com.leovonix.core.extractors.StreamSB8
import com.leovonix.core.extractors.StreamSB9
import com.leovonix.core.extractors.StreamSilk
import com.leovonix.core.extractors.StreamTape
import com.leovonix.core.extractors.StreamTapeNet
import com.leovonix.core.extractors.StreamTapeXyz
import com.leovonix.core.extractors.Watchadsontape
import com.leovonix.core.extractors.StreamWishExtractor
import com.leovonix.core.extractors.StreamhideCom
import com.leovonix.core.extractors.StreamhideTo
import com.leovonix.core.extractors.Streamhub2
import com.leovonix.core.extractors.Streamlare
import com.leovonix.core.extractors.StreamoUpload
import com.leovonix.core.extractors.Streamplay
import com.leovonix.core.extractors.Streamsss
import com.leovonix.core.extractors.Streamwish2
import com.leovonix.core.extractors.Strwish
import com.leovonix.core.extractors.Strwish2
import com.leovonix.core.extractors.Supervideo
import com.leovonix.core.extractors.Swdyu
import com.leovonix.core.extractors.Swhoi
import com.leovonix.core.extractors.TRsTX
import com.leovonix.core.extractors.Tantifilm
import com.leovonix.core.extractors.TauVideo
import com.leovonix.core.extractors.Techinmind
import com.leovonix.core.extractors.Tubeless
import com.leovonix.core.extractors.Uasopt
import com.leovonix.core.extractors.Up4FunTop
import com.leovonix.core.extractors.Up4Stream
import com.leovonix.core.extractors.Upstream
import com.leovonix.core.extractors.UpstreamExtractor
import com.leovonix.core.extractors.Uqload
import com.leovonix.core.extractors.Uqload1
import com.leovonix.core.extractors.Uqload2
import com.leovonix.core.extractors.Uqloadcx
import com.leovonix.core.extractors.Uqloadbz
import com.leovonix.core.extractors.UqloadsXyz
import com.leovonix.core.extractors.Urochsunloath
import com.leovonix.core.extractors.Userload
import com.leovonix.core.extractors.Userscloud
import com.leovonix.core.extractors.Uservideo
import com.leovonix.core.extractors.Videa
import com.leovonix.core.extractors.Vicloud
import com.leovonix.core.extractors.VidHidePro
import com.leovonix.core.extractors.VidHidePro1
import com.leovonix.core.extractors.VidHidePro2
import com.leovonix.core.extractors.VidHidePro3
import com.leovonix.core.extractors.VidHidePro4
import com.leovonix.core.extractors.VidHidePro5
import com.leovonix.core.extractors.VidHidePro6
import com.leovonix.core.extractors.VidHideHub
import com.leovonix.core.extractors.Ryderjet
import com.leovonix.core.extractors.Streamcash
import com.leovonix.core.extractors.Thebesthostertv
import com.leovonix.core.extractors.VidChampions
import com.leovonix.core.extractors.VidMoxy
import com.leovonix.core.extractors.VidStack
import com.leovonix.core.extractors.VideoSeyred
import com.leovonix.core.extractors.Videzz
import com.leovonix.core.extractors.Vidgomunime
import com.leovonix.core.extractors.Vidgomunimesb
import com.leovonix.core.extractors.VidhideExtractor
import com.leovonix.core.extractors.Vidmoly
import com.leovonix.core.extractors.Vidmolyme
import com.leovonix.core.extractors.Vidmolyto
import com.leovonix.core.extractors.Vidmolybiz
import com.leovonix.core.extractors.Vido
import com.leovonix.core.extractors.Vidoza
import com.leovonix.core.extractors.VinovoSi
import com.leovonix.core.extractors.VinovoTo
import com.leovonix.core.extractors.VidNest
import com.leovonix.core.extractors.VidaaraxCom
import com.leovonix.core.extractors.VidaaraxNet
import com.leovonix.core.extractors.Vidara
import com.leovonix.core.extractors.VidaraSo
import com.leovonix.core.extractors.Vidaraa
import com.leovonix.core.extractors.Vidaratem
import com.leovonix.core.extractors.Vidaraw
import com.leovonix.core.extractors.Vidarax
import com.leovonix.core.extractors.Vidavaca
import com.leovonix.core.extractors.Vide0Net
import com.leovonix.core.extractors.Vidmatrixa
import com.leovonix.core.extractors.Vids
import com.leovonix.core.extractors.Vidsonic
import com.leovonix.core.extractors.Vixeo
import com.leovonix.core.extractors.VkExtractor
import com.leovonix.core.extractors.Voe
import com.leovonix.core.extractors.Voe1
import com.leovonix.core.extractors.Voe2
import com.leovonix.core.extractors.Vtbe
import com.leovonix.core.extractors.Wibufile
import com.leovonix.core.extractors.WishembedPro
import com.leovonix.core.extractors.Wishfast
import com.leovonix.core.extractors.Wishonly
import com.leovonix.core.extractors.XStreamCdn
import com.leovonix.core.extractors.Xenolyzb
import com.leovonix.core.extractors.Yipsu
import com.leovonix.core.extractors.YourUpload
import com.leovonix.core.extractors.YoutubeExtractor
import com.leovonix.core.extractors.YoutubeMobileExtractor
import com.leovonix.core.extractors.YoutubeNoCookieExtractor
import com.leovonix.core.extractors.YoutubeShortLinkExtractor
import com.leovonix.core.extractors.Yufiles
import com.leovonix.core.extractors.Yuguaab
import com.leovonix.core.extractors.Zplayer
import com.leovonix.core.extractors.ZplayerV2
import com.leovonix.core.extractors.Ztreamhub
import com.leovonix.core.mvvm.logError
import com.leovonix.core.utils.Coroutines.atomicListOf
import io.ktor.http.Url
import io.ktor.http.decodeURLPart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlin.coroutines.cancellation.CancellationException
import kotlin.uuid.Uuid
import kotlin.uuid.toJavaUuid
import kotlin.uuid.toKotlinUuid

/**
 * For use in the ConcatenatingMediaSource.
 * If features are missing (headers), please report and we can add it.
 * @param durationUs use Long.toUs() for easier input
 * */
data class PlayListItem(
    val url: String,
    val durationUs: Long,
)

/**
 * Converts Seconds to MicroSeconds, multiplication by 1_000_000
 * */
fun Long.toUs(): Long {
    return this * 1_000_000
}

/**
 * If your site has an unorthodox m3u8-like system where there are multiple smaller videos concatenated
 * use this.
 * */
@Suppress("DEPRECATION")
data class ExtractorLinkPlayList(
    override val source: String,
    override val name: String,
    val playlist: List<PlayListItem>,
    override var referer: String,
    override var quality: Int,
    override var headers: Map<String, String> = mapOf(),
    /** Used for getExtractorVerifierJob() */
    override var extractorData: String? = null,
    override var type: ExtractorLinkType,
    override var audioTracks: List<AudioFile> = emptyList(),
) : ExtractorLink(
    source = source,
    name = name,
    url = "",
    referer = referer,
    quality = quality,
    headers = headers,
    extractorData = extractorData,
    type = type,
    audioTracks = audioTracks
) {
    constructor(
        source: String,
        name: String,
        playlist: List<PlayListItem>,
        referer: String,
        quality: Int,
        isM3u8: Boolean = false,
        headers: Map<String, String> = mapOf(),
        extractorData: String? = null,
    ) : this(
        source = source,
        name = name,
        playlist = playlist,
        referer = referer,
        quality = quality,
        type = if (isM3u8) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO,
        headers = headers,
        extractorData = extractorData,
    )
}

/** Metadata about the file type used for downloads and exoplayer hint,
 * if you respond with the wrong one the file will fail to download or be played */
enum class ExtractorLinkType {
    /** Single stream of bytes no matter the actual file type */
    VIDEO,

    /** Split into several .ts files, has support for encrypted m3u8s */
    M3U8,

    /** Like m3u8 but uses xml, currently no download support */
    DASH,

    /** No support at the moment */
    TORRENT,

    /** No support at the moment */
    MAGNET;

    // See https://www.iana.org/assignments/media-types/media-types.xhtml
    @JsonIgnore
    fun getMimeType(): String {
        return when (this) {
            VIDEO -> "video/mp4"
            M3U8 -> "application/x-mpegURL"
            DASH -> "application/dash+xml"
            TORRENT -> "application/x-bittorrent"
            MAGNET -> "application/x-bittorrent"
        }
    }
}

private fun inferTypeFromUrl(url: String): ExtractorLinkType {
    val path = try {
        Url(url).encodedPath.decodeURLPart()
    } catch (_: Throwable) {
        // don't log magnet links as errors
        null
    }
    return when {
        path?.endsWith(".m3u8") == true -> ExtractorLinkType.M3U8
        path?.endsWith(".mpd") == true -> ExtractorLinkType.DASH
        path?.endsWith(".torrent") == true -> ExtractorLinkType.TORRENT
        url.startsWith("magnet:") -> ExtractorLinkType.MAGNET
        else -> ExtractorLinkType.VIDEO
    }
}

val INFER_TYPE: ExtractorLinkType? = null

/**
 * [Uuid] for the ClearKey DRM scheme.
 *
 *
 * ClearKey is supported on Android devices running Android 5.0 (API Level 21) and up.
 */
val CLEARKEY_DRM_UUID = Uuid.fromLongs(-0x1d8e62a7567a4c37L, 0x781AB030AF78D30EL)

/**
 * [Uuid] for the Widevine DRM scheme.
 *
 *
 * Widevine is supported on Android devices running Android 4.3 (API Level 18) and up.
 */
val WIDEVINE_DRM_UUID = Uuid.fromLongs(-0x121074568629b532L, -0x5c37d8232ae2de13L)

/**
 * [Uuid] for the PlayReady DRM scheme.
 *
 *
 * PlayReady is supported on all AndroidTV devices. Note that most other Android devices do not
 * provide PlayReady support.
 */
val PLAYREADY_DRM_UUID = Uuid.fromLongs(-0x65fb0f8667bfbd7aL, -0x546d19a41f77a06bL)

// Deprecate after next stable

// @Deprecated("Use CLEARKEY_DRM_UUID", ReplaceWith("CLEARKEY_DRM_UUID"), level = DeprecationLevel.WARNING)
val CLEARKEY_UUID = CLEARKEY_DRM_UUID.toJavaUuid()

// @Deprecated("Use WIDEVINE_DRM_UUID", ReplaceWith("WIDEVINE_DRM_UUID"), level = DeprecationLevel.WARNING)
val WIDEVINE_UUID = WIDEVINE_DRM_UUID.toJavaUuid()

// @Deprecated("Use PLAYREADY_DRM_UUID", ReplaceWith("PLAYREADY_DRM_UUID"), level = DeprecationLevel.WARNING)
val PLAYREADY_UUID = PLAYREADY_DRM_UUID.toJavaUuid()

suspend fun newExtractorLink(
    source: String,
    name: String,
    url: String,
    type: ExtractorLinkType? = null,
    initializer: suspend ExtractorLink.() -> Unit = { }
): ExtractorLink {

    @Suppress("DEPRECATION_ERROR")
    val builder =
        ExtractorLink(
            source = source,
            name = name,
            url = url,
            type = type ?: INFER_TYPE
        )

    builder.initializer()
    return builder
}

// Deprecate after next stable
/* @Deprecated(
    message = "Use Kotlin Uuid (kotlin.uuid.Uuid) instead of Java UUID.",
    level = DeprecationLevel.WARNING,
) */
suspend fun newDrmExtractorLink(
    source: String,
    name: String,
    url: String,
    type: ExtractorLinkType? = null,
    uuid: java.util.UUID,
    initializer: suspend DrmExtractorLink.() -> Unit = { }
): DrmExtractorLink {
    @Suppress("DEPRECATION_ERROR")
    val builder =
        DrmExtractorLink(
            source = source,
            name = name,
            url = url,
            uuid = uuid.toKotlinUuid(),
            type = type ?: INFER_TYPE
        )

    builder.initializer()
    return builder
}

suspend fun newDrmExtractorLink(
    source: String,
    name: String,
    url: String,
    type: ExtractorLinkType? = null,
    uuid: Uuid,
    initializer: suspend DrmExtractorLink.() -> Unit = {},
): DrmExtractorLink {
    @Suppress("DEPRECATION_ERROR")
    val builder =
        DrmExtractorLink(
            source = source,
            name = name,
            url = url,
            uuid = uuid,
            type = type ?: INFER_TYPE
        )

    builder.initializer()
    return builder
}

/** Class holds extracted DRM media info to be passed to the player.
 * @property source Name of the media source, appears on player layout.
 * @property name Title of the media, appears on player layout.
 * @property url Url string of media file
 * @property referer Referer that will be used by network request.
 * @property quality Quality of the media file
 * @property headers Headers <String, String> map that will be used by network request.
 * @property extractorData Used for getExtractorVerifierJob()
 * @property type the type of the media, use [INFER_TYPE] if you want to auto infer the type from the url
 * @property kid  Base64 value of The KID element (Key Id) contains the identifier of the key associated with a license.
 * @property key Base64 value of Key to be used to decrypt the media file.
 * @property uuid Drm [Uuid] [WIDEVINE_DRM_UUID], [PLAYREADY_DRM_UUID], [CLEARKEY_DRM_UUID] (by default) .. etc
 * @property kty Key type "oct" (octet sequence) by default
 * @property keyRequestParameters Parameters that will used to request the key.
 * @see newDrmExtractorLink
 * */
@Suppress("DEPRECATION")
open class DrmExtractorLink private constructor(
    override val source: String,
    override val name: String,
    override val url: String,
    override var referer: String,
    override var quality: Int,
    override var headers: Map<String, String> = mapOf(),
    /** Used for getExtractorVerifierJob() */
    override var extractorData: String? = null,
    override var type: ExtractorLinkType,
    open var kid: String? = null,
    open var key: String? = null,
    open var uuid: Uuid,
    open var kty: String? = null,
    open var keyRequestParameters: HashMap<String, String>,
    open var licenseUrl: String? = null,
    override var audioTracks: List<AudioFile> = emptyList(),
) : ExtractorLink(
    source, name, url, referer, quality, headers, extractorData, type, audioTracks
) {
    @Deprecated("Use newDrmExtractorLink", level = DeprecationLevel.ERROR)
    constructor(
        source: String,
        name: String,
        url: String,
        referer: String? = null,
        quality: Int? = null,
        /** the type of the media, use INFER_TYPE if you want to auto infer the type from the url */
        type: ExtractorLinkType? = INFER_TYPE,
        headers: Map<String, String> = mapOf(),
        /** Used for getExtractorVerifierJob() */
        extractorData: String? = null,
        kid: String? = null,
        key: String? = null,
        uuid: Uuid = CLEARKEY_DRM_UUID,
        kty: String? = "oct",
        keyRequestParameters: HashMap<String, String> = hashMapOf(),
        licenseUrl: String? = null,
    ) : this(
        source = source,
        name = name,
        url = url,
        referer = referer ?: "",
        quality = quality ?: Qualities.Unknown.value,
        headers = headers,
        extractorData = extractorData,
        type = type ?: inferTypeFromUrl(url),
        kid = kid,
        key = key,
        uuid = uuid,
        keyRequestParameters = keyRequestParameters,
        kty = kty,
        licenseUrl = licenseUrl,
    )

    @Deprecated("Use newDrmExtractorLink", level = DeprecationLevel.ERROR)
    constructor(
        source: String,
        name: String,
        url: String,
        referer: String,
        quality: Int,
        /** the type of the media, use INFER_TYPE if you want to auto infer the type from the url */
        type: ExtractorLinkType?,
        headers: Map<String, String> = mapOf(),
        /** Used for getExtractorVerifierJob() */
        extractorData: String? = null,
        kid: String? = null,
        key: String? = null,
        uuid: Uuid = CLEARKEY_DRM_UUID,
        kty: String? = "oct",
        keyRequestParameters: HashMap<String, String> = hashMapOf(),
        licenseUrl: String? = null,
    ) : this(
        source = source,
        name = name,
        url = url,
        referer = referer,
        quality = quality,
        headers = headers,
        extractorData = extractorData,
        type = type ?: inferTypeFromUrl(url),
        kid = kid,
        key = key,
        uuid = uuid,
        keyRequestParameters = keyRequestParameters,
        kty = kty,
        licenseUrl = licenseUrl,
    )

    @Deprecated(message = "Use Kotlin Uuid", level = DeprecationLevel.HIDDEN)
    fun setUuid(uuid: java.util.UUID) {
        this.uuid = uuid.toKotlinUuid()
    }

    @Deprecated(message = "Use Kotlin Uuid", level = DeprecationLevel.HIDDEN)
    fun getUuid(): java.util.UUID = this.uuid.toJavaUuid()
}

/** Class holds extracted media info to be passed to the player.
 * @property source Name of the media source, appears on player layout.
 * @property name Title of the media, appears on player layout.
 * @property url Url string of media file
 * @property referer Referer that will be used by network request.
 * @property quality Quality of the media file
 * @property headers Headers <String, String> map that will be used by network request.
 * @property extractorData Used for getExtractorVerifierJob()
 * @property type Extracted link type (Video, M3u8, Dash, Torrent or Magnet)
 * @property audioTracks List of separate audio tracks that can be used with this video
 * @see newExtractorLink
 * */
@Serializable
open class ExtractorLink
@Deprecated("Use newExtractorLink", level = DeprecationLevel.WARNING)
constructor(
    @SerialName("source") open val source: String,
    @SerialName("name") open val name: String,
    @SerialName("url") override val url: String,
    @SerialName("referer") override var referer: String,
    @SerialName("quality") open var quality: Int,
    @SerialName("headers") override var headers: Map<String, String> = mapOf(),
    /** Used for getExtractorVerifierJob() */
    @SerialName("extractorData") open var extractorData: String? = null,
    @SerialName("type") open var type: ExtractorLinkType,
    /** List of separate audio tracks that can be merged with this video */
    @SerialName("audioTracks") open var audioTracks: List<AudioFile> = emptyList(),
) : IDownloadableMinimum {
    @get:JsonIgnore val isM3u8: Boolean get() = type == ExtractorLinkType.M3U8
    @get:JsonIgnore val isDash: Boolean get() = type == ExtractorLinkType.DASH

    // Cached video size
    @Transient private var videoSize: Long? = null

    /**
     * Get video size in bytes with one head request. Only available for ExtractorLinkType.Video
     * @param timeoutSeconds timeout of the head request.
     */
    suspend fun getVideoSize(timeoutSeconds: Long = 3L): Long? {
        // Content-Length is not applicable to other types of formats
        if (this.type != ExtractorLinkType.VIDEO) return null

        videoSize = videoSize ?: runCatching {
            val response =
                app.head(this.url, headers = headers, referer = referer, timeout = timeoutSeconds)
            response.headers["Content-Length"]?.toLong()
        }.getOrNull()

        return videoSize
    }

    @JsonIgnore
    fun getAllHeaders(): Map<String, String> {
        if (referer.isBlank()) {
            return headers
        } else if (headers.keys.none { it.equals("referer", ignoreCase = true) }) {
            return headers + mapOf("referer" to referer)
        }
        return headers
    }

    @Suppress("DEPRECATION")
    @Deprecated("Use newExtractorLink", level = DeprecationLevel.ERROR)
    constructor(
        source: String,
        name: String,
        url: String,
        referer: String? = null,
        quality: Int? = null,
        /** the type of the media, use INFER_TYPE if you want to auto infer the type from the url */
        type: ExtractorLinkType? = INFER_TYPE,
        headers: Map<String, String> = mapOf(),
        /** Used for getExtractorVerifierJob() */
        extractorData: String? = null,
    ) : this(
        source = source,
        name = name,
        url = url,
        referer = referer ?: "",
        quality = quality ?: Qualities.Unknown.value,
        headers = headers,
        extractorData = extractorData,
        type = type ?: inferTypeFromUrl(url)
    )

    @Suppress("DEPRECATION")
    @Deprecated("Use newExtractorLink", level = DeprecationLevel.ERROR)
    constructor(
        source: String,
        name: String,
        url: String,
        referer: String,
        quality: Int,
        /** the type of the media, use INFER_TYPE if you want to auto infer the type from the url */
        type: ExtractorLinkType?,
        headers: Map<String, String> = mapOf(),
        /** Used for getExtractorVerifierJob() */
        extractorData: String? = null,
    ) : this(
        source = source,
        name = name,
        url = url,
        referer = referer,
        quality = quality,
        headers = headers,
        extractorData = extractorData,
        type = type ?: inferTypeFromUrl(url)
    )

    /**
     * Old constructor without isDash, allows for backwards compatibility with extensions.
     * Should be removed after all extensions have updated their leo.jar
     **/
    @Suppress("DEPRECATION_ERROR")
    @Deprecated("Use newExtractorLink", level = DeprecationLevel.ERROR)
    constructor(
        source: String,
        name: String,
        url: String,
        referer: String,
        quality: Int,
        isM3u8: Boolean = false,
        headers: Map<String, String> = mapOf(),
        /** Used for getExtractorVerifierJob() */
        extractorData: String? = null
    ) : this(source, name, url, referer, quality, isM3u8, headers, extractorData, false)

    @Suppress("DEPRECATION")
    @Deprecated("Use newExtractorLink", level = DeprecationLevel.ERROR)
    constructor(
        source: String,
        name: String,
        url: String,
        referer: String,
        quality: Int,
        isM3u8: Boolean = false,
        headers: Map<String, String> = mapOf(),
        /** Used for getExtractorVerifierJob() */
        extractorData: String? = null,
        isDash: Boolean,
    ) : this(
        source = source,
        name = name,
        url = url,
        referer = referer,
        quality = quality,
        headers = headers,
        extractorData = extractorData,
        type = if (isDash) ExtractorLinkType.DASH else if (isM3u8) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO
    )

    override fun toString(): String {
        return "ExtractorLink(name=$name, url=$url, referer=$referer, type=$type)"
    }
}

/**
 * Removes https:// and www.
 * To match urls regardless of schema, perhaps Url() can be used?
 */
val schemaStripRegex = Regex("""^(https:|)//(www\.|)""")

enum class Qualities(var value: Int, val defaultPriority: Int) {
    Unknown(400, 4),
    P144(144, 0), // 144p
    P240(240, 2), // 240p
    P360(360, 3), // 360p
    P480(480, 4), // 480p
    P720(720, 5), // 720p
    P1080(1080, 6), // 1080p
    P1440(1440, 7), // 1440p
    P2160(2160, 8); // 4k or 2160p

    companion object {
        fun getStringByInt(qual: Int?): String {
            return when (qual) {
                0 -> "Auto"
                Unknown.value -> ""
                P2160.value -> "4K"
                null -> ""
                else -> "${qual}p"
            }
        }

        fun getStringByIntFull(quality: Int): String {
            return when (quality) {
                0 -> "Auto"
                Unknown.value -> "Unknown"
                P2160.value -> "4K"
                else -> "${quality}p"
            }
        }
    }
}

fun getQualityFromName(qualityName: String?): Int {
    if (qualityName == null)
        return Qualities.Unknown.value

    val match = qualityName.lowercase().replace("p", "").trim()
    return when (match) {
        "4k" -> Qualities.P2160
        else -> null
    }?.value ?: match.toIntOrNull() ?: Qualities.Unknown.value
}

private val packedRegex = Regex("""eval\(function\(p,a,c,k,e,.*\)\)""")
fun getPacked(string: String): String? {
    return packedRegex.find(string)?.value
}

fun getAndUnpack(string: String): String {
    val packedText = getPacked(string)
    return JsUnpacker(packedText).unpack() ?: string
}

suspend fun unshortenLinkSafe(url: String): String {
    return try {
        if (ShortLink.isShortLink(url))
            ShortLink.unshorten(url)
        else url
    } catch (e: Exception) {
        logError(e)
        url
    }
}

suspend fun loadExtractor(
    url: String,
    subtitleCallback: (SubtitleFile) -> Unit,
    callback: (ExtractorLink) -> Unit
): Boolean {
    return loadExtractor(
        url = url,
        referer = null,
        subtitleCallback = subtitleCallback,
        callback = callback
    )
}


/**
 * Tries to load the appropriate extractor based on link, returns true if any extractor is loaded.
 * */
@Throws(CancellationException::class)
suspend fun loadExtractor(
    url: String,
    referer: String? = null,
    subtitleCallback: (SubtitleFile) -> Unit,
    callback: (ExtractorLink) -> Unit
): Boolean {
    // Ensure this coroutine has not timed out
    coroutineScope { ensureActive() }

    val currentUrl = unshortenLinkSafe(url)
    val compareUrl = currentUrl.lowercase().replace(schemaStripRegex, "")

    // Iterate in reverse order so the new registered ExtractorApi takes priority
    for (index in extractorApis.lastIndex downTo 0) {
        val extractor = extractorApis[index]
        if (compareUrl.startsWith(extractor.mainUrl.replace(schemaStripRegex, ""))) {
            try {
                extractor.getUrl(currentUrl, referer, subtitleCallback, callback)
            } catch (e: Exception) {
                logError(e)
                // Rethrow if we have timed out
                if (e is CancellationException) {
                    throw e
                }
            }
            return true
        }
    }

    // this is to match mirror domains - like example.com, example.net
    for (index in extractorApis.lastIndex downTo 0) {
        val extractor = extractorApis[index]
        if (Levenshtein.partialRatio(
                extractor.mainUrl,
                currentUrl
            ) > 80
        ) {
            try {
                extractor.getUrl(currentUrl, referer, subtitleCallback, callback)
            } catch (e: Exception) {
                logError(e)
                // Rethrow if we have timed out
                if (e is CancellationException) {
                    throw e
                }
            }
            return true
        }
    }

    return false
}

val extractorApis: AtomicMutableList<ExtractorApi> = atomicListOf(
    //AllProvider(),
    Mp4Upload(),
    StreamTape(),
    StreamTapeNet(),
    ShaveTape(),
    StreamTapeXyz(),
    Watchadsontape(),

    //mixdrop extractors
    MixDropBz(),
    MixDropCh(),
    MixDropTo(),
    MixDropAg(),
    MixDrop(),
    MixDropPs(),
    Mdy(),
    MxDropTo(),
    MixDropSi(),

    XStreamCdn(),

    StreamSB(),
    Sblona(),
    Vidgomunimesb(),
    StreamSilk(),
    StreamSB1(),
    StreamSB2(),
    StreamSB3(),
    StreamSB4(),
    StreamSB5(),
    StreamSB6(),
    StreamSB7(),
    StreamSB8(),
    StreamSB9(),
    StreamSB10(),
    StreamSB11(),
    SBfull(),
    // Streamhub(), cause Streamhub2() works
    Streamhub2(),
    Ssbstream(),
    Sbthe(),
    Vidgomunime(),
    Sbflix(),
    Streamsss(),
    Sbspeed(),
    Sbsonic(),
    Sbface(),
    Sbrapid(),
    Lvturbo(),

    Fastream(),
    Videa(),
    FEmbed(),
    FeHD(),
    Fplayer(),
    DBfilm(),
    Luxubu(),
    LayarKaca(),
    Rasacintaku(),
    FEnet(),
    Kotakajair(),
    Cdnplayer(),
    //  WatchSB(), 'cause StreamSB.kt works
    Uqload(),
    Uqload1(),
    Uqload2(),
    Uqloadcx(),
    Uqloadbz(),
    Evoload(),
    Evoload1(),
    UpstreamExtractor(),

    Odnoklassniki(),
    TauVideo(),
    SibNet(),
    ContentX(),
    Hotlinger(),
    FourCX(),
    PlayRu(),
    FourPlayRu(),
    Pichive(),
    FourPichive(),
    HDMomPlayer(),
    HDPlayerSystem(),
    VideoSeyred(),
    PeaceMakerst(),
    HDStreamAble(),
    RapidVid(),
    TRsTX(),
    VidMoxy(),
    Sobreatsesuyp(),
    PixelDrain(),
    PixelDrainDev(),
    MailRu(),

    OkRuSSL(),
    OkRuSSLMobile(),
    OkRuHTTP(),
    OkRuHTTPMobile(),
    Sendvid(),

    // dood extractors
    DoodCxExtractor(),
    DoodPmExtractor(),
    DoodToExtractor(),
    DoodSoExtractor(),
    DoodLaExtractor(),
    Dooood(),
    D0000d(),
    D000dCom(),
    DoodstreamCom(),
    DoodWsExtractor(),
    DoodShExtractor(),
    DoodWatchExtractor(),
    DoodWfExtractor(),
    DoodYtExtractor(),
    Doodspro(),
    Dsvplay(),

    // GenericM3U8(),
    Zplayer(),
    ZplayerV2(),
    Upstream(),

    Maxstream(),
    Tantifilm(),
    Userload(),
    Supervideo(),
    Streamcash(),

    // StreamSB.kt works
    //  SBPlay(),
    //  SBPlay1(),
    //  SBPlay2(),

    PlayerVoxzer(),

    Blogger(),
    YourUpload(),

    Hxfile(),
    KotakAnimeid(),
    Neonime8n(),
    Neonime7n(),
    Yufiles(),
    Aico(),

    JWPlayer(),
    Meownime(),
    DesuArcg(),
    DesuOdchan(),
    DesuOdvip(),
    DesuDrive(),


    Keephealth(),
    Sbnet(),
    Sbasian(),
    Sblongvu(),
    Fembed9hd(),
    StreamM4u(),
    Krakenfiles(),
    Gofile(),
    Vicloud(),
    Uservideo(),
    Userscloud(),
    HubuCloud(),

    Movhide(),
    StreamhideCom(),
    StreamhideTo(),
    Wibufile(),
    FileMoonIn(),
    Moviesm4u(),
    Filesim(),
    Multimoviesshg(),
    Ahvsh(),
    Guccihide(),
    FileMoon(),
    FileMoonSx(),
    FilemoonV2(),

    Vido(),
    Linkbox(),
    Acefile(),
    Embedgram(),
    Mvidoo(),
    Streamplay(),
    Vidmoly(),
    Vidmolyme(),
    Vidmolyto(),
    Vidmolybiz(),
    Voe(),
    Voe1(),
    Voe2(),
    Tubeless(),
    Moviehab(),
    MoviehabNet(),
    Jeniusplay(),
    StreamoUpload(),
    Vidara(),
    Vidavaca(),
    Vidaraa(),
    Vidaraw(),
    Vidarax(),
    VidaraSo(),
    Vidaratem(),
    VidaaraxCom(),
    VidaaraxNet(),
    Odysseusa(),
    Handfacesnap(),
    Namefacesnap(),
    Thebesthostertv(),
    Vidmatrixa(),
    VidChampions(),
    Antarcticadocs(),
    Nameitweb(),

    GamoVideo(),
    Gdriveplayerapi(),
    Gdriveplayerapp(),
    Gdriveplayerfun(),
    Gdriveplayerio(),
    Gdriveplayerme(),
    Gdriveplayerbiz(),
    Gdriveplayerorg(),
    Gdriveplayerus(),
    Gdriveplayerco(),
    GoodstreamExtractor(),
    Gdriveplayer(),
    DatabaseGdrive(),
    DatabaseGdrive2(),
    Mediafire(),

    YoutubeExtractor(),
    YoutubeShortLinkExtractor(),
    YoutubeMobileExtractor(),
    YoutubeNoCookieExtractor(),
    Streamlare(),
    PlayLtXyz(),

    Cda(),
    Dailymotion(),
    Ztreamhub(),
    Rabbitstream(),
    Dokicloud(),
    Megacloud(),
    VidhideExtractor(),
    VidHidePro(),
    VidHidePro1(),
    VidHidePro2(),
    VidHidePro3(),
    VidHidePro4(),
    VidHidePro5(),
    VidHidePro6(),
    VidHideHub(),
    Ryderjet(),
    VidNest(),
    Dhtpre(),

    // CineMM Redirects
    Dhcplay(),
    HglinkTo(),

    // CineMM mirrors
    HgplayCDN(),
    Habetar(),
    Yuguaab(),
    Guxhag(),
    Auvexiug(),
    Xenolyzb(),
    Haxloppd(),
    Cavanhabg(),
    Dumbalag(),
    Uasopt(),

    Smoothpre(),
    Peytonepre(),
    LuluStream(),
    Lulustream1(),
    Lulustream2(),
    Luluvdoo(),
    StreamWishExtractor(),
    StreamHLS(),
    BigwarpIO(),
    BigwarpArt(),
    BgwpCC(),
    WishembedPro(),
    CdnwishCom(),
    FlaswishCom(),
    SfastwishCom(),
    Playerwish(),
    StreamEmbed(),
    EmturbovidExtractor(),
    Vtbe(),
    SecvideoOnline(),
    FsstOnline(),
    CsstOnline(),
    DsstOnline(),
    Simpulumlamerop(),
    Urochsunloath(),
    NathanFromSubject(),
    Yipsu(),
    MetaGnathTuggers(),
    Geodailymotion(),
    Mwish(),
    Hgcloudto(),
    Dwish(),
    Ewish(),
    Kswplayer(),
    Wishfast(),
    Streamwish2(),
    Strwish(),
    Strwish2(),
    Awish(),
    Obeywish(),
    Jodwish(),
    Swhoi(),
    Multimovies(),
    UqloadsXyz(),
    Doodporn(),
    Asnwish(),
    Nekowish(),
    Nekostream(),
    Swdyu(),
    Wishonly(),
    Ds2play(),
    Ds2video(),
    Vidsonic(),
    Vixeo(),
    InternetArchive(),
    VidStack(),
    GDMirrorbot(),
    Techinmind(),
    Server1uns(),
    VinovoSi(),
    VinovoTo(),
    Vidoza(),
    Videzz(),
    CloudMailRu(),
    HubCloud(),
    VkExtractor(),
    Bysezejataos(),
    ByseSX(),
    ByseVepoin(),
    ByseBuho(),
    MyVidPlay(),
    Playmogo(),
    Vide0Net(),
    Up4Stream(),
    Up4FunTop(),
    GUpload(),
    HlsWish(),
    ByseQekaho(),
    Flyfile(),
    Firestream(),
    FirestreamSite(),
    Vids(),
    Playmate(),
    Hexload(),

    // Registered after audit: concrete ExtractorApi subclasses that were defined but missing.
    Chillx(),
    Filegram(),
    GMPlayer(),
    Slmaxed(),
)


fun getExtractorApiFromName(name: String): ExtractorApi {
    for (api in extractorApis) {
        if (api.name == name) return api
    }
    return extractorApis[0]
}

fun requireReferer(name: String): Boolean {
    return getExtractorApiFromName(name).requiresReferer
}

fun httpsify(url: String): String {
    return if (url.startsWith("//")) "https:$url" else url
}

suspend fun getPostForm(requestUrl: String, html: String): String? {
    val document = Ksoup.parse(html)
    val inputs = document.select("Form > input")
    if (inputs.size < 4) return null
    var op: String? = null
    var id: String? = null
    var mode: String? = null
    var hash: String? = null

    for (input in inputs) {
        val value = input.attr("value")
        when (input.attr("name")) {
            "op" -> op = value
            "id" -> id = value
            "mode" -> mode = value
            "hash" -> hash = value
            else -> Unit
        }
    }
    if (op == null || id == null || mode == null || hash == null) {
        return null
    }
    delay(5000) // ye this is needed, wont work with 0 delay

    return app.post(
        requestUrl,
        headers = mapOf(
            "content-type" to "application/x-www-form-urlencoded",
            "referer" to requestUrl,
            "user-agent" to USER_AGENT,
            "accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8,application/signed-exchange;v=b3;q=0.9"
        ),
        data = mapOf("op" to op, "id" to id, "mode" to mode, "hash" to hash)
    ).text
}

fun ExtractorApi.fixUrl(url: String): String {
    if (url.startsWith("http") ||
        // Do not fix JSON objects when passed as urls.
        url.startsWith("{\"")
    ) {
        return url
    }
    if (url.isEmpty()) {
        return ""
    }

    val startsWithNoHttp = url.startsWith("//")
    if (startsWithNoHttp) {
        return "https:$url"
    } else {
        if (url.startsWith('/')) {
            return mainUrl + url
        }
        return "$mainUrl/$url"
    }
}

abstract class ExtractorApi {
    abstract val name: String
    abstract val mainUrl: String
    abstract val requiresReferer: Boolean

    /** Determines which plugin a given provider is from. This is the full path to the plugin. */
    var sourcePlugin: String? = null

    //suspend fun getSafeUrl(url: String, referer: String? = null): List<ExtractorLink>? {
    //    return safeAsync { getUrl(url, referer) }
    //}

    // this is the new extractorapi, override to add subtitles and stuff
    @Throws
    open suspend fun getUrl(
        url: String,
        referer: String? = null,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        getUrl(url, referer)?.forEach(callback)
    }

    suspend fun getSafeUrl(
        url: String,
        referer: String? = null,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        try {
            getUrl(url, referer, subtitleCallback, callback)
        } catch (e: Exception) {
            logError(e)
        }
    }

    /**
     * Will throw errors, use getSafeUrl if you don't want to handle the exception yourself
     */
    @Throws
    open suspend fun getUrl(url: String, referer: String? = null): List<ExtractorLink>? {
        return emptyList()
    }

    open fun getExtractorUrl(id: String): String {
        return id
    }
}
