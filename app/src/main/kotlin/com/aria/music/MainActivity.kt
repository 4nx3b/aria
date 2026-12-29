package com.aria.music

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.aria.music.constants.AiContentFilterKey
import com.aria.music.constants.AmoledDarkKey
import com.aria.music.constants.AppFontKey
import com.aria.music.constants.BassBoostKey
import com.aria.music.constants.BitPerfectModeKey
import com.aria.music.constants.CrossfadeSecondsKey
import com.aria.music.constants.CrossfeedPresetKey
import com.aria.music.constants.CrossfeedSpeakerAngleKey
import com.aria.music.constants.DynamicColorKey
import com.aria.music.constants.Eq10BandLevelsKey
import com.aria.music.constants.EqBandLevelsKey
import com.aria.music.constants.EqEnabledKey
import com.aria.music.constants.EqPresetKey
import com.aria.music.constants.LyricsRomanizeKey
import com.aria.music.constants.LyricsSyncOffsetMsKey
import com.aria.music.constants.ListenTogetherNameKey
import com.aria.music.constants.ListenTogetherServerKey
import com.aria.music.constants.OnboardingCompletedKey
import com.aria.music.constants.ReverbStrengthKey
import com.aria.music.constants.SeedColorKey
import com.aria.music.constants.SponsorBlockEnabledKey
import com.aria.music.constants.VirtualizerKey
import com.aria.music.data.db.AriaDao
import com.aria.music.models.MediaMetadata
import com.aria.music.ui.components.ArtImage
import com.aria.music.ui.components.ExpressiveFloatingNavBar
import com.aria.music.ui.components.ExpressiveMiniPlayer
import com.aria.music.ui.components.FloatingBottomScrim
import com.aria.music.ui.components.NavDestinationItem
import com.aria.music.ui.components.expressivePressScale
import com.aria.music.ui.screens.auth.YouTubeLoginScreen
import com.aria.music.ui.screens.details.AlbumDetailScreen
import com.aria.music.ui.screens.details.ArtistDetailScreen
import com.aria.music.ui.screens.details.BrowseMoodScreen
import com.aria.music.ui.screens.details.LocalPlaylistDetailScreen
import com.aria.music.ui.screens.details.RemotePlaylistDetailScreen
import com.aria.music.ui.screens.downloads.DownloadsScreen
import com.aria.music.ui.screens.home.HomeScreen
import com.aria.music.ui.screens.library.LibraryScreen
import com.aria.music.ui.screens.listentogether.ListenTogetherScreen
import com.aria.music.ui.screens.onboarding.OnboardingScreen
import com.aria.music.ui.screens.player.AcousticAuditDialog
import com.aria.music.ui.screens.player.AudioEffectsSheet
import com.aria.music.ui.screens.player.NowPlayingScreen
import com.aria.music.ui.screens.search.SearchScreen
import com.aria.music.ui.screens.settings.SettingsScreen
import com.aria.music.ui.screens.stats.StatsAndRewindScreen
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.theme.AriaTheme
import com.aria.music.ui.viewmodel.AriaAppStateViewModel
import com.aria.music.ui.viewmodel.DetailViewModel
import com.aria.music.ui.viewmodel.HomeViewModel
import com.aria.music.ui.viewmodel.SearchViewModel
import com.aria.music.ui.viewmodel.StatsViewModel
import dagger.hilt.android.AndroidEntryPoint
import java.net.URLDecoder
import java.net.URLEncoder
import javax.inject.Inject

@UnstableApi
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var dao: AriaDao

    private val notificationPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
    private var pendingDeepLink by mutableStateOf<android.net.Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Per edge-to-edge skill: prevent OS translucent scrim behind Aria's floating nav pill
            window.isNavigationBarContrastEnforced = false
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val initialOpenPlayer = intent?.getBooleanExtra("open_player", false) == true
        val voiceQuery = intent?.getStringExtra("voice_play_query")?.takeIf { it.isNotBlank() }
        pendingDeepLink = when {
            intent?.action == Intent.ACTION_VIEW -> intent.data
            voiceQuery != null -> android.net.Uri.parse("https://music.youtube.com/search?q=${URLEncoder.encode(voiceQuery, "UTF-8")}")
            else -> null
        }

        setContent {
            val appVm: AriaAppStateViewModel = hiltViewModel()
            val settings by appVm.settings.collectAsState()

            AriaTheme(settings = settings) {
                val baseDensity = androidx.compose.ui.platform.LocalDensity.current
                val scaledDensity = remember(baseDensity, settings.uiScale) {
                    androidx.compose.ui.unit.Density(
                        density = baseDensity.density * settings.uiScale.coerceIn(0.85f, 1.25f),
                        fontScale = baseDensity.fontScale,
                    )
                }
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides scaledDensity,
                ) {
                    AriaRoot(
                        appVm = appVm,
                        dao = dao,
                        initialOpenPlayer = initialOpenPlayer,
                        deepLinkUri = pendingDeepLink,
                        onDeepLinkConsumed = { pendingDeepLink = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_VIEW && intent.data != null) {
            pendingDeepLink = intent.data
        }
        intent.getStringExtra("voice_play_query")?.takeIf { it.isNotBlank() }?.let { q ->
            pendingDeepLink = android.net.Uri.parse("https://music.youtube.com/search?q=${URLEncoder.encode(q, "UTF-8")}")
        }
    }
}

private val TopNavItems = listOf(
    NavDestinationItem("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    NavDestinationItem("search", "Search", Icons.Rounded.Search, Icons.Outlined.Search),
    NavDestinationItem("library", "Library", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
)

@UnstableApi
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AriaRoot(
    appVm: AriaAppStateViewModel,
    dao: AriaDao,
    initialOpenPlayer: Boolean,
    deepLinkUri: android.net.Uri?,
    onDeepLinkConsumed: () -> Unit,
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "home"
    val showBottomChrome = currentRoute in setOf("home", "search", "library") ||
        currentRoute.startsWith("album/") ||
        currentRoute.startsWith("artist/") ||
        currentRoute.startsWith("playlist/") ||
        currentRoute.startsWith("local_playlist/") ||
        currentRoute.startsWith("browse/")

    val settings by appVm.settings.collectAsState()
    val account by appVm.account.collectAsState()
    val savedAccounts by appVm.savedAccounts.collectAsState()
    val likedSongs by appVm.likedSongs.collectAsState()
    val likedIds by appVm.likedSongIds.collectAsState()
    val playlists by appVm.playlists.collectAsState()
    val remotePlaylists by appVm.remotePlaylists.collectAsState()
    val savedAlbums by appVm.savedAlbums.collectAsState()
    val followedArtists by appVm.followedArtists.collectAsState()
    val recentlyPlayed by appVm.recentlyPlayed.collectAsState()
    val smartMixes by appVm.smartMixes.collectAsState()
    val offlineTracks by appVm.offlineTracks.collectAsState()
    val history by appVm.history.collectAsState()
    val pinnedItems by appVm.pinnedItems.collectAsState()
    val currentLyrics by appVm.currentLyrics.collectAsState()
    val lyricsLoading by appVm.lyricsLoading.collectAsState()
    val translatedLyrics by appVm.translatedLyrics.collectAsState()
    val translatingLyrics by appVm.translatingLyrics.collectAsState()
    val manualLyricsResults by appVm.manualLyricsResults.collectAsState()
    val manualLyricsSearching by appVm.manualLyricsSearching.collectAsState()
    val activeDownloads by appVm.activeDownloads.collectAsState()
    val backupNotice by appVm.backupNotice.collectAsState()
    val cacheUsageBytes by appVm.cacheUsageBytes.collectAsState()
    val audioCacheBytes by appVm.audioCacheBytes.collectAsState()
    val imageCacheBytes by appVm.imageCacheBytes.collectAsState()
    val localTracks by appVm.localTracks.collectAsState()
    val localScanning by appVm.localScanning.collectAsState()
    val playbackLogs by appVm.playbackLogs.collectAsState()

    val controller = appVm.playerController
    val currentTrack by controller.currentTrack.collectAsState()
    val queue by controller.queue.collectAsState()
    val currentIndex by controller.currentIndex.collectAsState()
    val isPlaying by controller.isPlaying.collectAsState()
    val isBuffering by controller.isBuffering.collectAsState()
    val shuffle by controller.shuffleEnabled.collectAsState()
    val repeat by controller.repeatMode.collectAsState()
    val speed by controller.playbackSpeed.collectAsState()
    val pitch by controller.playbackPitch.collectAsState()
    val loopStartMs by controller.loopStartMs.collectAsState()
    val loopEndMs by controller.loopEndMs.collectAsState()
    val streamStats by controller.currentStreamStats.collectAsState()
    val sleepMs by controller.sleepTimerRemainingMs.collectAsState()
    val sleepEndOfTrack by controller.sleepAfterCurrentTrack.collectAsState()
    val cachedIds by controller.cachedTrackIds.collectAsState()
    val playbackError by controller.lastError.collectAsState()
    val infoMessage by controller.infoMessage.collectAsState()

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) appVm.exportBackup(uri) }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) appVm.importBackup(uri) }

    val safSyncFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri -> if (uri != null) appVm.syncBackupToSafFolder(uri) }

    val crashLogFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri -> if (uri != null) appVm.setCrashLogFolder(uri) }

    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) appVm.importPlaylistFromCsv(uri) }

    var pendingExportText by remember { mutableStateOf("") }
    var pendingExportLabel by remember { mutableStateOf("file") }
    val exportTextLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri -> if (uri != null && pendingExportText.isNotEmpty()) appVm.exportTextToUri(uri, pendingExportText, pendingExportLabel) }

    var playerExpanded by remember { mutableStateOf(initialOpenPlayer) }
    var showEqSheet by remember { mutableStateOf(false) }
    var auditTrack by remember { mutableStateOf<MediaMetadata?>(null) }
    var editingTrack by remember { mutableStateOf<MediaMetadata?>(null) }
    var coverGenPlaylist by remember { mutableStateOf<Triple<String, String, List<String>>?>(null) }
    var showMixItDialog by remember { mutableStateOf(false) }
    var showProfileSpacesDialog by remember { mutableStateOf(false) }
    var showStorageCacheSheet by remember { mutableStateOf(false) }
    var showGestureStudio by remember { mutableStateOf(false) }
    var showLanRemoteDialog by remember { mutableStateOf(false) }
    var showDlnaDialog by remember { mutableStateOf(false) }
    var showUpdaterDialog by remember { mutableStateOf(false) }
    var showPresetPackDialog by remember { mutableStateOf(false) }
    var actionTrack by remember { mutableStateOf<MediaMetadata?>(null) }
    var playlistPickerTrack by remember { mutableStateOf<MediaMetadata?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(playbackError) {
        val msg = playbackError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        controller.clearError()
    }

    LaunchedEffect(backupNotice) {
        val msg = backupNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        appVm.clearBackupNotice()
    }

    LaunchedEffect(infoMessage) {
        val msg = infoMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        controller.clearInfo()
    }

    LaunchedEffect(deepLinkUri) {
        val uri = deepLinkUri ?: return@LaunchedEffect
        val host = uri.host.orEmpty().lowercase()
        val listId = uri.getQueryParameter("list")
        val videoId = when {
            host.contains("youtu.be") -> uri.lastPathSegment
            else -> uri.getQueryParameter("v")
        }
        when {
            !videoId.isNullOrBlank() -> {
                appVm.playVideoById(videoId)
                playerExpanded = true
            }
            !listId.isNullOrBlank() -> navController.navigate("playlist/${enc(listId)}")
            uri.path?.startsWith("/search") == true -> {
                val q = uri.getQueryParameter("q")
                if (!q.isNullOrBlank()) {
                    navController.navigate("search")
                    appVm.playerController.clearError()
                }
            }
            uri.path?.startsWith("/browse/") == true -> {
                val bid = uri.lastPathSegment
                if (!bid.isNullOrBlank()) {
                    if (bid.startsWith("MPRE") || bid.startsWith("OLAK")) navController.navigate("album/${enc(bid)}")
                    else if (bid.startsWith("UC")) navController.navigate("artist/${enc(bid)}")
                    else navController.navigate("playlist/${enc(bid)}")
                }
            }
        }
        onDeepLinkConsumed()
    }

    BackHandler(enabled = playerExpanded) { playerExpanded = false }

    val floatingPadding = PaddingValues(
        bottom = when {
            !showBottomChrome -> 16.dp
            currentTrack != null -> (settings.navBarHeightDp + settings.navBarBottomMarginDp + settings.miniPlayerHeightDp + settings.miniPlayerGapDp + 24).dp
            else -> (settings.navBarHeightDp + settings.navBarBottomMarginDp + 20).dp
        },
    )

    val effectiveMotion = settings.uiPreset.lockedExpressiveMotion ?: settings.expressiveMotion
    val bgDepthScale by animateFloatAsState(
        targetValue = if (playerExpanded && effectiveMotion) 0.94f else 1f,
        animationSpec = AriaMotion.spatialDefault(),
        label = "rootDepthScale",
    )
    val bgDepthAlpha by animateFloatAsState(
        targetValue = if (playerExpanded && effectiveMotion) 0.62f else 1f,
        animationSpec = AriaMotion.effects(),
        label = "rootDepthAlpha",
    )
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState, modifier = Modifier.padding(bottom = floatingPadding.calculateBottomPadding())) },
            modifier = Modifier.graphicsLayer {
                scaleX = bgDepthScale
                scaleY = bgDepthScale
                alpha = bgDepthAlpha
            },
        ) { _ ->
            NavHost(
                navController = navController,
                startDestination = "home",
                modifier = Modifier.fillMaxSize(),
                enterTransition = {
                    if (effectiveMotion) {
                        slideInHorizontally(AriaMotion.spatialDefault()) { (it * 0.10f).toInt() } +
                            scaleIn(initialScale = 0.96f, animationSpec = AriaMotion.spatialDefault()) +
                            fadeIn(tween(200))
                    } else fadeIn(tween(120))
                },
                exitTransition = {
                    if (effectiveMotion) {
                        slideOutHorizontally(tween(210)) { -(it * 0.05f).toInt() } +
                            scaleOut(targetScale = 0.97f, animationSpec = tween(210)) +
                            fadeOut(tween(150))
                    } else fadeOut(tween(100))
                },
                popEnterTransition = {
                    if (effectiveMotion) {
                        slideInHorizontally(AriaMotion.spatialDefault()) { -(it * 0.07f).toInt() } +
                            scaleIn(initialScale = 0.97f, animationSpec = AriaMotion.spatialDefault()) +
                            fadeIn(tween(200))
                    } else fadeIn(tween(120))
                },
                popExitTransition = {
                    if (effectiveMotion) {
                        slideOutHorizontally(tween(220)) { (it * 0.10f).toInt() } +
                            scaleOut(targetScale = 0.96f, animationSpec = tween(220)) +
                            fadeOut(tween(150))
                    } else fadeOut(tween(100))
                },
            ) {
                composable("home") {
                    val homeVm: HomeViewModel = hiltViewModel()
                    HomeScreen(
                        homeViewModel = homeVm,
                        account = account,
                        pinnedItems = pinnedItems,
                        recentlyPlayed = recentlyPlayed.map { it.toMediaMetadata() },
                        smartMixes = smartMixes,
                        bottomPadding = floatingPadding,
                        onPlayTrack = { controller.playSingle(it) },
                        onPlayMix = { tracks -> controller.playTracks(tracks, 0) },
                        onOpenAlbum = { navController.navigate("album/${enc(it)}") },
                        onOpenArtist = { navController.navigate("artist/${enc(it)}") },
                        onOpenPlaylist = { navController.navigate("playlist/${enc(it)}") },
                        onOpenStats = { navController.navigate("stats") },
                        onOpenSettings = { navController.navigate("settings") },
                        onOpenSignIn = { navController.navigate("login") },
                        onTrackMore = { actionTrack = it },
                    )
                }

                composable("search") {
                    val searchVm: SearchViewModel = hiltViewModel()
                    SearchScreen(
                        searchViewModel = searchVm,
                        currentTrackId = currentTrack?.id,
                        isPlaying = isPlaying,
                        cachedIds = cachedIds,
                        aiFilterEnabled = settings.aiContentFilter,
                        bottomPadding = floatingPadding,
                        onPlayTrack = { controller.playSingle(it) },
                        onOpenAlbum = { navController.navigate("album/${enc(it)}") },
                        onOpenArtist = { navController.navigate("artist/${enc(it)}") },
                        onOpenPlaylist = { navController.navigate("playlist/${enc(it)}") },
                        onOpenBrowse = { bid, p -> navController.navigate("browse/${enc(bid)}?params=${enc(p.orEmpty())}") },
                        onTrackMore = { actionTrack = it },
                    )
                }

                composable("library") {
                    LibraryScreen(
                        account = account,
                        likedSongs = likedSongs,
                        playlists = playlists,
                        remotePlaylists = remotePlaylists,
                        savedAlbums = savedAlbums,
                        followedArtists = followedArtists,
                        history = history,
                        localTracks = localTracks,
                        localScanning = localScanning,
                        currentTrackId = currentTrack?.id,
                        isPlaying = isPlaying,
                        cachedIds = cachedIds,
                        bottomPadding = floatingPadding,
                        onPlayTracks = { tracks, idx, shuf -> controller.playTracks(tracks, idx, shuf) },
                        onOpenLocalPlaylist = { navController.navigate("local_playlist/${enc(it)}") },
                        onOpenRemotePlaylist = { navController.navigate("playlist/${enc(it)}") },
                        onOpenAlbum = { navController.navigate("album/${enc(it)}") },
                        onOpenArtist = { navController.navigate("artist/${enc(it)}") },
                        onCreatePlaylist = { n, d -> appVm.createPlaylist(n, d) },
                        onImportPlaylistUrl = { url, prog ->
                            appVm.importPlaylistFromUrl(url, prog).map { "${it.title} (${it.matchedTracks.size})" }
                        },
                        onOpenDownloads = { navController.navigate("downloads") },
                        onScanLocalMusic = { appVm.scanLocalMusic() },
                        onSwipePlayNext = { controller.playNext(it) },
                        onSwipeToggleLike = { appVm.toggleLike(it) },
                        swipeEnabled = settings.swipeActionsEnabled,
                        likedIds = likedIds,
                        onTrackMore = { actionTrack = it },
                    )
                }

                composable("album/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                    val id = dec(entry.arguments?.getString("id").orEmpty())
                    val detailVm: DetailViewModel = hiltViewModel()
                    AlbumDetailScreen(
                        browseId = id,
                        viewModel = detailVm,
                        isSaved = savedAlbums.any { it.id == id },
                        isPinned = pinnedItems.any { it.id == id },
                        currentTrackId = currentTrack?.id,
                        isPlaying = isPlaying,
                        cachedIds = cachedIds,
                        bottomPadding = floatingPadding,
                        onBack = { navController.popBackStack() },
                        onPlayTracks = { tracks, idx, shuf -> controller.playTracks(tracks, idx, shuf) },
                        onToggleSave = { title, artist, artistId, year, thumb -> appVm.toggleSaveAlbum(id, title, artist, artistId, year, thumb) },
                        onTogglePin = { title, sub, thumb -> appVm.togglePin(id, "album", title, sub, thumb) },
                        onOpenArtist = { navController.navigate("artist/${enc(it)}") },
                        onTrackMore = { actionTrack = it },
                    )
                }

                composable("artist/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                    val id = dec(entry.arguments?.getString("id").orEmpty())
                    val detailVm: DetailViewModel = hiltViewModel()
                    ArtistDetailScreen(
                        browseId = id,
                        viewModel = detailVm,
                        isFollowed = followedArtists.any { it.id == id },
                        isPinned = pinnedItems.any { it.id == id },
                        currentTrackId = currentTrack?.id,
                        isPlaying = isPlaying,
                        cachedIds = cachedIds,
                        bottomPadding = floatingPadding,
                        onBack = { navController.popBackStack() },
                        onPlayTracks = { tracks, idx, shuf -> controller.playTracks(tracks, idx, shuf) },
                        onToggleFollow = { name, thumb -> appVm.toggleFollowArtist(id, name, thumb) },
                        onTogglePin = { name, thumb -> appVm.togglePin(id, "artist", name, "Artist", thumb) },
                        onOpenAlbum = { navController.navigate("album/${enc(it)}") },
                        onOpenArtist = { navController.navigate("artist/${enc(it)}") },
                        onOpenPlaylist = { navController.navigate("playlist/${enc(it)}") },
                        onTrackMore = { actionTrack = it },
                    )
                }

                composable("playlist/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                    val id = dec(entry.arguments?.getString("id").orEmpty())
                    val detailVm: DetailViewModel = hiltViewModel()
                    RemotePlaylistDetailScreen(
                        playlistId = id,
                        viewModel = detailVm,
                        isPinned = pinnedItems.any { it.id == id },
                        currentTrackId = currentTrack?.id,
                        isPlaying = isPlaying,
                        likedIds = likedIds,
                        cachedIds = cachedIds,
                        swipeEnabled = settings.swipeActionsEnabled,
                        bottomPadding = floatingPadding,
                        onBack = { navController.popBackStack() },
                        onPlayTracks = { tracks, idx, shuf -> controller.playTracks(tracks, idx, shuf) },
                        onPlayNextTracks = { controller.playNextTracks(it) },
                        onAddTracksToQueue = { controller.addTracksToQueue(it) },
                        onDownloadOffline = { appVm.downloadPlaylistOffline(it) },
                        onSwipePlayNext = { controller.playNext(it) },
                        onSwipeToggleLike = { appVm.toggleLike(it) },
                        onTogglePin = { title, sub, thumb -> appVm.togglePin(id, "playlist", title, sub, thumb) },
                        onExportPlaylist = { name, body ->
                            pendingExportText = body
                            pendingExportLabel = name
                            exportTextLauncher.launch(name)
                        },
                        onTrackMore = { actionTrack = it },
                    )
                }

                composable("local_playlist/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                    val id = dec(entry.arguments?.getString("id").orEmpty())
                    val pl by dao.observePlaylist(id).collectAsState(initial = null)
                    val songs by dao.observePlaylistSongs(id).collectAsState(initial = emptyList())
                    LocalPlaylistDetailScreen(
                        playlist = pl,
                        songs = songs,
                        currentTrackId = currentTrack?.id,
                        isPlaying = isPlaying,
                        likedIds = likedIds,
                        cachedIds = cachedIds,
                        swipeEnabled = settings.swipeActionsEnabled,
                        bottomPadding = floatingPadding,
                        onBack = { navController.popBackStack() },
                        onPlayTracks = { tracks, idx, shuf -> controller.playTracks(tracks, idx, shuf) },
                        onPlayNextTracks = { controller.playNextTracks(it) },
                        onAddTracksToQueue = { controller.addTracksToQueue(it) },
                        onDownloadOffline = { appVm.downloadPlaylistOffline(it) },
                        onSwipePlayNext = { controller.playNext(it) },
                        onSwipeToggleLike = { appVm.toggleLike(it) },
                        onRenamePlaylist = { name, desc -> appVm.renamePlaylist(id, name, desc) },
                        onUpdateTag = { tag -> appVm.updatePlaylistTag(id, tag) },
                        onGenerateCover = { urls, name -> coverGenPlaylist = Triple(id, name, urls) },
                        onExportPlaylist = { name, body ->
                            pendingExportText = body
                            pendingExportLabel = name
                            exportTextLauncher.launch(name)
                        },
                        onReorderTracks = { ordered -> appVm.reorderLocalPlaylist(id, ordered) },
                        onRemoveTrack = { songId -> appVm.removeTrackFromPlaylist(id, songId) },
                        onDeletePlaylist = { appVm.deletePlaylist(id) },
                        onTrackMore = { actionTrack = it },
                    )
                }

                composable(
                    "browse/{id}?params={params}",
                    arguments = listOf(
                        navArgument("id") { type = NavType.StringType },
                        navArgument("params") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { entry ->
                    val bid = dec(entry.arguments?.getString("id").orEmpty())
                    val params = dec(entry.arguments?.getString("params").orEmpty()).takeIf { it.isNotBlank() }
                    val detailVm: DetailViewModel = hiltViewModel()
                    BrowseMoodScreen(
                        browseId = bid,
                        params = params,
                        viewModel = detailVm,
                        bottomPadding = floatingPadding,
                        onBack = { navController.popBackStack() },
                        onPlayTrack = { controller.playSingle(it) },
                        onOpenAlbum = { navController.navigate("album/${enc(it)}") },
                        onOpenArtist = { navController.navigate("artist/${enc(it)}") },
                        onOpenPlaylist = { navController.navigate("playlist/${enc(it)}") },
                    )
                }

                composable("stats") {
                    val statsVm: StatsViewModel = hiltViewModel()
                    StatsAndRewindScreen(
                        statsViewModel = statsVm,
                        bottomPadding = PaddingValues(bottom = 24.dp),
                        onBack = { navController.popBackStack() },
                        onOpenArtist = { navController.navigate("artist/${enc(it)}") },
                    )
                }

                composable("settings") {
                    SettingsScreen(
                        settings = settings,
                        account = account,
                        cacheUsageBytes = cacheUsageBytes,
                        audioCacheBytes = audioCacheBytes,
                        imageCacheBytes = imageCacheBytes,
                        playbackLogs = playbackLogs,
                        bottomPadding = PaddingValues(bottom = 24.dp),
                        onBack = { navController.popBackStack() },
                        onOpenSignIn = { navController.navigate("login") },
                        onSignOut = { appVm.signOutYouTube() },
                        onRotateGuestSession = { appVm.rotateGuestSession() },
                        onUpdatePref = { k, v -> appVm.updatePref(k, v) },
                        onMoveLyricsProvider = { p, d -> appVm.moveLyricsProvider(p, d) },
                        onToggleLyricsProvider = { p -> appVm.toggleLyricsProvider(p) },
                        currentTrack = currentTrack,
                        onProbeLyrics = { sample -> appVm.probeLyricsProviders(sample) },
                        onExportBackup = { exportBackupLauncher.launch("aria-backup-${System.currentTimeMillis()}.json") },
                        onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                        onClearMediaCache = { appVm.clearMediaCache() },
                        onClearImageCache = { appVm.clearImageCache() },
                        onClearHistory = { appVm.clearHistory() },
                        onClearLogs = { appVm.clearPlaybackLogs() },
                        onExportDiagnostics = { bundle ->
                            val fileName = "aria-diagnostics-${System.currentTimeMillis()}.txt"
                            pendingExportText = bundle
                            pendingExportLabel = fileName
                            exportTextLauncher.launch(fileName)
                        },
                        onPickCrashLogFolder = { crashLogFolderLauncher.launch(null) },
                        onResetCrashLogFolder = { appVm.resetCrashLogFolder() },
                        onTestCrashLogSave = { appVm.testCrashLogSave() },
                        onOpenAudioLab = { navController.navigate("audio_lab") },
                        onOpenMixIt = { showMixItDialog = true },
                        onOpenProfileSpaces = { showProfileSpacesDialog = true },
                        onOpenStorageManager = { showStorageCacheSheet = true },
                        onImportCsvPlaylist = { csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*")) },
                        onOpenRewrap = { navController.navigate("rewrap") },
                        onOpenDevSpace = { navController.navigate("dev_space") },
                        onOpenGestureStudio = { showGestureStudio = true },
                        onOpenLanRemote = { showLanRemoteDialog = true },
                        onOpenDlnaScanner = { showDlnaDialog = true },
                        onCheckUpdates = { showUpdaterDialog = true },
                        onOpenPresetPacks = { showPresetPackDialog = true },
                        onReplayOnboarding = { navController.navigate("onboarding") },
                        savedAccounts = savedAccounts,
                        onSaveAccountSlot = { appVm.saveCurrentAccountSlot() },
                        onSwitchAccountSlot = { appVm.switchAccountSlot(it) },
                        onOpenListenTogether = { navController.navigate("listen_together") },
                        onPickSafSyncFolder = { safSyncFolderLauncher.launch(null) },
                        onUploadWebDav = { u, usr, p -> appVm.uploadBackupWebDav(u, usr, p) },
                        onRestoreWebDav = { u, usr, p -> appVm.restoreBackupWebDav(u, usr, p) },
                        onRecognitionMatchSearch = { navController.navigate("search") },
                    )
                }

                composable("audio_lab") {
                    com.aria.music.ui.screens.audiolab.AudioLabScreen(
                        settings = settings,
                        isPlaying = isPlaying,
                        bottomPadding = PaddingValues(bottom = 24.dp),
                        onBack = { navController.popBackStack() },
                        onOpenEqualizer = { showEqSheet = true },
                        onSetProFx = { d8, st, tb, cp -> appVm.setProFx(d8, st, tb, cp) },
                        onSetPeqEnabled = { appVm.updatePref(com.aria.music.constants.PeqEnabledKey, it) },
                        onSavePeqProfile = { appVm.savePeqProfile(it) },
                        onSaveDeviceProfile = { appVm.saveDeviceAudioProfile(it) },
                        onApplyDeviceProfile = { appVm.applyDeviceAudioProfile(it) },
                        onToggleAutoSwitchDeviceProfile = { appVm.updatePref(com.aria.music.constants.AutoSwitchDeviceProfileKey, it) },
                        onSetBitPerfect = { appVm.updatePref(BitPerfectModeKey, it) },
                    )
                }

                composable("rewrap") {
                    com.aria.music.ui.screens.recap.RewrapStoryScreen(
                        history = history,
                        onClose = { navController.popBackStack() },
                    )
                }

                composable("dev_space") {
                    com.aria.music.ui.screens.devspace.DevSpaceScreen(
                        bottomPadding = PaddingValues(bottom = 24.dp),
                        onBack = { navController.popBackStack() },
                    )
                }

                composable("listen_together") {
                    ListenTogetherScreen(
                        manager = appVm.listenTogetherManager,
                        defaultServerUrl = settings.listenTogetherServer,
                        defaultDisplayName = settings.listenTogetherName.ifBlank { account.name },
                        currentTrackId = currentTrack?.id,
                        currentPositionMs = controller.positionMs.value,
                        isPlaying = isPlaying,
                        bottomPadding = PaddingValues(bottom = 24.dp),
                        onSaveConfig = { srv, nm ->
                            appVm.updatePref(ListenTogetherServerKey, srv)
                            appVm.updatePref(ListenTogetherNameKey, nm)
                        },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable("downloads") {
                    DownloadsScreen(
                        offlineTracks = offlineTracks,
                        activeDownloads = activeDownloads,
                        audioCacheBytes = audioCacheBytes,
                        bottomPadding = PaddingValues(bottom = 24.dp),
                        onBack = { navController.popBackStack() },
                        onPlayTracks = { tracks, idx -> controller.playTracks(tracks, idx) },
                        onRemoveTrack = { appVm.removeOfflineTrack(it) },
                        onClearAllCache = { appVm.clearMediaCache() },
                    )
                }

                composable("onboarding") {
                    OnboardingScreen(
                        settings = settings,
                        onSelectFont = { appVm.updatePref(AppFontKey, it.name) },
                        onSelectSeedColor = {
                            appVm.updatePref(DynamicColorKey, false)
                            appVm.updatePref(SeedColorKey, it)
                        },
                        onToggleAmoled = { appVm.updatePref(AmoledDarkKey, it) },
                        onToggleEq = { appVm.updatePref(EqEnabledKey, it) },
                        onToggleSponsorBlock = { appVm.updatePref(SponsorBlockEnabledKey, it) },
                        onToggleAiFilter = { appVm.updatePref(AiContentFilterKey, it) },
                        onOpenSignIn = { navController.navigate("login") },
                        onComplete = {
                            appVm.updatePref(OnboardingCompletedKey, true)
                            navController.popBackStack()
                        },
                    )
                }

                composable("login") {
                    YouTubeLoginScreen(
                        onSignedIn = {
                            appVm.loadRemotePlaylists()
                            navController.popBackStack()
                        },
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }

        // Floating Mini Player + Pill Navigation Bar with smooth spring slide-in/out
        AnimatedVisibility(
            visible = showBottomChrome,
            enter = slideInVertically(AriaMotion.spatialDefault()) { it } + fadeIn(AriaMotion.effects()),
            exit = slideOutVertically(AriaMotion.spatialFast()) { it } + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            FloatingBottomScrim(
                bottomMarginDp = settings.navBarBottomMarginDp,
                gapDp = settings.miniPlayerGapDp,
            ) {
                val track = currentTrack
                if (track != null) {
                    ExpressiveMiniPlayer(
                        track = track,
                        playing = isPlaying,
                        buffering = isBuffering,
                        positionMsFlow = controller.positionMs,
                        durationMsFlow = controller.durationMs,
                        blurEnabled = settings.floatingBlur,
                        heightDp = settings.miniPlayerHeightDp,
                        cornerDp = settings.miniPlayerCornerDp,
                        artCornerDp = settings.miniPlayerArtCornerDp,
                        showProgress = settings.miniPlayerShowProgress,
                        wavyProgress = settings.miniPlayerWavyProgress,
                        showPrevNext = settings.miniPlayerShowPrevNext,
                        showLiveBars = settings.miniPlayerShowLiveBars,
                        onOpenPlayer = { playerExpanded = true },
                        onTogglePlay = { controller.togglePlayPause() },
                        onNext = { controller.skipNext() },
                        onPrevious = { controller.skipPrevious() },
                        modifier = Modifier.padding(horizontal = settings.miniPlayerHorizontalPaddingDp.coerceIn(4, 28).dp),
                    )
                }
                ExpressiveFloatingNavBar(
                    items = TopNavItems,
                    selectedRoute = when {
                        currentRoute.startsWith("search") -> "search"
                        currentRoute.startsWith("library") -> "library"
                        else -> "home"
                    },
                    blurEnabled = settings.floatingBlur,
                    style = settings.navBarStyle,
                    heightDp = settings.navBarHeightDp,
                    cornerPct = settings.navBarCornerPct,
                    onSelect = { route ->
                        navController.navigate(route) {
                            popUpTo("home") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    modifier = Modifier.padding(horizontal = settings.navBarHorizontalPaddingDp.coerceIn(4, 36).dp),
                )
            }
        }

        // Full-screen Spring-Animated Now Playing Sheet
        AnimatedVisibility(
            visible = playerExpanded && currentTrack != null,
            enter = slideInVertically(animationSpec = AriaMotion.spatialSlow()) { it } + scaleIn(initialScale = 0.96f, animationSpec = AriaMotion.spatialDefault()) + fadeIn(tween(180)),
            exit = slideOutVertically(animationSpec = AriaMotion.spatialDefault()) { it } + scaleOut(targetScale = 0.96f) + fadeOut(tween(150)),
        ) {
            currentTrack?.let { track ->
                NowPlayingScreen(
                    track = track,
                    queue = queue,
                    currentIndex = currentIndex,
                    playing = isPlaying,
                    buffering = isBuffering,
                    positionMsFlow = controller.positionMs,
                    durationMsFlow = controller.durationMs,
                    shuffleEnabled = shuffle,
                    repeatMode = repeat,
                    playbackSpeed = speed,
                    playbackPitch = pitch,
                    isLiked = track.id in likedIds,
                    isCached = track.id in cachedIds,
                    streamStats = streamStats,
                    sleepTimerRemainingMs = sleepMs,
                    sleepAfterTrack = sleepEndOfTrack,
                    loopStartMs = loopStartMs,
                    loopEndMs = loopEndMs,
                    lyrics = currentLyrics,
                    lyricsLoading = lyricsLoading,
                    translatedLyrics = translatedLyrics,
                    translatingLyrics = translatingLyrics,
                    manualLyricsResults = manualLyricsResults,
                    manualLyricsSearching = manualLyricsSearching,
                    settings = settings,
                    onDismiss = { playerExpanded = false },
                    onTogglePlay = { controller.togglePlayPause() },
                    onSeek = { controller.seekTo(it) },
                    onPrevious = { controller.skipPrevious() },
                    onNext = { controller.skipNext() },
                    onToggleShuffle = { controller.toggleShuffle() },
                    onCycleRepeat = { controller.cycleRepeatMode() },
                    onToggleLike = { appVm.toggleLike(track) },
                    onStartRadio = { appVm.startRadioFrom(track) },
                    onAddToPlaylist = { playlistPickerTrack = track },
                    onToggleOffline = {
                        if (track.id in cachedIds) appVm.removeOfflineTrack(track.id)
                        else appVm.downloadTrackForOffline(track)
                    },
                    onOpenArtist = {
                        playerExpanded = false
                        navController.navigate("artist/${enc(it)}")
                    },
                    onOpenAlbum = {
                        playerExpanded = false
                        navController.navigate("album/${enc(it)}")
                    },
                    onRefreshLyrics = { appVm.fetchLyrics(track, force = true) },
                    onToggleRomanize = { appVm.updatePref(LyricsRomanizeKey, !settings.lyricsRomanize) },
                    onTranslateLyrics = { appVm.translateCurrentLyrics(track) },
                    onExportLyricsLrc = { name, body ->
                        pendingExportText = body
                        pendingExportLabel = name
                        exportTextLauncher.launch(name)
                    },
                    onExportLyricsTxt = { name, body ->
                        pendingExportText = body
                        pendingExportLabel = name
                        exportTextLauncher.launch(name)
                    },
                    onSetLyricsOffset = { appVm.updatePref(LyricsSyncOffsetMsKey, it) },
                    onManualLyricsSearch = { appVm.searchLyricsManually(it) },
                    onApplyManualLyrics = { appVm.applyManualLyrics(track.id, it) },
                    onQueueSelect = { controller.skipToQueueIndex(it) },
                    onQueueMove = { f, t -> controller.moveQueueItem(f, t) },
                    onQueueRemove = { controller.removeQueueItem(it) },
                    onQueueClear = { controller.clearQueue() },
                    onSetSleepMinutes = { controller.setSleepTimerMinutes(it) },
                    onSleepAfterTrack = { controller.sleepAfterTrack() },
                    onCancelSleep = { controller.cancelSleepTimer() },
                    onSetSpeedPitch = { s, p -> controller.setPlaybackParameters(s, p) },
                    onSetLoopA = { controller.setLoopPointA() },
                    onSetLoopB = { controller.setLoopPointB() },
                    onClearLoop = { controller.clearLoop() },
                    onOpenEqualizer = { showEqSheet = true },
                    onInspectQuality = { auditTrack = track },
                    onSelectBackdrop = { appVm.updatePref(com.aria.music.constants.PlayerBackdropStyleKey, it.name) },
                    onSelectSeekBarStyle = { appVm.updatePref(com.aria.music.constants.SeekBarStyleKey, it.name) },
                    onArtworkRadiusChange = { appVm.updatePref(com.aria.music.constants.ArtworkRadiusDpKey, it) },
                    onArtworkScaleChange = { appVm.updatePref(com.aria.music.constants.ArtworkScalePctKey, it) },
                    onToggleCanvasMotion = { appVm.updatePref(com.aria.music.constants.CanvasMotionEnabledKey, it) },
                    onToggleBottomRoutePill = { appVm.updatePref(com.aria.music.constants.ShowBottomRoutePillKey, it) },
                )
            }
        }
    }

    // Equalizer & Rust DSP Sheet
    if (showEqSheet) {
        AudioEffectsSheet(
            settings = settings,
            isPlaying = isPlaying,
            onToggleEnabled = { appVm.updatePref(EqEnabledKey, it) },
            onToggleTenBand = { appVm.toggleEqTenBand(it) },
            onSelectPreset = { appVm.selectEqPreset(it) },
            onBandLevelChange = { idx, mb ->
                if (settings.eqTenBand) {
                    val levels = settings.eq10BandLevels.toMutableList()
                    while (levels.size < 10) levels.add(0)
                    levels[idx] = mb
                    appVm.updatePref(EqPresetKey, "custom")
                    appVm.updatePref(Eq10BandLevelsKey, levels.joinToString(","))
                } else {
                    val levels = settings.eqBandLevels.toMutableList()
                    while (levels.size < 5) levels.add(0)
                    levels[idx] = mb
                    appVm.updatePref(EqPresetKey, "custom")
                    appVm.updatePref(EqBandLevelsKey, levels.joinToString(","))
                }
            },
            onResetFlat = { appVm.resetEqFlat() },
            onImportEqJson = { appVm.importEqJson(it) },
            onBassBoostChange = { appVm.updatePref(BassBoostKey, it) },
            onVirtualizerChange = { appVm.updatePref(VirtualizerKey, it) },
            onReverbChange = { appVm.updatePref(ReverbStrengthKey, it) },
            onSelectCrossfeed = { appVm.updatePref(CrossfeedPresetKey, it.name) },
            onSpeakerAngleChange = { appVm.updatePref(CrossfeedSpeakerAngleKey, it) },
            onSetBitPerfect = { appVm.updatePref(BitPerfectModeKey, it) },
            onDismiss = { showEqSheet = false },
        )
    }

    // Acoustic Quality Audit (Spek Spectrogram + Lossless/Upscaled Verdict)
    auditTrack?.let { track ->
        AcousticAuditDialog(
            track = track,
            onRunAudit = { onProgress -> appVm.runAcousticAudit(track, onProgress) },
            onDismiss = { auditTrack = null },
        )
    }

    // Sora Wave 4 Dialogs & Sheets
    editingTrack?.let { track ->
        val ctx = androidx.compose.ui.platform.LocalContext.current
        com.aria.music.ui.screens.wave4.SongEditDialog(
            track = track,
            existing = remember(track.id) { com.aria.music.songedit.SongOverrideStore.get(ctx, track.id) },
            onSave = { appVm.saveSongOverride(it) },
            onClear = { appVm.clearSongOverride(track.id) },
            onDismiss = { editingTrack = null },
        )
    }

    coverGenPlaylist?.let { (plId, plName, urls) ->
        com.aria.music.ui.screens.wave4.PlaylistCoverDialog(
            playlistName = plName,
            hasArtwork = urls.isNotEmpty(),
            onGenerateMosaic = { appVm.generatePlaylistMosaicCover(plId, urls) },
            onGenerateGradient = { top, bot, mono -> appVm.generatePlaylistGradientCover(plId, plName, top, bot, mono) },
            onDismiss = { coverGenPlaylist = null },
        )
    }

    if (showMixItDialog) {
        com.aria.music.ui.screens.wave4.MixItDialog(
            initialAiFilter = settings.aiContentFilter,
            onBuildAndPlay = { seed, vibe, count, ai -> appVm.buildAndPlayMixIt(seed, vibe, count, ai) },
            onDismiss = { showMixItDialog = false },
        )
    }

    if (showProfileSpacesDialog) {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        var profiles by remember { mutableStateOf(com.aria.music.profiles.ProfileSpaceManager.loadProfiles(ctx)) }
        var activeId by remember { mutableStateOf(com.aria.music.profiles.ProfileSpaceManager.getActiveProfileId(ctx)) }
        com.aria.music.ui.screens.wave4.ProfileSpacesDialog(
            profiles = profiles,
            activeId = activeId,
            onSwitch = { prof, pin ->
                if (com.aria.music.profiles.ProfileSpaceManager.verifyPin(prof, pin)) {
                    com.aria.music.profiles.ProfileSpaceManager.setActiveProfileId(ctx, prof.id)
                    activeId = prof.id
                    appVm.updatePref(DynamicColorKey, false)
                    appVm.updatePref(SeedColorKey, prof.seedColorArgb)
                    true
                } else false
            },
            onCreate = { name, seedArgb, pin ->
                com.aria.music.profiles.ProfileSpaceManager.createProfile(ctx, name, seedArgb, pin)
                profiles = com.aria.music.profiles.ProfileSpaceManager.loadProfiles(ctx)
            },
            onDelete = { id ->
                com.aria.music.profiles.ProfileSpaceManager.deleteProfile(ctx, id)
                profiles = com.aria.music.profiles.ProfileSpaceManager.loadProfiles(ctx)
                activeId = com.aria.music.profiles.ProfileSpaceManager.getActiveProfileId(ctx)
            },
            onDismiss = { showProfileSpacesDialog = false },
        )
    }

    if (showStorageCacheSheet) {
        var cachedList by remember { mutableStateOf(appVm.listCachedItems()) }
        com.aria.music.ui.screens.wave4.StorageCacheManagerSheet(
            items = cachedList,
            titleLookup = { appVm.lookupCachedTitle(it) },
            onExport = { item, title -> appVm.exportCachedItem(item, title) },
            onDelete = { id ->
                appVm.deleteCachedItem(id)
                cachedList = cachedList.filterNot { it.mediaId == id }
            },
            onDismiss = { showStorageCacheSheet = false },
        )
    }

    // Sora Waves 5 & 6 Dialogs
    if (showGestureStudio) {
        com.aria.music.ui.screens.gesture.GestureStudioDialog(
            currentDoubleTap = settings.playerDoubleTapAction,
            swipeEnabled = settings.swipeActionsEnabled,
            onSelectDoubleTap = { appVm.updatePref(com.aria.music.constants.PlayerDoubleTapActionKey, it.name) },
            onToggleSwipe = { appVm.updatePref(com.aria.music.constants.SwipeActionsEnabledKey, it) },
            onDismiss = { showGestureStudio = false },
        )
    }

    if (showLanRemoteDialog) {
        com.aria.music.ui.screens.wave56.LanRemoteDialog(
            snapshotProvider = {
                com.aria.music.link.LanRemoteServer.RemoteSnapshot(
                    title = currentTrack?.title ?: "Aria",
                    artist = currentTrack?.artistText.orEmpty(),
                    isPlaying = isPlaying,
                )
            },
            onPlayPause = { controller.togglePlayPause() },
            onNext = { controller.skipNext() },
            onPrev = { controller.skipPrevious() },
            onDismiss = { showLanRemoteDialog = false },
        )
    }

    if (showDlnaDialog) {
        com.aria.music.ui.screens.wave56.DlnaScannerDialog(onDismiss = { showDlnaDialog = false })
    }

    if (showUpdaterDialog) {
        com.aria.music.ui.screens.wave56.UpdaterDialog(onDismiss = { showUpdaterDialog = false })
    }

    if (showPresetPackDialog) {
        com.aria.music.ui.screens.wave56.PresetPackDialog(
            settings = settings,
            onExportJson = { name, body ->
                pendingExportText = body
                pendingExportLabel = name
                exportTextLauncher.launch(name)
            },
            onImportPack = { pack ->
                appVm.updatePref(AppFontKey, pack.appFont)
                appVm.updatePref(com.aria.music.constants.ThemeModeKey, pack.themeMode)
                appVm.updatePref(DynamicColorKey, false)
                appVm.updatePref(SeedColorKey, pack.seedColorArgb)
                appVm.updatePref(AmoledDarkKey, pack.amoledDark)
                appVm.updatePref(com.aria.music.constants.PlayerBackdropStyleKey, pack.playerBackdropStyle)
                appVm.updatePref(com.aria.music.constants.SeekBarStyleKey, pack.seekBarStyle)
                appVm.updatePref(com.aria.music.constants.ArtworkRadiusDpKey, pack.artworkRadiusDp)
                appVm.updatePref(CrossfeedPresetKey, pack.crossfeedPreset)
                appVm.updatePref(EqEnabledKey, pack.eqEnabled)
                appVm.updatePref(com.aria.music.constants.EqTenBandKey, pack.eqTenBand)
                appVm.updatePref(EqBandLevelsKey, pack.eqBandLevels.joinToString(","))
                appVm.updatePref(Eq10BandLevelsKey, pack.eq10BandLevels.joinToString(","))
                appVm.setProFx(pack.eightDSpeed, pack.stageWidthPct, pack.tubeWarmth, pack.compAmount)
            },
            onDismiss = { showPresetPackDialog = false },
        )
    }

    // Reusable Song Action Sheet
    actionTrack?.let { track ->
        val ctx = androidx.compose.ui.platform.LocalContext.current
        ModalBottomSheet(onDismissRequest = { actionTrack = null }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 14.dp)) {
                    ArtImage(track.thumbnailUrl, track.title, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(48.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(track.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.artistText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
                val liked = track.id in likedIds
                ActionSheetRow(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (liked) "Remove from Liked" else "Like song") {
                    appVm.toggleLike(track); actionTrack = null
                }
                ActionSheetRow(Icons.Rounded.QueuePlayNext, "Play next") {
                    controller.playNext(track); actionTrack = null
                }
                ActionSheetRow(Icons.Rounded.QueueMusic, "Add to queue") {
                    controller.addToQueue(track); actionTrack = null
                }
                ActionSheetRow(Icons.Rounded.Radio, "Start radio mix") {
                    appVm.startRadioFrom(track); actionTrack = null
                }
                ActionSheetRow(Icons.Rounded.PlaylistAdd, "Add to playlist") {
                    playlistPickerTrack = track; actionTrack = null
                }
                val isCached = track.id in cachedIds
                val dlProgress = activeDownloads[track.id]
                ActionSheetRow(
                    if (isCached) Icons.Rounded.DeleteOutline else Icons.Rounded.OfflinePin,
                    when {
                        dlProgress != null -> "Saving offline (${(dlProgress * 100).toInt()}%)..."
                        isCached -> "Remove offline cache"
                        else -> "Save for offline"
                    },
                ) {
                    if (isCached) appVm.removeOfflineTrack(track.id) else appVm.downloadTrackForOffline(track)
                    actionTrack = null
                }
                ActionSheetRow(Icons.Rounded.GraphicEq, "Inspect audio quality") {
                    auditTrack = track; actionTrack = null
                }
                ActionSheetRow(Icons.Rounded.PlaylistAdd, "Edit metadata & lyrics") {
                    editingTrack = track; actionTrack = null
                }
                ActionSheetRow(Icons.Rounded.Share, "Share link") {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "${track.title} — ${track.artistText}\nhttps://music.youtube.com/watch?v=${track.id}")
                    }
                    ctx.startActivity(Intent.createChooser(intent, "Share song"))
                    actionTrack = null
                }
            }
        }
    }

    // Add to Playlist Picker Sheet
    playlistPickerTrack?.let { track ->
        ModalBottomSheet(onDismissRequest = { playlistPickerTrack = null }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Add to playlist", style = MaterialTheme.typography.titleLarge)
                if (playlists.isEmpty()) {
                    Text("Create a local playlist in Library first.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
                } else {
                    playlists.forEach { pw ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = {
                                appVm.addTrackToPlaylist(pw.playlist.id, track)
                                playlistPickerTrack = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(pw.playlist.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text("${pw.songCount} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionSheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .expressivePressScale(0.97f, src)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(vertical = 13.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
private fun dec(s: String): String = URLDecoder.decode(s, "UTF-8")
