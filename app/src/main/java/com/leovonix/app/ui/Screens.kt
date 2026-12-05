package com.leovonix.app.ui

import com.leovonix.app.BuildConfig
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import android.util.Log
import android.widget.Toast
import androidx.compose.material3.LinearProgressIndicator
import coil3.compose.AsyncImage
import com.leovonix.app.data.ActiveDownload
import com.leovonix.app.data.AppDownloader
import com.leovonix.app.data.DownloadedItem
import com.leovonix.app.data.Episode
import com.leovonix.app.data.Season
import com.leovonix.app.data.AppPreferences
import com.leovonix.app.data.CatalogRepository
import com.leovonix.app.data.ExtensionKind
import com.leovonix.app.data.ExtensionStore
import com.leovonix.app.data.ExtensionInfo
import com.leovonix.app.data.LogBuffer
import com.leovonix.app.data.Media
import com.leovonix.app.data.MediaRegistry
import com.leovonix.app.data.Network
import com.leovonix.app.data.QrHelper
import com.leovonix.app.data.SearchCache
import com.leovonix.app.data.builtInExtensions
import com.leovonix.app.data.appScope
import com.leovonix.app.data.mediaById
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private val ALL_LANGUAGES: List<Pair<String, String>> = listOf(
    "en" to "English", "hi" to "हिंदी", "ta" to "தமிழ்", "te" to "తెలుగు",
    "ml" to "മലയാളം", "kn" to "ಕನ್ನಡ", "bn" to "বাংলা", "mr" to "मराठी",
    "gu" to "ગુજરાતી", "pa" to "ਪੰਜਾਬੀ", "ur" to "اردو", "or" to "ଓଡ଼ିଆ",
    "as" to "অসমীয়া", "ne" to "नेपाली", "si" to "සිංහල", "es" to "Español",
    "fr" to "Français", "de" to "Deutsch", "it" to "Italiano", "pt" to "Português",
    "ru" to "Русский", "ja" to "日本語", "ko" to "한국어", "zh" to "中文",
    "ar" to "العربية", "tr" to "Türkçe", "id" to "Bahasa Indonesia", "ms" to "Bahasa Melayu",
    "th" to "ไทย", "vi" to "Tiếng Việt", "fil" to "Filipino", "fa" to "فارسی",
    "he" to "עברית", "el" to "Ελληνικά", "nl" to "Nederlands", "pl" to "Polski",
    "uk" to "Українська", "ro" to "Română", "hu" to "Magyar", "cs" to "Čeština",
    "sv" to "Svenska", "da" to "Dansk", "fi" to "Suomi", "no" to "Norsk"
)

object Routes {
    const val Home = "home"
    const val Search = "search"
    const val Library = "library"
    const val Downloads = "downloads"
    const val Settings = "settings"
    const val Extensions = "extensions"
    const val Detail = "detail/{mediaId}"
    const val Player = "player/{mediaId}"
    const val Extension = "extension/{extensionId}"
    const val Logs = "logs"

    fun detail(id: String) = "detail/$id"
    fun player(id: String) = "player/$id"
    fun extension(id: String) = "extension/$id"
}

private data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private data class LiveSection(
    val extension: ExtensionInfo,
    val items: List<Media>
)

private val bottomNavItems = listOf(
    BottomNavItem(Routes.Home, "Home", Icons.Rounded.Home),
    BottomNavItem(Routes.Search, "Search", Icons.Rounded.Search),
    BottomNavItem(Routes.Library, "My List", Icons.Rounded.BookmarkBorder),
    BottomNavItem(Routes.Downloads, "Downloads", Icons.Rounded.Download)
)

@Composable
fun LeoVoniXApp() {
    val context = LocalContext.current
    val prefs = remember { AppPreferences(context) }
    val extensionStore = remember { ExtensionStore(context) }
    val catalog = remember { CatalogRepository(extensionStore) }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val mainRoutes = remember { setOf(Routes.Home, Routes.Search, Routes.Library, Routes.Downloads) }
    val showBottomBar = route in mainRoutes
    LaunchedEffect(Unit) {
        appScope.launch { extensionStore.refreshRemoteExtensions(prefs.forceRefreshExtensions) }
    }

    Scaffold(
        containerColor = Midnight,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                LeoBottomBar(route = route, navController = navController)
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.Home,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding())
        ) {
            composable(Routes.Home) {
                HomeScreen(
                    prefs = prefs,
                    store = extensionStore,
                    catalog = catalog,
                    onOpenMedia = { navController.navigate(Routes.detail(it.id)) },
                    onOpenSettings = { navController.navigate(Routes.Settings) },
                    onOpenExtensions = { navController.navigate(Routes.Extensions) },
                    onOpenLibrary = { navController.navigate(Routes.Library) },
                    onOpenSearch = { navController.navigate(Routes.Search) }
                )
            }
            composable(Routes.Search) {
                SearchScreen(
                    catalog = catalog,
                    onOpenMedia = { navController.navigate(Routes.detail(it.id)) },
                    onOpenSettings = { navController.navigate(Routes.Settings) }
                )
            }
            composable(Routes.Library) {
                LibraryScreen(
                    prefs = prefs,
                    onOpenMedia = { navController.navigate(Routes.detail(it.id)) },
                    onOpenSettings = { navController.navigate(Routes.Settings) },
                    onExplore = { navController.navigate(Routes.Home) }
                )
            }
            composable(Routes.Downloads) {
                DownloadsScreen(
                    onOpenSettings = { navController.navigate(Routes.Settings) },
                    onExplore = { navController.navigate(Routes.Home) },
                    onPlayOffline = { offlineMedia ->
                        MediaRegistry.register(listOf(offlineMedia))
                        navController.navigate(Routes.player(offlineMedia.id))
                    }
                )
            }
            composable(Routes.Settings) {
                SettingsScreen(
                    prefs = prefs,
                    store = extensionStore,
                    onBack = { navController.popBackStack() },
                    onManageExtensions = { navController.navigate(Routes.Extensions) },
                    onLogs = { navController.navigate(Routes.Logs) }
                )
            }
            composable(Routes.Extensions) {
                ExtensionsScreen(
                    store = extensionStore,
                    onBack = { navController.popBackStack() },
                    onOpenExtension = { navController.navigate(Routes.extension(it.id)) }
                )
            }
            composable(Routes.Extension) { entry ->
                val extension = extensionStore.extensionById(entry.arguments?.getString("extensionId").orEmpty())
                if (extension == null) {
                    NotFoundScreen(onBack = { navController.popBackStack() })
                } else {
                    ExtensionDetailScreen(
                        extension = extension,
                        catalog = catalog,
                        onBack = { navController.popBackStack() },
                        onOpenMedia = { navController.navigate(Routes.detail(it.id)) }
                    )
                }
            }
            composable(Routes.Detail) { entry ->
                val media = mediaById(entry.arguments?.getString("mediaId").orEmpty())
                if (media == null) {
                    NotFoundScreen(onBack = { navController.popBackStack() })
                } else {
                    DetailScreen(
                        media = media,
                        prefs = prefs,
                        catalog = catalog,
                        onBack = { navController.popBackStack() },
                        onPlay = { targetMedia -> navController.navigate(Routes.player(targetMedia.id)) },
                        onOpenMedia = { navController.navigate(Routes.detail(it.id)) }
                    )
                }
            }
            composable(Routes.Player) { entry ->
                val media = mediaById(entry.arguments?.getString("mediaId").orEmpty())
                if (media == null) {
                    NotFoundScreen(onBack = { navController.popBackStack() })
                } else {
                    PlayerScreen(
                        media = media,
                        prefs = prefs,
                        catalog = catalog,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
            composable(Routes.Logs) {
                LogsScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

@Composable
private fun LeoBottomBar(route: String?, navController: NavHostController) {
    NavigationBar(
        containerColor = DeepSurface.copy(alpha = 0.98f),
        tonalElevation = 0.dp
    ) {
        bottomNavItems.forEach { item ->
            NavigationBarItem(
                selected = route == item.route,
                onClick = {
                    navController.navigate(item.route) {
                        popUpTo(Routes.Home) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(item.icon, contentDescription = item.label) },
                label = { Text(item.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Midnight,
                    selectedTextColor = NeonCyan,
                    indicatorColor = NeonCyan,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary
                )
            )
        }
    }
}

@Composable
private fun HomeScreen(
    prefs: AppPreferences,
    store: ExtensionStore,
    catalog: CatalogRepository,
    onOpenMedia: (Media) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenSearch: () -> Unit = {}
) {
    val continueItems = remember(prefs.progressRevision) {
        prefs.cachedMedia()
            .distinctBy { it.id }
            .map { it to prefs.progressFor(it.id) }
            .filter { (_, progress) -> progress > 0.01f && progress < 0.98f }
            .sortedByDescending { it.second }
            .take(8)
            .map { it.first }
    }

    // Recently viewed items (from watch history) - show on home page even without playback progress
    val recentItems = remember(prefs.watchHistoryRevision) {
        prefs.watchHistory()
            .distinctBy { it.id }
            .take(10)
    }

    val context = LocalContext.current
    val scanLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        com.journeyapps.barcodescanner.ScanContract()
    ) { result ->
        val decoded = QrHelper.decode(result.contents ?: "")
        if (decoded != null) {
            val (tid, _, t) = decoded
            Network.resumeMediaId = tid
            Network.resumePositionMs = t
            val media = prefs.cachedMedia().find { it.id == tid }
                ?: MediaRegistry.find(tid)
            if (media != null) {
                onOpenMedia(media)
            } else {
                android.widget.Toast.makeText(context, "Title not found", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    ScreenBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item { BrandTopBar(onSettings = onOpenSettings) }

            // Surprise Me card
            item {
                var surprisePick by remember { mutableStateOf<Media?>(null) }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppPadding, vertical = 8.dp)
                        .clickable {
                            val pool = prefs.cachedMedia()
                    .distinctBy { it.id }
                    .filter { it.title.length > 2 }
                            surprisePick = pool.randomOrNull()
                        },
                    color = CardSurface,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = NeonCyan)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Surprise Me", color = TextPrimary, fontWeight = FontWeight.Bold)
                            Text("Pick a random title", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                surprisePick?.let { picked ->
                    AlertDialog(
                        onDismissRequest = { surprisePick = null },
                        containerColor = CardSurface,
                        title = { Text(picked.title, color = TextPrimary) },
                        text = { Text("${picked.year ?: ""} • ${picked.source}", color = TextSecondary) },
                        confirmButton = {
                            TextButton(onClick = {
                                val p = picked
                                surprisePick = null
                                onOpenMedia(p)
                            }) { Text("Play Full", color = NeonCyan) }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                val pool = prefs.cachedMedia()
                                    .distinctBy { it.id }.filter { it.title.length > 2 }
                                surprisePick = pool.randomOrNull()
                            }) { Text("Pick Another", color = TextSecondary) }
                        }
                    )
                }
            }

            // Binge streak card
            item {
                val streak = remember(prefs.progressRevision) { prefs.streakCount() }
                if (streak > 0) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppPadding, vertical = 8.dp),
                        color = CardSurface,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🔥", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "$streak-day streak",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Scan to Resume card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppPadding, vertical = 8.dp)
                        .clickable { scanLauncher.launch(null) },
                    color = CardSurface,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = NeonCyan)
                        Spacer(Modifier.width(10.dp))
                        Text("Scan to Resume", color = TextPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Continue Watching section (playback progress > 1%)
            if (continueItems.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    SectionHeader(
                        title = "Continue Watching",
                        actionLabel = "My List",
                        onAction = onOpenLibrary
                    )
                }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AppPadding, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(continueItems, key = { it.id }) { media ->
                            ContinueCard(
                                media = media,
                                progress = prefs.progressFor(media.id),
                                onClick = { onOpenMedia(media) }
                            )
                        }
                    }
                }
            }

            // Recently Viewed section (watch history)
            if (recentItems.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    SectionHeader(
                        title = "Recently Viewed",
                        actionLabel = "My List",
                        onAction = onOpenLibrary
                    )
                }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AppPadding, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(recentItems, key = { it.id }) { media ->
                            PosterCard(
                                media = media,
                                onClick = { onOpenMedia(media) },
                                modifier = Modifier.width(160.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchScreen(
    catalog: CatalogRepository,
    onOpenMedia: (Media) -> Unit,
    onOpenSettings: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedGenre by rememberSaveable { mutableStateOf("All") }
    var remoteResults by remember { mutableStateOf<List<Media>>(emptyList()) }
    var remoteLoading by remember { mutableStateOf(false) }
    var streamComplete by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val voiceLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val text = result.data
                ?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!text.isNullOrBlank()) query = text
        }
    }
    val filters = remember {
        listOf("All", "Movies", "Web Series", "Anime", "4K Movies", "Bollywood & Hindi", "Global")
    }
    fun matchesFilter(media: Media, filter: String): Boolean {
        if (filter == "All") return true
        if (filter == "Movies") return !media.isSeries && !media.title.contains("Season", true) && !media.title.contains("Series", true)
        if (filter == "Web Series") return media.isSeries || media.title.contains("Season", true) || media.title.contains("Series", true)
        if (filter == "Anime") return media.genres.any { it.contains("Anime", ignoreCase = true) } || media.source.contains("Anime", ignoreCase = true)
        if (filter == "4K Movies") return media.title.contains("4k", ignoreCase = true) || media.title.contains("2160p", ignoreCase = true) || media.genres.any { it.contains("4k", ignoreCase = true) || it.contains("2160", ignoreCase = true) } || media.source == "TorraStream" || media.source == "YTS"
        if (filter == "Bollywood & Hindi") return media.genres.any { it.contains("Bollywood", ignoreCase = true) || it.contains("Hindi", ignoreCase = true) } || media.source == "HindMoviez" || media.source == "HDHub4u" || media.source == "VegaMovies"
        if (filter == "Global") return media.source == "Goojara" || media.source == "Cinemacity" || media.source == "StreamPlay" || media.source == "AllMovieLand" || media.source == "YouTube"
        return media.genres.any { it.equals(filter, ignoreCase = true) }
    }

    val results = remember(remoteResults, selectedGenre, query) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            emptyList()
        } else {
            val filtered = remoteResults
                .filter { !it.posterUrl.contains("picsum.photos") }
                .filter { matchesFilter(it, selectedGenre) }
            val hasRealProvider = filtered.any {
                !it.providerId.equals("cinemeta", ignoreCase = true) &&
                    !it.source.equals("Cinemeta", ignoreCase = true)
            }
            val visible = if (hasRealProvider) {
                filtered.filterNot {
                    it.providerId.equals("cinemeta", ignoreCase = true) ||
                        it.source.equals("Cinemeta", ignoreCase = true)
                }
            } else {
                filtered
            }
            visible.sortedByDescending {
                CatalogRepository.relevanceScore(it.title, trimmed, it.year, it.rating)
            }
        }
    }

    // Persistent search scope that survives recomposition
    val searchScope = remember { kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO) }
    var currentSearchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            remoteResults = emptyList()
            remoteLoading = false
            return@LaunchedEffect
        }
        delay(350)

        // Instant restore from cache if same query was searched before
        val cached = SearchCache.getFor(trimmed)
        if (cached != null && cached.isNotEmpty()) {
            remoteResults = cached
            remoteLoading = false
            streamComplete = true
        } else {
            remoteResults = emptyList()
            remoteLoading = true
            streamComplete = false
        }

        // Cancel previous search if still running
        currentSearchJob?.cancel()

        currentSearchJob = searchScope.launch {
            try {
                val flow = catalog.searchStream(trimmed)
                val collected = mutableListOf<Media>()
                flow.collect { media ->
                    if (!media.posterUrl.contains("picsum.photos")) {
                        collected.add(media)
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            remoteResults = collected.toList()
                            remoteLoading = false
                            SearchCache.set(trimmed, collected.toList())
                        }
                    }
                }
                android.util.Log.d("LEOVONIX_Search", catalog.lastDiagnosticSummary())
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    streamComplete = true
                    remoteLoading = false
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("LEOVONIX_Search", "Search failed: ${e.message}\n${catalog.lastDiagnosticSummary()}", e)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    remoteLoading = false
                    streamComplete = true
                }
            }
        }
    }

    ScreenBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            BrandTopBar(onSettings = onOpenSettings)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppPadding),
                placeholder = { Text("Search movies, series, anime…", color = TextSecondary) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = NeonCyan)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan.copy(alpha = 0.6f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                    focusedContainerColor = CardSurface,
                    unfocusedContainerColor = CardSurface,
                    cursorColor = NeonCyan,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
            Spacer(Modifier.height(12.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = AppPadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filters) { f ->
                    GenreChip(
                        label = f,
                        selected = f == selectedGenre,
                        onClick = { selectedGenre = f }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            if (remoteLoading) {
                LinearProgressIndicator(
                    progress = { if (streamComplete) 1f else 0.35f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppPadding, vertical = 2.dp),
                    color = NeonCyan,
                    trackColor = Color.White.copy(alpha = 0.12f)
                )
                Row(
                    modifier = Modifier.padding(horizontal = AppPadding, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = NeonCyan,
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "Searching LEOVONIX sources…",
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (query.trim().length < 2) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppPadding, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = NeonCyan.copy(alpha = 0.4f),
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Search Movies & Web Series",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Type at least 2 characters to search",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else if (results.isEmpty() && !remoteLoading) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppPadding, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    EmptyState(
                        icon = Icons.Rounded.Search,
                        title = "No results found",
                        message = "Try a different spelling or shorter query (e.g., \"GoT\" for Game of Thrones)."
                    )
                }
            } else {
                // Group results by provider name; rank providers & cards by fuzzy relevance
                val trimmedQuery = query.trim()
                val groupedResults = remember(results, trimmedQuery) {
                    results.groupBy { it.source.ifBlank { "LEOVONIX" } }
                        .map { (source, items) ->
                            val ranked = items.sortedByDescending {
                                CatalogRepository.relevanceScore(it.title, trimmedQuery, it.year, it.rating)
                            }
                            source to ranked.take(6)
                        }
                        .sortedByDescending { (_, items) ->
                            items.firstOrNull()?.let {
                                CatalogRepository.relevanceScore(it.title, trimmedQuery, it.year, it.rating)
                            } ?: 0
                        }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    items(groupedResults, key = { it.first }) { (source, providerItems) ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = AppPadding, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = source,
                                    color = NeonCyan,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${providerItems.size} ${if (providerItems.size == 1) "match" else "matches"}",
                                    color = TextSecondary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = AppPadding),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(providerItems, key = { it.id }) { media ->
                                    PosterCard(
                                        media = media,
                                        onClick = { onOpenMedia(media) },
                                        modifier = Modifier.width(132.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryScreen(
    prefs: AppPreferences,
    onOpenMedia: (Media) -> Unit,
    onOpenSettings: () -> Unit,
    onExplore: () -> Unit
) {
    val saved = remember(prefs.watchlist) {
        prefs.cachedMedia()
            .distinctBy { it.id }
            .filter { prefs.isInWatchlist(it.id) }
    }

    ScreenBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            BrandTopBar(onSettings = onOpenSettings)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppPadding, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "My List",
                        color = TextPrimary,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${saved.size} saved ${if (saved.size == 1) "title" else "titles"}",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Bookmark,
                    contentDescription = null,
                    tint = NeonCyan
                )
            }
            if (saved.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.BookmarkBorder,
                    title = "Your list is empty",
                    message = "Tap My List on any movie to keep it here for later.",
                    actionLabel = "Explore movies",
                    onAction = onExplore
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = AppPadding,
                        end = AppPadding,
                        top = 12.dp,
                        bottom = 24.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    items(saved, key = { it.id }) { media ->
                        PosterCard(
                            media = media,
                            onClick = { onOpenMedia(media) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadsScreen(
    onOpenSettings: () -> Unit,
    onExplore: () -> Unit,
    onPlayOffline: (Media) -> Unit
) {
    val context = LocalContext.current
    var downloadedItems by remember { mutableStateOf(emptyList<DownloadedItem>()) }
    var activeDownloads by remember { mutableStateOf(emptyList<ActiveDownload>()) }

    LaunchedEffect(Unit) {
        while (true) {
            downloadedItems = AppDownloader.getDownloadedItems(context)
            activeDownloads = AppDownloader.getActiveDownloads(context)
            delay(2000)
        }
    }

    ScreenBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                BrandTopBar(onSettings = onOpenSettings)
                Text(
                    text = "Downloads",
                    color = TextPrimary,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = AppPadding, vertical = 8.dp)
                )
            }

            if (activeDownloads.isNotEmpty()) {
                item {
                    Text(
                        text = "ACTIVE DOWNLOADS (${activeDownloads.size})",
                        color = NeonCyan,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = AppPadding, vertical = 6.dp)
                    )
                }
                items(activeDownloads, key = { it.id }) { dl ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppPadding, vertical = 6.dp),
                        color = CardSurface,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = dl.title,
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        AppDownloader.cancelDownload(context, dl.id)
                                        activeDownloads = AppDownloader.getActiveDownloads(context)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = NeonMagenta)
                                }
                            }
                            LinearProgressIndicator(
                                progress = { dl.progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = NeonCyan,
                                trackColor = Midnight
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${AppDownloader.formatFileSize(dl.bytesDownloaded)} / ${if (dl.totalBytes > 0) AppDownloader.formatFileSize(dl.totalBytes) else "..."}",
                                    color = TextSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "${dl.progressPercent}%",
                                    color = NeonCyan,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(14.dp)) }
            }

            if (downloadedItems.isNotEmpty()) {
                item {
                    Text(
                        text = "SAVED OFFLINE (${downloadedItems.size})",
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = AppPadding, vertical = 6.dp)
                    )
                }
                items(downloadedItems, key = { it.id }) { item ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppPadding, vertical = 6.dp),
                        color = CardSurface,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DeepSurface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Movie, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(26.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.sizeFormatted} • Offline ready",
                                    color = TextSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            IconButton(
                                onClick = {
                                    val offlineMedia = Media(
                                        id = item.id,
                                        title = item.title,
                                        year = 2026,
                                        rating = 9.0,
                                        durationMinutes = 0,
                                        genres = listOf("Offline", "Downloaded"),
                                        synopsis = "Locally downloaded video file.",
                                        posterUrl = "",
                                        backdropUrl = "",
                                        videoUrl = android.net.Uri.fromFile(item.file).toString(),
                                        source = "Downloads",
                                        providerId = "local",
                                        providerItemId = item.file.absolutePath
                                    )
                                    onPlayOffline(offlineMedia)
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(NeonCyan.copy(alpha = 0.15f))
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play Offline", tint = NeonCyan)
                            }
                            IconButton(
                                onClick = {
                                    AppDownloader.deleteDownloadedItem(item)
                                    downloadedItems = AppDownloader.getDownloadedItems(context)
                                    Toast.makeText(context, "Deleted from downloads", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = NeonMagenta.copy(alpha = 0.8f))
                            }
                        }
                    }
                }
            } else if (activeDownloads.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Download,
                        title = "No downloads yet",
                        message = "Download any movie or episode by pressing the Download button on its detail page. Watch completely offline anytime.",
                        actionLabel = "Browse movies",
                        onAction = onExplore
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    prefs: AppPreferences,
    store: ExtensionStore,
    onBack: () -> Unit,
    onManageExtensions: () -> Unit,
    onLogs: () -> Unit
) {
    val context = LocalContext.current
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showParallelDialog by remember { mutableStateOf(false) }
    var showConnDialog by remember { mutableStateOf(false) }
    var selectedCategory by rememberSaveable { mutableStateOf("General") }
    val settingsCategories = listOf("General", "Player", "Language", "Extensions", "Data", "About")

    val backupLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(prefs.exportBackup().toByteArray())
                }
            }
            android.widget.Toast.makeText(context, "Backup saved", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val restoreLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val json = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            }.getOrNull()
            val ok = json != null && prefs.importBackup(json)
            android.widget.Toast.makeText(
                context,
                if (ok) "Backup restored" else "Restore failed",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    ScreenBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item { SimpleTopBar(title = "Settings", onBack = onBack) }
            item {
                ProfileCard()
                Spacer(Modifier.height(16.dp))
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = AppPadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(settingsCategories) { cat ->
                        GenreChip(
                            label = cat,
                            selected = cat == selectedCategory,
                            onClick = { selectedCategory = cat }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            if (selectedCategory == "General" || selectedCategory == "Player") {
            item { SettingsSectionTitle("Playback") }
            item {
                SettingsSwitchRow(
                    icon = Icons.Rounded.PlayArrow,
                    title = "Autoplay next",
                    subtitle = "Start the next title automatically",
                    checked = prefs.autoplayNext,
                    onCheckedChange = prefs::updateAutoplayNext
                )
            }
            item {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Download,
                    title = "Data saver",
                    subtitle = "Prefer lower bitrate streams on mobile data",
                    checked = prefs.dataSaver,
                    onCheckedChange = prefs::updateDataSaver
                )
            }
            }
            if (selectedCategory == "Extensions") {
            item {
                Spacer(Modifier.height(12.dp))
                SettingsSectionTitle("Extensions")
            }
            item {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Cloud,
                    title = "Bypass Cloudflare",
                    subtitle = "Auto-solve Cloudflare challenges (CinemaCity etc.)",
                    checked = prefs.bypassCloudflare,
                    onCheckedChange = prefs::updateBypassCloudflare
                )
            }
            item {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Refresh,
                    title = "Force refresh extensions",
                    subtitle = "Re-fetch the extension list on every launch",
                    checked = prefs.forceRefreshExtensions,
                    onCheckedChange = prefs::updateForceRefreshExtensions
                )
            }
            item {
                SettingsSwitchRow(
                    icon = Icons.Rounded.VisibilityOff,
                    title = "Hide dead results",
                    subtitle = "Filter out providers that fail to resolve",
                    checked = prefs.hideDeadResults,
                    onCheckedChange = prefs::updateHideDeadResults
                )
            }
            }
            if (selectedCategory == "Language") {
            item {
                Spacer(Modifier.height(12.dp))
                SettingsSectionTitle("Language")
            }
            item {
                SettingsRow(
                    icon = Icons.Rounded.VolumeUp,
                    title = "Audio language",
                    subtitle = languageLabel(prefs.audioLanguage),
                    onClick = { showAudioDialog = true }
                )
            }
            item {
                SettingsRow(
                    icon = Icons.Rounded.Subtitles,
                    title = "Subtitles",
                    subtitle = languageLabel(prefs.subtitleLanguage),
                    onClick = { showSubtitleDialog = true }
                )
            }
            item {
                SettingsRow(
                    icon = Icons.Rounded.Bedtime,
                    title = "Sleep timer",
                    subtitle = if (prefs.sleepTimerMinutes == 0) "Off" else "${prefs.sleepTimerMinutes} min",
                    onClick = {
                        val next = when (prefs.sleepTimerMinutes) {
                            0 -> 15; 15 -> 30; 30 -> 45; 45 -> 60; 60 -> 90; 90 -> 120; else -> 0
                        }
                        prefs.updateSleepTimer(next)
                    }
                )
            }
            }
            if (selectedCategory == "Extensions") {
            item {
                Spacer(Modifier.height(12.dp))
                SettingsSectionTitle("Extensions")
            }
            item {
                SettingsRow(
                    icon = Icons.Rounded.Widgets,
                    title = "Manage extensions",
                    subtitle = "${store.extensions.size} LEOVONIX Servers • ${store.remoteExtensions.size} Active",
                    onClick = onManageExtensions
                )
            }
            if (prefs.watchlist.isNotEmpty()) {
                item {
                    SettingsRow(
                        icon = Icons.Rounded.Delete,
                        title = "Clear My List",
                        subtitle = "${prefs.watchlist.size} saved titles",
                        onClick = prefs::clearWatchlist
                    )
                }
            }
            }
            if (selectedCategory == "Data") {
            item {
                Spacer(Modifier.height(12.dp))
                SettingsSectionTitle("Data")
            }
            item {
                SettingsRow(
                    icon = Icons.Rounded.Backup,
                    title = "Backup",
                    subtitle = "Export watchlist, history, progress",
                    onClick = { backupLauncher.launch("leovonix_backup.json") }
                )
            }
            item {
                SettingsRow(
                    icon = Icons.Rounded.Restore,
                    title = "Restore",
                    subtitle = "Import from a backup file",
                    onClick = { restoreLauncher.launch(arrayOf("application/json")) }
                )
            }
            item {
                SettingsRow(
                    icon = Icons.Rounded.DataUsage,
                    title = "Data used",
                    subtitle = com.leovonix.app.data.AppDownloader.formatFileSize(
                        com.leovonix.app.data.FastDownloader.totalDataUsed.get()
                    ),
                    onClick = { }
                )
            }
            item {
                SettingsRow(
                    icon = Icons.Rounded.Schedule,
                    title = "Download scheduler",
                    subtitle = if (prefs.downloadScheduleTime.isBlank()) "Off" else prefs.downloadScheduleTime,
                    onClick = {
                        val next = when (prefs.downloadScheduleTime) {
                            "" -> "02:00"; "02:00" -> "04:00"; "04:00" -> "06:00"; "06:00" -> "22:00"; else -> ""
                        }
                        prefs.updateDownloadScheduleTime(next)
                    }
                )
            }
            }
            if (selectedCategory == "About") {
            item {
                Spacer(Modifier.height(12.dp))
                SettingsSectionTitle("About")
            }
            item {
                SettingsRow(
                    icon = Icons.Rounded.Article,
                    title = "Logs",
                    subtitle = "View actual errors (resolve, plugin, Cloudflare)",
                    onClick = onLogs
                )
            }
            item {
                SettingsRow(
                    icon = Icons.Rounded.Send,
                    title = "Telegram Community",
                    subtitle = "Join @Dara_OG for updates & support",
                    onClick = {
                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://t.me/LEOVONIX"))
                        context.startActivity(intent)
                    }
                )
            }
            item {
                Spacer(Modifier.height(12.dp))
                SettingsSectionTitle("Downloads")
            }
            item {
                SettingsRow(
                    icon = Icons.Rounded.Download,
                    title = "Parallel downloads",
                    subtitle = "How many files download at once (1-10)",
                    onClick = { showParallelDialog = true }
                )
            }
            item {
                SettingsRow(
                    icon = Icons.Rounded.Speed,
                    title = "Concurrent connections",
                    subtitle = "Connections per file (1-10) — higher = faster",
                    onClick = { showConnDialog = true }
                )
            }
            item { AboutCard() }
            }
        }
    }

    if (showAudioDialog) {
        LanguageDialog(
            title = "Audio language",
            options = listOf("original" to "Original") + ALL_LANGUAGES,
            selected = prefs.audioLanguage,
            onSelect = prefs::updateAudioLanguage,
            onDismiss = { showAudioDialog = false }
        )
    }
    if (showSubtitleDialog) {
        LanguageDialog(
            title = "Subtitles",
            options = listOf("off" to "Off") + ALL_LANGUAGES,
            selected = prefs.subtitleLanguage,
            onSelect = prefs::updateSubtitleLanguage,
            onDismiss = { showSubtitleDialog = false }
        )
    }
    if (showParallelDialog) {
        NumberDialog(
            title = "Parallel downloads",
            subtitle = "Files downloading at once",
            selected = prefs.parallelDownloads,
            onSelect = prefs::updateParallelDownloads,
            onDismiss = { showParallelDialog = false }
        )
    }
    if (showConnDialog) {
        NumberDialog(
            title = "Concurrent connections",
            subtitle = "Connections per file (higher = faster)",
            selected = prefs.concurrentConnections,
            onSelect = prefs::updateConcurrentConnections,
            onDismiss = { showConnDialog = false }
        )
    }
}

@Composable
private fun NumberDialog(
    title: String,
    subtitle: String,
    selected: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text(title, color = TextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(subtitle, color = TextSecondary, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 6.dp))
                (1..10).forEach { n ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { onSelect(n); onDismiss() },
                        color = if (n == selected) NeonCyan.copy(alpha = 0.2f) else ElevatedSurface,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = n.toString(),
                            color = if (n == selected) NeonCyan else TextPrimary,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = NeonCyan) }
        }
    )
}

@Composable
private fun ProfileCard() {
    Box(
        modifier = Modifier
            .padding(horizontal = AppPadding)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(NeonCyan.copy(alpha = 0.18f), CardSurface, CardSurface)
                )
            )
            .border(1.dp, NeonCyan.copy(alpha = 0.18f), RoundedCornerShape(24.dp))
            .padding(18.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(NeonCyan, NeonViolet))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "L",
                    color = Midnight,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LEOVONIX VIP",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Ultra 4K HDR • Unlimited Streaming",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            SourcePill(source = "Active", accent = SuccessGreen)
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title.uppercase(),
        color = TextSecondary,
        style = MaterialTheme.typography.labelSmall,
        letterSpacing = 1.6.sp,
        modifier = Modifier.padding(horizontal = AppPadding, vertical = 8.dp)
    )
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = AppPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsIcon(icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
            Text(text = subtitle, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Midnight,
                checkedTrackColor = NeonCyan,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = ElevatedSurface
            )
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = AppPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsIcon(icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
            Text(text = subtitle, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextSecondary)
    }
}

@Composable
private fun SettingsIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun AboutCard() {
    Surface(
        modifier = Modifier
            .padding(horizontal = AppPadding)
            .fillMaxWidth(),
        color = CardSurface,
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "LEOVONIX v${BuildConfig.VERSION_NAME}",
                color = TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Native Jetpack Compose • Media3 ExoPlayer",
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "Official LEOVONIX OTT Streaming Platform by Devanshu (@Dara_OG). Ultra-fast native player with multi-server stream fallback.",
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun LanguageDialog(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                options.forEach { (code, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelect(code)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected == code,
                            onClick = {
                                onSelect(code)
                                onDismiss()
                            }
                        )
                        Text(
                            text = label,
                            color = TextPrimary,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = NeonCyan)
            }
        }
    )
}

private fun languageLabel(code: String): String = when (code) {
    "original" -> "Original"
    "en" -> "English"
    "hi" -> "हिंदी"
    "off" -> "Off"
    else -> code
}

@Composable
private fun DownloadQualityDialog(
    mediaTitle: String,
    catalog: CatalogRepository,
    media: com.leovonix.app.data.Media,
    onSelectQuality: (String) -> Unit,
    onDismiss: () -> Unit
) {
    // Resolve actual available qualities (cached streams) — don't show 4K when only 720p exists.
    val availableQualities = remember(media.id) {
        val cached = MediaRegistry.getQualityStreams(media.id)?.keys.orEmpty()
        if (cached.isNotEmpty()) cached.toList() else listOf("1080p", "720p", "480p")
    }
    val qualities = listOf(
        "4K" to "4K Ultra HD (2160p)",
        "1080p" to "1080p Full HD (Recommended)",
        "720p" to "720p HD (Balanced)",
        "480p" to "480p SD (Data Saver)"
    ).filter { (qKey, _) ->
        availableQualities.contains(qKey) || availableQualities.contains("Auto")
    }.ifEmpty { listOf("1080p" to "1080p (Auto)") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text(
                text = "Select Download Quality",
                color = TextPrimary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = mediaTitle,
                    color = NeonCyan,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                qualities.forEach { (qKey, label) ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectQuality(qKey)
                                onDismiss()
                            },
                        color = ElevatedSurface,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                color = if (qKey == "1080p") NeonCyan else TextPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (qKey == "1080p") FontWeight.Bold else FontWeight.Normal
                            )
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = if (qKey == "1080p") NeonCyan else TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            GhostButton(text = "Cancel", onClick = onDismiss)
        },
        confirmButton = {}
    )
}

@Composable
private fun ExtensionsScreen(
    store: ExtensionStore,
    onBack: () -> Unit,
    onOpenExtension: (ExtensionInfo) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var removeTarget by remember { mutableStateOf<ExtensionInfo?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    val extensions = store.extensions
    val activeCount = remember(extensions) { extensions.count { it.enabled } }

    val categories = remember(extensions) {
        listOf("All") + extensions.map { it.category }.distinct()
    }

    val filteredExtensions = remember(extensions, searchQuery, selectedCategory) {
        extensions.filter { ext ->
            val matchesCategory = selectedCategory == "All" || ext.category == selectedCategory
            val matchesSearch = searchQuery.isBlank() ||
                ext.name.contains(searchQuery, ignoreCase = true) ||
                ext.description.contains(searchQuery, ignoreCase = true) ||
                ext.source.contains(searchQuery, ignoreCase = true)
            matchesCategory && matchesSearch
        }
    }

    ScreenBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { SimpleTopBar(title = "LEOVONIX Servers", onBack = onBack) }
            item {
                Box(
                    modifier = Modifier
                        .padding(horizontal = AppPadding)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(NeonCyan.copy(alpha = 0.22f), CardSurface)
                            )
                        )
                        .border(1.dp, NeonCyan.copy(alpha = 0.25f), RoundedCornerShape(24.dp))
                        .padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(NeonCyan.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Widgets,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${extensions.size} LEOVONIX Servers • $activeCount Active",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Official 4K, Bollywood, Anime & Live TV cloud servers by Devanshu (@Dara_OG)",
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppPadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = {
                            extensions.forEach { if (!it.enabled) store.toggle(it.id) }
                        }
                    ) { Text("Enable all", color = NeonCyan) }
                    TextButton(
                        onClick = {
                            extensions.forEach { if (it.enabled) store.toggle(it.id) }
                        }
                    ) { Text("Disable all", color = NeonCyan) }
                }
            }
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppPadding),
                    placeholder = { Text("Filter ${extensions.size} servers (Vega, Bolly, Anime, IPTV)…", color = TextSecondary) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = NeonCyan)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = TextSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan.copy(alpha = 0.6f),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                        focusedContainerColor = CardSurface,
                        unfocusedContainerColor = CardSurface,
                        cursorColor = NeonCyan,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = AppPadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categories) { cat ->
                        val count = if (cat == "All") extensions.size else extensions.count { it.category == cat }
                        GenreChip(
                            label = "$cat ($count)",
                            selected = cat == selectedCategory,
                            onClick = { selectedCategory = cat }
                        )
                    }
                }
            }
            items(filteredExtensions, key = { it.id }) { extension ->
                ExtensionCard(
                    extension = extension,
                    onClick = { onOpenExtension(extension) },
                    onToggle = { store.toggle(extension.id) },
                    onRemove = if (extension.removable) {
                        { removeTarget = extension }
                    } else {
                        null
                    }
                )
            }
            item {
                Column(
                    modifier = Modifier
                        .padding(horizontal = AppPadding)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(CardSurface)
                        .border(1.dp, NeonCyan.copy(alpha = 0.2f), RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Add a real source",
                        color = TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Install a Stremio addon with a manifest URL, or load an M3U / M3U8 IPTV playlist.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    NeonButton(
                        text = "Add extension",
                        onClick = { showAddDialog = true },
                        icon = Icons.Rounded.Add
                    )
                }
            }
            item {
                Surface(
                    modifier = Modifier
                        .padding(horizontal = AppPadding)
                        .fillMaxWidth(),
                    color = CardSurface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = TextSecondary)
                        Column {
                            Text(
                                text = "How pulling works",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Catalogs are fetched live. Internet Archive streams public-domain films; addons and playlists must expose direct HTTP streams.",
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddExtensionDialog(
            store = store,
            onDismiss = { showAddDialog = false }
        )
    }

    removeTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text("Remove ${target.name}?") },
            text = { Text("This extension will be removed from the app. You can add it again later.") },
            confirmButton = {
                TextButton(onClick = {
                    store.remove(target.id)
                    removeTarget = null
                }) {
                    Text("Remove", color = NeonMagenta)
                }
            },
            dismissButton = {
                TextButton(onClick = { removeTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AddExtensionDialog(
    store: ExtensionStore,
    onDismiss: () -> Unit
) {
    var kind by remember { mutableStateOf(ExtensionKind.STREMIO) }
    var url by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        title = { Text("Add extension") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (kind == ExtensionKind.STREMIO) {
                        "Paste a Stremio addon manifest URL. The addon must expose a catalog and direct HTTP streams."
                    } else {
                        "Paste an M3U or M3U8 playlist URL. Channels are loaded live from the playlist."
                    },
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GenreChip(
                        label = "Stremio addon",
                        selected = kind == ExtensionKind.STREMIO,
                        onClick = { kind = ExtensionKind.STREMIO; error = null }
                    )
                    GenreChip(
                        label = "M3U / IPTV",
                        selected = kind == ExtensionKind.M3U,
                        onClick = { kind = ExtensionKind.M3U; error = null }
                    )
                }
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            if (kind == ExtensionKind.STREMIO) "Manifest URL" else "Playlist URL",
                            color = TextSecondary
                        )
                    },
                    placeholder = {
                        Text(
                            if (kind == ExtensionKind.STREMIO) "https://addon.example.com/manifest.json" else "https://example.com/playlist.m3u",
                            color = TextSecondary.copy(alpha = 0.6f)
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan.copy(alpha = 0.6f),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                        focusedContainerColor = CardSurface,
                        unfocusedContainerColor = CardSurface,
                        cursorColor = NeonCyan,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                if (loading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = NeonCyan,
                            strokeWidth = 2.dp
                        )
                        Text("Connecting…", color = TextSecondary)
                    }
                }
                error?.let {
                    Text(
                        text = it,
                        color = NeonMagenta,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !loading && url.isNotBlank(),
                onClick = {
                    scope.launch {
                        loading = true
                        error = null
                        val result = if (kind == ExtensionKind.STREMIO) {
                            store.addStremio(url)
                        } else {
                            store.addM3u(url)
                        }
                        loading = false
                        result.onSuccess { onDismiss() }
                            .onFailure { error = it.message ?: "Could not add extension" }
                    }
                }
            ) {
                Text(if (loading) "Adding…" else "Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !loading) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ExtensionCard(
    extension: ExtensionInfo,
    onClick: () -> Unit,
    onToggle: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null
) {
    val accent = Color(extension.accent)
    val countLabel = extension.category

    Box(
        modifier = Modifier
            .padding(horizontal = AppPadding)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.16f), CardSurface, CardSurface)
                )
            )
            .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = extensionIcon(extension.icon),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = extension.name,
                        color = TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "v${extension.version} • ${extension.author}",
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = accent)
            }
            Text(
                text = extension.description,
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SourcePill(
                    source = countLabel,
                    accent = accent,
                    modifier = Modifier
                        .weight(1f, fill = false)
                )
                SourcePill(
                    source = if (extension.enabled) "ONLINE • ACTIVE" else "DISABLED",
                    accent = if (extension.enabled) SuccessGreen else TextSecondary,
                    modifier = Modifier
                        .weight(1f, fill = false)
                )
                if (onToggle != null) {
                    Switch(
                        checked = extension.enabled,
                        onCheckedChange = { onToggle() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Midnight,
                            checkedTrackColor = NeonCyan,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = CardSurface
                        )
                    )
                }
                if (onRemove != null) {
                    IconButton(onClick = onRemove) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Remove ${extension.name}",
                            tint = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

private fun extensionIcon(name: String): ImageVector = when (name) {
    "movie" -> Icons.Rounded.Movie
    "cloud" -> Icons.Rounded.Public
    "anime" -> Icons.Rounded.Star
    "public" -> Icons.Rounded.Public
    "live" -> Icons.Rounded.LiveTv
    "archive" -> Icons.Rounded.Public
    else -> Icons.Rounded.Widgets
}

@Composable
private fun ExtensionDetailScreen(
    extension: ExtensionInfo,
    catalog: CatalogRepository,
    onBack: () -> Unit,
    onOpenMedia: (Media) -> Unit
) {
    val accent = Color(extension.accent)
    var searchQuery by rememberSaveable(extension.id) { mutableStateOf("") }
    var searchResults by remember(extension.id) { mutableStateOf<List<Media>>(emptyList()) }
    var searchLoading by remember(extension.id) { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }

    // Persistent search scope that survives recomposition
    val searchScope = remember { kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO) }
    var currentSearchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    LaunchedEffect(searchQuery, extension.id) {
        val trimmed = searchQuery.trim()
        if (trimmed.length < 2) {
            searchResults = emptyList()
            searchLoading = false
            return@LaunchedEffect
        }
        delay(350)
        
        // Cancel previous search if still running
        currentSearchJob?.cancel()
        
        searchLoading = true
        searchError = null
        
        currentSearchJob = searchScope.launch {
            try {
                val results = withTimeoutOrNull(20_000L) {
                    catalog.searchExtension(extension, trimmed)
                }

                val diagnosticError = if (results == null) {
                    "${extension.name} timed out after 20s"
                } else if (results.isEmpty()) {
                    catalog.lastSearchDiagnostics[extension.source]
                        ?.takeIf { it.startsWith("Failed") }
                        ?: catalog.lastPluginError(extension.id)
                } else null

                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    searchResults = results.orEmpty().filter { !it.posterUrl.contains("picsum.photos") }
                    searchLoading = false
                    searchError = diagnosticError
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    searchError = "Search failed: ${e.message}"
                    searchLoading = false
                    Log.e("LEOVONIX_ExtDetail", "Search error for ${extension.id}: ${e.message}", e)
                }
            }
        }
    }

    val quickTerms = remember {
        listOf("Game of Thrones", "Avengers", "Pushpa 2", "Mirzapur", "Demon Slayer", "Dune")
    }

    ScreenBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            SimpleTopBar(
                title = extension.name,
                onBack = onBack
            )

            // Server Header Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppPadding, vertical = 6.dp),
                color = CardSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = extensionIcon(extension.icon),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = extension.name,
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = NeonCyan.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "ONLINE",
                                    color = NeonCyan,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${extension.category} • v${extension.version} • Devanshu (@Dara_OG)",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // In-Extension Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppPadding),
                placeholder = { Text("Search in ${extension.source}…", color = TextSecondary) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = accent)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent.copy(alpha = 0.6f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                    focusedContainerColor = CardSurface,
                    unfocusedContainerColor = CardSurface,
                    cursorColor = accent,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )

            Spacer(Modifier.height(8.dp))

            when {
                searchLoading -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = accent)
                        Spacer(Modifier.height(12.dp))
                        Text("Searching ${extension.name}…", color = TextSecondary)
                    }
                }

                searchError != null -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.Error, contentDescription = null, tint = NeonMagenta, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("Search Error", color = NeonMagenta, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text(searchError!!, color = TextSecondary, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
                    }
                }

                searchQuery.trim().length >= 2 && searchResults.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Rounded.Search,
                        title = "No results",
                        message = "No titles found on ${extension.source} for \"$searchQuery\"."
                    )
                }

                searchResults.isNotEmpty() -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = AppPadding,
                            end = AppPadding,
                            top = 10.dp,
                            bottom = 24.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(searchResults, key = { it.id }) { media ->
                            PosterCard(
                                media = media,
                                onClick = { onOpenMedia(media) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                else -> {
                    // Clean Server Information Screen
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = AppPadding, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = CardSurface,
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = "SERVER INFORMATION",
                                    color = TextSecondary,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = extension.description,
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Endpoint", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                                    Text(extension.source, color = accent, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Category", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                                    Text(extension.category, color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Author", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                                    Text(extension.author, color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        Spacer(Modifier.height(20.dp))

                        Text(
                            text = "SEARCH SUGGESTIONS FOR THIS SERVER",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.Start)
                        )
                        Spacer(Modifier.height(10.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(quickTerms) { term ->
                                Surface(
                                    color = CardSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
                                    modifier = Modifier.clickable { searchQuery = term }
                                ) {
                                    Text(
                                        text = term,
                                        color = accent,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
}
            }
        }
    }
}
            }
        }
    }
}

@Composable
private fun DetailScreen(
    media: Media,
    prefs: AppPreferences,
    catalog: CatalogRepository,
    onBack: () -> Unit,
    onPlay: (Media) -> Unit,
    onOpenMedia: (Media) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isDownloading by remember { mutableStateOf(false) }
    val inList = prefs.isInWatchlist(media.id)
    val related = remember(media.id) {
        MediaRegistry.bySource(media.source)
            .distinctBy { it.id }
            .filter { it.source == media.source && it.id != media.id }
            .take(8)
    }

    var seasons by remember(media.id) { mutableStateOf(media.seasons) }
    var selectedSeasonNum by remember(media.id) { mutableIntStateOf(1) }
    var episodesLoading by remember(media.id) { mutableStateOf(false) }
    var showDownloadDialog by remember { mutableStateOf(false) }
    var downloadTarget by remember { mutableStateOf<Media?>(null) }

    val isSeriesItem = media.isSeries || media.title.contains("Season", true) || media.title.contains("Series", true) || seasons.isNotEmpty()

    LaunchedEffect(media.id) {
        val isCs3Url = media.providerItemId?.startsWith(com.leovonix.app.data.PluginLoader.PREFIX_URL) == true
        if ((isSeriesItem || isCs3Url) && (seasons.isEmpty() || seasons.all { it.episodes.isEmpty() })) {
            episodesLoading = true
            val rich = if (isCs3Url) runCatching { catalog.loadRichDetails(media) }.getOrNull() else null
            val loaded = if (rich != null && rich.seasons.isNotEmpty()) {
                MediaRegistry.updateSeasons(media.id, rich.seasons)
                rich.seasons
            } else if (isSeriesItem) {
                runCatching { catalog.loadEpisodes(media) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            seasons = loaded
            if (loaded.isNotEmpty()) {
                selectedSeasonNum = loaded.first().seasonNumber
            }
            episodesLoading = false
        }
    }

    ScreenBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(430.dp)
                ) {
                    AsyncImage(
                        model = media.backdropUrl,
                        contentDescription = media.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Midnight.copy(alpha = 0.35f),
                                        Color.Transparent,
                                        Midnight
                                    )
                                )
                            )
                    )
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(10.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                    ) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = AppPadding, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SourcePill(source = media.source)
                        Text(
                            text = media.title,
                            color = Color.White,
                            style = MaterialTheme.typography.displaySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RatingPill(rating = media.rating)
                            Text(
                                text = media.metaLine,
                                color = TextSecondary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppPadding, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NeonButton(
                        text = if (isSeriesItem && seasons.isNotEmpty()) "Play S${selectedSeasonNum} E1" else "Play now",
                        onClick = {
                            val target = if (isSeriesItem && seasons.isNotEmpty()) {
                                val currentSeason = seasons.firstOrNull { it.seasonNumber == selectedSeasonNum } ?: seasons.first()
                                val firstEp = currentSeason.episodes.firstOrNull()
                                if (firstEp != null) {
                                    val epMedia = media.copy(
                                        id = "${media.id}_s${firstEp.seasonNumber}e${firstEp.episodeNumber}",
                                        title = "${media.title} - S${firstEp.seasonNumber} E${firstEp.episodeNumber}: ${firstEp.title}",
                                        videoUrl = firstEp.videoUrl,
                                        providerItemId = firstEp.data.ifBlank { media.providerItemId },
                                        episodeNumber = firstEp.episodeNumber,
                                        seasonNumber = firstEp.seasonNumber,
                                        seriesId = media.id
                                    )
                                    MediaRegistry.register(epMedia)
                                    epMedia
                                } else media
                            } else media
                            prefs.cacheMedia(target)
                            prefs.addToWatchHistory(target)
                            onPlay(target)
                        },
                        icon = Icons.Rounded.PlayArrow,
                        modifier = Modifier.weight(1f)
                    )
                    if (media.source != "YouTube") {
                        GhostButton(
                            text = "Download",
                            onClick = {
                                val target = if (isSeriesItem && seasons.isNotEmpty()) {
                                    val currentSeason = seasons.firstOrNull { it.seasonNumber == selectedSeasonNum } ?: seasons.first()
                                    val firstEp = currentSeason.episodes.firstOrNull()
                                    if (firstEp != null) {
                                        val epMedia = media.copy(
                                            id = "${media.id}_s${firstEp.seasonNumber}e${firstEp.episodeNumber}",
                                            title = "${media.title} - S${firstEp.seasonNumber} E${firstEp.episodeNumber}: ${firstEp.title}",
                                            videoUrl = firstEp.videoUrl,
                                            providerItemId = firstEp.data.ifBlank { media.providerItemId },
                                            episodeNumber = firstEp.episodeNumber,
                                            seasonNumber = firstEp.seasonNumber,
                                            seriesId = media.id
                                        )
                                        MediaRegistry.register(epMedia)
                                        epMedia
                                    } else media
                                } else media
                                downloadTarget = target
                                showDownloadDialog = true
                            },
                            icon = Icons.Rounded.Download
                        )
                    }
                    IconButton(
                        onClick = {
                            if (inList) {
                                prefs.toggleWatchlist(media.id)
                                prefs.uncacheMedia(media.id)
                            } else {
                                prefs.cacheMedia(media)
                                prefs.toggleWatchlist(media.id)
                            }
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(CardSurface)
                    ) {
                        Icon(
                            if (inList) Icons.Rounded.Check else Icons.Rounded.BookmarkBorder,
                            contentDescription = "My List",
                            tint = if (inList) NeonCyan else Color.White
                        )
                    }
                }
            }
            item {
                Text(
                    text = media.synopsis,
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = AppPadding)
                )
            }
            if (media.needsResolution) {
                item {
                    Text(
                        text = "Stream will be resolved from ${media.source} when you press Play.",
                        color = NeonCyan.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = AppPadding, vertical = 8.dp)
                    )
                }
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = AppPadding, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(media.genres) { genre ->
                        GenreChip(label = genre, selected = false, onClick = {})
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppPadding),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InfoStat("Year", media.year.toString(), Modifier.weight(1f))
                    InfoStat("Duration", media.durationLabel, Modifier.weight(1f))
                    InfoStat("Rating", String.format(java.util.Locale.US, "%.1f", media.rating), Modifier.weight(1f))
                }
            }

            if (isSeriesItem) {
                item {
                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Episodes",
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (episodesLoading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = NeonCyan,
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Loading...",
                                    color = TextSecondary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                if (seasons.size > 1) {
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = AppPadding, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(seasons) { season ->
                                GenreChip(
                                    label = season.title,
                                    selected = season.seasonNumber == selectedSeasonNum,
                                    onClick = {
                                        selectedSeasonNum = season.seasonNumber
                                        val curEps = seasons.firstOrNull { it.seasonNumber == season.seasonNumber }?.episodes.orEmpty()
                                        if (curEps.isEmpty()) {
                                            coroutineScope.launch {
                                                episodesLoading = true
                                                val loadedEps = catalog.loadSeasonEpisodes(media, season.seasonNumber)
                                                if (loadedEps.isNotEmpty()) {
                                                    seasons = seasons.map { s ->
                                                        if (s.seasonNumber == season.seasonNumber) s.copy(episodes = loadedEps) else s
                                                    }
                                                }
                                                episodesLoading = false
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                val currentSeasonEpisodes = seasons.firstOrNull { it.seasonNumber == selectedSeasonNum }?.episodes.orEmpty()
                if (currentSeasonEpisodes.isNotEmpty()) {
                    items(currentSeasonEpisodes, key = { it.id }) { ep ->
                        EpisodeItemCard(
                            media = media,
                            episode = ep,
                            onPlayEpisode = {
                                val epMedia = media.copy(
                                    id = "${media.id}_s${ep.seasonNumber}e${ep.episodeNumber}",
                                    title = "${media.title} - S${ep.seasonNumber} E${ep.episodeNumber}: ${ep.title}",
                                    videoUrl = ep.videoUrl,
                                    providerItemId = ep.data.ifBlank { media.providerItemId },
                                    episodeNumber = ep.episodeNumber,
                                    seasonNumber = ep.seasonNumber,
                                    seriesId = media.id
                                )
                                MediaRegistry.register(epMedia)
                                prefs.cacheMedia(epMedia)
                                prefs.addToWatchHistory(epMedia)
                                onPlay(epMedia)
                            },
                            onDownloadEpisode = {
                                val epMedia = media.copy(
                                    id = "${media.id}_s${ep.seasonNumber}e${ep.episodeNumber}",
                                    title = "${media.title} S${ep.seasonNumber}E${ep.episodeNumber}",
                                    videoUrl = ep.videoUrl,
                                    providerItemId = ep.data.ifBlank { media.providerItemId }
                                )
                                downloadTarget = epMedia
                                showDownloadDialog = true
                            }
                        )
                    }
                } else if (episodesLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Loading seasons and episodes...",
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
            if (related.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(26.dp))
                    SectionHeader(title = "More Like This")
                }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AppPadding, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(related, key = { it.id }) { item ->
                            PosterCard(
                                media = item,
                                onClick = { onOpenMedia(item) },
                                modifier = Modifier.width(142.dp)
                            )
                        }
                    }
                }
            }
        }

        if (showDownloadDialog && downloadTarget != null) {
            val dlMedia = downloadTarget!!
            DownloadQualityDialog(
                mediaTitle = dlMedia.title,
                catalog = catalog,
                media = dlMedia,
                onSelectQuality = { q ->
                    showDownloadDialog = false
                    coroutineScope.launch {
                        Toast.makeText(context, "Resolving $q stream for download...", Toast.LENGTH_SHORT).show()
                        val streamUrl = catalog.resolveDownloadUrl(dlMedia, preferredQuality = q)
                        if (!streamUrl.isNullOrBlank()) {
                            AppDownloader.enqueueDownload(context, streamUrl, "${dlMedia.title} [$q]", q)
                            Toast.makeText(context, "Download started! Check Downloads tab", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Could not resolve stream for $q", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onDismiss = { showDownloadDialog = false }
            )
        }
    }
}

@Composable
private fun InfoStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = CardSurface,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label.uppercase(),
                color = TextSecondary,
                style = MaterialTheme.typography.labelSmall
            )
            Text(
                text = value,
                color = TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun NotFoundScreen(onBack: () -> Unit) {
    ScreenBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            SimpleTopBar(title = "Not found", onBack = onBack)
            EmptyState(
                icon = Icons.Rounded.Search,
                title = "Title unavailable",
                message = "This item is not in the current catalog."
            )
        }
    }
}

@Composable
private fun EpisodeItemCard(
    media: Media,
    episode: Episode,
    onPlayEpisode: () -> Unit,
    onDownloadEpisode: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppPadding, vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp)),
        color = CardSurface,
        onClick = onPlayEpisode
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = NeonCyan.copy(alpha = 0.15f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "E${episode.episodeNumber}",
                        color = NeonCyan,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = episode.title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Season ${episode.seasonNumber} • Episode ${episode.episodeNumber}",
                    color = TextSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            IconButton(
                onClick = onPlayEpisode,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(NeonCyan)
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "Play Episode",
                    tint = Midnight,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (media.source != "YouTube") {
                IconButton(
                    onClick = onDownloadEpisode,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                ) {
                    Icon(
                        Icons.Rounded.Download,
                        contentDescription = "Download Episode",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LogsScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var entries by remember { mutableStateOf(LogBuffer.entries()) }
    val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSurface)
            .systemBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = "Logs",
                color = TextPrimary,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = {
                val text = entries.joinToString("\n") {
                    "${it.time} ${it.level} ${it.tag}: ${it.msg}"
                }
                clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("leovonix-logs", text))
            }) {
                Text("Copy", color = NeonCyan)
            }
            TextButton(onClick = {
                LogBuffer.clear()
                entries = LogBuffer.entries()
            }) {
                Text("Clear", color = NeonCyan)
            }
        }
        if (entries.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("No logs yet. Play a title to see errors here.", color = TextSecondary)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(entries) { e ->
                    val color = when (e.level) {
                        "E" -> Color(0xFFEF4444)
                        "W" -> Color(0xFFF59E0B)
                        "I" -> Color(0xFF22C55E)
                        else -> TextSecondary
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "${e.level} ",
                            color = color,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.width(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = e.tag,
                                color = TextSecondary,
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                text = e.msg,
                                color = TextPrimary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

