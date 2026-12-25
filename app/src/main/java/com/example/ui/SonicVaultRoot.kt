package com.example.ui

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.ServerProfileEntity
import com.example.data.local.TrackEntity
import com.example.data.model.ThemeMode
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.FloatingMiniPlayer
import com.example.ui.components.ServerEditorDialog
import com.example.ui.components.ServerSwitcherSheet
import com.example.ui.screens.AlbumDetailScreen
import com.example.ui.screens.ArtistDetailScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.viewmodel.SonicViewModel

private const val ROUTE_LIBRARY = "library"
private const val ROUTE_SEARCH = "search"
private const val ROUTE_PLAYLISTS = "playlists"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_ALBUM_DETAIL = "album/{albumId}"
private const val ROUTE_ARTIST_DETAIL = "artist/{artistId}"
private const val ROUTE_PLAYLIST_DETAIL = "playlist/{playlistId}"

private data class TopNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TopNavItems = listOf(
    TopNavItem(ROUTE_LIBRARY, "曲库", Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic),
    TopNavItem(ROUTE_SEARCH, "搜索", Icons.Filled.Search, Icons.Outlined.Search),
    TopNavItem(ROUTE_PLAYLISTS, "歌单", Icons.Filled.QueueMusic, Icons.Outlined.QueueMusic),
    TopNavItem(ROUTE_SETTINGS, "设置", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun SonicVaultRoot(viewModel: SonicViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val offlineModeOnly by viewModel.offlineModeOnly.collectAsStateWithLifecycle()
    val streamBitrate by viewModel.streamBitrate.collectAsStateWithLifecycle()
    val albumGridColumns by viewModel.albumGridColumns.collectAsStateWithLifecycle()
    val albumSortOrder by viewModel.albumSortOrder.collectAsStateWithLifecycle()
    val autoCacheLimit by viewModel.autoCacheLimit.collectAsStateWithLifecycle()
    val bluetoothLyricsMode by viewModel.bluetoothLyricsMode.collectAsStateWithLifecycle()
    val bluetoothLyricsOffsetMs by viewModel.bluetoothLyricsOffsetMs.collectAsStateWithLifecycle()
    val lyricsKeepScreenOn by viewModel.lyricsKeepScreenOn.collectAsStateWithLifecycle()
    val isBluetoothAudioConnected by viewModel.isBluetoothAudioConnected.collectAsStateWithLifecycle()
    val allServers by viewModel.allServers.collectAsStateWithLifecycle()
    val activeServer by viewModel.activeServer.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val albums by viewModel.sortedAlbums.collectAsStateWithLifecycle()
    val recentAlbums by viewModel.recentAlbums.collectAsStateWithLifecycle()
    val starredAlbums by viewModel.starredAlbums.collectAsStateWithLifecycle()
    val starredTracks by viewModel.starredTracks.collectAsStateWithLifecycle()
    val offlineTracks by viewModel.offlineTracks.collectAsStateWithLifecycle()
    val offlineBytes by viewModel.offlineBytes.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val albumLoadStates by viewModel.albumLoadStates.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val rootScope = rememberCoroutineScope()
    val nowPlayingProgress = remember { Animatable(0f) }
    var isDraggingNowPlaying by remember { mutableStateOf(false) }
    var lastNowPlayingDragDelta by remember { mutableFloatStateOf(0f) }
    var libraryScrollToTopTrigger by remember { mutableIntStateOf(0) }

    var showServerSwitcher by remember { mutableStateOf(false) }
    var showServerEditor by remember { mutableStateOf(false) }
    var editingServer by remember { mutableStateOf<ServerProfileEntity?>(null) }
    var trackForPlaylistSheet by remember { mutableStateOf<TrackEntity?>(null) }
    var requestedNotifPerm by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* playback works regardless of notification permission result */ }

    val playTracksWithNotificationCheck: (List<TrackEntity>, Int) -> Unit = { tracks, index ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !requestedNotifPerm) {
            requestedNotifPerm = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        viewModel.playbackController.playTracks(tracks, index)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearToast()
        }
    }
    LaunchedEffect(playbackState.errorMessage) {
        playbackState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.playbackController.dismissError()
        }
    }

    val currentTrack = playbackState.currentTrack
    val miniPlayerSpace = if (currentTrack != null) 82.dp else 12.dp

    val navigateTab: (String) -> Unit = { route ->
        if (route == ROUTE_LIBRARY && currentRoute == ROUTE_LIBRARY) {
            libraryScrollToTopTrigger++
        } else {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp
        val density = LocalDensity.current
        val screenHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }

        val openNowPlaying: () -> Unit = {
            rootScope.launch {
                nowPlayingProgress.animateTo(1f, spring(dampingRatio = 0.88f, stiffness = 380f))
            }
        }
        val closeNowPlaying: () -> Unit = {
            rootScope.launch {
                nowPlayingProgress.animateTo(0f, spring(dampingRatio = 0.88f, stiffness = 380f))
            }
        }
        val handleNowPlayingDragDelta: (Float) -> Unit = { dragAmount ->
            isDraggingNowPlaying = true
            lastNowPlayingDragDelta = dragAmount
            rootScope.launch {
                val next = (nowPlayingProgress.value - dragAmount / screenHeightPx).coerceIn(0f, 1f)
                nowPlayingProgress.snapTo(next)
            }
        }
        val handleNowPlayingDragEnd: (Boolean) -> Unit = { openingFromMini ->
            isDraggingNowPlaying = false
            val current = nowPlayingProgress.value
            val target = if (openingFromMini) {
                when {
                    lastNowPlayingDragDelta < -10f && current > 0.04f -> 1f
                    lastNowPlayingDragDelta > 10f -> 0f
                    current >= 0.22f -> 1f
                    else -> 0f
                }
            } else {
                when {
                    lastNowPlayingDragDelta > 10f && current < 0.96f -> 0f
                    lastNowPlayingDragDelta < -10f -> 1f
                    current <= 0.78f -> 0f
                    else -> 1f
                }
            }
            lastNowPlayingDragDelta = 0f
            rootScope.launch {
                nowPlayingProgress.animateTo(target, spring(dampingRatio = 0.86f, stiffness = 380f))
            }
        }

        LaunchedEffect(currentTrack) {
            if (currentTrack == null && nowPlayingProgress.value > 0f) {
                nowPlayingProgress.snapTo(0f)
            }
        }

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 2.dp
                    ) {
                        TopNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag("nav_${item.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        TopNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag("rail_${item.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_LIBRARY,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(ROUTE_LIBRARY) {
                            LibraryScreen(
                                activeServer = activeServer,
                                syncStatus = syncStatus,
                                offlineOnly = offlineModeOnly,
                                pendingSyncCount = pendingSyncCount,
                                themeMode = themeMode,
                                recentAlbums = recentAlbums,
                                albums = albums,
                                artists = artists,
                                starredAlbums = starredAlbums,
                                starredTracks = starredTracks,
                                offlineTracks = offlineTracks,
                                offlineBytes = offlineBytes,
                                currentPlayingTrackId = currentTrack?.id,
                                albumGridColumns = albumGridColumns,
                                onSetAlbumGridColumns = { viewModel.setAlbumGridColumns(it) },
                                albumSortOrder = albumSortOrder,
                                onSetAlbumSortOrder = { viewModel.setAlbumSortOrder(it) },
                                scrollToTopTrigger = libraryScrollToTopTrigger,
                                onOpenServerSwitcher = { showServerSwitcher = true },
                                onAddServer = {
                                    editingServer = null
                                    showServerEditor = true
                                },
                                onEnableDemo = { viewModel.enableDemoMode() },
                                onSyncNow = { viewModel.syncNow() },
                                onQuickToggleTheme = {
                                    val next = if (themeMode == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT
                                    viewModel.setThemeMode(next)
                                },
                                onAlbumClick = { al -> navController.navigate("album/${Uri.encode(al.id)}") },
                                onArtistClick = { ar -> navController.navigate("artist/${Uri.encode(ar.id)}") },
                                onPlayTracks = playTracksWithNotificationCheck,
                                onToggleTrackStar = { viewModel.toggleTrackStar(it) },
                                onDownloadTrack = { viewModel.downloadTrack(it) },
                                onRemoveDownload = { viewModel.removeDownload(it) },
                                onPlayNext = { viewModel.playbackController.playNext(it) },
                                onAppendToQueue = { viewModel.playbackController.appendToQueue(it) },
                                onAddTrackToPlaylist = { trackForPlaylistSheet = it },
                                contentBottomPadding = miniPlayerSpace
                            )
                        }

                        composable(ROUTE_SEARCH) {
                            SearchScreen(
                                searchState = searchState,
                                server = activeServer,
                                currentPlayingTrackId = currentTrack?.id,
                                onQueryChange = { viewModel.updateSearchQuery(it) },
                                onAlbumClick = { al -> navController.navigate("album/${Uri.encode(al.id)}") },
                                onArtistClick = { ar -> navController.navigate("artist/${Uri.encode(ar.id)}") },
                                onPlayTracks = playTracksWithNotificationCheck,
                                onToggleTrackStar = { viewModel.toggleTrackStar(it) },
                                onDownloadTrack = { viewModel.downloadTrack(it) },
                                onRemoveDownload = { viewModel.removeDownload(it) },
                                onPlayNext = { viewModel.playbackController.playNext(it) },
                                onAppendToQueue = { viewModel.playbackController.appendToQueue(it) },
                                onAddTrackToPlaylist = { trackForPlaylistSheet = it },
                                contentBottomPadding = miniPlayerSpace
                            )
                        }

                        composable(ROUTE_PLAYLISTS) {
                            PlaylistsScreen(
                                playlists = playlists,
                                server = activeServer,
                                onPlaylistClick = { pl -> navController.navigate("playlist/${Uri.encode(pl.id)}") },
                                onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                                contentBottomPadding = miniPlayerSpace
                            )
                        }

                        composable(ROUTE_SETTINGS) {
                            SettingsScreen(
                                themeMode = themeMode,
                                servers = allServers,
                                activeServer = activeServer,
                                syncStatus = syncStatus,
                                offlineModeOnly = offlineModeOnly,
                                streamBitrate = streamBitrate,
                                autoCacheLimit = autoCacheLimit,
                                bluetoothLyricsMode = bluetoothLyricsMode,
                                bluetoothLyricsOffsetMs = bluetoothLyricsOffsetMs,
                                lyricsKeepScreenOn = lyricsKeepScreenOn,
                                isBluetoothAudioConnected = isBluetoothAudioConnected,
                                offlineTrackCount = offlineTracks.size,
                                offlineBytes = offlineBytes,
                                pendingSyncCount = pendingSyncCount,
                                onSetThemeMode = { viewModel.setThemeMode(it) },
                                onSelectServer = { viewModel.switchServer(it) },
                                onAddServer = {
                                    editingServer = null
                                    showServerEditor = true
                                },
                                onEditServer = { srv ->
                                    editingServer = srv
                                    showServerEditor = true
                                },
                                onDeleteServer = { viewModel.deleteServer(it) },
                                onEnableDemo = { viewModel.enableDemoMode() },
                                onSyncNow = { viewModel.syncNow() },
                                onSetOfflineMode = { viewModel.setOfflineMode(it) },
                                onSetStreamBitrate = { viewModel.setStreamBitrate(it) },
                                onSetAutoCacheLimit = { viewModel.setAutoCacheLimit(it) },
                                onSetBluetoothLyricsMode = { viewModel.setBluetoothLyricsMode(it) },
                                onSetBluetoothLyricsOffsetMs = { viewModel.setBluetoothLyricsOffsetMs(it) },
                                onSetLyricsKeepScreenOn = { viewModel.setLyricsKeepScreenOn(it) },
                                onClearOfflineCache = { viewModel.clearActiveServerDownloads() },
                                contentBottomPadding = miniPlayerSpace
                            )
                        }

                        composable(
                            route = ROUTE_ALBUM_DETAIL,
                            arguments = listOf(navArgument("albumId") { type = NavType.StringType })
                        ) { entry ->
                            val albumId = entry.arguments?.getString("albumId").orEmpty()
                            val srvId = activeServer?.id.orEmpty()
                            val album by viewModel.observeAlbum(srvId, albumId).collectAsStateWithLifecycle(null)
                            val tracks by viewModel.observeAlbumTracks(srvId, albumId).collectAsStateWithLifecycle(emptyList())
                            val loadState = albumLoadStates[albumId]
                            val resolvedArtistId = album?.artistId?.takeIf { it.isNotBlank() }
                                ?: tracks.firstOrNull { it.artistId.isNotBlank() }?.artistId
                                ?: artists.firstOrNull {
                                    val target = album?.artistName.orEmpty()
                                    target.isNotBlank() && it.name.equals(target, ignoreCase = true)
                                }?.id

                            AlbumDetailScreen(
                                albumId = albumId,
                                album = album,
                                tracks = tracks,
                                isLoadingTracks = loadState?.isLoading == true || loadState?.hasLoaded != true,
                                loadError = loadState?.errorMessage,
                                server = activeServer,
                                currentPlayingTrackId = currentTrack?.id,
                                onBack = { navController.popBackStack() },
                                onRefreshAlbum = { viewModel.loadAlbumTracksIfNeeded(albumId) },
                                onArtistClick = resolvedArtistId?.let { targetArtistId ->
                                    { navController.navigate("artist/${Uri.encode(targetArtistId)}") }
                                },
                                onToggleAlbumStar = { viewModel.toggleAlbumStar(it) },
                                onPlayTracks = playTracksWithNotificationCheck,
                                onDownloadAlbum = { list, name -> viewModel.downloadTracks(list, name) },
                                onToggleTrackStar = { viewModel.toggleTrackStar(it) },
                                onDownloadTrack = { viewModel.downloadTrack(it) },
                                onRemoveDownload = { viewModel.removeDownload(it) },
                                onPlayNext = { viewModel.playbackController.playNext(it) },
                                onAppendToQueue = { viewModel.playbackController.appendToQueue(it) },
                                onAddTrackToPlaylist = { trackForPlaylistSheet = it },
                                contentBottomPadding = miniPlayerSpace
                            )
                        }

                        composable(
                            route = ROUTE_ARTIST_DETAIL,
                            arguments = listOf(navArgument("artistId") { type = NavType.StringType })
                        ) { entry ->
                            val artistId = entry.arguments?.getString("artistId").orEmpty()
                            val srvId = activeServer?.id.orEmpty()
                            val artist = artists.firstOrNull { it.id == artistId }
                            val artistAlbums by viewModel.observeArtistAlbums(srvId, artistId).collectAsStateWithLifecycle(emptyList())

                            ArtistDetailScreen(
                                artistId = artistId,
                                artist = artist,
                                albums = artistAlbums,
                                server = activeServer,
                                onBack = { navController.popBackStack() },
                                onRefreshArtist = { viewModel.loadArtistDetailIfNeeded(artistId) },
                                onAlbumClick = { al -> navController.navigate("album/${Uri.encode(al.id)}") },
                                contentBottomPadding = miniPlayerSpace
                            )
                        }

                        composable(
                            route = ROUTE_PLAYLIST_DETAIL,
                            arguments = listOf(navArgument("playlistId") { type = NavType.StringType })
                        ) { entry ->
                            val playlistId = entry.arguments?.getString("playlistId").orEmpty()
                            val srvId = activeServer?.id.orEmpty()
                            val playlist by viewModel.observePlaylist(srvId, playlistId).collectAsStateWithLifecycle(null)
                            val plTracks by viewModel.observePlaylistTracks(srvId, playlistId).collectAsStateWithLifecycle(emptyList())

                            PlaylistDetailScreen(
                                playlist = playlist,
                                tracks = plTracks,
                                server = activeServer,
                                currentPlayingTrackId = currentTrack?.id,
                                onBack = { navController.popBackStack() },
                                onRefreshPlaylist = { viewModel.loadPlaylistTracksIfNeeded(playlistId) },
                                onPlayTracks = playTracksWithNotificationCheck,
                                onDownloadPlaylist = { list, name -> viewModel.downloadTracks(list, name) },
                                onDeletePlaylist = { pl -> viewModel.deletePlaylist(pl.serverId, pl.id, pl.name) },
                                onRemoveFromPlaylist = { pos -> viewModel.removeTrackFromPlaylist(srvId, playlistId, pos) },
                                onToggleTrackStar = { viewModel.toggleTrackStar(it) },
                                onDownloadTrack = { viewModel.downloadTrack(it) },
                                onRemoveDownload = { viewModel.removeDownload(it) },
                                onPlayNext = { viewModel.playbackController.playNext(it) },
                                onAppendToQueue = { viewModel.playbackController.appendToQueue(it) },
                                onAddTrackToPlaylist = { trackForPlaylistSheet = it },
                                contentBottomPadding = miniPlayerSpace
                            )
                        }
                    }

                    if (currentTrack != null) {
                        FloatingMiniPlayer(
                            track = currentTrack,
                            server = activeServer,
                            isPlaying = playbackState.isPlaying,
                            positionMs = playbackState.positionMs,
                            durationMs = playbackState.durationMs,
                            onOpenNowPlaying = openNowPlaying,
                            onTogglePlayPause = { viewModel.playbackController.togglePlayPause() },
                            onSkipNext = { viewModel.playbackController.skipNext() },
                            onSkipPrevious = { viewModel.playbackController.skipPrevious(forcePrevious = true) },
                            onSwipeUpDragDelta = handleNowPlayingDragDelta,
                            onSwipeUpDragEnd = { handleNowPlayingDragEnd(true) },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .then(if (useRail) Modifier.navigationBarsPadding() else Modifier)
                        )
                    }
                }
            }
        }

        // Interactive Finger-Following Full-Screen Now Playing Overlay
        val playerProgress = nowPlayingProgress.value
        if (currentTrack != null && (playerProgress > 0.001f || isDraggingNowPlaying)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f * playerProgress))
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = (1f - playerProgress) * screenHeightPx
                    }
            ) {
                NowPlayingScreen(
                    playbackState = playbackState,
                    server = activeServer,
                    onCollapse = closeNowPlaying,
                    onTogglePlayPause = { viewModel.playbackController.togglePlayPause() },
                    onSkipNext = { viewModel.playbackController.skipNext() },
                    onSkipPrevious = { viewModel.playbackController.skipPrevious() },
                    onSwipeSkipPrevious = { viewModel.playbackController.skipPrevious(forcePrevious = true) },
                    onSeekTo = { viewModel.playbackController.seekTo(it) },
                    onToggleShuffle = { viewModel.playbackController.toggleShuffle() },
                    onCycleRepeat = { viewModel.playbackController.cycleRepeatMode() },
                    onToggleStar = { viewModel.toggleTrackStar(it) },
                    onDownloadTrack = { viewModel.downloadTrack(it) },
                    onRemoveDownload = { viewModel.removeDownload(it) },
                    onAddToPlaylist = { trackForPlaylistSheet = it },
                    onMoveQueueItem = { from, to -> viewModel.playbackController.moveQueueItem(from, to) },
                    onRemoveQueueItem = { viewModel.playbackController.removeQueueItem(it) },
                    onSkipToQueueIndex = { viewModel.playbackController.skipToQueueIndex(it) },
                    onClearQueue = {
                        viewModel.playbackController.clearQueue()
                        closeNowPlaying()
                    },
                    onSaveQueueAsPlaylist = { name -> viewModel.saveCurrentQueueAsPlaylist(name) },
                    onDismissDragDelta = handleNowPlayingDragDelta,
                    onDismissDragEnd = { handleNowPlayingDragEnd(false) },
                    isInteractiveExpanded = playerProgress > 0.05f,
                    lyricsKeepScreenOn = lyricsKeepScreenOn
                )
            }
        }
    }

    if (showServerSwitcher) {
        ServerSwitcherSheet(
            servers = allServers,
            activeServerId = activeServer?.id,
            onDismiss = { showServerSwitcher = false },
            onSelectServer = { viewModel.switchServer(it) },
            onAddServer = {
                editingServer = null
                showServerEditor = true
            },
            onEditServer = { srv ->
                editingServer = srv
                showServerEditor = true
            },
            onDeleteServer = { viewModel.deleteServer(it) },
            onEnableDemo = { viewModel.enableDemoMode() }
        )
    }

    if (showServerEditor) {
        ServerEditorDialog(
            initialServer = editingServer,
            onDismiss = { showServerEditor = false },
            onTestConnection = { url, user, pass, legacy ->
                viewModel.testServerConnection(url, user, pass, legacy)
            },
            onSave = { id, name, url, user, pass, legacy, done ->
                viewModel.saveAndSyncServer(id, name, url, user, pass, legacy, done)
            }
        )
    }

    trackForPlaylistSheet?.let { track ->
        AddToPlaylistSheet(
            track = track,
            playlists = playlists,
            onDismiss = { trackForPlaylistSheet = null },
            onSelectPlaylist = { pl -> viewModel.addTrackToPlaylist(pl.id, pl.name, track) },
            onCreatePlaylist = { name -> viewModel.createPlaylist(name, listOf(track.id)) }
        )
    }
}
