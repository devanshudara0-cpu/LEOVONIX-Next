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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.leovonix.app.data.AppPreferences
import com.leovonix.app.data.CatalogRepository
import com.leovonix.app.data.Media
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
    val isYouTube = media.source == "YouTube" || media.id.startsWith("yt:") ||
        media.videoUrl.contains("youtube.com") || media.videoUrl.contains("youtu.be")
    if (isYouTube) {
        YouTubePlayer(media = media, onBack = onBack)
        return
    }

    val context = LocalContext.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val activity = remember(context) { context.findActivity() }
    val window = activity?.window
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    // Dynamic headers based on media's provider
    fun getProviderHeaders(providerId: String, url: String): Map<String, String> {
        val defaultHeaders = mapOf(
            "User-Agent" to "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36",
            "Accept" to "*/*",
            "Accept-Language" to "en-US,en;q=0.9",
            "Accept-Encoding" to "gzip, deflate, br"
        )
        
        val referer = when {
            providerId.contains("hindmoviez") || url.contains("hindmovie") -> "https://v5.hindmovie.im/"
            providerId.contains("hdhub4u") || url.contains("hdhub4u") -> "https://hdhub4u.hot/"
            providerId.contains("vegamovies") || url.contains("vegamovies") -> "https://vegamovies.fail/"
            providerId.contains("bollyflix") || url.contains("bollyflix") -> "https://new1.bollyflix.tours/"
            providerId.contains("moviesdrive") || url.contains("moviesdrive") -> "https://new5.moviesdrive.cyou/"
            providerId.contains("moviesmod") || url.contains("moviesmod") -> "https://moviesmod.free/"
            providerId.contains("cinecity") || url.contains("cinemacity") -> "https://cinemacity.to/"
            providerId.contains("goojara") || url.contains("goojara") -> "https://www.goojara.to/"
            providerId.contains("animepahe") || url.contains("animepahe") -> "https://animepahe.ru/"
            providerId.contains("hianime") || url.contains("hianime") -> "https://hianime.to/"
            providerId.contains("youtube") -> "https://www.youtube.com/"
            providerId.contains("netflixmirror") || url.contains("netflixmirror") -> "https://netflixmirror.org/"
            providerId.contains("torra") || url.contains("torrastream") -> "https://torrastream.com/"
            providerId.contains("yts") || url.contains("yts.mx") -> "https://yts.mx/"
            providerId.contains("streamplay") || url.contains("streamplay") -> "https://streamplay.to/"
            providerId.contains("allmovie") || url.contains("allmovieland") -> "https://allmovieland.com/"
            providerId.contains("cine") -> "https://v3-cinemeta.strem.io/"
            else -> ""
        }
        
        val origin = when {
            providerId.contains("hindmoviez") || url.contains("hindmovie") -> "https://v5.hindmovie.im"
            providerId.contains("hdhub4u") || url.contains("hdhub4u") -> "https://hdhub4u.hot"
            providerId.contains("vegamovies") || url.contains("vegamovies") -> "https://vegamovies.fail"
            providerId.contains("bollyflix") || url.contains("bollyflix") -> "https://new1.bollyflix.tours"
            providerId.contains("moviesdrive") || url.contains("moviesdrive") -> "https://new5.moviesdrive.cyou"
            providerId.contains("moviesmod") || url.contains("moviesmod") -> "https://moviesmod.free"
            providerId.contains("cinecity") || url.contains("cinemacity") -> "https://cinemacity.to"
            providerId.contains("goojara") || url.contains("goojara") -> "https://www.goojara.to"
            providerId.contains("animepahe") || url.contains("animepahe") -> "https://animepahe.ru"
            providerId.contains("hianime") || url.contains("hianime") -> "https://hianime.to"
            providerId.contains("youtube") -> "https://www.youtube.com"
            providerId.contains("netflixmirror") || url.contains("netflixmirror") -> "https://netflixmirror.org"
            providerId.contains("torra") || url.contains("torrastream") -> "https://torrastream.com"
            providerId.contains("yts") || url.contains("yts.mx") -> "https://yts.mx"
            providerId.contains("streamplay") || url.contains("streamplay") -> "https://streamplay.to"
            providerId.contains("allmovie") || url.contains("allmovieland") -> "https://allmovieland.com"
            providerId.contains("cine") -> "https://v3-cinemeta.strem.io"
            else -> ""
        }
        
        val headers = defaultHeaders.toMutableMap()
        if (referer.isNotBlank()) headers["Referer"] = referer
        if (origin.isNotBlank()) headers["Origin"] = origin
        return headers
    }

    // Dynamic headers based on media's provider
    val customHeaders = remember(media.providerId, media.providerItemId) {
        getProviderHeaders(media.providerId ?: media.source, media.providerItemId ?: media.videoUrl)
    }

    val httpDataSourceFactory = remember(customHeaders) {
        androidx.media3.datasource.DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36")
            .setConnectTimeoutMs(45_000)
            .setReadTimeoutMs(45_000)
            .setAllowCrossProtocolRedirects(true)
            .setKeepPostFor302Redirects(true)
            .setDefaultRequestProperties(customHeaders)
    }
    val loadControl = remember {
        androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                30_000,
                180_000,
                2_000,
                4_000
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
    }
    val mediaSourceFactory = remember(httpDataSourceFactory) {
        androidx.media3.exoplayer.source.DefaultMediaSourceFactory(httpDataSourceFactory)
    }

    val exoPlayer = remember(media.id) {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .build()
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
                if (lastPos > 1000L) {
                    // CDN timeout or drop: seamlessly retry from current position
                    exoPlayer.prepare()
                    exoPlayer.seekTo(lastPos)
                    exoPlayer.play()
                    return
                }
                error = "Source unavailable. ${playerError.localizedMessage ?: "The stream could not be opened."}"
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

        val url = runCatching {
            if (media.videoUrl.isNotBlank() && quality == "Auto") media.videoUrl
            else catalog.resolve(media, preferredQuality = quality)
        }.getOrNull()
        if (url.isNullOrBlank()) {
            resolving = false
            isBuffering = false
            error = "No playable stream was returned by ${media.source}."
            return@LaunchedEffect
        }
        val currentUri = exoPlayer.currentMediaItem?.localConfiguration?.uri?.toString()
        if (currentUri == url) {
            // Stream URL is unchanged (HLS variant switched via trackSelectionParameters)
            resolving = false
            isBuffering = false
            return@LaunchedEffect
        }
        val currentSeek = exoPlayer.currentPosition.takeIf { it > 1000L } ?: 0L
        exoPlayer.setMediaItem(buildMediaItem(media, url, prefs.subtitleLanguage))
        exoPlayer.prepare()
        if (currentSeek > 0L) exoPlayer.seekTo(currentSeek)
        exoPlayer.playWhenReady = true
        resolving = false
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
        val requestedHeight = when (quality) {
            "1080p" -> 1080
            "720p" -> 720
            "480p" -> 480
            else -> Int.MAX_VALUE
        }
        val maxHeight = if (prefs.dataSaver) minOf(requestedHeight, 480) else requestedHeight
        val audioLanguage = if (prefs.audioLanguage == "original") null else prefs.audioLanguage
        val subtitleLanguage = if (prefs.subtitleLanguage == "off") null else prefs.subtitleLanguage
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguage(audioLanguage)
            .setPreferredTextLanguage(subtitleLanguage)
            .setSelectUndeterminedTextLanguage(subtitleLanguage != null)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, subtitleLanguage == null)
            .setMaxVideoSize(Int.MAX_VALUE, maxHeight)
            .build()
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
                    setPlayer(exoPlayer)
                }
            },
            update = { view ->
                view.setPlayer(exoPlayer)
                view.resizeMode = fitMode
            },
            modifier = Modifier.fillMaxSize()
        )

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

        AnimatedVisibility(
        visible = doubleTapFeedback != null,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Surface(
            modifier = Modifier
                .align(if (doubleTapFeedback?.contains("⏪") == true) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 32.dp, vertical = 16.dp),
            color = Midnight.copy(alpha = 0.9f),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                text = doubleTapFeedback ?: "",
                color = NeonCyan,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
            )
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
                            text = media.source,
                            color = Color.White.copy(alpha = 0.65f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    PlayerMenu(
                        icon = Icons.Rounded.HighQuality,
                        contentDescription = "Quality",
                        options = listOf(
                            "Auto" to "Auto (Best)",
                            "4K" to "4K UHD (2160p)",
                            "1080p" to "1080p Full HD",
                            "720p" to "720p HD",
                            "480p" to "480p SD"
                        ),
                        selectedValue = quality,
                        onSelect = { q ->
                            quality = q
                            android.widget.Toast.makeText(context, "Quality: $q", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    )
                    PlayerMenu(
                        icon = Icons.Rounded.Subtitles,
                        contentDescription = "Subtitles",
                        options = listOf(
                            "off" to "Off",
                            "en" to "English",
                            "hi" to "हिंदी"
                        ),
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
                        IconButton(onClick = {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                        }) {
                            Icon(
                                Icons.Rounded.Replay10,
                                contentDescription = "Rewind 10 seconds",
                                tint = Color.White
                            )
                        }
                        Spacer(Modifier.width(18.dp))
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
                        Spacer(Modifier.width(18.dp))
                        IconButton(onClick = {
                            exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L)
                        }) {
                            Icon(
                                Icons.Rounded.Forward10,
                                contentDescription = "Forward 10 seconds",
                                tint = Color.White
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
    }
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

private fun buildMediaItem(media: Media, url: String, subtitleLanguage: String): MediaItem {
    val subtitles = if (subtitleLanguage.isNotBlank() && subtitleLanguage != "off") {
        listOf(
            MediaItem.SubtitleConfiguration.Builder(
                Uri.parse("asset:///demo_$subtitleLanguage.vtt")
            )
                .setMimeType(MimeTypes.TEXT_VTT)
                .setLanguage(subtitleLanguage)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
        )
    } else {
        emptyList()
    }
    return MediaItem.Builder()
        .setUri(url)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(media.title)
                .setArtist(media.source)
                .build()
        )
        .setSubtitleConfigurations(subtitles)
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

