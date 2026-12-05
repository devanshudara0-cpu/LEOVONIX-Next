package com.leovonix.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Groups
import com.leovonix.app.data.ClipHelper
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.media3.datasource.HttpDataSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.HttpMediaDrmCallback
import androidx.media3.exoplayer.drm.LocalMediaDrmCallback
import androidx.media3.exoplayer.source.ClippingMediaSource
import androidx.media3.exoplayer.source.ConcatenatingMediaSource2
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.leovonix.core.APIHolder
import com.leovonix.core.utils.ExtractorLinkType
import com.leovonix.core.utils.newExtractorLink
import com.leovonix.app.data.AppPreferences
import com.leovonix.app.data.CatalogRepository
import com.leovonix.app.data.Media
import com.leovonix.app.data.MediaRegistry
import com.leovonix.app.data.Network
import com.leovonix.app.data.appScope
import com.leovonix.app.data.QrHelper
import com.leovonix.app.data.WatchPartyManager
import com.leovonix.app.data.ResolvedStreams
import com.leovonix.app.data.StreamCandidate
import com.leovonix.app.data.StreamKind
import com.leovonix.app.data.SubtitleCandidate
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import androidx.core.net.toUri
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    media: Media,
    prefs: AppPreferences,
    catalog: CatalogRepository,
    onBack: () -> Unit
) {
    val isYouTubeSource = media.source == "YouTube" || media.id.startsWith("yt:") ||
        media.videoUrl.contains("youtube.com", true) || media.videoUrl.contains("youtu.be", true)
    var allowYouTubeEmbedFallback by remember(media.id) { mutableStateOf(false) }

    if (isYouTubeSource && allowYouTubeEmbedFallback) {
        YouTubePlayer(media = media, onBack = onBack)
        return
    }

    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val activity = remember(context) { context.findActivity() }
    val window = activity?.window
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    // Dynamic headers based on media's provider + ExtractorLink headers
    fun getProviderHeaders(providerId: String, candidate: StreamCandidate): Map<String, String> {
        val defaultHeaders = mapOf(
            "User-Agent" to Network.USER_AGENT,
            "Accept" to "*/*",
            "Accept-Language" to "en-US,en;q=0.9"
        )

        val originsById = mapOf(
            "hindmoviez" to "https://v5.hindmovie.im",
            "hdhub4u" to "https://hdhub4u.hot",
            "vegamovies" to "https://vegamovies.fail",
            "bollyflix" to "https://new1.bollyflix.tours",
            "moviesdrive" to "https://new5.moviesdrive.cyou",
            "moviesmod" to "https://moviesmod.free",
            "cinemacity" to "https://cinemacity.to",
            "goojara" to "https://www.goojara.to",
            "animepahe" to "https://animepahe.ru",
            "hianime" to "https://hianime.to",
            "youtube" to "https://www.youtube.com",
            "netflixmirror" to "https://netfree.cc",
            "torrastream" to "https://torrastream.com",
            "yts" to "https://yts.mx",
            "streamplay" to "https://streamplay.to",
            "allmovieland" to "https://allmovieland.com",
            "cinemeta" to "https://v3-cinemeta.strem.io"
        )

        val fallbackOrigin = originsById.entries.firstOrNull {
            it.key.equals(providerId.trim(), ignoreCase = true)
        }?.value ?: run {
            val host = runCatching { java.net.URI(candidate.url).host?.lowercase() }.getOrNull().orEmpty()
            originsById.values.firstOrNull { o ->
                val oHost = java.net.URI(o).host.lowercase().removePrefix("www.")
                host.isNotEmpty() && (host == oHost || host.endsWith(".$oHost"))
            }
        }.orEmpty()

        val headers = defaultHeaders.toMutableMap()
        if (candidate.referer.isNotBlank()) {
            headers["Referer"] = candidate.referer
            runCatching {
                val u = java.net.URI(candidate.referer)
                headers["Origin"] = "${u.scheme}://${u.host}"
            }
        } else if (fallbackOrigin.isNotBlank()) {
            headers["Referer"] = "$fallbackOrigin/"
            headers["Origin"] = fallbackOrigin
        }

        val cachedHeaders = MediaRegistry.getStreamHeaders(candidate.url)
        cachedHeaders.forEach { (k, v) -> if (v.isNotBlank()) headers[k] = v }
        candidate.headers.forEach { (k, v) -> if (v.isNotBlank()) headers[k] = v }
        return headers
    }

    val renderersFactory = remember {
        NextRenderersFactory(context).apply {
            // ON (not PREFER): use hardware decoder first, FFmpeg extension only as fallback.
            // PREFER forced software 4K decode -> 10-15 FPS (Cloudstream uses hardware = smooth).
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            setEnableDecoderFallback(true)
        }
    }
    val loadControl = remember {
        androidx.media3.exoplayer.DefaultLoadControl.Builder()
            // 2 s min buffer -> starts in ~2-3 s (Cloudstream-like). 50 s max + 64 MB cap
            // keeps 4K from exhausting the heap without delaying playback start.
            .setBufferDurationsMs(2_000, 50_000, 1_000, 2_000)
            .setTargetBufferBytes(64 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(true)
            .setBackBuffer(10_000, false)
            .build()
    }
    val exoPlayer = remember(media.id) {
        ExoPlayer.Builder(context)
            .setRenderersFactory(renderersFactory)
            .setLoadControl(loadControl)
            .build()
            .also { player ->
                // Start paused — the LEOVONIX intro plays first (pre-roll), then the movie
                // starts from 0 (natural, total viewing = 2s intro + full movie).
                player.playWhenReady = false
                // Unlock full 4K from the very first prepare(): lift the cap to 3840x2160, drop the "stay within
                // the screen size" viewport limit (what pins adaptive HLS/DASH ladders to ~1080p on 1080p phones)
                // and prefer the highest bitrate the device can decode.
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .setMaxVideoSize(3840, 2160)
                    .clearViewportSizeConstraints()
                    // Do NOT force highest bitrate: that pins 4K and disables adaptive downscale,
                    // so any connection dip -> endless buffering (the 4K lag). Let ExoPlayer pick
                    // the highest SUSTAINABLE bitrate (4K when the link holds, lower when it dips).
                    .setForceHighestSupportedBitrate(false)
                    .build()
            }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by rememberSaveable { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var buffered by remember { mutableFloatStateOf(0f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var quality by rememberSaveable { mutableStateOf("Auto") }
    var savedPosition by rememberSaveable { mutableLongStateOf(0L) }
    var fitValue by rememberSaveable { mutableStateOf("fit") }
    var error by remember { mutableStateOf<String?>(null) }
    var resolving by remember(media.id) { mutableStateOf(true) }
    var retryKey by remember { mutableIntStateOf(0) }
    var resumeApplied by remember(media.id) { mutableStateOf(false) }
    val resumeFraction = remember(media.id) { prefs.progressFor(media.id) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var dragText by remember { mutableStateOf<String?>(null) }
    var doubleTapFeedback by remember { mutableStateOf<String?>(null) }
    var audioTracks by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var qualitySwitchError by rememberSaveable { mutableStateOf<String?>(null) }
    var resolvedStreams by remember(media.id) { mutableStateOf<ResolvedStreams?>(null) }
    var candidateIndex by remember(media.id) { mutableIntStateOf(0) }
    var positionRetryCount by remember(media.id) { mutableIntStateOf(0) }
    var showSources by remember(media.id) { mutableStateOf(false) }
    var showResumeQr by remember(media.id) { mutableStateOf(false) }
    var showClipDialog by remember(media.id) { mutableStateOf(false) }
    var showPartyDialog by remember(media.id) { mutableStateOf(false) }
    var partyCode by remember(media.id) { mutableStateOf("") }
    var clipStart by remember(media.id) { mutableLongStateOf(0L) }
    var clipDuration by remember(media.id) { mutableLongStateOf(30_000L) }
    var failedCandidates by remember(media.id) { mutableStateOf<Set<Int>>(emptySet()) }
    var showIntro by remember(media.id) { mutableStateOf(true) }

    LaunchedEffect(media.id) {
        showIntro = true
        exoPlayer.playWhenReady = false
        kotlinx.coroutines.delay(2_000)
        showIntro = false
        exoPlayer.playWhenReady = true
    }

    // Sleep timer: auto-stop after N minutes.
    LaunchedEffect(prefs.sleepTimerMinutes) {
        val minutes = prefs.sleepTimerMinutes
        if (minutes > 0) {
            kotlinx.coroutines.delay(minutes * 60_000L)
            runCatching { exoPlayer.pause() }
            android.widget.Toast.makeText(context, "Sleep timer — playback paused", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    var dragMode by remember { mutableIntStateOf(0) }
    var dragTotal by remember { mutableStateOf(Offset.Zero) }
    var dragStartX by remember { mutableFloatStateOf(0f) }
    var dragStartPosition by remember { mutableLongStateOf(0L) }
    var dragStartBrightness by remember {
        mutableFloatStateOf(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
    }
    var dragStartVolume by remember { mutableIntStateOf(0) }

    val fitMode = when (fitValue) {
        "fill" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        "zoom" -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    error = null
                    positionRetryCount = 0
                    if (!resumeApplied) {
                        resumeApplied = true
                        val total = exoPlayer.duration
                        if (!media.isLive && resumeFraction > 0.01f && total != C.TIME_UNSET && total > 0L) {
                            exoPlayer.seekTo((total * resumeFraction).toLong())
                        }
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val list = mutableListOf<Pair<String, String>>()
                list += "original" to "Default / Original"
                list += "hi" to "हिंदी (Hindi)"
                list += "en" to "English"
                list += "te" to "తెలుగు (Telugu)"
                list += "ta" to "தமிழ் (Tamil)"
                list += "ja" to "日本語 (Japanese)"
                for (group in tracks.groups) {
                    if (group.type == C.TRACK_TYPE_AUDIO) {
                        for (i in 0 until group.length) {
                            val format = group.getTrackFormat(i)
                            val lang = format.language?.lowercase()
                            val label = format.label ?: format.language ?: "Audio ${i + 1}"
                            if (!lang.isNullOrBlank() && list.none { it.first.equals(lang, true) }) {
                                list += lang to label
                            }
                        }
                    }
                }
                audioTracks = list.distinctBy { it.first }
            }

            override fun onPlayerError(playerError: PlaybackException) {
                val lastPos = exoPlayer.currentPosition
                if (lastPos > 1000L && positionRetryCount < 1) {
                    positionRetryCount++
                    exoPlayer.prepare()
                    exoPlayer.seekTo(lastPos)
                    exoPlayer.play()
                    return
                }
                val list = resolvedStreams?.candidates.orEmpty()
                val failedIdx = candidateIndex
                val failedNow = failedCandidates + failedIdx
                failedCandidates = failedNow
                // Next source that has not failed yet: later ones first, then wrap around to earlier ones.
                val nextIdx = (failedIdx + 1 until list.size).firstOrNull { it !in failedNow }
                    ?: (0 until failedIdx).firstOrNull { it !in failedNow }
                if (nextIdx != null) {
                    candidateIndex = nextIdx
                    positionRetryCount = 0
                    isBuffering = true
                    error = null
                    android.widget.Toast.makeText(
                        context,
                        "Source ${failedIdx + 1} failed (${describePlaybackError(playerError)}) – trying ${nextIdx + 1}/${list.size}…",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                    return
                }
                if (isYouTubeSource) {
                    allowYouTubeEmbedFallback = true
                    return
                }
                error = "All ${list.size.coerceAtLeast(1)} source(s) failed: ${describePlaybackError(playerError)} (${playerError.localizedMessage ?: "Stream unavailable."})"
                isBuffering = false
                resolving = false
                controlsVisible = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            val safeDuration = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
            prefs.saveProgress(media.id, exoPlayer.currentPosition, safeDuration)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer, media.id, retryKey, quality) {
        resolving = true
        error = null
        isBuffering = true
        positionRetryCount = 0

        val result = runCatching {
            if (media.providerId == "local" || media.videoUrl.startsWith("file://") || media.videoUrl.startsWith("/")) {
                // Local downloaded file — never re-resolve via network.
                val localUrl = if (media.videoUrl.startsWith("/"))
                    android.net.Uri.fromFile(java.io.File(media.videoUrl)).toString() else media.videoUrl
                ResolvedStreams(
                    candidates = listOf(
                        StreamCandidate(url = localUrl, name = "Local", source = media.source, kind = StreamKind.VIDEO)
                    )
                )
            } else {
                catalog.resolveStreams(media, preferredQuality = quality)
            }
        }.getOrElse { err ->
            ResolvedStreams(errors = listOf(err.message ?: "Resolution failed"))
        }

        if (result.candidates.isEmpty()) {
            if (isYouTubeSource) {
                allowYouTubeEmbedFallback = true
                return@LaunchedEffect
            }
            resolving = false
            isBuffering = false
            val errDetail = result.errors.takeIf { it.isNotEmpty() }?.joinToString("; ")
            error = if (errDetail != null) {
                "No playable stream from ${media.source}.\n$errDetail"
            } else {
                "No playable stream was returned by ${media.source}."
            }
            return@LaunchedEffect
        }

        resolvedStreams = result
        failedCandidates = emptySet()
        candidateIndex = 0
        resolving = false
    }

    LaunchedEffect(exoPlayer, resolvedStreams, candidateIndex) {
        val currentResolved = resolvedStreams ?: return@LaunchedEffect
        val rawCandidate = currentResolved.candidates.getOrNull(candidateIndex) ?: return@LaunchedEffect

        val currentSeek = exoPlayer.currentPosition.takeIf { it > 1000L } ?: 0L
        val headers = getProviderHeaders(media.providerId ?: media.source, rawCandidate)
        // URLs without a telling extension: sniff Content-Type / first bytes so HLS & DASH are not opened as MP4.
        val candidate = withDetectedKind(rawCandidate, headers)

        val api = APIHolder.getApiFromNameNull(candidate.providerApiName ?: candidate.source)
        val dummyLink = if (api != null && candidate.url.isNotBlank()) {
            val csType = when (candidate.kind) {
                StreamKind.M3U8 -> ExtractorLinkType.M3U8
                StreamKind.DASH -> ExtractorLinkType.DASH
                StreamKind.VIDEO -> ExtractorLinkType.VIDEO
            }
            runCatching {
                newExtractorLink(candidate.source, candidate.name, candidate.url, csType) {
                    this.referer = candidate.referer
                    this.quality = candidate.quality
                    this.headers = candidate.headers
                    this.extractorData = candidate.extractorData
                }
            }.getOrNull()
        } else null
        val videoInterceptor = if (api != null && dummyLink != null) {
            runCatching { api.getVideoInterceptor(dummyLink) }.getOrNull()
        } else null

        val okHttpFactory = OkHttpDataSource.Factory(Network.playerOkHttpClient(videoInterceptor))
            .setUserAgent(headers["User-Agent"] ?: Network.USER_AGENT)
            .setDefaultRequestProperties(headers)
        // DefaultDataSource supports file://, content://, asset:// and http(s):// (offline downloads).
        val defaultMediaFactory = DefaultMediaSourceFactory(
            androidx.media3.datasource.DefaultDataSource.Factory(context, okHttpFactory)
        )

        val videoSource: MediaSource = when {
            candidate.playlistSlices.isNotEmpty() -> {
                val builder = ConcatenatingMediaSource2.Builder()
                candidate.playlistSlices.forEach { (sliceUrl, durUs) ->
                    val item = buildCandidateMediaItem(media, candidate.copy(url = sliceUrl))
                    builder.add(ClippingMediaSource(defaultMediaFactory.createMediaSource(item), durUs))
                }
                builder.build()
            }
            candidate.drm != null -> {
                val drm = candidate.drm
                val item = buildCandidateMediaItem(media, candidate)
                val drmCallback = if (!drm.key.isNullOrBlank() && !drm.kid.isNullOrBlank()) {
                    val keyJson = "{\"keys\":[{\"kty\":\"${drm.kty ?: "oct"}\",\"k\":\"${drm.key}\",\"kid\":\"${drm.kid}\"}],\"type\":\"temporary\"}"
                    LocalMediaDrmCallback(keyJson.toByteArray())
                } else {
                    HttpMediaDrmCallback(drm.licenseUrl.orEmpty(), okHttpFactory)
                }
                val manager = DefaultDrmSessionManager.Builder()
                    .setPlayClearSamplesWithoutKeys(true)
                    .setMultiSession(drm.key.isNullOrBlank())
                    .setKeyRequestParameters(HashMap(drm.keyRequestParameters))
                    .setUuidAndExoMediaDrmProvider(drm.uuid, FrameworkMediaDrm.DEFAULT_PROVIDER)
                    .build(drmCallback)
                DashMediaSource.Factory(okHttpFactory)
                    .setDrmSessionManagerProvider { manager }
                    .createMediaSource(item)
            }
            else -> defaultMediaFactory.createMediaSource(buildCandidateMediaItem(media, candidate))
        }

        val subSources = currentResolved.subtitles.mapNotNull { sub ->
            runCatching {
                val subFactory = if (sub.headers.isNotEmpty()) {
                    OkHttpDataSource.Factory(Network.playerOkHttpClient())
                        .setUserAgent(Network.USER_AGENT)
                        .setDefaultRequestProperties(sub.headers)
                } else okHttpFactory
                val subConfig = buildSubtitleConfig(sub)
                SingleSampleMediaSource.Factory(subFactory).createMediaSource(subConfig, C.TIME_UNSET)
            }.getOrNull()
        }

        val audioSources = candidate.audioTracks.mapNotNull { audio ->
            runCatching {
                val audioFactory = if (audio.headers.isNotEmpty()) {
                    OkHttpDataSource.Factory(Network.playerOkHttpClient())
                        .setUserAgent(Network.USER_AGENT)
                        .setDefaultRequestProperties(audio.headers)
                } else okHttpFactory
                DefaultMediaSourceFactory(audioFactory).createMediaSource(MediaItem.fromUri(audio.url))
            }.getOrNull()
        }

        val mergedSource: MediaSource = if (subSources.isEmpty() && audioSources.isEmpty()) {
            videoSource
        } else {
            MergingMediaSource(*(listOf(videoSource) + subSources + audioSources).toTypedArray())
        }

        exoPlayer.setMediaSource(mergedSource)
        exoPlayer.prepare()
        if (currentSeek > 0L) exoPlayer.seekTo(currentSeek)
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(doubleTapFeedback) {
        if (doubleTapFeedback != null) {
            delay(800)
            doubleTapFeedback = null
        }
    }

    LaunchedEffect(exoPlayer, media.id) {
        while (true) {
            delay(15_000)
            val total = exoPlayer.duration
            if (total != C.TIME_UNSET && total > 0L) {
                prefs.saveProgress(media.id, exoPlayer.currentPosition, total)
            }
        }
    }

    LaunchedEffect(exoPlayer, prefs.audioLanguage, prefs.subtitleLanguage, prefs.dataSaver, quality) {
        if (exoPlayer.currentPosition > 0L) savedPosition = exoPlayer.currentPosition
        val requestedHeight = when (quality) {
            "4K" -> 2160
            "1080p" -> 1080
            "720p" -> 720
            "480p" -> 480
            else -> 2160
        }
        val maxHeight = if (prefs.dataSaver) minOf(requestedHeight, 480) else requestedHeight
        val maxWidth = if (maxHeight >= 2160) 3840 else Int.MAX_VALUE
        val audioLanguage = if (prefs.audioLanguage == "original") null else prefs.audioLanguage
        val subtitleLanguage = if (prefs.subtitleLanguage == "off") null else prefs.subtitleLanguage
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguage(audioLanguage)
            .setPreferredTextLanguage(subtitleLanguage)
            .setSelectUndeterminedTextLanguage(subtitleLanguage != null)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, subtitleLanguage == null)
            .setMaxVideoSize(maxWidth, maxHeight)
            .clearViewportSizeConstraints()
            // Adaptive bitrate (never force highest) so 4K plays when the link sustains it and
            // downscales smoothly when it dips — no 4K buffering/lag.
            .setForceHighestSupportedBitrate(false)
            .build()
        val saved = if (Network.resumeMediaId == media.id) Network.resumePositionMs else savedPosition
        if (saved > 0L) {
            exoPlayer.seekTo(saved)
            if (Network.resumeMediaId == media.id) Network.resumeMediaId = null
        }
        qualitySwitchError = null
    }

    LaunchedEffect(exoPlayer, speed) {
        exoPlayer.setPlaybackSpeed(speed)
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            position = exoPlayer.currentPosition.coerceAtLeast(0L)
            duration = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
            buffered = if (duration > 0L) {
                (exoPlayer.bufferedPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            delay(500)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, locked) {
        if (controlsVisible && isPlaying && !locked) {
            delay(4000)
            controlsVisible = false
        }
    }

    DisposableEffect(activity, window) {
        if (activity == null || window == null) {
            onDispose { }
        } else {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val originalOrientation = activity.requestedOrientation
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            onDispose {
                controller.show(WindowInsetsCompat.Type.systemBars())
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                window.attributes = window.attributes.apply {
                    screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
                activity.requestedOrientation = originalOrientation
                // Binge streak: record watch time (position at exit).
                runCatching { prefs.addWatchTime(exoPlayer.currentPosition) }
            }
        }
    }

    BackHandler {
        if (locked) {
            dragText = "Screen locked"
        } else {
            onBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { size = it }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    setKeepContentOnPlayerReset(true)
                    setBackgroundColor(android.graphics.Color.BLACK)
                    // Ensure fullscreen (default programmatic PlayerView is wrap_content -> top-left corner).
                    layoutParams = android.view.ViewGroup.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setPlayer(exoPlayer)
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) view.setPlayer(exoPlayer)
                if (view.resizeMode != fitMode) view.resizeMode = fitMode
            },
            modifier = Modifier.fillMaxSize()
        )

        // LEOVONIX watermark (top-right corner, always visible)
        Text(
            text = "LEOVONIX",
            color = Color.White.copy(alpha = 0.55f),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
        )

        // LEOVONIX intro branding (first 2s)
        if (showIntro) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Midnight),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "LEOVONIX",
                    color = NeonCyan,
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size = it }
                .pointerInput(locked) {
                    if (locked) return@pointerInput
                    detectTapGestures(
                        onDoubleTap = { offset ->
                            val screenWidth = size.width.toFloat().coerceAtLeast(1f)
                            if (offset.x < screenWidth * 0.42f) {
                                val newPos = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                exoPlayer.seekTo(newPos)
                                doubleTapFeedback = "⏪ -10s"
                            } else if (offset.x > screenWidth * 0.58f) {
                                val safeDuration = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: Long.MAX_VALUE
                                val newPos = (exoPlayer.currentPosition + 10_000L).coerceAtMost(safeDuration)
                                exoPlayer.seekTo(newPos)
                                doubleTapFeedback = "+10s ⏩"
                            } else {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            }
                        },
                        onTap = {
                            controlsVisible = !controlsVisible
                        }
                    )
                }
        )

        if (isBuffering && error == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(46.dp),
                    color = NeonCyan,
                    strokeWidth = 3.dp
                )
                if (resolving) {
                    Text(
                        text = "Resolving ${media.source}…",
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        Box(
            modifier = Modifier.fillMaxSize()
        ) {
        AnimatedVisibility(
        modifier = Modifier.align(if (doubleTapFeedback?.contains("⏪") == true) Alignment.CenterStart else Alignment.CenterEnd),
        visible = doubleTapFeedback != null,
        enter = scaleIn(initialScale = 0.7f) + fadeIn(),
        exit = scaleOut(targetScale = 0.7f) + fadeOut()
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(Midnight.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (doubleTapFeedback?.contains("⏪") == true) Icons.Rounded.Replay10 else Icons.Rounded.Forward10,
                contentDescription = null,
                tint = NeonCyan,
                modifier = Modifier.size(40.dp)
            )
        }
    }
        }

        dragText?.let { text ->
            Surface(
                modifier = Modifier.align(Alignment.Center),
                color = Color.Black.copy(alpha = 0.68f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = text,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
        }

        if (error != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = error ?: "Playback error",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Surface(
                    onClick = {
                        error = null
                        retryKey++
                    },
                    color = NeonCyan,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "Retry",
                        color = Midnight,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = locked,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            IconButton(
                onClick = {
                    locked = false
                    controlsVisible = true
                },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(20.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Unlock",
                    tint = Color.White
                )
            }
        }

        AnimatedVisibility(
            visible = controlsVisible && !locked,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    val activeCandidate = resolvedStreams?.candidates?.getOrNull(candidateIndex)
                    val subtitleLabel = buildString {
                        append(activeCandidate?.source?.ifBlank { media.source } ?: media.source)
                        activeCandidate?.qualityLabel?.takeIf { it.isNotBlank() }?.let { append(" • $it") }
                        val total = resolvedStreams?.candidates?.size ?: 0
                        if (total > 1) append(" (${candidateIndex + 1}/$total)")
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = media.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitleLabel,
                            color = Color.White.copy(alpha = 0.65f),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val candidatesList = resolvedStreams?.candidates.orEmpty()
                    val qualityOptions = if (candidatesList.size > 1) {
                        candidatesList.mapIndexed { idx, c ->
                            "cand:$idx" to "${c.name.ifBlank { c.source }}${if (c.qualityLabel.isNotBlank()) " (${c.qualityLabel})" else ""}"
                        } + listOf(
                            "Auto" to "Auto (Best)",
                            "4K" to "Prefer 4K (2160p)",
                            "1080p" to "Prefer 1080p",
                            "720p" to "Prefer 720p",
                            "480p" to "Prefer 480p"
                        )
                    } else {
                        listOf(
                            "Auto" to "Auto (Best)",
                            "4K" to "4K UHD (2160p)",
                            "1080p" to "1080p Full HD",
                            "720p" to "720p HD",
                            "480p" to "480p SD"
                        )
                    }
                    PlayerMenu(
                        icon = Icons.Rounded.HighQuality,
                        contentDescription = "Quality / Server",
                        options = qualityOptions,
                        selectedValue = if (candidatesList.size > 1) "cand:$candidateIndex" else quality,
                        onSelect = { selection ->
                            if (selection.startsWith("cand:")) {
                                val idx = selection.removePrefix("cand:").toIntOrNull() ?: 0
                                candidateIndex = idx
                                positionRetryCount = 0
                                error = null
                                android.widget.Toast.makeText(
                                    context,
                                    "Switching server ${idx + 1}/${candidatesList.size}",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                quality = selection
                                android.widget.Toast.makeText(context, "Quality: $selection", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    if (!resolvedStreams?.candidates.isNullOrEmpty()) {
                        TextButton(
                            onClick = { showSources = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Dns, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sources", style = MaterialTheme.typography.labelLarge)
                        }
                        // Picture-in-Picture (Android 8+)
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                            TextButton(
                                onClick = {
                                    runCatching {
                                        activity?.enterPictureInPictureMode(
                                            android.app.PictureInPictureParams.Builder().build()
                                        )
                                    }
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PiP", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        // Share (direct stream/download link of the current quality)
                        TextButton(
                            onClick = {
                                val link = resolvedStreams?.candidates?.getOrNull(candidateIndex)?.url
                                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        android.content.Intent.EXTRA_TEXT,
                                        if (!link.isNullOrBlank()) link else "${media.title} - LEOVONIX"
                                    )
                                }
                                context.startActivity(android.content.Intent.createChooser(send, "Share"))
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share", style = MaterialTheme.typography.labelLarge)
                        }
                        // Continue on another device (QR handoff)
                        TextButton(
                            onClick = { showResumeQr = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Rounded.QrCode, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Resume", style = MaterialTheme.typography.labelLarge)
                        }
                        // Clip (trim + export)
                        TextButton(
                            onClick = {
                                clipStart = exoPlayer.currentPosition
                                showClipDialog = true
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clip", style = MaterialTheme.typography.labelLarge)
                        }
                        // Watch Party
                        TextButton(
                            onClick = { showPartyDialog = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Party", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    val availableSubs = buildList {
                        add("off" to "Off")
                        add("en" to "English")
                        add("hi" to "हिंदी")
                        resolvedStreams?.subtitles.orEmpty().forEach { sub ->
                            val code = sub.lang.take(2).lowercase().ifBlank { sub.lang }
                            if (none { it.first.equals(code, true) && it.second.equals(sub.lang, true) }) {
                                add(code to sub.lang)
                            }
                        }
                    }.distinctBy { "${it.first}:${it.second}" }
                    PlayerMenu(
                        icon = Icons.Rounded.Subtitles,
                        contentDescription = "Subtitles",
                        options = availableSubs,
                        selectedValue = prefs.subtitleLanguage,
                        onSelect = prefs::updateSubtitleLanguage
                    )
                    PlayerMenu(
                        icon = Icons.Rounded.Audiotrack,
                        contentDescription = "Audio Language",
                        options = if (audioTracks.isNotEmpty()) audioTracks else listOf(
                            "original" to "Default / Original",
                            "hi" to "हिंदी (Hindi)",
                            "en" to "English",
                            "te" to "తెలుగు (Telugu)",
                            "ta" to "தமிழ் (Tamil)",
                            "ja" to "日本語 (Japanese)"
                        ),
                        selectedValue = prefs.audioLanguage,
                        onSelect = { lang ->
                            prefs.updateAudioLanguage(lang)
                            val audioLang = if (lang == "original") null else lang
                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                                .setPreferredAudioLanguage(audioLang)
                                .build()
                            val label = audioTracks.firstOrNull { it.first == lang }?.second ?: lang
                            android.widget.Toast.makeText(context, "Audio track: $label", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    )
                    PlayerMenu(
                        icon = Icons.Rounded.Speed,
                        contentDescription = "Speed",
                        options = listOf(
                            "0.5" to "0.5x",
                            "0.75" to "0.75x",
                            "1.0" to "1x",
                            "1.25" to "1.25x",
                            "1.5" to "1.5x",
                            "2.0" to "2x"
                        ),
                        selectedValue = speed.toString(),
                        onSelect = { speed = it.toFloat() }
                    )
                    PlayerMenu(
                        icon = Icons.Rounded.AspectRatio,
                        contentDescription = "Aspect ratio",
                        options = listOf(
                            "fit" to "Fit",
                            "fill" to "Fill",
                            "zoom" to "Zoom"
                        ),
                        selectedValue = fitValue,
                        onSelect = { fitValue = it }
                    )
                    IconButton(onClick = {
                        activity?.requestedOrientation = if (isLandscape) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        }
                    }) {
                        Icon(
                            Icons.Rounded.ScreenRotation,
                            contentDescription = "Rotate",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = {
                        locked = true
                        controlsVisible = false
                    }) {
                        Icon(
                            Icons.Rounded.LockOpen,
                            contentDescription = "Lock",
                            tint = Color.White
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = formatTime(position),
                            color = Color.White,
                            fontSize = 12.sp
                        )
Slider(
                            value = if (duration > 0L) {
                                (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            },
                            onValueChange = { value ->
                                if (duration > 0L) {
                                    exoPlayer.seekTo((value * duration).toLong())
                                }
                            },
                            enabled = duration > 0L,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = NeonCyan,
                                activeTrackColor = NeonCyan,
                                inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                            )
                        )
                        Text(
                            text = if (media.isLive) "LIVE" else formatTime(duration),
                            color = if (media.isLive) NeonMagenta else Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (media.isLive) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(NeonCyan)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Midnight,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    if (buffered > 0f) {
                        Text(
                            text = "Buffered ${(buffered * 100).roundToInt()}%",
                            color = Color.White.copy(alpha = 0.45f),
                            fontSize = 10.sp,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                }
            }
        }

        if (showPartyDialog) {
            androidx.compose.material3.AlertDialog(
    onDismissRequest = { showPartyDialog = false },
    containerColor = CardSurface,
    titleContentColor = TextPrimary,
    textContentColor = TextSecondary,
    title = { Text("Watch Party", color = TextPrimary) },
    text = {
    Column {
    val room = WatchPartyManager.currentRoom
    if (room == null) {
    Text("Create a party or join with a code", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
    Spacer(Modifier.height(8.dp))
    TextButton(onClick = {
    runCatching {
    val r = WatchPartyManager.createRoom()
    partyCode = r.code
    }.onFailure {
    android.widget.Toast.makeText(context, "Party unavailable", android.widget.Toast.LENGTH_SHORT).show()
    }
    }) { Text("Create Party", color = NeonCyan) }
    Spacer(Modifier.height(6.dp))
    androidx.compose.material3.OutlinedTextField(
    value = partyCode,
    onValueChange = { partyCode = it },
    placeholder = { Text("Enter party code") },
    modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(6.dp))
    TextButton(onClick = {
    runCatching {
    val r = WatchPartyManager.joinRoom(partyCode)
    if (r == null) {
    android.widget.Toast.makeText(context, "Room not found", android.widget.Toast.LENGTH_SHORT).show()
    }
    }.onFailure {
    android.widget.Toast.makeText(context, "Party unavailable", android.widget.Toast.LENGTH_SHORT).show()
    }
    }) { Text("Join", color = NeonCyan) }
    } else {
    Text("Party code: ${room.code}", color = TextPrimary, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(6.dp))
    Text("Share this code with friends", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
    Spacer(Modifier.height(8.dp))
    TextButton(onClick = {
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(android.content.Intent.EXTRA_TEXT, "Join my LEOVONIX Watch Party: ${room.code}")
    }
    context.startActivity(android.content.Intent.createChooser(send, "Share"))
    }) { Text("Share Code", color = NeonCyan) }
    TextButton(onClick = {
    WatchPartyManager.leave()
    showPartyDialog = false
    }) { Text("Leave", color = Color(0xFFEF4444)) }
    }
    }
    },
    confirmButton = {
    TextButton(onClick = { showPartyDialog = false }) { Text("Close", color = NeonCyan) }
    }
    )
    }

        if (showClipDialog) {
            androidx.compose.material3.AlertDialog(
    onDismissRequest = { showClipDialog = false },
    containerColor = CardSurface,
    titleContentColor = TextPrimary,
    textContentColor = TextSecondary,
    title = { Text("Clip", color = TextPrimary) },
    text = {
    Column {
    Text("Start: ${clipStart / 1000}s", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
    androidx.compose.material3.Slider(
    value = clipStart.toFloat(),
    onValueChange = { clipStart = it.toLong() },
    valueRange = 0f..(duration.coerceAtLeast(1000L)).toFloat()
    )
    Spacer(Modifier.height(8.dp))
    Text("Duration: ${clipDuration / 1000}s", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
    androidx.compose.material3.Slider(
    value = clipDuration.toFloat(),
    onValueChange = { clipDuration = it.toLong() },
    valueRange = 5f..120f
    )
    }
    },
    confirmButton = {
    TextButton(onClick = {
    showClipDialog = false
    appScope.launch {
    val url = resolvedStreams?.candidates?.getOrNull(candidateIndex)?.url
    if (url != null) {
    val file = withContext(Dispatchers.IO) {
    ClipHelper.clip(context, url, clipStart, clipDuration, media.title)
    }
    if (file != null) {
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
    type = "video/*"
    putExtra(android.content.Intent.EXTRA_STREAM, android.net.Uri.fromFile(file))
    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(android.content.Intent.createChooser(send, "Share"))
    } else {
    android.widget.Toast.makeText(context, "Clip not available for this source", android.widget.Toast.LENGTH_SHORT).show()
    }
    }
    }
    }) { Text("Clip", color = NeonCyan) }
    },
    dismissButton = {
    TextButton(onClick = { showClipDialog = false }) { Text("Cancel", color = TextSecondary) }
    }
    )
    }

        if (showResumeQr) {
            val qr = remember(media.id, candidateIndex) {
    runCatching { QrHelper.generate(QrHelper.encode(media.id, media.source, exoPlayer.currentPosition)) }.getOrNull()
    }
    androidx.compose.material3.AlertDialog(
    onDismissRequest = { showResumeQr = false },
    containerColor = CardSurface,
    titleContentColor = TextPrimary,
    textContentColor = TextSecondary,
    title = { Text("Continue on another device", color = TextPrimary) },
    text = {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
    if (qr != null) {
    androidx.compose.foundation.Image(
    bitmap = qr.asImageBitmap(),
    contentDescription = "Resume QR",
    modifier = Modifier.size(220.dp)
    )
    }
    Spacer(Modifier.height(8.dp))
    Text("Scan this QR on your other device", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
    }
    },
    confirmButton = {
    TextButton(onClick = { showResumeQr = false }) { Text("Done", color = NeonCyan) }
    }
    )
    }

        if (showSources) {
            SourcesPanel(
                candidates = resolvedStreams?.candidates.orEmpty(),
                activeIndex = candidateIndex,
                failed = failedCandidates,
                onSelect = { idx ->
                    showSources = false
                    failedCandidates = failedCandidates - idx
                    if (idx != candidateIndex) {
                        candidateIndex = idx
                        positionRetryCount = 0
                        error = null
                        android.widget.Toast.makeText(
                            context,
                            "Switching to source ${idx + 1}/${resolvedStreams?.candidates?.size ?: 0}",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                onDismiss = { showSources = false }
            )
        }
    }
}

/** In-player bottom sheet (no extra window, so immersive fullscreen playback is not disturbed). */
@Composable
private fun SourcesPanel(
    candidates: List<StreamCandidate>,
    activeIndex: Int,
    failed: Set<Int>,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val maxSheetHeight = (configuration.screenHeightDp * 0.8f).dp
    val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    BackHandler { onDismiss() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) }
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(if (landscape) 0.6f else 1f)
                .heightIn(max = maxSheetHeight)
                .pointerInput(Unit) { detectTapGestures(onTap = { }) },
            color = CardSurface,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(modifier = Modifier.navigationBarsPadding()) {
                Text(
                    text = "Sources",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)
                )
                Text(
                    text = "${candidates.size} available • tap to switch",
                    color = TextSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp)
                )
                LazyColumn {
                    itemsIndexed(candidates) { idx, c ->
                        val isActive = idx == activeIndex
                        val isFailed = idx in failed
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(idx) }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = c.name.ifBlank { c.source },
                                    color = if (isFailed) TextSecondary else TextPrimary,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val format = when (c.kind) {
                                    StreamKind.M3U8 -> "HLS"
                                    StreamKind.DASH -> "DASH"
                                    StreamKind.VIDEO -> "Direct"
                                }
                                Text(
                                    text = listOf(c.qualityLabel, format).filter { it.isNotBlank() }.joinToString(" • "),
                                    color = TextSecondary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            when {
                                isActive -> Icon(Icons.Rounded.Check, contentDescription = "Playing", tint = NeonCyan)
                                isFailed -> Text("Failed", color = Color(0xFFFF6B6B), style = MaterialTheme.typography.labelMedium)
                                else -> {
                                    val health = when {
                                        c.qualityLabel.contains("2160", true) || c.qualityLabel.contains("4k", true) ->
                                            "Excellent" to Color(0xFF4ADE80)
                                        c.qualityLabel.contains("1080", true) -> "Good" to NeonCyan
                                        c.qualityLabel.contains("720", true) -> "Fair" to Color(0xFFF59E0B)
                                        else -> "Data saver" to TextSecondary
                                    }
                                    Text(health.first, color = health.second, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Short human-readable reason for a playback failure (HTTP status, timeout, format, decoder...). */
@androidx.annotation.OptIn(UnstableApi::class)
private fun describePlaybackError(e: PlaybackException): String {
    var t: Throwable? = e
    while (t != null) {
        if (t is HttpDataSource.InvalidResponseCodeException) return "HTTP ${t.responseCode}"
        t = t.cause
    }
    return when (e.errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "network timeout"
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> "no connection"
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> "unsupported format"
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED -> "decoder error"
        else -> e.errorCodeName
    }
}

/**
 * For stream URLs with no telling extension, ask the server (same headers ExoPlayer will use) whether this is
 * HLS, DASH or a plain file, so an extension-less .m3u8 is not opened as progressive ("Source error").
 */
private suspend fun withDetectedKind(candidate: StreamCandidate, headers: Map<String, String>): StreamCandidate {
    if (candidate.kind != StreamKind.VIDEO || candidate.drm != null || candidate.playlistSlices.isNotEmpty()) return candidate
    val url = candidate.url
    val path = url.substringBefore('?').lowercase()
    val known = listOf(".mp4", ".mkv", ".webm", ".mov", ".avi", ".m4v", ".ts")
    if (known.any { path.endsWith(it) } || url.contains(".m3u8", true) || url.contains(".mpd", true)) return candidate
    val sniffed = Network.sniffStreamKind(url, headers) ?: return candidate
    return if (sniffed == candidate.kind) candidate else candidate.copy(kind = sniffed)
}

@Composable
private fun PlayerMenu(
    icon: ImageVector,
    contentDescription: String,
    options: List<Pair<String, String>>,
    selectedValue: String,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(icon, contentDescription = contentDescription, tint = Color.White)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label, color = TextPrimary) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    },
                    trailingIcon = {
                        if (value == selectedValue) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = NeonCyan)
                        }
                    }
                )
            }
        }
    }
}

private fun buildCandidateMediaItem(media: Media, candidate: StreamCandidate): MediaItem {
    val mimeType = when (candidate.kind) {
        StreamKind.M3U8 -> MimeTypes.APPLICATION_M3U8
        StreamKind.DASH -> MimeTypes.APPLICATION_MPD
        StreamKind.VIDEO -> when {
            candidate.url.contains(".m3u8", ignoreCase = true) -> MimeTypes.APPLICATION_M3U8
            candidate.url.contains(".mpd", ignoreCase = true) -> MimeTypes.APPLICATION_MPD
            else -> null
        }
    }
    return MediaItem.Builder()
        .setUri(candidate.url)
        .apply {
            if (mimeType != null) setMimeType(mimeType)
        }
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(media.title)
                .setArtist(candidate.source.ifBlank { media.source })
                .build()
        )
        .build()
}

private fun buildSubtitleConfig(sub: SubtitleCandidate): MediaItem.SubtitleConfiguration {
    val lower = sub.url.lowercase()
    val mime = when {
        ".vtt" in lower -> MimeTypes.TEXT_VTT
        ".ass" in lower || ".ssa" in lower -> MimeTypes.TEXT_SSA
        else -> MimeTypes.APPLICATION_SUBRIP
    }
    val langCode = sub.lang.take(2).lowercase().ifBlank { "en" }
    return MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
        .setMimeType(mime)
        .setLanguage(langCode)
        .setLabel(sub.lang)
        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
        .build()
}

private fun setBrightness(window: Window?, value: Float) {
    if (window == null) return
    window.attributes = window.attributes.apply {
        screenBrightness = value.coerceIn(0.01f, 1f)
    }
}

private fun formatTime(milliseconds: Long): String {
    if (milliseconds <= 0L) return "00:00"
    val totalSeconds = milliseconds / 1000L
    val seconds = totalSeconds % 60L
    val minutes = (totalSeconds / 60L) % 60L
    val hours = totalSeconds / 3600L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

@Composable
private fun YouTubePlayer(
    media: Media,
    onBack: () -> Unit
) {
    val videoId = remember(media) {
        media.providerItemId?.takeIf { it.isNotBlank() }
            ?: if (media.id.startsWith("yt:")) media.id.removePrefix("yt:")
            else if (media.videoUrl.contains("v=")) media.videoUrl.substringAfter("v=").substringBefore("&")
            else media.videoUrl.substringAfterLast("/").substringBefore("?")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                android.webkit.WebView(ctx).apply {
                    setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        allowContentAccess = true
                        allowFileAccess = true
                        mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        userAgentString = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                    }
                    webChromeClient = android.webkit.WebChromeClient()
                    webViewClient = object : android.webkit.WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: android.webkit.WebView?, request: android.webkit.WebResourceRequest?): Boolean {
                            return false
                        }
                    }
                    val embedHtml = """
                        <!DOCTYPE html>
                        <html>
                        <head>
                          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                          <style>
                            html, body { margin:0; padding:0; width:100%; height:100%; background-color:#000000; overflow:hidden; }
                            iframe { width:100%; height:100%; border:none; }
                          </style>
                        </head>
                        <body>
                          <iframe src="https://www.youtube.com/embed/$videoId?autoplay=1&playsinline=1&controls=1&modestbranding=1&rel=0&enablejsapi=1"
                                  allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share"
                                  allowfullscreen>
                          </iframe>
                        </body>
                        </html>
                    """.trimIndent()
                    loadDataWithBaseURL("https://www.youtube.com", embedHtml, "text/html", "UTF-8", null)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
            ) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = media.title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "YouTube Player • In-App",
                    color = NeonCyan,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

