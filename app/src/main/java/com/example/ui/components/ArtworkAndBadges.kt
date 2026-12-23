package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.R
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.example.data.local.ServerProfileEntity
import com.example.data.local.TrackEntity
import com.example.data.model.DownloadState
import com.example.data.model.SyncStatus
import com.example.data.remote.SubsonicAuth
import com.example.ui.theme.HeartFavoriteRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SyncOnlineGreen

/**
 * Resolves a deterministic editorial ambient color for a given coverArtId (used for Now Playing glow & demo covers).
 */
fun resolveCoverAccentColor(coverArtId: String?): Color {
    return when (coverArtId) {
        "demo_cover_amber" -> Color(0xFFD98A1C)
        "demo_cover_teal" -> Color(0xFF1B7A7A)
        "demo_cover_coral" -> Color(0xFFD15B3E)
        "demo_cover_indigo" -> Color(0xFF4B5EAA)
        else -> {
            val hash = (coverArtId ?: "vault").hashCode()
            val palette = listOf(
                Color(0xFFD98A1C),
                Color(0xFF1F7A7A),
                Color(0xFFC95A42),
                Color(0xFF4C60A8),
                Color(0xFF8C5279),
                Color(0xFF3E7C59)
            )
            palette[kotlin.math.abs(hash) % palette.size]
        }
    }
}

fun preloadCoverArt(
    context: android.content.Context,
    server: ServerProfileEntity?,
    coverArtId: String?,
    sizePx: Int = 600
) {
    if (server == null || server.isDemo || coverArtId.isNullOrBlank()) return
    val bucketSize = if (sizePx <= 320) 300 else 600
    val cacheKey = "cover_${server.id}_${coverArtId}_$bucketSize"
    val memCache = context.imageLoader.memoryCache
    if (memCache?.get(MemoryCache.Key(cacheKey)) != null) return
    val url = SubsonicAuth.buildCoverArtUrl(server, coverArtId, bucketSize) ?: return
    val request = ImageRequest.Builder(context)
        .data(url)
        .size(bucketSize)
        .memoryCacheKey(cacheKey)
        .diskCacheKey(cacheKey)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .allowHardware(false)
        .crossfade(false)
        .build()
    context.imageLoader.enqueue(request)
}

@Composable
fun SonicArtwork(
    server: ServerProfileEntity?,
    coverArtId: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    sizePx: Int = 512
) {
    val shape = RoundedCornerShape(cornerRadius)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bucketSize = if (sizePx <= 320) 300 else 600
    val cacheKey = remember(server?.id, coverArtId, bucketSize) {
        if (server != null && !coverArtId.isNullOrBlank()) {
            "cover_${server.id}_${coverArtId}_$bucketSize"
        } else null
    }
    val altBucketSize = if (bucketSize == 600) 300 else 600
    val altCacheKey = remember(server?.id, coverArtId, altBucketSize) {
        if (server != null && !coverArtId.isNullOrBlank()) {
            "cover_${server.id}_${coverArtId}_$altBucketSize"
        } else null
    }

    // Synchronously probe Coil RAM cache on Frame 0 so cached covers render immediately with zero blank flash
    val exactCachedBitmap = remember(cacheKey) {
        cacheKey?.let { context.imageLoader.memoryCache?.get(MemoryCache.Key(it))?.bitmap }
    }
    val fallbackCachedBitmap = remember(cacheKey, altCacheKey) {
        exactCachedBitmap ?: altCacheKey?.let { context.imageLoader.memoryCache?.get(MemoryCache.Key(it))?.bitmap }
    }

    val imageRequest = remember(server?.id, server?.baseUrl, coverArtId, bucketSize) {
        if (server != null && !server.isDemo && !coverArtId.isNullOrBlank()) {
            val url = SubsonicAuth.buildCoverArtUrl(server, coverArtId, bucketSize)
            if (url != null) {
                ImageRequest.Builder(context)
                    .data(url)
                    .size(bucketSize)
                    .memoryCacheKey(cacheKey)
                    .diskCacheKey(cacheKey)
                    .placeholderMemoryCacheKey(altCacheKey)
                    .error(R.drawable.img_vault_artwork_placeholder_1797991309561)
                    .fallback(R.drawable.img_vault_artwork_placeholder_1797991309561)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .allowHardware(false)
                    .crossfade(false)
                    .build()
            } else null
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        if (exactCachedBitmap != null && !exactCachedBitmap.isRecycled) {
            val imgBitmap = remember(exactCachedBitmap) { exactCachedBitmap.asImageBitmap() }
            Image(
                bitmap = imgBitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            androidx.compose.runtime.LaunchedEffect(server?.id, coverArtId) {
                val srvId = server?.id
                if (CoverColorCache.getOrNull(srvId, coverArtId) == null) {
                    CoverColorCache.extractAndStore(
                        srvId,
                        coverArtId,
                        android.graphics.drawable.BitmapDrawable(context.resources, exactCachedBitmap)
                    )
                }
            }
        } else if (imageRequest != null) {
            // If alternate resolution (300/600) is already in RAM, paint it synchronously underneath to avoid any grey flash
            if (fallbackCachedBitmap != null && !fallbackCachedBitmap.isRecycled) {
                val fallbackImg = remember(fallbackCachedBitmap) { fallbackCachedBitmap.asImageBitmap() }
                Image(
                    bitmap = fallbackImg,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onSuccess = { result ->
                    val srvId = server?.id
                    if (CoverColorCache.getOrNull(srvId, coverArtId) == null) {
                        scope.launch {
                            CoverColorCache.extractAndStore(srvId, coverArtId, result.result.drawable)
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else if (coverArtId != null && coverArtId.startsWith("demo_")) {
            EditorialVinylFallback(coverArtId = coverArtId)
        } else {
            Image(
                painter = painterResource(id = R.drawable.img_vault_artwork_placeholder_1797991309561),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun EditorialVinylFallback(coverArtId: String?) {
    val accent = resolveCoverAccentColor(coverArtId)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.85f),
                        Color(0xFF141822)
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val maxRadius = size.minDimension * 0.44f
            for (i in 1..5) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f + i * 0.015f),
                    radius = maxRadius * (i / 5f),
                    center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = size.minDimension * 0.012f)
                )
            }
            drawCircle(
                color = accent,
                radius = size.minDimension * 0.13f,
                center = center
            )
            drawCircle(
                color = Color(0xFF0D0F14),
                radius = size.minDimension * 0.04f,
                center = center
            )
        }
    }
}

@Composable
fun ServerStatusPill(
    server: ServerProfileEntity?,
    syncStatus: SyncStatus,
    offlineOnly: Boolean,
    pendingCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSyncing = syncStatus is SyncStatus.Syncing
    val dotColor by animateColorAsState(
        targetValue = when {
            offlineOnly -> MaterialTheme.colorScheme.secondary
            isSyncing -> MaterialTheme.colorScheme.primary
            server == null -> MaterialTheme.colorScheme.outline
            else -> SyncOnlineGreen
        },
        label = "server_dot"
    )

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = modifier.testTag("server_switcher_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = server?.name ?: "未连接服务器",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (offlineOnly) {
                Icon(
                    imageVector = Icons.Default.CloudOff,
                    contentDescription = stringResource(R.string.offline_mode),
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(14.dp)
                )
            } else if (pendingCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "$pendingCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun TrackRowItem(
    track: TrackEntity,
    server: ServerProfileEntity?,
    isCurrentPlaying: Boolean,
    showCover: Boolean = true,
    onClick: () -> Unit,
    onToggleStar: () -> Unit,
    onDownloadClick: () -> Unit,
    onRemoveDownloadClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAppendToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    extraMenuAction: Pair<String, () -> Unit>? = null,
    modifier: Modifier = Modifier
) {
    val dlState = DownloadState.fromValue(track.downloadState)
    val scope = rememberCoroutineScope()
    val actionCount = if (extraMenuAction != null) 3 else 2
    val revealWidthDp = (actionCount * 52).dp
    val revealWidthPx = with(LocalDensity.current) { revealWidthDp.toPx() }
    val offsetX = remember(track.id) { Animatable(0f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .testTag("track_row_${track.id}")
    ) {
        // Left-swipe revealed icon action tray (anchored to trailing edge)
        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .height(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    onPlayNext()
                    scope.launch { offsetX.animateTo(0f, spring()) }
                },
                modifier = Modifier
                    .width(52.dp)
                    .fillMaxHeight()
                    .testTag("swipe_play_next_${track.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.QueueMusic,
                    contentDescription = "下一首播放",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }

            IconButton(
                onClick = {
                    onAddToPlaylist()
                    scope.launch { offsetX.animateTo(0f, spring()) }
                },
                modifier = Modifier
                    .width(52.dp)
                    .fillMaxHeight()
                    .testTag("swipe_add_playlist_${track.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.PlaylistAdd,
                    contentDescription = "添加到歌单",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            if (extraMenuAction != null) {
                IconButton(
                    onClick = {
                        extraMenuAction.second()
                        scope.launch { offsetX.animateTo(0f, spring()) }
                    },
                    modifier = Modifier
                        .width(52.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .testTag("swipe_extra_${track.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = extraMenuAction.first,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Foreground track row (slides left on horizontal swipe)
        Surface(
            onClick = {
                if (offsetX.value < -10f) {
                    scope.launch { offsetX.animateTo(0f, spring()) }
                } else {
                    onClick()
                }
            },
            color = if (isCurrentPlaying) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.background
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(revealWidthPx) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            val target = (offsetX.value + dragAmount).coerceIn(-revealWidthPx, 0f)
                            if (offsetX.value < 0f || dragAmount < 0f) {
                                change.consume()
                                scope.launch { offsetX.snapTo(target) }
                            }
                        },
                        onDragEnd = {
                            scope.launch {
                                val target = if (offsetX.value < -revealWidthPx * 0.35f) -revealWidthPx else 0f
                                offsetX.animateTo(target, spring())
                            }
                        },
                        onDragCancel = {
                            scope.launch { offsetX.animateTo(0f, spring()) }
                        }
                    )
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showCover) {
                    Box(modifier = Modifier.size(48.dp)) {
                        SonicArtwork(
                            server = server,
                            coverArtId = track.coverArtId,
                            contentDescription = track.title,
                            cornerRadius = 10.dp,
                            sizePx = 180,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (isCurrentPlaying) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black.copy(alpha = 0.5f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = stringResource(R.string.now_playing),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier.width(34.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCurrentPlaying) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = stringResource(R.string.now_playing),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text(
                                text = if (track.trackNumber > 0) "%02d".format(track.trackNumber) else "•",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isCurrentPlaying) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isCurrentPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (dlState == DownloadState.DOWNLOADED) {
                            Icon(
                                imageVector = Icons.Default.DownloadForOffline,
                                contentDescription = stringResource(R.string.offline_ready),
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(13.dp)
                            )
                        } else if (dlState == DownloadState.DOWNLOADING) {
                            CircularProgressIndicator(
                                progress = { track.downloadProgress.coerceIn(0.05f, 1f) },
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = buildString {
                                append(track.artistName.ifBlank { "未知艺人" })
                                if (track.suffix != null) {
                                    append(" · ")
                                    append(track.suffix.uppercase())
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = formatDurationSec(track.durationSec),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onToggleStar,
                    modifier = Modifier.testTag("star_track_${track.id}")
                ) {
                    Icon(
                        imageVector = if (track.isStarred) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = stringResource(R.string.cd_toggle_favorite),
                        tint = if (track.isStarred) HeartFavoriteRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FloatingMiniPlayer(
    track: TrackEntity,
    server: ServerProfileEntity?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit = {},
    onSwipeUpDragDelta: (Float) -> Unit = {},
    onSwipeUpDragEnd: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val progress = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val coverAccent = rememberCoverAccentColor(server = server, coverArtId = track.coverArtId)
    val isDark = MaterialTheme.colorScheme.background.red < 0.25f
    val accentIconColor = remember(coverAccent, isDark) { coverAccent.forThemeContrast(isDark) }
    val fillTint = if (isDark) {
        coverAccent.copy(alpha = 0.34f)
    } else {
        coverAccent.copy(alpha = 0.22f)
    }
    val baseCardColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
    } else {
        Color.White.copy(alpha = 0.94f)
    }
    val barHeight = 60.dp
    val density = LocalDensity.current
    val maxSwipeShiftPx = with(density) { 120.dp.toPx() }
    val swipeTriggerPx = with(density) { 54.dp.toPx() }

    val scope = rememberCoroutineScope()
    val horizontalOffset = remember { Animatable(0f) }

    val latestDragDelta by rememberUpdatedState(onSwipeUpDragDelta)
    val latestDragEnd by rememberUpdatedState(onSwipeUpDragEnd)
    val latestSkipNext by rememberUpdatedState(onSkipNext)
    val latestSkipPrev by rememberUpdatedState(onSkipPrevious)

    Surface(
        onClick = onOpenNowPlaying,
        shape = RoundedCornerShape(16.dp),
        color = baseCardColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .height(barHeight)
            .pointerInput(maxSwipeShiftPx, swipeTriggerPx) {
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
                                latestDragEnd()
                            } else if (lockedAxis == 1) {
                                val currentX = horizontalOffset.value
                                scope.launch {
                                    when {
                                        currentX < -swipeTriggerPx || (lastDx < -14f && currentX < -18f) -> {
                                            horizontalOffset.animateTo(-maxSwipeShiftPx, tween(130))
                                            latestSkipNext()
                                            horizontalOffset.snapTo(maxSwipeShiftPx * 0.7f)
                                            horizontalOffset.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 420f))
                                        }
                                        currentX > swipeTriggerPx || (lastDx > 14f && currentX > 18f) -> {
                                            horizontalOffset.animateTo(maxSwipeShiftPx, tween(130))
                                            latestSkipPrev()
                                            horizontalOffset.snapTo(-maxSwipeShiftPx * 0.7f)
                                            horizontalOffset.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 420f))
                                        }
                                        else -> {
                                            horizontalOffset.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 460f))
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
                                    scope.launch {
                                        horizontalOffset.snapTo(accX.coerceIn(-maxSwipeShiftPx, maxSwipeShiftPx))
                                    }
                                } else if (accY < 0f) {
                                    lockedAxis = 2
                                    change.consume()
                                    latestDragDelta(accY)
                                }
                            }
                        } else if (lockedAxis == 1) {
                            if (delta.x != 0f) {
                                change.consume()
                                lastDx = delta.x
                                scope.launch {
                                    val next = (horizontalOffset.value + delta.x).coerceIn(-maxSwipeShiftPx, maxSwipeShiftPx)
                                    horizontalOffset.snapTo(next)
                                }
                            }
                        } else if (lockedAxis == 2) {
                            if (delta.y != 0f) {
                                change.consume()
                                latestDragDelta(delta.y)
                            }
                        }
                    }
                }
            }
            .testTag("floating_mini_player")
    ) {
        val swipeFraction = (kotlin.math.abs(horizontalOffset.value) / maxSwipeShiftPx).coerceIn(0f, 1f)

        Box(modifier = Modifier.fillMaxSize()) {
            // Full-height cover-colored progress fill across the entire bar (reference design)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val coverPx = barHeight.toPx()
                val fillRight = (coverPx + (size.width - coverPx) * progress).coerceIn(coverPx, size.width)
                val corner = 16.dp.toPx()
                drawRoundRect(
                    color = fillTint,
                    topLeft = Offset.Zero,
                    size = androidx.compose.ui.geometry.Size(width = fillRight, height = size.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner, corner)
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Full-bleed flush album cover + track info shift horizontally during left/right track swipe
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp))
                        .graphicsLayer {
                            translationX = horizontalOffset.value
                            alpha = 1f - swipeFraction * 0.45f
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SonicArtwork(
                        server = server,
                        coverArtId = track.coverArtId,
                        contentDescription = track.title,
                        cornerRadius = 0.dp,
                        sizePx = 200,
                        modifier = Modifier.size(barHeight)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (track.downloadState == DownloadState.DOWNLOADED.value) {
                                Icon(
                                    imageVector = Icons.Default.CloudDone,
                                    contentDescription = stringResource(R.string.offline_ready),
                                    tint = accentIconColor,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Text(
                                text = track.artistName.ifBlank { track.albumName },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.testTag("mini_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = accentIconColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.testTag("mini_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
        }
    }
}

fun formatDurationSec(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%d:%02d".format(mins, secs)
}

fun formatDurationMs(ms: Long): String = formatDurationSec((ms / 1000L).toInt())

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> "%.2f GB".format(gb)
        mb >= 1.0 -> "%.1f MB".format(mb)
        else -> "%.0f KB".format(kb)
    }
}
