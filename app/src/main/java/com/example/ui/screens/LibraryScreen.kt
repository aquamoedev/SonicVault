package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AlbumEntity
import com.example.data.local.ArtistEntity
import com.example.data.local.ServerProfileEntity
import com.example.data.local.TrackEntity
import com.example.data.model.AlbumSortOrder
import com.example.data.model.SyncStatus
import com.example.data.model.ThemeMode
import com.example.ui.components.SonicArtwork
import com.example.ui.components.TrackRowItem
import com.example.ui.components.formatBytes
import com.example.ui.theme.HeartFavoriteRed

enum class LibraryFilter(val label: String) {
    ALBUMS("全部专辑"),
    ARTISTS("艺人"),
    STARRED("红心收藏"),
    OFFLINE("已离线")
}

@Composable
fun LibraryScreen(
    activeServer: ServerProfileEntity?,
    syncStatus: SyncStatus,
    offlineOnly: Boolean,
    pendingSyncCount: Int,
    themeMode: ThemeMode,
    recentAlbums: List<AlbumEntity>,
    albums: List<AlbumEntity>,
    artists: List<ArtistEntity>,
    starredAlbums: List<AlbumEntity>,
    starredTracks: List<TrackEntity>,
    offlineTracks: List<TrackEntity>,
    offlineBytes: Long,
    currentPlayingTrackId: String?,
    albumGridColumns: Int = 2,
    onSetAlbumGridColumns: (Int) -> Unit = {},
    albumSortOrder: AlbumSortOrder = AlbumSortOrder.NAME,
    onSetAlbumSortOrder: (AlbumSortOrder) -> Unit = {},
    scrollToTopTrigger: Int = 0,
    onOpenServerSwitcher: () -> Unit,
    onAddServer: () -> Unit,
    onEnableDemo: () -> Unit,
    onSyncNow: () -> Unit,
    onQuickToggleTheme: () -> Unit,
    onAlbumClick: (AlbumEntity) -> Unit,
    onArtistClick: (ArtistEntity) -> Unit,
    onPlayTracks: (List<TrackEntity>, Int) -> Unit,
    onToggleTrackStar: (TrackEntity) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    onRemoveDownload: (TrackEntity) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAppendToQueue: (TrackEntity) -> Unit,
    onAddTrackToPlaylist: (TrackEntity) -> Unit,
    contentBottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    var selectedFilter by rememberSaveable { mutableStateOf(LibraryFilter.ALBUMS) }
    val listState = rememberLazyListState()

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            if (listState.firstVisibleItemIndex > 12) {
                listState.scrollToItem(10)
            }
            listState.animateScrollToItem(0)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Spacer(modifier = Modifier.height(6.dp))

        // Sync Banner
        AnimatedVisibility(visible = syncStatus is SyncStatus.Syncing || syncStatus is SyncStatus.Error) {
            when (syncStatus) {
                is SyncStatus.Syncing -> {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Text(
                            text = syncStatus.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().clip(CircleShape),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
                is SyncStatus.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = syncStatus.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onSyncNow) {
                                Text("重试")
                            }
                        }
                    }
                }
                else -> Unit
            }
        }

        if (activeServer == null) {
            ConnectServerOnboarding(
                onAddServer = onAddServer,
                onEnableDemo = onEnableDemo,
                modifier = Modifier.fillMaxSize()
            )
            return
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = contentBottomPadding + 24.dp)
        ) {
            // Hero Editorial Brand Line
            item(key = "header") {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                    Text(
                        text = "SonicVault",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${albums.size} 张专辑 · ${artists.size} 位艺人 · 已离线 ${offlineTracks.size} 首",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Recently Played / Added horizontal album rail
            if (recentAlbums.isNotEmpty() || albums.isNotEmpty()) {
                val railAlbums = recentAlbums.ifEmpty { albums.take(8) }
                item(key = "recent_rail") {
                    Column(modifier = Modifier.padding(top = 16.dp)) {
                        Text(
                            text = "最近同步与常听",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(railAlbums, key = { "recent_${it.id}" }) { album ->
                                AlbumHeroCard(
                                    album = album,
                                    server = activeServer,
                                    onClick = { onAlbumClick(album) },
                                    modifier = Modifier.width(148.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Filter Chips Row
            item(key = "filter_chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(LibraryFilter.entries) { filter ->
                        val selected = selectedFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { selectedFilter = filter },
                            label = {
                                Text(
                                    text = when (filter) {
                                        LibraryFilter.OFFLINE -> "${filter.label} (${offlineTracks.size})"
                                        LibraryFilter.STARRED -> "${filter.label} (${starredTracks.size})"
                                        else -> filter.label
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = CircleShape,
                            modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            // Dynamic Filter Body
            when (selectedFilter) {
                LibraryFilter.ALBUMS -> {
                    if (albums.isEmpty()) {
                        item(key = "empty_albums") {
                            EmptyLibraryCard(
                                title = "曲库尚未同步专辑",
                                subtitle = "点击下方按钮从 Subsonic 服务器同步您的全部曲库元数据。",
                                actionLabel = "立即同步",
                                onAction = onSyncNow
                            )
                        }
                    } else {
                        val cols = albumGridColumns.coerceIn(2, 4)
                        val rowSpacing = when (cols) {
                            2 -> 14.dp
                            3 -> 10.dp
                            else -> 8.dp
                        }
                        val rowHPadding = when (cols) {
                            2 -> 20.dp
                            3 -> 16.dp
                            else -> 14.dp
                        }
                        val rowVPadding = when (cols) {
                            2 -> 7.dp
                            3 -> 5.dp
                            else -> 4.dp
                        }

                        item(key = "albums_size_bar") {
                            var sortMenuExpanded by remember { mutableStateOf(false) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 12.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box {
                                    Surface(
                                        onClick = { sortMenuExpanded = true },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("album_sort_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                                contentDescription = "专辑排序",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = albumSortOrder.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Icon(
                                                imageVector = Icons.Default.ArrowDropDown,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = sortMenuExpanded,
                                        onDismissRequest = { sortMenuExpanded = false }
                                    ) {
                                        AlbumSortOrder.entries.forEach { order ->
                                            val isSelected = order == albumSortOrder
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = order.label,
                                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                        color = if (isSelected) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurface
                                                        }
                                                    )
                                                },
                                                trailingIcon = if (isSelected) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = "已选中",
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                } else null,
                                                onClick = {
                                                    onSetAlbumSortOrder(order)
                                                    sortMenuExpanded = false
                                                },
                                                modifier = Modifier.testTag("album_sort_${order.key}")
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val sizeOptions = listOf(
                                        Triple(2, Icons.Default.GridView, "大卡片（2列）"),
                                        Triple(3, Icons.Default.ViewModule, "中卡片（3列）"),
                                        Triple(4, Icons.Default.Apps, "小卡片（4列）")
                                    )
                                    sizeOptions.forEach { (colCount, icon, desc) ->
                                        val isSelected = cols == colCount
                                        IconButton(
                                            onClick = { onSetAlbumGridColumns(colCount) },
                                            modifier = Modifier.testTag("album_size_${colCount}_cols")
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(
                                                        if (isSelected) {
                                                            MaterialTheme.colorScheme.primaryContainer
                                                        } else {
                                                            androidx.compose.ui.graphics.Color.Transparent
                                                        }
                                                    )
                                            ) {
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = desc,
                                                    tint = if (isSelected) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val rows = albums.chunked(cols)
                        itemsIndexed(
                            rows,
                            key = { idx, row -> "album_row_${albumSortOrder.key}_${cols}_${row.first().id}_$idx" }
                        ) { _, rowAlbums ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = rowHPadding, vertical = rowVPadding),
                                horizontalArrangement = Arrangement.spacedBy(rowSpacing)
                            ) {
                                for (album in rowAlbums) {
                                    AlbumGridCard(
                                        album = album,
                                        server = activeServer,
                                        columns = cols,
                                        onClick = { onAlbumClick(album) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(cols - rowAlbums.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                LibraryFilter.ARTISTS -> {
                    if (artists.isEmpty()) {
                        item(key = "empty_artists") {
                            EmptyLibraryCard(
                                title = "暂无艺人数据",
                                subtitle = "同步服务器后将按字母序呈现全部艺人目录。",
                                actionLabel = "同步艺人",
                                onAction = onSyncNow
                            )
                        }
                    } else {
                        items(artists, key = { "artist_${it.id}" }) { artist ->
                            ArtistRowCard(
                                artist = artist,
                                server = activeServer,
                                onClick = { onArtistClick(artist) },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                LibraryFilter.STARRED -> {
                    if (starredAlbums.isNotEmpty()) {
                        item(key = "starred_albums_header") {
                            Text(
                                text = "红心专辑 (${starredAlbums.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(starredAlbums, key = { "star_al_${it.id}" }) { album ->
                                    AlbumHeroCard(
                                        album = album,
                                        server = activeServer,
                                        onClick = { onAlbumClick(album) },
                                        modifier = Modifier.width(136.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (starredTracks.isEmpty() && starredAlbums.isEmpty()) {
                        item(key = "empty_starred") {
                            EmptyLibraryCard(
                                title = "还没有红心收藏",
                                subtitle = "点击任意曲目或专辑的红心图标，收藏状态会自动双向同步至 Subsonic 服务器。",
                                actionLabel = "同步云端收藏",
                                onAction = onSyncNow
                            )
                        }
                    } else if (starredTracks.isNotEmpty()) {
                        item(key = "starred_tracks_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "红心单曲 (${starredTracks.size})",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                FilledTonalButton(onClick = { onPlayTracks(starredTracks, 0) }) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("播放全部")
                                }
                            }
                        }
                        itemsIndexed(starredTracks, key = { _, t -> "star_tr_${t.id}" }) { index, track ->
                            TrackRowItem(
                                track = track,
                                server = activeServer,
                                isCurrentPlaying = track.id == currentPlayingTrackId,
                                onClick = { onPlayTracks(starredTracks, index) },
                                onToggleStar = { onToggleTrackStar(track) },
                                onDownloadClick = { onDownloadTrack(track) },
                                onRemoveDownloadClick = { onRemoveDownload(track) },
                                onPlayNext = { onPlayNext(track) },
                                onAppendToQueue = { onAppendToQueue(track) },
                                onAddToPlaylist = { onAddTrackToPlaylist(track) },
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                }

                LibraryFilter.OFFLINE -> {
                    item(key = "offline_banner") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                    Column {
                                        Text(
                                            text = "本地离线缓存 · ${formatBytes(offlineBytes)}",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "播放时自动优先解码本地文件，零流量消耗",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (offlineTracks.isNotEmpty()) {
                                    IconButton(onClick = { onPlayTracks(offlineTracks, 0) }) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "播放离线曲目",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (offlineTracks.isEmpty()) {
                        item(key = "empty_offline") {
                            EmptyLibraryCard(
                                title = "暂无离线缓存曲目",
                                subtitle = "红心收藏与播放过的曲目会自动缓存至本地，可在设置中调整自动缓存上限。",
                                actionLabel = "查看全部专辑",
                                onAction = { selectedFilter = LibraryFilter.ALBUMS }
                            )
                        }
                    } else {
                        itemsIndexed(offlineTracks, key = { _, t -> "off_${t.id}" }) { index, track ->
                            TrackRowItem(
                                track = track,
                                server = activeServer,
                                isCurrentPlaying = track.id == currentPlayingTrackId,
                                onClick = { onPlayTracks(offlineTracks, index) },
                                onToggleStar = { onToggleTrackStar(track) },
                                onDownloadClick = { onDownloadTrack(track) },
                                onRemoveDownloadClick = { onRemoveDownload(track) },
                                onPlayNext = { onPlayNext(track) },
                                onAppendToQueue = { onAppendToQueue(track) },
                                onAddToPlaylist = { onAddTrackToPlaylist(track) },
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectServerOnboarding(
    onAddServer: () -> Unit,
    onEnableDemo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                shadowElevation = 10.dp,
                modifier = Modifier.size(128.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_vault_artwork_placeholder_1797991309561),
                    contentDescription = "SonicVault",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Text(
                text = "欢迎来到 SonicVault",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.connect_server_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onAddServer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("onboarding_add_server_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("连接 Subsonic 服务器", style = MaterialTheme.typography.labelLarge)
            }
            FilledTonalButton(
                onClick = onEnableDemo,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("onboarding_demo_button")
            ) {
                Text("先体验示例曲库（含同步歌词与离线播放）", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun AlbumHeroCard(
    album: AlbumEntity,
    server: ServerProfileEntity?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier.testTag("album_card_${album.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                SonicArtwork(
                    server = server,
                    coverArtId = album.coverArtId,
                    contentDescription = album.name,
                    cornerRadius = 12.dp,
                    modifier = Modifier.fillMaxSize()
                )
                if (album.isStarred) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "已收藏",
                            tint = HeartFavoriteRed,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(14.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = album.artistName.ifBlank { "未知艺人" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AlbumGridCard(
    album: AlbumEntity,
    server: ServerProfileEntity?,
    columns: Int = 2,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (columns <= 2) {
        AlbumHeroCard(album = album, server = server, onClick = onClick, modifier = modifier)
        return
    }
    val cardCorner = if (columns == 3) 14.dp else 10.dp
    val innerPad = if (columns == 3) 7.dp else 5.dp
    val artCorner = if (columns == 3) 10.dp else 7.dp
    val artPx = if (columns == 3) 300 else 220

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(cardCorner),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier.testTag("album_card_${album.id}")
    ) {
        Column(modifier = Modifier.padding(innerPad)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                SonicArtwork(
                    server = server,
                    coverArtId = album.coverArtId,
                    contentDescription = album.name,
                    cornerRadius = artCorner,
                    sizePx = artPx,
                    modifier = Modifier.fillMaxSize()
                )
                if (album.isStarred && columns == 3) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "已收藏",
                            tint = HeartFavoriteRed,
                            modifier = Modifier
                                .padding(3.dp)
                                .size(11.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(if (columns == 3) 6.dp else 4.dp))
            Text(
                text = album.name,
                style = if (columns == 3) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (columns == 3) {
                Text(
                    text = album.artistName.ifBlank { "未知艺人" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ArtistRowCard(
    artist: ArtistEntity,
    server: ServerProfileEntity?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("artist_row_${artist.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SonicArtwork(
                server = server,
                coverArtId = artist.coverArtId,
                contentDescription = artist.name,
                cornerRadius = 26.dp,
                sizePx = 180,
                modifier = Modifier.size(52.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${artist.albumCount} 张专辑",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (artist.isStarred) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = "已收藏艺人",
                    tint = HeartFavoriteRed,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            FilledTonalButton(onClick = onAction) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(actionLabel)
            }
        }
    }
}
