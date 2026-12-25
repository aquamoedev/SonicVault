package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AlbumEntity
import com.example.data.local.ArtistEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.ServerProfileEntity
import com.example.data.local.TrackEntity
import com.example.ui.components.SonicArtwork
import com.example.ui.components.TrackRowItem
import com.example.ui.components.formatDurationSec
import com.example.ui.components.resolveCoverAccentColor
import com.example.ui.theme.HeartFavoriteRed

@Composable
fun AlbumDetailScreen(
    albumId: String,
    album: AlbumEntity?,
    tracks: List<TrackEntity>,
    isLoadingTracks: Boolean = false,
    loadError: String? = null,
    server: ServerProfileEntity?,
    currentPlayingTrackId: String?,
    onBack: () -> Unit,
    onRefreshAlbum: () -> Unit,
    onArtistClick: (() -> Unit)? = null,
    onToggleAlbumStar: (AlbumEntity) -> Unit,
    onPlayTracks: (List<TrackEntity>, Int) -> Unit,
    onDownloadAlbum: (List<TrackEntity>, String) -> Unit,
    onToggleTrackStar: (TrackEntity) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    onRemoveDownload: (TrackEntity) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAppendToQueue: (TrackEntity) -> Unit,
    onAddTrackToPlaylist: (TrackEntity) -> Unit,
    contentBottomPadding: Dp
) {
    LaunchedEffect(server?.id, albumId) {
        onRefreshAlbum()
    }

    val accent = resolveCoverAccentColor(album?.coverArtId)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = contentBottomPadding + 28.dp)
    ) {
        item(key = "album_header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.24f),
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("album_back_button")) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }
                        if (album != null) {
                            IconButton(
                                onClick = { onToggleAlbumStar(album) },
                                modifier = Modifier.testTag("star_album_button")
                            ) {
                                Icon(
                                    imageVector = if (album.isStarred) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = stringResource(R.string.cd_toggle_favorite),
                                    tint = if (album.isStarred) HeartFavoriteRed else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SonicArtwork(
                            server = server,
                            coverArtId = album?.coverArtId,
                            contentDescription = album?.name,
                            cornerRadius = 18.dp,
                            modifier = Modifier.size(136.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = album?.name ?: "专辑详情",
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val artistLabel = album?.artistName.orEmpty().ifBlank { "未知艺人" }
                            if (onArtistClick != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onArtistClick)
                                        .padding(vertical = 2.dp)
                                        .testTag("album_artist_button")
                                ) {
                                    Text(
                                        text = artistLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "查看艺人详情",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = artistLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = buildString {
                                    album?.year?.let { append("$it · ") }
                                    album?.genre?.takeIf { it.isNotBlank() }?.let { append("$it · ") }
                                    append("${tracks.size.coerceAtLeast(album?.songCount ?: 0)} 首")
                                    val dur = tracks.sumOf { it.durationSec }.takeIf { it > 0 } ?: (album?.durationSec ?: 0)
                                    if (dur > 0) append(" · ${formatDurationSec(dur)}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { if (tracks.isNotEmpty()) onPlayTracks(tracks, 0) },
                            enabled = tracks.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("album_play_all_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("播放全部")
                        }
                        FilledTonalButton(
                            onClick = { if (tracks.isNotEmpty()) onPlayTracks(tracks.shuffled(), 0) },
                            enabled = tracks.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.Shuffle, contentDescription = "随机播放")
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }

        if (tracks.isEmpty()) {
            item(key = "album_tracks_status") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when {
                        isLoadingTracks -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 2.5.dp
                            )
                            Text(
                                text = "正在加载专辑曲目…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        !loadError.isNullOrBlank() -> {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "加载专辑曲目失败：$loadError",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            OutlinedButton(
                                onClick = onRefreshAlbum,
                                modifier = Modifier.testTag("album_retry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("重新加载")
                            }
                        }
                        else -> {
                            Text(
                                text = "该专辑暂无曲目",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onRefreshAlbum,
                                modifier = Modifier.testTag("album_retry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("重新加载")
                            }
                        }
                    }
                }
            }
        } else {
            itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                TrackRowItem(
                    track = track,
                    server = server,
                    isCurrentPlaying = track.id == currentPlayingTrackId,
                    showCover = false,
                    onClick = { onPlayTracks(tracks, index) },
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

@Composable
fun ArtistDetailScreen(
    artistId: String = "",
    artist: ArtistEntity?,
    albums: List<AlbumEntity>,
    server: ServerProfileEntity?,
    onBack: () -> Unit,
    onRefreshArtist: () -> Unit = {},
    onAlbumClick: (AlbumEntity) -> Unit,
    contentBottomPadding: Dp
) {
    LaunchedEffect(server?.id, artistId) {
        if (artistId.isNotBlank()) {
            onRefreshArtist()
        }
    }

    val displayName = artist?.name?.takeIf { it.isNotBlank() }
        ?: albums.firstOrNull { it.artistName.isNotBlank() }?.artistName
        ?: "艺人详情"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = contentBottomPadding + 28.dp)
    ) {
        item(key = "artist_header") {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("artist_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SonicArtwork(
                        server = server,
                        coverArtId = artist?.coverArtId ?: albums.firstOrNull()?.coverArtId,
                        contentDescription = displayName,
                        cornerRadius = 40.dp,
                        modifier = Modifier.size(80.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "${albums.size} 张同步专辑",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        val rows = albums.chunked(2)
        itemsIndexed(rows, key = { i, _ -> "artist_al_row_$i" }) { _, pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                for (al in pair) {
                    AlbumGridCard(
                        album = al,
                        server = server,
                        onClick = { onAlbumClick(al) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun PlaylistDetailScreen(
    playlist: PlaylistEntity?,
    tracks: List<TrackEntity>,
    server: ServerProfileEntity?,
    currentPlayingTrackId: String?,
    onBack: () -> Unit,
    onRefreshPlaylist: () -> Unit,
    onPlayTracks: (List<TrackEntity>, Int) -> Unit,
    onDownloadPlaylist: (List<TrackEntity>, String) -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit,
    onRemoveFromPlaylist: (Int) -> Unit,
    onToggleTrackStar: (TrackEntity) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    onRemoveDownload: (TrackEntity) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAppendToQueue: (TrackEntity) -> Unit,
    onAddTrackToPlaylist: (TrackEntity) -> Unit,
    contentBottomPadding: Dp
) {
    LaunchedEffect(playlist?.id) {
        onRefreshPlaylist()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = contentBottomPadding + 28.dp)
    ) {
        item(key = "pl_header") {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("playlist_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                    if (playlist != null) {
                        IconButton(
                            onClick = {
                                onDeletePlaylist(playlist)
                                onBack()
                            },
                            modifier = Modifier.testTag("delete_playlist_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "删除歌单",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SonicArtwork(
                        server = server,
                        coverArtId = playlist?.coverArtId ?: tracks.firstOrNull()?.coverArtId,
                        contentDescription = playlist?.name,
                        cornerRadius = 18.dp,
                        modifier = Modifier.size(112.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playlist?.name ?: "歌单",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!playlist?.comment.isNullOrBlank()) {
                            Text(
                                text = playlist!!.comment,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${tracks.size} 首曲目 · ${formatDurationSec(tracks.sumOf { it.durationSec })}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { if (tracks.isNotEmpty()) onPlayTracks(tracks, 0) },
                        enabled = tracks.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("播放歌单")
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        if (tracks.isEmpty()) {
            item(key = "pl_empty") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Text(
                        text = "此歌单暂无曲目，可在任意曲目菜单中选择“添加到歌单”。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            itemsIndexed(tracks, key = { idx, t -> "${t.id}_$idx" }) { index, track ->
                TrackRowItem(
                    track = track,
                    server = server,
                    isCurrentPlaying = track.id == currentPlayingTrackId,
                    onClick = { onPlayTracks(tracks, index) },
                    onToggleStar = { onToggleTrackStar(track) },
                    onDownloadClick = { onDownloadTrack(track) },
                    onRemoveDownloadClick = { onRemoveDownload(track) },
                    onPlayNext = { onPlayNext(track) },
                    onAppendToQueue = { onAppendToQueue(track) },
                    onAddToPlaylist = { onAddTrackToPlaylist(track) },
                    extraMenuAction = "从歌单移除" to { onRemoveFromPlaylist(index) },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}
