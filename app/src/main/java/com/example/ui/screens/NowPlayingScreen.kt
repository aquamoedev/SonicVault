package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import androidx.media3.common.Player
import com.example.R
import com.example.data.local.ServerProfileEntity
import com.example.data.local.TrackEntity
import com.example.data.model.DownloadState
import com.example.data.model.LyricLine
import com.example.data.model.TrackLyrics
import com.example.playback.PlaybackState
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.SonicArtwork
import com.example.ui.components.formatDurationMs
import com.example.ui.components.preloadCoverArt
import com.example.ui.components.rememberCoverAccentColor
import com.example.ui.theme.HeartFavoriteRed
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    playbackState: PlaybackState,
    server: ServerProfileEntity?,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleStar: (TrackEntity) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    onRemoveDownload: (TrackEntity) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onSkipToQueueIndex: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onSaveQueueAsPlaylist: (String) -> Unit,
    onSwipeSkipPrevious: () -> Unit = onSkipPrevious,
    onDismissDragDelta: (Float) -> Unit = {},
    onDismissDragEnd: () -> Unit = {},
    isInteractiveExpanded: Boolean = true,
    lyricsKeepScreenOn: Boolean = true
) {
    val track = playbackState.currentTrack
    var showFullLyrics by remember { mutableStateOf(false) }
    var showSaveQueueDialog by remember { mutableStateOf(false) }

    val hostView = LocalView.current
    val keepAwakeActive = isInteractiveExpanded && showFullLyrics && lyricsKeepScreenOn
    DisposableEffect(hostView, keepAwakeActive) {
        if (keepAwakeActive) {
            hostView.keepScreenOn = true
        }
        onDispose {
            if (keepAwakeActive) {
                hostView.keepScreenOn = false
            }
        }
    }

    val scope = rememberCoroutineScope()
    val queueOpenProgress = remember { Animatable(0f) }
    var isDraggingQueue by remember { mutableStateOf(false) }
    var lastQueueDragDelta by remember { mutableFloatStateOf(0f) }

    val openQueueAnimated: () -> Unit = {
        scope.launch {
            queueOpenProgress.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 420f))
        }
    }
    val closeQueueAnimated: () -> Unit = {
        scope.launch {
            queueOpenProgress.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 420f))
        }
    }

    // Left arrow & system back: close queue first, then exit full lyrics, then collapse player
    val handleBack: () -> Unit = {
        when {
            queueOpenProgress.value > 0.05f -> closeQueueAnimated()
            showFullLyrics -> showFullLyrics = false
            else -> onCollapse()
        }
    }
    BackHandler(enabled = isInteractiveExpanded) { handleBack() }

    val coverAccent = rememberCoverAccentColor(server = server, coverArtId = track?.coverArtId)
    val bgColor = MaterialTheme.colorScheme.background

    Surface(
        color = bgColor,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .fillMaxSize()
            .testTag("now_playing_screen")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            coverAccent.copy(alpha = 0.28f),
                            bgColor.copy(alpha = 0.96f),
                            bgColor
                        ),
                        center = Offset(540f, 380f),
                        radius = 1200f
                    )
                )
        ) {
            val density = LocalDensity.current
            val queueSheetHeightDp = (maxHeight * 0.72f).coerceAtMost(560.dp)
            val queueSheetHeightPx = with(density) { queueSheetHeightDp.toPx().coerceAtLeast(1f) }

            val handleQueueDragDelta: (Float) -> Unit = { deltaY ->
                isDraggingQueue = true
                lastQueueDragDelta = deltaY
                scope.launch {
                    val next = (queueOpenProgress.value - deltaY / queueSheetHeightPx).coerceIn(0f, 1f)
                    queueOpenProgress.snapTo(next)
                }
            }
            val handleQueueDragEnd: (Boolean) -> Unit = { isOpening ->
                isDraggingQueue = false
                val current = queueOpenProgress.value
                val target = if (isOpening) {
                    when {
                        lastQueueDragDelta < -10f && current > 0.04f -> 1f
                        lastQueueDragDelta > 10f -> 0f
                        current >= 0.25f -> 1f
                        else -> 0f
                    }
                } else {
                    when {
                        lastQueueDragDelta > 10f && current < 0.96f -> 0f
                        lastQueueDragDelta < -10f -> 1f
                        current <= 0.72f -> 0f
                        else -> 1f
                    }
                }
                lastQueueDragDelta = 0f
                scope.launch {
                    queueOpenProgress.animateTo(target, spring(dampingRatio = 0.86f, stiffness = 420f))
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .widthIn(max = 640.dp)
                    .align(Alignment.TopCenter)
            ) {
                // Minimal Top Bar: V-Chevron smoothly rotating 90° into < in Lyrics mode
                val chevronRotation by animateFloatAsState(
                    targetValue = if (showFullLyrics) 90f else 0f,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 380f),
                    label = "chevron_rotation"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = handleBack,
                        modifier = Modifier.testTag("collapse_now_playing_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = stringResource(if (showFullLyrics) R.string.cd_back else R.string.cd_close),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .size(30.dp)
                                .graphicsLayer { rotationZ = chevronRotation }
                        )
                    }

                if (showFullLyrics && track != null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artistName.ifBlank { track.albumName },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (track != null) {
                        IconButton(
                            onClick = { onAddToPlaylist(track) },
                            modifier = Modifier.testTag("now_playing_add_playlist")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlaylistAdd,
                                contentDescription = "添加到歌单",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (track == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "当前没有正在播放的曲目",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                AnimatedContent(
                    targetState = showFullLyrics,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    modifier = Modifier.weight(1f),
                    label = "now_playing_lyrics_switch"
                ) { inLyricsMode ->
                    if (!inLyricsMode) {
                        PlayerCoverContent(
                            track = track,
                            server = server,
                            playbackState = playbackState,
                            onTogglePlayPause = onTogglePlayPause,
                            onSkipNext = onSkipNext,
                            onSkipPrevious = onSkipPrevious,
                            onSwipeSkipPrevious = onSwipeSkipPrevious,
                            onSeekTo = onSeekTo,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            onToggleStar = { onToggleStar(track) },
                            onOpenLyrics = { showFullLyrics = true },
                            onOpenQueueClick = openQueueAnimated,
                            onQueueDragDelta = handleQueueDragDelta,
                            onQueueDragEnd = { handleQueueDragEnd(true) },
                            onCoverDismissDragDelta = onDismissDragDelta,
                            onCoverDismissDragEnd = onDismissDragEnd
                        )
                    } else {
                        SyncedLyricsPane(
                            lyrics = playbackState.lyrics,
                            isLoading = playbackState.isLoadingLyrics,
                            positionMs = playbackState.positionMs,
                            onSeekTo = onSeekTo
                        )
                    }
                }
            }
            }

            // Interactive Finger-Following Queue Sheet Overlay
            val sheetProgress = queueOpenProgress.value
            if (sheetProgress > 0.001f || isDraggingQueue) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.50f * sheetProgress))
                        .then(
                            if (sheetProgress > 0.3f && !isDraggingQueue) {
                                Modifier.clickable(
                                    interactionSource = null,
                                    indication = null,
                                    onClick = closeQueueAnimated
                                )
                            } else {
                                Modifier
                            }
                        )
                )

                val latestSheetDragDelta by rememberUpdatedState(handleQueueDragDelta)
                val latestSheetDragEnd by rememberUpdatedState { handleQueueDragEnd(false) }

                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .height(queueSheetHeightDp)
                        .graphicsLayer {
                            translationY = (1f - sheetProgress) * queueSheetHeightPx
                        }
                        .testTag("queue_bottom_sheet")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                    ) {
                        // Draggable sheet top handle + header to slide sheet down with finger or cancel back up
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            latestSheetDragDelta(dragAmount)
                                        },
                                        onDragEnd = { latestSheetDragEnd() },
                                        onDragCancel = { latestSheetDragEnd() }
                                    )
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp, bottom = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(42.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                                )
                            }
                        }

                        ReorderableQueuePane(
                            queue = playbackState.queue,
                            currentIndex = playbackState.currentIndex,
                            server = server,
                            onSkipToIndex = { idx -> onSkipToQueueIndex(idx) },
                            onMoveItem = onMoveQueueItem,
                            onRemoveItem = onRemoveQueueItem,
                            onClearQueue = {
                                closeQueueAnimated()
                                onClearQueue()
                            },
                            onSaveAsPlaylist = { showSaveQueueDialog = true },
                            onHeaderDragDelta = handleQueueDragDelta,
                            onHeaderDragEnd = { handleQueueDragEnd(false) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showSaveQueueDialog) {
        CreatePlaylistDialog(
            title = "将当前队列存为 Subsonic 歌单",
            onDismiss = { showSaveQueueDialog = false },
            onConfirm = { name ->
                onSaveQueueAsPlaylist(name)
                showSaveQueueDialog = false
            }
        )
    }
}

@Composable
private fun PlayerCoverContent(
    track: TrackEntity,
    server: ServerProfileEntity?,
    playbackState: PlaybackState,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSwipeSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleStar: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueueClick: () -> Unit,
    onQueueDragDelta: (Float) -> Unit,
    onQueueDragEnd: () -> Unit,
    onCoverDismissDragDelta: (Float) -> Unit,
    onCoverDismissDragEnd: () -> Unit
) {
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderDragFraction by remember { mutableFloatStateOf(0f) }

    val durationMs = playbackState.durationMs.coerceAtLeast((track.durationSec * 1000L).coerceAtLeast(1000L))
    val currentFraction = if (isDraggingSlider) {
        sliderDragFraction
    } else {
        (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }
    val displayPosMs = if (isDraggingSlider) (sliderDragFraction * durationMs).toLong() else playbackState.positionMs
    val latestQueueDelta by rememberUpdatedState(onQueueDragDelta)
    val latestQueueEnd by rememberUpdatedState(onQueueDragEnd)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 4.dp)
    ) {
        val compactHeight = maxHeight < 660.dp
        val maxCoverSize = if (compactHeight) 224.dp else 296.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1 & 2. Cohesive Upper Stage: Interactive Swipeable Album Cover Carousel + Tight 3-Line Vertical Lyrics
            var coverSwipeProgress by remember { mutableFloatStateOf(0f) }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                SwipeableAlbumCoverCarousel(
                    track = track,
                    playbackState = playbackState,
                    server = server,
                    maxCoverSize = maxCoverSize,
                    onOpenLyrics = onOpenLyrics,
                    onSkipNext = onSkipNext,
                    onSwipeSkipPrevious = onSwipeSkipPrevious,
                    onDismissDragDelta = onCoverDismissDragDelta,
                    onDismissDragEnd = onCoverDismissDragEnd,
                    onSwipeProgressChange = { coverSwipeProgress = it },
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                InlineLyricsPreview(
                    trackId = track.id,
                    lyrics = playbackState.lyrics,
                    isLoadingLyrics = playbackState.isLoadingLyrics,
                    positionMs = playbackState.positionMs,
                    swipeFadeProgress = coverSwipeProgress,
                    onClick = onOpenLyrics,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3. Track Title, Artist, Favorite, Bitrate & Offline Badges, Seekbar & Transport Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = buildString {
                                append(track.artistName.ifBlank { "未知艺人" })
                                if (track.albumName.isNotBlank()) {
                                    append(" · ")
                                    append(track.albumName)
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onToggleStar,
                        modifier = Modifier.testTag("now_playing_star_button")
                    ) {
                        Icon(
                            imageVector = if (track.isStarred) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = stringResource(R.string.cd_toggle_favorite),
                            tint = if (track.isStarred) HeartFavoriteRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Restored Format, Bitrate & Offline Status Badges
                val dlState = DownloadState.fromValue(track.downloadState)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        val badgeText = buildString {
                            append(track.suffix?.uppercase() ?: "AUDIO")
                            track.bitRate?.takeIf { it > 0 }?.let { append(" · $it kbps") }
                        }
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (dlState == DownloadState.DOWNLOADED) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ) {
                        Text(
                            text = when (dlState) {
                                DownloadState.DOWNLOADED -> "已离线本地解码"
                                DownloadState.DOWNLOADING -> "缓存中 ${(track.downloadProgress * 100).toInt()}%"
                                else -> "Subsonic 流式"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (dlState == DownloadState.DOWNLOADED) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Seek Slider
                Slider(
                    value = currentFraction,
                    onValueChange = {
                        isDraggingSlider = true
                        sliderDragFraction = it
                    },
                    onValueChangeFinished = {
                        isDraggingSlider = false
                        onSeekTo((sliderDragFraction * durationMs).toLong())
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("now_playing_seekbar")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDurationMs(displayPosMs),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatDurationMs(durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Transport Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleShuffle,
                        modifier = Modifier.testTag("shuffle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = "随机播放",
                            tint = if (playbackState.shuffleEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    IconButton(
                        onClick = onSkipPrevious,
                        modifier = Modifier.testTag("previous_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = stringResource(R.string.cd_previous_track),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Surface(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .size(66.dp)
                            .testTag("now_playing_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (playbackState.isBuffering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 3.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_play_pause),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier.testTag("next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = stringResource(R.string.cd_next_track),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    IconButton(
                        onClick = onCycleRepeat,
                        modifier = Modifier.testTag("repeat_button")
                    ) {
                        val repeatIcon = if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) {
                            Icons.Default.RepeatOne
                        } else {
                            Icons.Default.Repeat
                        }
                        Icon(
                            imageVector = repeatIcon,
                            contentDescription = "循环模式",
                            tint = if (playbackState.repeatMode != Player.REPEAT_MODE_OFF) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Interactive Swipe-Up Pill Handle: drags Queue Sheet smoothly 1:1 with finger, drag back down to cancel
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(CircleShape)
                        .clickable { onOpenQueueClick() }
                        .pointerInput(Unit) {
                            var activeQueueDrag = false
                            detectVerticalDragGestures(
                                onDragStart = { activeQueueDrag = false },
                                onVerticalDrag = { change, dragAmount ->
                                    if (dragAmount < 0f || activeQueueDrag) {
                                        activeQueueDrag = true
                                        change.consume()
                                        latestQueueDelta(dragAmount)
                                    }
                                },
                                onDragEnd = {
                                    if (activeQueueDrag) {
                                        activeQueueDrag = false
                                        latestQueueEnd()
                                    }
                                },
                                onDragCancel = {
                                    if (activeQueueDrag) {
                                        activeQueueDrag = false
                                        latestQueueEnd()
                                    }
                                }
                            )
                        }
                        .testTag("swipe_up_queue_handle"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f))
                    )
                }
            }
        }
    }
}

/**
 * Interactive Album Cover Carousel supporting:
 * - Horizontal Left/Right finger-following swipe with live adjacent cover replacement animation (Next / Previous track)
 * - Directional slide + scale replacement animation when switched via Prev/Next buttons
 * - Vertical downward swipe to interactively collapse Now Playing back to the main screen
 * - Tap to open full-screen synced lyrics
 */
@Composable
private fun SwipeableAlbumCoverCarousel(
    track: TrackEntity,
    playbackState: PlaybackState,
    server: ServerProfileEntity?,
    maxCoverSize: Dp,
    onOpenLyrics: () -> Unit,
    onSkipNext: () -> Unit,
    onSwipeSkipPrevious: () -> Unit,
    onDismissDragDelta: (Float) -> Unit,
    onDismissDragEnd: () -> Unit,
    onSwipeProgressChange: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val queue = playbackState.queue
    val currentIndex = playbackState.currentIndex
    val repeatAll = playbackState.repeatMode == Player.REPEAT_MODE_ALL

    val prevTrack = remember(queue, currentIndex, repeatAll) {
        when {
            currentIndex > 0 -> queue.getOrNull(currentIndex - 1)
            repeatAll && queue.size > 1 -> queue.lastOrNull()
            else -> null
        }
    }
    val nextTrack = remember(queue, currentIndex, repeatAll) {
        when {
            currentIndex in 0 until queue.lastIndex -> queue.getOrNull(currentIndex + 1)
            repeatAll && queue.size > 1 -> queue.firstOrNull()
            else -> null
        }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dragOffsetX = remember { Animatable(0f) }
    var pendingSwipedTrackId by remember { mutableStateOf<String?>(null) }
    var lastObservedIndex by remember { mutableIntStateOf(currentIndex) }
    var transitionDirection by remember { mutableIntStateOf(1) }

    // Pre-warm adjacent covers into Coil RAM cache so swiping renders them synchronously on frame 0
    LaunchedEffect(server?.id, prevTrack?.coverArtId, nextTrack?.coverArtId) {
        preloadCoverArt(context, server, prevTrack?.coverArtId, 800)
        preloadCoverArt(context, server, nextTrack?.coverArtId, 800)
    }

    // Track direction for button-triggered changes and execute pixel-exact handoff after swipe
    LaunchedEffect(track.id, currentIndex) {
        if (pendingSwipedTrackId == track.id) {
            dragOffsetX.snapTo(0f)
            pendingSwipedTrackId = null
        } else if (currentIndex != lastObservedIndex) {
            transitionDirection = if (currentIndex >= lastObservedIndex) 1 else -1
        }
        lastObservedIndex = currentIndex
    }

    val latestPrevTrack by rememberUpdatedState(prevTrack)
    val latestNextTrack by rememberUpdatedState(nextTrack)
    val latestSkipNext by rememberUpdatedState(onSkipNext)
    val latestSwipePrev by rememberUpdatedState(onSwipeSkipPrevious)
    val latestDismissDelta by rememberUpdatedState(onDismissDragDelta)
    val latestDismissEnd by rememberUpdatedState(onDismissDragEnd)

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        val density = LocalDensity.current
        val boundedMaxHeight = if (maxHeight != Dp.Infinity) maxHeight else maxCoverSize
        val coverSizeDp = minOf(
            maxCoverSize,
            (maxWidth - 48.dp).coerceAtLeast(160.dp),
            boundedMaxHeight.coerceAtLeast(120.dp)
        )
        val slideDistancePx = with(density) { (coverSizeDp + 36.dp).toPx().coerceAtLeast(1f) }
        val triggerThresholdPx = slideDistancePx * 0.24f

        // Synchronously zero the visual offset on the exact frame track switches to the swiped target
        // (before LaunchedEffect resets dragOffsetX), preventing any 1-frame flash of the next+1 cover.
        val isCompletedSwipeHandoff = pendingSwipedTrackId == track.id
        val offset = if (isCompletedSwipeHandoff) 0f else dragOffsetX.value
        val progress = (kotlin.math.abs(offset) / slideDistancePx).coerceIn(0f, 1f)
        LaunchedEffect(progress) {
            onSwipeProgressChange(progress)
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(coverSizeDp)
                .pointerInput(slideDistancePx) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var lockedAxis = 0 // 0 = undecided, 1 = horizontal, 2 = vertical
                        var accX = 0f
                        var accY = 0f
                        var lastDx = 0f

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (lockedAxis == 2) {
                                    latestDismissEnd()
                                } else if (lockedAxis == 1) {
                                    val curOffset = dragOffsetX.value
                                    val targetNext = latestNextTrack
                                    val targetPrev = latestPrevTrack
                                    scope.launch {
                                        when {
                                            targetNext != null && (curOffset < -triggerThresholdPx || (lastDx < -14f && curOffset < -24f)) -> {
                                                pendingSwipedTrackId = targetNext.id
                                                dragOffsetX.animateTo(
                                                    -slideDistancePx,
                                                    spring(dampingRatio = 0.88f, stiffness = 420f)
                                                )
                                                latestSkipNext()
                                                delay(450L)
                                                if (pendingSwipedTrackId == targetNext.id) {
                                                    pendingSwipedTrackId = null
                                                    dragOffsetX.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 420f))
                                                }
                                            }
                                            targetPrev != null && (curOffset > triggerThresholdPx || (lastDx > 14f && curOffset > 24f)) -> {
                                                pendingSwipedTrackId = targetPrev.id
                                                dragOffsetX.animateTo(
                                                    slideDistancePx,
                                                    spring(dampingRatio = 0.88f, stiffness = 420f)
                                                )
                                                latestSwipePrev()
                                                delay(450L)
                                                if (pendingSwipedTrackId == targetPrev.id) {
                                                    pendingSwipedTrackId = null
                                                    dragOffsetX.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 420f))
                                                }
                                            }
                                            else -> {
                                                dragOffsetX.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 440f))
                                            }
                                        }
                                    }
                                }
                                break
                            }

                            val delta = change.positionChange()
                            if (lockedAxis == 0) {
                                accX += delta.x
                                accY += delta.y
                                val absX = kotlin.math.abs(accX)
                                val absY = kotlin.math.abs(accY)
                                if (absX > touchSlop || absY > touchSlop) {
                                    if (absX > absY) {
                                        lockedAxis = 1
                                        change.consume()
                                        lastDx = accX
                                        val damped = when {
                                            accX < 0f && latestNextTrack == null -> accX * 0.25f
                                            accX > 0f && latestPrevTrack == null -> accX * 0.25f
                                            else -> accX
                                        }.coerceIn(-slideDistancePx, slideDistancePx)
                                        scope.launch { dragOffsetX.snapTo(damped) }
                                    } else if (accY > 0f) {
                                        lockedAxis = 2
                                        change.consume()
                                        latestDismissDelta(accY)
                                    }
                                }
                            } else if (lockedAxis == 1) {
                                if (delta.x != 0f) {
                                    change.consume()
                                    lastDx = delta.x
                                    scope.launch {
                                        val raw = dragOffsetX.value + delta.x
                                        val resistance = when {
                                            raw < 0f && latestNextTrack == null -> 0.25f
                                            raw > 0f && latestPrevTrack == null -> 0.25f
                                            else -> 1f
                                        }
                                        val nextVal = (dragOffsetX.value + delta.x * resistance)
                                            .coerceIn(-slideDistancePx, slideDistancePx)
                                        dragOffsetX.snapTo(nextVal)
                                    }
                                }
                            } else if (lockedAxis == 2) {
                                if (delta.y != 0f) {
                                    change.consume()
                                    latestDismissDelta(delta.y)
                                }
                            }
                        }
                    }
                }
        ) {
            // Incoming Previous Cover (glides in from left during right swipe)
            if (prevTrack != null && offset > 1f) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = (18f * progress).dp,
                    modifier = Modifier
                        .size(coverSizeDp)
                        .graphicsLayer {
                            translationX = -slideDistancePx + offset
                            val s = 0.88f + 0.12f * progress
                            scaleX = s
                            scaleY = s
                            alpha = 0.45f + 0.55f * progress
                        }
                ) {
                    SonicArtwork(
                        server = server,
                        coverArtId = prevTrack.coverArtId,
                        contentDescription = prevTrack.title,
                        cornerRadius = 24.dp,
                        sizePx = 800,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Incoming Next Cover (glides in from right during left swipe)
            if (nextTrack != null && offset < -1f) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = (18f * progress).dp,
                    modifier = Modifier
                        .size(coverSizeDp)
                        .graphicsLayer {
                            translationX = slideDistancePx + offset
                            val s = 0.88f + 0.12f * progress
                            scaleX = s
                            scaleY = s
                            alpha = 0.45f + 0.55f * progress
                        }
                ) {
                    SonicArtwork(
                        server = server,
                        coverArtId = nextTrack.coverArtId,
                        contentDescription = nextTrack.title,
                        cornerRadius = 24.dp,
                        sizePx = 800,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Active Center Cover (with directional replacement animation for button clicks + seamless swipe handoff)
            AnimatedContent(
                targetState = track,
                contentKey = { it.id },
                transitionSpec = {
                    if (pendingSwipedTrackId == targetState.id) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        val dir = transitionDirection
                        (slideInHorizontally(tween(260)) { fullWidth -> (fullWidth * 0.55f * dir).toInt() } +
                            fadeIn(tween(220)) +
                            scaleIn(tween(260), initialScale = 0.90f)) togetherWith
                            (slideOutHorizontally(tween(240)) { fullWidth -> (-fullWidth * 0.55f * dir).toInt() } +
                                fadeOut(tween(180)) +
                                scaleOut(tween(240), targetScale = 0.90f))
                    }
                },
                label = "album_cover_replace"
            ) { displayTrack ->
                Surface(
                    onClick = onOpenLyrics,
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = (18f * (1f - progress * 0.4f)).dp,
                    modifier = Modifier
                        .size(coverSizeDp)
                        .graphicsLayer {
                            translationX = offset
                            val s = 1f - 0.08f * progress
                            scaleX = s
                            scaleY = s
                            alpha = 1f - 0.22f * progress
                        }
                        .testTag("cover_to_lyrics_button")
                ) {
                    SonicArtwork(
                        server = server,
                        coverArtId = displayTrack.coverArtId,
                        contentDescription = stringResource(R.string.cd_album_cover),
                        cornerRadius = 24.dp,
                        sizePx = 800,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

private data class InlineLyricsSnapshot(
    val trackId: String,
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val isLoading: Boolean
)

/**
 * Displays a 2-3 line vertically-scrolling lyrics viewport beneath the album artwork,
 * using a subtle, understated crossfade on track transitions so lyrics never flash abruptly.
 */
@Composable
private fun InlineLyricsPreview(
    trackId: String,
    lyrics: TrackLyrics?,
    isLoadingLyrics: Boolean,
    positionMs: Long,
    swipeFadeProgress: Float = 0f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = remember(trackId, lyrics, isLoadingLyrics) {
        InlineLyricsSnapshot(
            trackId = trackId,
            lines = lyrics?.lines.orEmpty(),
            isSynced = lyrics?.isSynced == true,
            isLoading = isLoadingLyrics
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(66.dp)
            .clip(RoundedCornerShape(12.dp))
            .graphicsLayer {
                alpha = (1f - swipeFadeProgress * 0.55f).coerceIn(0.45f, 1f)
            }
            .clickable(onClick = onClick)
            .testTag("inline_lyrics_preview")
    ) {
        Crossfade(
            targetState = snapshot,
            animationSpec = tween(durationMillis = 340),
            label = "inline_lyrics_gentle_crossfade"
        ) { state ->
            when {
                state.isLoading -> {
                    // Keep calm quiet space while fetching new track lyrics instead of flashing placeholder text
                    Box(modifier = Modifier.fillMaxSize())
                }
                state.lines.isEmpty() -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Text(
                            text = "♪ 暂无同步歌词 ♪",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.48f),
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                else -> {
                    val activeIdx = remember(state.lines, state.isSynced, positionMs) {
                        if (!state.isSynced) 0
                        else state.lines.indexOfLast { (it.timestampMs ?: Long.MAX_VALUE) <= positionMs + 250L }
                            .coerceAtLeast(0)
                    }
                    val previewListState = rememberLazyListState()

                    LaunchedEffect(activeIdx, state.lines.size) {
                        if (activeIdx in state.lines.indices) {
                            val targetTop = (activeIdx - 1).coerceIn(0, (state.lines.size - 3).coerceAtLeast(0))
                            previewListState.animateScrollToItem(index = targetTop)
                        }
                    }

                    LazyColumn(
                        state = previewListState,
                        userScrollEnabled = false,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(state.lines, key = { idx, line -> "pv_${state.trackId}_${idx}_${line.timestampMs}" }) { index, line ->
                            val isActive = index == activeIdx
                            val textColor by animateColorAsState(
                                targetValue = if (isActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                },
                                label = "inline_lyric_color"
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                                    .padding(horizontal = 8.dp)
                            ) {
                                Text(
                                    text = line.text,
                                    style = if (isActive) {
                                        MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    } else {
                                        MaterialTheme.typography.bodySmall
                                    },
                                    color = textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncedLyricsPane(
    lyrics: TrackLyrics?,
    isLoading: Boolean,
    positionMs: Long,
    onSeekTo: (Long) -> Unit
) {
    val listState = rememberLazyListState()
    val lines = lyrics?.lines.orEmpty()
    val isSynced = lyrics?.isSynced == true

    val activeLineIndex = remember(lines, isSynced, positionMs) {
        if (!isSynced || lines.isEmpty()) -1
        else lines.indexOfLast { (it.timestampMs ?: Long.MAX_VALUE) <= positionMs + 250L }
    }

    LaunchedEffect(activeLineIndex) {
        if (activeLineIndex >= 0 && activeLineIndex < lines.size) {
            listState.animateScrollToItem(index = (activeLineIndex - 2).coerceAtLeast(0))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center)
            )
        } else if (lines.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.Center)
            ) {
                Icon(
                    imageVector = Icons.Default.Lyrics,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.no_lyrics_available),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 36.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("synced_lyrics_list")
            ) {
                itemsIndexed(lines, key = { idx, line -> "${idx}_${line.timestampMs}" }) { index, line ->
                    val isActive = index == activeLineIndex
                    val alpha by animateFloatAsState(
                        targetValue = when {
                            !isSynced -> 0.9f
                            isActive -> 1f
                            else -> 0.42f
                        },
                        label = "lyric_alpha"
                    )
                    val color by animateColorAsState(
                        targetValue = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                        label = "lyric_color"
                    )

                    Text(
                        text = line.text,
                        style = if (isActive) {
                            MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, lineHeight = 32.sp)
                        } else {
                            MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 28.sp)
                        },
                        color = color.copy(alpha = alpha),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = line.timestampMs != null) {
                                line.timestampMs?.let(onSeekTo)
                            }
                            .padding(vertical = 4.dp, horizontal = 6.dp)
                            .testTag("lyric_line_$index")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReorderableQueuePane(
    queue: List<TrackEntity>,
    currentIndex: Int,
    server: ServerProfileEntity?,
    onSkipToIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onSaveAsPlaylist: () -> Unit,
    onHeaderDragDelta: (Float) -> Unit = {},
    onHeaderDragEnd: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val rowHeightDp = 70.dp
    val rowHeightPx = with(LocalDensity.current) { rowHeightDp.toPx() }
    var draggedIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val latestHeaderDelta by rememberUpdatedState(onHeaderDragDelta)
    val latestHeaderEnd by rememberUpdatedState(onHeaderDragEnd)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            latestHeaderDelta(dragAmount)
                        },
                        onDragEnd = { latestHeaderEnd() },
                        onDragCancel = { latestHeaderEnd() }
                    )
                }
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "播放队列 (${queue.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "左滑移出 · 拖拽右侧手柄排序",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onSaveAsPlaylist,
                    enabled = queue.isNotEmpty(),
                    modifier = Modifier.testTag("save_queue_playlist_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlaylistAdd,
                        contentDescription = "存为歌单",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onClearQueue,
                    enabled = queue.isNotEmpty(),
                    modifier = Modifier.testTag("clear_queue_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = "清空队列",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(
            contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("reorderable_queue_list")
        ) {
            itemsIndexed(
                items = queue,
                key = { idx, tr ->
                    var occ = 0
                    for (i in 0 until idx) {
                        if (queue[i].id == tr.id) occ++
                    }
                    "${tr.id}_occ_$occ"
                }
            ) { index, track ->
                val isCurrent = index == currentIndex
                val isDragging = index == draggedIndex
                val currentRowIndex by rememberUpdatedState(index)
                val currentQueueSize by rememberUpdatedState(queue.size)
                val elevation by animateDpAsState(
                    targetValue = if (isDragging) 12.dp else 0.dp,
                    label = "drag_elevation"
                )

                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        if (value == SwipeToDismissBoxValue.EndToStart) {
                            onRemoveItem(currentRowIndex)
                            true
                        } else {
                            false
                        }
                    }
                )

                SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = false,
                    enableDismissFromEndToStart = draggedIndex < 0,
                    backgroundContent = {
                        val isSwipingLeft = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
                        if (isSwipingLeft) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.errorContainer)
                                    .padding(end = 20.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "移出队列",
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize())
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeightDp)
                        .zIndex(if (isDragging) 2f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                            scaleX = if (isDragging) 1.02f else 1f
                            scaleY = if (isDragging) 1.02f else 1f
                        }
                        .testTag("queue_item_$index")
                ) {
                    val activeRowColor = MaterialTheme.colorScheme.primaryContainer
                        .copy(alpha = 0.38f)
                        .compositeOver(MaterialTheme.colorScheme.surfaceContainerHigh)
                    Surface(
                        onClick = { onSkipToIndex(index) },
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
                            isCurrent -> activeRowColor
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = if (isDragging || isCurrent) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                        } else null,
                        shadowElevation = elevation,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(46.dp)) {
                                SonicArtwork(
                                    server = server,
                                    coverArtId = track.coverArtId,
                                    contentDescription = track.title,
                                    cornerRadius = 10.dp,
                                    sizePx = 140,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color.Black.copy(alpha = 0.5f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.GraphicEq,
                                            contentDescription = "正在播放",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artistName.ifBlank { track.albumName },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Drag Handle with continuous vertical drag gesture
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .pointerInput(Unit) {
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                draggedIndex = currentRowIndex
                                                dragOffsetY = 0f
                                            },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                if (draggedIndex < 0) return@detectVerticalDragGestures
                                                dragOffsetY += dragAmount
                                                val threshold = rowHeightPx * 0.65f
                                                val lastIdx = currentQueueSize - 1
                                                if (dragOffsetY > threshold && draggedIndex < lastIdx) {
                                                    val next = draggedIndex + 1
                                                    onMoveItem(draggedIndex, next)
                                                    draggedIndex = next
                                                    dragOffsetY -= rowHeightPx
                                                } else if (dragOffsetY < -threshold && draggedIndex > 0) {
                                                    val prev = draggedIndex - 1
                                                    onMoveItem(draggedIndex, prev)
                                                    draggedIndex = prev
                                                    dragOffsetY += rowHeightPx
                                                }
                                            },
                                            onDragEnd = {
                                                draggedIndex = -1
                                                dragOffsetY = 0f
                                            },
                                            onDragCancel = {
                                                draggedIndex = -1
                                                dragOffsetY = 0f
                                            }
                                        )
                                    }
                                    .testTag("drag_handle_$index")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DragHandle,
                                    contentDescription = stringResource(R.string.cd_drag_handle),
                                    tint = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
