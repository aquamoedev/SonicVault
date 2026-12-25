package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.SonicVaultApp
import com.example.data.local.AlbumEntity
import com.example.data.local.ArtistEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.ServerProfileEntity
import com.example.data.local.TrackEntity
import com.example.data.model.AlbumSortOrder
import com.example.data.model.BluetoothLyricsMode
import com.example.data.model.CacheSizeLimit
import com.example.data.model.PingResult
import com.example.data.model.StreamBitrate
import com.example.data.model.SyncStatus
import com.example.data.model.ThemeMode
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.SubsonicRepository
import com.example.playback.OfflineDownloadManager
import com.example.playback.PlaybackController
import com.example.playback.PlaybackState
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val albums: List<AlbumEntity> = emptyList(),
    val artists: List<ArtistEntity> = emptyList(),
    val tracks: List<TrackEntity> = emptyList(),
    val isRemoteSearching: Boolean = false
)

data class AlbumLoadState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val hasLoaded: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SonicViewModel(
    private val repository: SubsonicRepository,
    private val prefs: UserPreferencesRepository,
    private val downloadManager: OfflineDownloadManager,
    val playbackController: PlaybackController
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = prefs.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.DARK)

    val offlineModeOnly: StateFlow<Boolean> = prefs.offlineModeOnly
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val streamBitrate: StateFlow<StreamBitrate> = prefs.streamBitrate
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StreamBitrate.ORIGINAL)

    val albumGridColumns: StateFlow<Int> = prefs.albumGridColumns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 2)

    val albumSortOrder: StateFlow<AlbumSortOrder> = prefs.albumSortOrder
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AlbumSortOrder.NAME)

    val autoCacheLimit: StateFlow<CacheSizeLimit> = prefs.autoCacheLimit
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CacheSizeLimit.GB_1)

    val bluetoothLyricsMode: StateFlow<BluetoothLyricsMode> = prefs.bluetoothLyricsMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BluetoothLyricsMode.BLUETOOTH_ONLY)

    val bluetoothLyricsOffsetMs: StateFlow<Int> = prefs.bluetoothLyricsOffsetMs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1000)

    val lyricsKeepScreenOn: StateFlow<Boolean> = prefs.lyricsKeepScreenOn
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val isBluetoothAudioConnected: StateFlow<Boolean> = playbackController.isBluetoothAudioConnected

    val allServers: StateFlow<List<ServerProfileEntity>> = repository.allServers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeServer: StateFlow<ServerProfileEntity?> = repository.activeServer
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val syncStatus: StateFlow<SyncStatus> = repository.syncStatus

    val pendingSyncCount: StateFlow<Int> = repository.pendingSyncCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val artists: StateFlow<List<ArtistEntity>> = repository.artists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albums: StateFlow<List<AlbumEntity>> = repository.albums
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentAlbums: StateFlow<List<AlbumEntity>> = repository.recentAlbums
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val starredAlbums: StateFlow<List<AlbumEntity>> = repository.starredAlbums
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val starredTracks: StateFlow<List<TrackEntity>> = repository.starredTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTracks: StateFlow<List<TrackEntity>> = repository.allTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sortedAlbums: StateFlow<List<AlbumEntity>> = combine(
        albums,
        allTracks,
        albumSortOrder
    ) { albumList, tracks, sortOrder ->
        val collator = Collator.getInstance(Locale.getDefault()).apply {
            strength = Collator.PRIMARY
        }
        when (sortOrder) {
            AlbumSortOrder.NAME -> albumList.sortedWith(
                Comparator { a, b ->
                    val nameCmp = collator.compare(a.name, b.name)
                    if (nameCmp != 0) nameCmp else collator.compare(a.artistName, b.artistName)
                }
            )
            AlbumSortOrder.DATE_ADDED -> albumList.sortedWith(
                Comparator { a, b ->
                    val aHas = a.createdAt.isNotBlank()
                    val bHas = b.createdAt.isNotBlank()
                    when {
                        aHas && bHas -> {
                            val cmp = b.createdAt.compareTo(a.createdAt)
                            if (cmp != 0) cmp else collator.compare(a.name, b.name)
                        }
                        aHas != bHas -> if (aHas) -1 else 1
                        else -> {
                            val yearCmp = (b.year ?: 0).compareTo(a.year ?: 0)
                            if (yearCmp != 0) yearCmp
                            else {
                                val syncCmp = a.syncedOrder.compareTo(b.syncedOrder)
                                if (syncCmp != 0) syncCmp else collator.compare(a.name, b.name)
                            }
                        }
                    }
                }
            )
            AlbumSortOrder.PLAY_COUNT -> {
                val trackPlayByAlbum = tracks
                    .filter { it.albumId.isNotBlank() }
                    .groupBy { it.albumId }
                    .mapValues { (_, list) -> list.sumOf { it.playCount } }
                albumList.sortedWith(
                    Comparator { a, b ->
                        val aPlays = maxOf(a.playCount, trackPlayByAlbum[a.id] ?: 0)
                        val bPlays = maxOf(b.playCount, trackPlayByAlbum[b.id] ?: 0)
                        val playCmp = bPlays.compareTo(aPlays)
                        if (playCmp != 0) playCmp
                        else {
                            val recentCmp = b.isRecent.compareTo(a.isRecent)
                            if (recentCmp != 0) recentCmp
                            else {
                                val createdCmp = b.createdAt.compareTo(a.createdAt)
                                if (createdCmp != 0) createdCmp else collator.compare(a.name, b.name)
                            }
                        }
                    }
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val offlineTracks: StateFlow<List<TrackEntity>> = repository.offlineTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val offlineBytes: StateFlow<Long> = repository.offlineBytes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val playlists: StateFlow<List<PlaylistEntity>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playbackState: StateFlow<PlaybackState> = playbackController.state

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _albumLoadStates = MutableStateFlow<Map<String, AlbumLoadState>>(emptyMap())
    val albumLoadStates: StateFlow<Map<String, AlbumLoadState>> = _albumLoadStates.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    private val _isRemoteSearching = MutableStateFlow(false)

    val searchState: StateFlow<SearchUiState> = combine(
        _searchQuery,
        activeServer,
        _isRemoteSearching
    ) { query, server, remoteSearching -> Triple(query, server, remoteSearching) }
        .flatMapLatest { (query, server, remoteSearching) ->
            val trimmed = query.trim()
            if (server == null || trimmed.isEmpty()) {
                flowOf(SearchUiState(query = query))
            } else {
                combine(
                    repository.searchAlbumsLocal(server.id, trimmed),
                    repository.searchArtistsLocal(server.id, trimmed),
                    repository.searchTracksLocal(server.id, trimmed)
                ) { al, ar, tr ->
                    SearchUiState(
                        query = query,
                        albums = al,
                        artists = ar,
                        tracks = tr,
                        isRemoteSearching = remoteSearching
                    )
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchUiState())

    init {
        viewModelScope.launch {
            _searchQuery.debounce(380L).collect { q ->
                if (q.trim().length >= 2) {
                    _isRemoteSearching.value = true
                    repository.searchRemoteAndCache(q)
                    _isRemoteSearching.value = false
                }
            }
        }
        // Automatically cache all starred tracks in background by default
        viewModelScope.launch {
            starredTracks.collect { tracks ->
                if (tracks.isNotEmpty()) {
                    downloadManager.cacheStarredTracks(tracks)
                }
            }
        }
    }

    fun updateSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    // ---- Detail observers ----
    fun observeAlbum(serverId: String, albumId: String): Flow<AlbumEntity?> =
        repository.observeAlbum(serverId, albumId)

    fun observeAlbumTracks(serverId: String, albumId: String): Flow<List<TrackEntity>> =
        repository.observeAlbumTracks(serverId, albumId)

    fun observeArtistAlbums(serverId: String, artistId: String): Flow<List<AlbumEntity>> =
        repository.observeArtistAlbums(serverId, artistId)

    fun observePlaylist(serverId: String, playlistId: String): Flow<PlaylistEntity?> =
        repository.observePlaylist(serverId, playlistId)

    fun observePlaylistTracks(serverId: String, playlistId: String): Flow<List<TrackEntity>> =
        repository.observePlaylistTracks(serverId, playlistId)

    fun loadAlbumTracksIfNeeded(albumId: String) {
        if (albumId.isBlank()) return
        viewModelScope.launch {
            val server = activeServer.value
            if (server == null) {
                _albumLoadStates.value = _albumLoadStates.value + (
                    albumId to AlbumLoadState(
                        isLoading = false,
                        errorMessage = "当前未选择服务器",
                        hasLoaded = true
                    )
                )
                return@launch
            }
            val prev = _albumLoadStates.value[albumId]
            _albumLoadStates.value = _albumLoadStates.value + (
                albumId to AlbumLoadState(
                    isLoading = true,
                    errorMessage = null,
                    hasLoaded = prev?.hasLoaded == true
                )
            )
            val result = repository.syncAlbumDetail(server, albumId)
            _albumLoadStates.value = _albumLoadStates.value + (
                albumId to AlbumLoadState(
                    isLoading = false,
                    errorMessage = result.exceptionOrNull()?.localizedMessage,
                    hasLoaded = true
                )
            )
        }
    }

    fun loadArtistDetailIfNeeded(artistId: String) {
        if (artistId.isBlank()) return
        viewModelScope.launch {
            val server = activeServer.value ?: return@launch
            repository.syncArtistDetail(server, artistId)
        }
    }

    fun loadPlaylistTracksIfNeeded(playlistId: String) {
        viewModelScope.launch {
            val server = activeServer.value ?: return@launch
            repository.syncPlaylistDetail(server, playlistId)
        }
    }

    // ---- Sync & Servers ----
    fun syncNow() {
        if (syncStatus.value is SyncStatus.Syncing) return
        viewModelScope.launch {
            val result = repository.syncActiveServer()
            result.onSuccess {
                val summary = (repository.syncStatus.value as? SyncStatus.Success)?.summary
                showToast(summary ?: "曲库同步完成")
            }.onFailure { err ->
                val errorText = (repository.syncStatus.value as? SyncStatus.Error)?.message
                    ?: err.localizedMessage
                    ?: "曲库同步失败，请检查网络连接"
                showToast(errorText)
            }
        }
    }

    suspend fun testServerConnection(
        url: String,
        username: String,
        password: String,
        useLegacyAuth: Boolean
    ): PingResult = repository.testConnection(url, username, password, useLegacyAuth)

    fun saveAndSyncServer(
        existingId: String?,
        name: String,
        url: String,
        username: String,
        password: String,
        useLegacyAuth: Boolean,
        onComplete: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.saveServer(existingId, name, url, username, password, useLegacyAuth, activate = true)
            res.onSuccess {
                onComplete(true, null)
                repository.syncActiveServer()
            }.onFailure { err ->
                onComplete(false, err.localizedMessage ?: "保存服务器失败")
            }
        }
    }

    fun switchServer(serverId: String) {
        viewModelScope.launch {
            repository.switchActiveServer(serverId)
            showToast("已切换曲库服务器")
            repository.syncActiveServer()
        }
    }

    fun deleteServer(serverId: String) {
        viewModelScope.launch {
            repository.deleteServer(serverId)
            showToast("已移除服务器及本地缓存")
        }
    }

    fun enableDemoMode() {
        viewModelScope.launch {
            repository.enableDemoMode()
            showToast("已开启 SonicVault 示例曲库")
        }
    }

    // ---- Preferences ----
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setAlbumGridColumns(columns: Int) {
        viewModelScope.launch { prefs.setAlbumGridColumns(columns) }
    }

    fun setAlbumSortOrder(order: AlbumSortOrder) {
        viewModelScope.launch { prefs.setAlbumSortOrder(order) }
    }

    fun setOfflineMode(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setOfflineModeOnly(enabled)
            showToast(if (enabled) "已开启离线模式，仅播放本地缓存" else "已恢复在线流式播放")
        }
    }

    fun setStreamBitrate(bitrate: StreamBitrate) {
        viewModelScope.launch {
            prefs.setStreamBitrate(bitrate)
            showToast("流式音质已设为：${bitrate.label}")
        }
    }

    fun setAutoCacheLimit(limit: CacheSizeLimit) {
        viewModelScope.launch {
            prefs.setAutoCacheLimit(limit)
            downloadManager.enforceAutoCacheLimit()
            showToast("自动缓存上限已设为：${limit.label}")
        }
    }

    fun setBluetoothLyricsMode(mode: BluetoothLyricsMode) {
        viewModelScope.launch {
            prefs.setBluetoothLyricsMode(mode)
            showToast("蓝牙车机歌词已设为：${mode.label}")
        }
    }

    fun setBluetoothLyricsOffsetMs(offsetMs: Int) {
        viewModelScope.launch {
            prefs.setBluetoothLyricsOffsetMs(offsetMs)
        }
    }

    fun setLyricsKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setLyricsKeepScreenOn(enabled)
        }
    }

    // ---- Two-way Star / Playlist / Offline ----
    fun toggleTrackStar(track: TrackEntity) {
        viewModelScope.launch {
            val willBeStarred = !track.isStarred
            repository.toggleTrackStar(track)
            playbackController.syncTrackStateInQueue(track.id) { it.copy(isStarred = willBeStarred) }
            if (willBeStarred) {
                downloadManager.cacheStarredTracks(listOf(track.copy(isStarred = true)))
            } else {
                downloadManager.enforceAutoCacheLimit()
            }
        }
    }

    fun toggleAlbumStar(album: AlbumEntity) {
        viewModelScope.launch {
            repository.toggleAlbumStar(album)
        }
    }

    fun downloadTrack(track: TrackEntity) {
        downloadManager.downloadTrack(track)
        showToast("开始离线缓存：${track.title}")
    }

    fun downloadTracks(tracks: List<TrackEntity>, label: String) {
        if (tracks.isEmpty()) return
        downloadManager.downloadTracks(tracks)
        showToast("已加入离线下载队列：$label (${tracks.size} 首)")
    }

    fun removeDownload(track: TrackEntity) {
        downloadManager.removeDownload(track)
        showToast("已清除本地缓存：${track.title}")
    }

    fun clearActiveServerDownloads() {
        val server = activeServer.value ?: return
        downloadManager.clearDownloadsForServer(server.id)
        showToast("已清空当前服务器的离线音频缓存")
    }

    fun createPlaylist(name: String, initialTrackIds: List<String> = emptyList()) {
        viewModelScope.launch {
            repository.createPlaylist(name, initialTrackIds)
                .onSuccess { showToast("已创建歌单「${it.name}」并同步") }
                .onFailure { showToast(it.localizedMessage ?: "创建歌单失败") }
        }
    }

    fun addTrackToPlaylist(playlistId: String, playlistName: String, track: TrackEntity) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlistId, track)
                .onSuccess { showToast("已添加到「$playlistName」") }
                .onFailure { showToast(it.localizedMessage ?: "添加到歌单失败") }
        }
    }

    fun removeTrackFromPlaylist(serverId: String, playlistId: String, position: Int) {
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(serverId, playlistId, position)
            showToast("已从歌单移除")
        }
    }

    fun deletePlaylist(serverId: String, playlistId: String, playlistName: String) {
        viewModelScope.launch {
            repository.deletePlaylist(serverId, playlistId)
            showToast("已删除歌单「$playlistName」")
        }
    }

    fun saveCurrentQueueAsPlaylist(name: String) {
        val ids = playbackState.value.queue.map { it.id }
        if (ids.isEmpty()) {
            showToast("当前播放队列为空")
            return
        }
        createPlaylist(name, ids)
    }

    companion object {
        fun factory(app: SonicVaultApp): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SonicViewModel(
                    repository = app.repository,
                    prefs = app.preferences,
                    downloadManager = app.downloadManager,
                    playbackController = app.playbackController
                ) as T
            }
        }
    }
}
