package com.example.data.repository

import android.content.Context
import com.example.data.demo.DemoLibrarySeeder
import com.example.data.local.AlbumEntity
import com.example.data.local.ArtistEntity
import com.example.data.local.LibraryDao
import com.example.data.local.LyricsCacheEntity
import com.example.data.local.PendingSyncActionEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackCrossRef
import com.example.data.local.ServerDao
import com.example.data.local.ServerProfileEntity
import com.example.data.local.TrackEntity
import com.example.data.model.DownloadState
import com.example.data.model.LyricLine
import com.example.data.model.PingResult
import com.example.data.model.SubsonicAlbumDto
import com.example.data.model.SubsonicTrackDto
import com.example.data.model.SyncStatus
import com.example.data.model.TrackLyrics
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.SubsonicAuth
import com.example.data.remote.SubsonicClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class SubsonicRepository(
    private val context: Context,
    private val serverDao: ServerDao,
    private val libraryDao: LibraryDao,
    private val prefs: UserPreferencesRepository,
    val clientFactory: SubsonicClientFactory
) {

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    val allServers: Flow<List<ServerProfileEntity>> = serverDao.observeAllServers()

    val activeServer: Flow<ServerProfileEntity?> = combine(
        serverDao.observeAllServers(),
        prefs.activeServerId
    ) { servers, selectedId ->
        servers.firstOrNull { it.id == selectedId } ?: servers.firstOrNull()
    }

    val artists: Flow<List<ArtistEntity>> = activeServer.flatMapLatest { server ->
        if (server == null) flowOf(emptyList()) else libraryDao.observeArtists(server.id)
    }

    val albums: Flow<List<AlbumEntity>> = activeServer.flatMapLatest { server ->
        if (server == null) flowOf(emptyList()) else libraryDao.observeAlbums(server.id)
    }

    val recentAlbums: Flow<List<AlbumEntity>> = activeServer.flatMapLatest { server ->
        if (server == null) flowOf(emptyList()) else libraryDao.observeRecentAlbums(server.id)
    }

    val starredAlbums: Flow<List<AlbumEntity>> = activeServer.flatMapLatest { server ->
        if (server == null) flowOf(emptyList()) else libraryDao.observeStarredAlbums(server.id)
    }

    val starredTracks: Flow<List<TrackEntity>> = activeServer.flatMapLatest { server ->
        if (server == null) flowOf(emptyList()) else libraryDao.observeStarredTracks(server.id)
    }

    val allTracks: Flow<List<TrackEntity>> = activeServer.flatMapLatest { server ->
        if (server == null) flowOf(emptyList()) else libraryDao.observeAllTracks(server.id)
    }

    val offlineTracks: Flow<List<TrackEntity>> = activeServer.flatMapLatest { server ->
        if (server == null) flowOf(emptyList()) else libraryDao.observeOfflineTracks(server.id)
    }

    val offlineBytes: Flow<Long> = activeServer.flatMapLatest { server ->
        if (server == null) flowOf(0L) else libraryDao.observeOfflineBytes(server.id)
    }

    val playlists: Flow<List<PlaylistEntity>> = activeServer.flatMapLatest { server ->
        if (server == null) flowOf(emptyList()) else libraryDao.observePlaylists(server.id)
    }

    val pendingSyncCount: Flow<Int> = activeServer.flatMapLatest { server ->
        if (server == null) flowOf(0) else libraryDao.observePendingActionsCount(server.id)
    }

    fun observeAlbum(serverId: String, albumId: String): Flow<AlbumEntity?> =
        libraryDao.observeAlbum(serverId, albumId)

    fun observeAlbumTracks(serverId: String, albumId: String): Flow<List<TrackEntity>> =
        libraryDao.observeTracksByAlbum(serverId, albumId)

    fun observeArtistAlbums(serverId: String, artistId: String): Flow<List<AlbumEntity>> =
        libraryDao.observeAlbumsByArtist(serverId, artistId)

    fun observePlaylist(serverId: String, playlistId: String): Flow<PlaylistEntity?> =
        libraryDao.observePlaylist(serverId, playlistId)

    fun observePlaylistTracks(serverId: String, playlistId: String): Flow<List<TrackEntity>> =
        libraryDao.observePlaylistTracks(serverId, playlistId)

    fun searchAlbumsLocal(serverId: String, query: String): Flow<List<AlbumEntity>> =
        libraryDao.searchAlbumsLocal(serverId, query)

    fun searchArtistsLocal(serverId: String, query: String): Flow<List<ArtistEntity>> =
        libraryDao.searchArtistsLocal(serverId, query)

    fun searchTracksLocal(serverId: String, query: String): Flow<List<TrackEntity>> =
        libraryDao.searchTracksLocal(serverId, query)

    suspend fun getActiveServerNow(): ServerProfileEntity? = activeServer.first()

    // ==================== Server Management ====================

    suspend fun testConnection(
        rawUrl: String,
        username: String,
        password: String,
        useLegacyAuth: Boolean
    ): PingResult = withContext(Dispatchers.IO) {
        val normalized = SubsonicAuth.normalizeBaseUrl(rawUrl)
            ?: return@withContext PingResult(false, errorMessage = "请输入有效的 http:// 或 https:// 服务器地址")
        if (username.isBlank()) {
            return@withContext PingResult(false, errorMessage = "请输入用户名")
        }
        try {
            val api = clientFactory.createForBaseUrl(normalized)
            val auth = SubsonicAuth.createAuthParams(username.trim(), password, useLegacyAuth).queryMap
            val envelope = api.ping(auth)
            val resp = envelope.response
            if (resp != null && resp.status == "ok") {
                PingResult(
                    ok = true,
                    serverVersion = resp.serverVersion ?: resp.version,
                    type = resp.type ?: "Subsonic",
                    isOpenSubsonic = resp.openSubsonic == true
                )
            } else {
                PingResult(
                    ok = false,
                    errorMessage = resp?.error?.message ?: "服务器认证失败，请检查账号或密码"
                )
            }
        } catch (e: Exception) {
            PingResult(false, errorMessage = "连接失败：${e.localizedMessage ?: "无法访问目标服务器"}")
        }
    }

    suspend fun saveServer(
        existingId: String?,
        name: String,
        rawUrl: String,
        username: String,
        password: String,
        useLegacyAuth: Boolean,
        activate: Boolean = true
    ): Result<ServerProfileEntity> = withContext(Dispatchers.IO) {
        val normalized = SubsonicAuth.normalizeBaseUrl(rawUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("服务器地址格式无效"))
        val cleanName = name.trim().ifEmpty { normalized.removePrefix("https://").removePrefix("http://") }
        val existing = existingId?.let { serverDao.getServerById(it) }
        val profile = ServerProfileEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = cleanName,
            baseUrl = normalized,
            username = username.trim(),
            password = password,
            useLegacyAuth = useLegacyAuth,
            isDemo = false,
            serverType = existing?.serverType ?: "Subsonic",
            serverVersion = existing?.serverVersion ?: "",
            supportsOpenSubsonic = existing?.supportsOpenSubsonic ?: false,
            lastSyncedAt = existing?.lastSyncedAt ?: 0L,
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        )
        serverDao.upsertServer(profile)
        if (activate) {
            prefs.setActiveServerId(profile.id)
        }
        Result.success(profile)
    }

    suspend fun switchActiveServer(serverId: String) {
        prefs.setActiveServerId(serverId)
    }

    suspend fun deleteServer(serverId: String) = withContext(Dispatchers.IO) {
        // Delete cached audio files belonging to this server
        val offlineDir = File(context.filesDir, "offline_cache/$serverId")
        if (offlineDir.exists()) offlineDir.deleteRecursively()
        libraryDao.wipeServerData(serverId)
        serverDao.deleteServer(serverId)
        val remaining = serverDao.getAllServers()
        prefs.setActiveServerId(remaining.firstOrNull()?.id)
    }

    suspend fun enableDemoMode(): ServerProfileEntity {
        val demo = DemoLibrarySeeder.ensureDemoLibrarySeeded(context, serverDao, libraryDao)
        prefs.setActiveServerId(demo.id)
        _syncStatus.value = SyncStatus.Success("已加载示例曲库（可随时在设置中连接真实 Subsonic 服务器）")
        return demo
    }

    // ==================== Full Library & Two-Way Sync ====================

    suspend fun syncActiveServer(): Result<Unit> = withContext(Dispatchers.IO) {
        val server = getActiveServerNow() ?: return@withContext Result.failure(IllegalStateException("尚未配置服务器"))
        if (server.isDemo) {
            _syncStatus.value = SyncStatus.Syncing("正在校验示例曲库…")
            DemoLibrarySeeder.ensureDemoLibrarySeeded(context, serverDao, libraryDao)
            _syncStatus.value = SyncStatus.Success("示例曲库已就绪")
            return@withContext Result.success(Unit)
        }
        if (prefs.offlineModeOnly.first()) {
            _syncStatus.value = SyncStatus.Success("离线模式已开启，使用本地曲库缓存")
            return@withContext Result.success(Unit)
        }

        _syncStatus.value = SyncStatus.Syncing("正在连接 ${server.name}…")
        try {
            val api = clientFactory.createFor(server)
            val auth = { SubsonicAuth.createAuthParams(server.username, server.password, server.useLegacyAuth).queryMap }

            // 1. Ping & server capabilities
            val pingResp = api.ping(auth()).response
            if (pingResp == null || pingResp.status != "ok") {
                val msg = pingResp?.error?.message ?: "无法连接到 Subsonic 服务器"
                _syncStatus.value = SyncStatus.Error(msg)
                return@withContext Result.failure(IllegalStateException(msg))
            }

            // 2. Push any queued offline mutations (stars / scrobbles) first
            flushPendingSyncActions(server)

            // 3. Fetch starred items so we know favorite flags
            _syncStatus.value = SyncStatus.Syncing("正在同步收藏与艺人…")
            val starredResp = runCatching { api.getStarred2(auth()).response?.starred2 }.getOrNull()
            val starredArtistIds = starredResp?.artist?.map { it.id }?.toSet().orEmpty()
            val starredAlbumIds = starredResp?.album?.map { it.id }?.toSet().orEmpty()
            val starredSongIds = starredResp?.song?.mapNotNull { it.id?.takeIf { id -> id.isNotBlank() } }?.toSet().orEmpty()

            // 4. Fetch artists
            val artistsApiResp = api.getArtists(auth()).response
            val artistsResp = artistsApiResp?.artists
            val artistEntities = artistsResp?.index.orEmpty().flatMap { idx ->
                idx.artist.orEmpty().map { dto ->
                    ArtistEntity(
                        serverId = server.id,
                        id = dto.id,
                        name = dto.name,
                        albumCount = dto.albumCount,
                        coverArtId = dto.coverArt,
                        isStarred = !dto.starred.isNullOrBlank() || dto.id in starredArtistIds
                    )
                }
            }
            if (artistsApiResp?.status == "ok") {
                libraryDao.reconcileArtists(server.id, artistEntities)
            } else if (artistEntities.isNotEmpty()) {
                libraryDao.upsertArtists(artistEntities)
            }

            // 5. Fetch recent, newest, frequent & alphabetical albums
            _syncStatus.value = SyncStatus.Syncing("正在同步专辑曲库…")
            val existingAlbumsById = libraryDao.getAlbumsByServer(server.id).associateBy { it.id }

            val recentDtos = runCatching {
                api.getAlbumList2(auth(), type = "recent", size = 30, offset = 0).response?.albumList2?.album.orEmpty()
            }.getOrDefault(emptyList())
            val recentIds = recentDtos.map { it.id }.toSet()

            val newestDtos = runCatching {
                api.getAlbumList2(auth(), type = "newest", size = 100, offset = 0).response?.albumList2?.album.orEmpty()
            }.getOrDefault(emptyList())

            val frequentDtos = runCatching {
                api.getAlbumList2(auth(), type = "frequent", size = 100, offset = 0).response?.albumList2?.album.orEmpty()
            }.getOrDefault(emptyList())

            val allAlbumDtos = linkedMapOf<String, SubsonicAlbumDto>()
            fun mergeAlbumDto(dto: SubsonicAlbumDto) {
                val prev = allAlbumDtos[dto.id]
                if (prev == null) {
                    allAlbumDtos[dto.id] = dto
                } else {
                    allAlbumDtos[dto.id] = prev.copy(
                        created = prev.created?.takeIf { it.isNotBlank() } ?: dto.created,
                        playCount = maxOf(prev.playCount ?: 0, dto.playCount ?: 0).takeIf { it > 0 } ?: prev.playCount ?: dto.playCount,
                        starred = prev.starred?.takeIf { it.isNotBlank() } ?: dto.starred
                    )
                }
            }
            recentDtos.forEach(::mergeAlbumDto)
            newestDtos.forEach(::mergeAlbumDto)
            frequentDtos.forEach(::mergeAlbumDto)
            var offset = 0
            val pageSize = 200
            var albumListingComplete = true
            while (offset < 50_000) {
                val pageResp = api.getAlbumList2(auth(), type = "alphabeticalByName", size = pageSize, offset = offset).response
                if (pageResp == null || pageResp.status != "ok") {
                    albumListingComplete = false
                    break
                }
                val page = pageResp.albumList2?.album.orEmpty()
                page.forEach(::mergeAlbumDto)
                if (page.size < pageSize) break
                offset += pageSize
                if (offset >= 50_000) {
                    albumListingComplete = false
                }
            }
            starredResp?.album?.forEach(::mergeAlbumDto)

            val albumEntities = allAlbumDtos.values.mapIndexed { index, dto ->
                val existing = existingAlbumsById[dto.id]
                AlbumEntity(
                    serverId = server.id,
                    id = dto.id,
                    name = dto.name.ifBlank { dto.title.orEmpty() },
                    artistId = dto.artistId.orEmpty(),
                    artistName = dto.artist.orEmpty(),
                    year = dto.year,
                    genre = dto.genre,
                    songCount = dto.songCount,
                    durationSec = dto.duration,
                    coverArtId = dto.coverArt,
                    isStarred = !dto.starred.isNullOrBlank() || dto.id in starredAlbumIds,
                    isRecent = dto.id in recentIds,
                    syncedOrder = index,
                    createdAt = dto.created?.takeIf { it.isNotBlank() } ?: existing?.createdAt.orEmpty(),
                    playCount = maxOf(dto.playCount ?: 0, existing?.playCount ?: 0)
                )
            }
            if (albumListingComplete) {
                libraryDao.reconcileAlbums(server.id, albumEntities)
            } else if (albumEntities.isNotEmpty()) {
                libraryDao.upsertAlbums(albumEntities)
            }

            // 6. Sync starred tracks directly
            if (!starredResp?.song.isNullOrEmpty()) {
                upsertTracksPreservingDownloads(server.id, starredResp!!.song!!, starredSongIds)
            }

            // 7. Prefetch tracks for recent albums so home & search are immediately rich
            _syncStatus.value = SyncStatus.Syncing("正在同步近期专辑音轨…")
            for (album in albumEntities.take(12)) {
                runCatching {
                    val detail = api.getAlbum(auth(), album.id).response?.album
                    val songs = detail?.song.orEmpty().filter { !it.id.isNullOrBlank() && it.isDir != true }
                    if (songs.isNotEmpty()) {
                        upsertTracksPreservingDownloads(
                            serverId = server.id,
                            dtos = songs,
                            starredIds = starredSongIds,
                            forcedAlbumId = album.id,
                            forcedAlbumName = detail?.name?.takeIf { it.isNotBlank() }
                                ?: detail?.title?.takeIf { it.isNotBlank() }
                                ?: album.name
                        )
                    }
                }
            }

            // 8. Sync playlists
            _syncStatus.value = SyncStatus.Syncing("正在同步云端歌单…")
            val playlistsApiResp = runCatching { api.getPlaylists(auth()).response }.getOrNull()
            val playlistsDtos = playlistsApiResp?.playlists?.playlist.orEmpty()
            val playlistEntities = playlistsDtos.map { dto ->
                PlaylistEntity(
                    serverId = server.id,
                    id = dto.id,
                    name = dto.name,
                    comment = dto.comment.orEmpty(),
                    songCount = dto.songCount,
                    durationSec = dto.duration,
                    coverArtId = dto.coverArt,
                    changedAt = dto.changed.orEmpty()
                )
            }
            if (playlistsApiResp?.status == "ok") {
                libraryDao.reconcilePlaylists(server.id, playlistEntities)
            } else if (playlistEntities.isNotEmpty()) {
                libraryDao.upsertPlaylists(playlistEntities)
            }

            serverDao.updateServerSyncInfo(
                id = server.id,
                timestamp = System.currentTimeMillis(),
                version = pingResp.serverVersion ?: pingResp.version,
                type = pingResp.type ?: "Subsonic",
                openSubsonic = pingResp.openSubsonic == true
            )

            _syncStatus.value = SyncStatus.Success(
                "已同步 ${albumEntities.size} 张专辑 · ${artistEntities.size} 位艺人 · ${playlistEntities.size} 个歌单"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            val msg = "同步失败：${e.localizedMessage ?: "请检查网络与服务器状态"}"
            _syncStatus.value = SyncStatus.Error(msg)
            Result.failure(e)
        }
    }

    suspend fun syncAlbumDetail(server: ServerProfileEntity, albumId: String): Result<Int> = withContext(Dispatchers.IO) {
        if (albumId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("无效的专辑 ID"))
        }
        val cachedTracks = libraryDao.getTracksByAlbum(server.id, albumId)
        if (server.isDemo) {
            return@withContext Result.success(cachedTracks.size)
        }
        if (prefs.offlineModeOnly.first()) {
            return@withContext if (cachedTracks.isNotEmpty()) {
                Result.success(cachedTracks.size)
            } else {
                Result.failure(IllegalStateException("当前处于仅离线模式，暂无本地缓存曲目"))
            }
        }

        try {
            val api = clientFactory.createFor(server)
            val auth = { SubsonicAuth.createAuthParams(server.username, server.password, server.useLegacyAuth).queryMap }

            var resolvedAlbumName: String? = null
            var errorMessage: String? = null
            var songs: List<SubsonicTrackDto> = emptyList()

            val albumResp = runCatching { api.getAlbum(auth(), albumId).response }.getOrElse { err ->
                errorMessage = err.localizedMessage
                null
            }
            if (albumResp != null) {
                val detail = albumResp.album
                resolvedAlbumName = detail?.name?.takeIf { it.isNotBlank() } ?: detail?.title?.takeIf { it.isNotBlank() }
                songs = detail?.song.orEmpty().filter { !it.id.isNullOrBlank() && it.isDir != true }
                if (songs.isEmpty() && albumResp.status != "ok") {
                    errorMessage = albumResp.error?.message ?: "服务器未能返回专辑详情"
                }
            }

            // Fallback to getMusicDirectory for folder-based Subsonic/Gonic/Airsonic album IDs
            if (songs.isEmpty()) {
                val dirResp = runCatching { api.getMusicDirectory(auth(), albumId).response }.getOrNull()
                val dir = dirResp?.directory
                if (resolvedAlbumName.isNullOrBlank()) {
                    resolvedAlbumName = dir?.name?.takeIf { it.isNotBlank() }
                }
                val dirSongs = dir?.child.orEmpty().filter { !it.id.isNullOrBlank() && it.isDir != true }
                if (dirSongs.isNotEmpty()) {
                    songs = dirSongs
                    errorMessage = null
                } else if (errorMessage == null && dirResp != null && dirResp.status != "ok") {
                    errorMessage = dirResp.error?.message
                }
            }

            if (songs.isNotEmpty()) {
                upsertTracksPreservingDownloads(
                    serverId = server.id,
                    dtos = songs,
                    starredIds = emptySet(),
                    forcedAlbumId = albumId,
                    forcedAlbumName = resolvedAlbumName
                )
                return@withContext Result.success(songs.size)
            }

            if (cachedTracks.isNotEmpty()) {
                return@withContext Result.success(cachedTracks.size)
            }
            if (!errorMessage.isNullOrBlank()) {
                return@withContext Result.failure(IllegalStateException(errorMessage))
            }
            Result.success(0)
        } catch (e: Exception) {
            if (cachedTracks.isNotEmpty()) {
                Result.success(cachedTracks.size)
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun syncArtistDetail(server: ServerProfileEntity, artistId: String) = withContext(Dispatchers.IO) {
        if (artistId.isBlank() || server.isDemo || prefs.offlineModeOnly.first()) return@withContext
        runCatching {
            val api = clientFactory.createFor(server)
            val auth = SubsonicAuth.createAuthParams(server.username, server.password, server.useLegacyAuth).queryMap
            val detail = api.getArtist(auth, artistId).response?.artist ?: return@withContext
            val resolvedArtistId = detail.id.ifBlank { artistId }
            val resolvedArtistName = detail.name
            if (resolvedArtistName.isNotBlank()) {
                libraryDao.upsertArtists(
                    listOf(
                        ArtistEntity(
                            serverId = server.id,
                            id = resolvedArtistId,
                            name = resolvedArtistName,
                            albumCount = detail.albumCount.takeIf { it > 0 } ?: detail.album.orEmpty().size,
                            coverArtId = detail.coverArt,
                            isStarred = !detail.starred.isNullOrBlank()
                        )
                    )
                )
            }
            val artistAlbumDtos = detail.album.orEmpty()
            if (artistAlbumDtos.isNotEmpty()) {
                val existingById = libraryDao.getAlbumsByServer(server.id).associateBy { it.id }
                val entities = artistAlbumDtos.mapIndexed { idx, dto ->
                    val existing = existingById[dto.id]
                    AlbumEntity(
                        serverId = server.id,
                        id = dto.id,
                        name = dto.name.ifBlank { dto.title.orEmpty() },
                        artistId = dto.artistId?.takeIf { it.isNotBlank() } ?: resolvedArtistId,
                        artistName = dto.artist?.takeIf { it.isNotBlank() } ?: resolvedArtistName,
                        year = dto.year ?: existing?.year,
                        genre = dto.genre ?: existing?.genre,
                        songCount = dto.songCount.takeIf { it > 0 } ?: existing?.songCount ?: 0,
                        durationSec = dto.duration.takeIf { it > 0 } ?: existing?.durationSec ?: 0,
                        coverArtId = dto.coverArt ?: existing?.coverArtId,
                        isStarred = !dto.starred.isNullOrBlank() || (existing?.isStarred == true),
                        isRecent = existing?.isRecent == true,
                        syncedOrder = existing?.syncedOrder ?: (2000 + idx),
                        createdAt = dto.created?.takeIf { it.isNotBlank() } ?: existing?.createdAt.orEmpty(),
                        playCount = maxOf(dto.playCount ?: 0, existing?.playCount ?: 0)
                    )
                }
                libraryDao.upsertAlbums(entities)
            }
        }
    }

    suspend fun syncPlaylistDetail(server: ServerProfileEntity, playlistId: String) = withContext(Dispatchers.IO) {
        if (server.isDemo || prefs.offlineModeOnly.first()) return@withContext
        runCatching {
            val api = clientFactory.createFor(server)
            val auth = SubsonicAuth.createAuthParams(server.username, server.password, server.useLegacyAuth).queryMap
            val detail = api.getPlaylist(auth, playlistId).response?.playlist ?: return@withContext
            val songs = detail.entry.orEmpty().filter { !it.id.isNullOrBlank() && it.isDir != true }
            if (songs.isNotEmpty()) {
                upsertTracksPreservingDownloads(server.id, songs, emptySet())
            }
            val refs = songs.mapIndexed { index, dto ->
                PlaylistTrackCrossRef(server.id, playlistId, dto.id.orEmpty(), index)
            }
            libraryDao.replacePlaylistTracks(server.id, playlistId, refs)
            val resolvedCount = if (detail.songCount > 0) detail.songCount else songs.size
            val resolvedDuration = if (detail.duration > 0) detail.duration else songs.sumOf { it.duration ?: 0 }
            libraryDao.upsertPlaylist(
                PlaylistEntity(
                    serverId = server.id,
                    id = detail.id,
                    name = detail.name,
                    comment = detail.comment.orEmpty(),
                    songCount = resolvedCount,
                    durationSec = resolvedDuration,
                    coverArtId = detail.coverArt ?: songs.firstOrNull()?.coverArt,
                    changedAt = detail.changed.orEmpty()
                )
            )
        }
    }

    suspend fun searchRemoteAndCache(query: String) = withContext(Dispatchers.IO) {
        val server = getActiveServerNow() ?: return@withContext
        if (server.isDemo || query.trim().length < 2 || prefs.offlineModeOnly.first()) return@withContext
        runCatching {
            val api = clientFactory.createFor(server)
            val auth = SubsonicAuth.createAuthParams(server.username, server.password, server.useLegacyAuth).queryMap
            val result = api.search3(auth, query = query.trim()).response?.searchResult3 ?: return@withContext
            result.artist?.map { dto ->
                ArtistEntity(server.id, dto.id, dto.name, dto.albumCount, dto.coverArt, !dto.starred.isNullOrBlank())
            }?.takeIf { it.isNotEmpty() }?.let { libraryDao.upsertArtists(it) }

            val existingAlbumsById = libraryDao.getAlbumsByServer(server.id).associateBy { it.id }
            result.album?.mapIndexed { idx, dto ->
                val existing = existingAlbumsById[dto.id]
                AlbumEntity(
                    serverId = server.id,
                    id = dto.id,
                    name = dto.name.ifBlank { dto.title.orEmpty() },
                    artistId = dto.artistId.orEmpty(),
                    artistName = dto.artist.orEmpty(),
                    year = dto.year,
                    genre = dto.genre,
                    songCount = dto.songCount,
                    durationSec = dto.duration,
                    coverArtId = dto.coverArt,
                    isStarred = !dto.starred.isNullOrBlank() || (existing?.isStarred == true),
                    isRecent = existing?.isRecent == true,
                    syncedOrder = existing?.syncedOrder ?: (1000 + idx),
                    createdAt = dto.created?.takeIf { it.isNotBlank() } ?: existing?.createdAt.orEmpty(),
                    playCount = maxOf(dto.playCount ?: 0, existing?.playCount ?: 0)
                )
            }?.takeIf { it.isNotEmpty() }?.let { libraryDao.upsertAlbums(it) }

            result.song?.takeIf { it.isNotEmpty() }?.let {
                upsertTracksPreservingDownloads(server.id, it, emptySet())
            }
        }
    }

    // ==================== Two-Way Mutations (Star / Playlist / Scrobble) ====================

    suspend fun toggleTrackStar(track: TrackEntity) = withContext(Dispatchers.IO) {
        val newStarred = !track.isStarred
        libraryDao.updateTrackStarred(track.serverId, track.id, newStarred)
        val server = serverDao.getServerById(track.serverId) ?: return@withContext
        if (server.isDemo) return@withContext

        val pushed = pushStarTrack(server, track.id, newStarred)
        if (!pushed) {
            libraryDao.insertPendingAction(
                PendingSyncActionEntity(
                    serverId = server.id,
                    actionType = if (newStarred) "STAR_TRACK" else "UNSTAR_TRACK",
                    targetId = track.id
                )
            )
        }
    }

    suspend fun toggleAlbumStar(album: AlbumEntity) = withContext(Dispatchers.IO) {
        val newStarred = !album.isStarred
        libraryDao.updateAlbumStarred(album.serverId, album.id, newStarred)
        val server = serverDao.getServerById(album.serverId) ?: return@withContext
        if (server.isDemo) return@withContext

        val pushed = pushStarAlbum(server, album.id, newStarred)
        if (!pushed) {
            libraryDao.insertPendingAction(
                PendingSyncActionEntity(
                    serverId = server.id,
                    actionType = if (newStarred) "STAR_ALBUM" else "UNSTAR_ALBUM",
                    targetId = album.id
                )
            )
        }
    }

    suspend fun createPlaylist(name: String, initialTrackIds: List<String> = emptyList()): Result<PlaylistEntity> =
        withContext(Dispatchers.IO) {
            val server = getActiveServerNow() ?: return@withContext Result.failure(IllegalStateException("无活跃服务器"))
            val cleanName = name.trim()
            if (cleanName.isEmpty()) return@withContext Result.failure(IllegalArgumentException("歌单名称不能为空"))

            if (server.isDemo) {
                val id = "pl_local_${System.currentTimeMillis()}"
                val tracks = if (initialTrackIds.isNotEmpty()) libraryDao.getTracksByIds(server.id, initialTrackIds) else emptyList()
                val entity = PlaylistEntity(
                    serverId = server.id,
                    id = id,
                    name = cleanName,
                    songCount = tracks.size,
                    durationSec = tracks.sumOf { it.durationSec },
                    coverArtId = tracks.firstOrNull()?.coverArtId
                )
                libraryDao.upsertPlaylist(entity)
                libraryDao.replacePlaylistTracks(
                    server.id,
                    id,
                    initialTrackIds.mapIndexed { idx, tid -> PlaylistTrackCrossRef(server.id, id, tid, idx) }
                )
                return@withContext Result.success(entity)
            }

            try {
                val api = clientFactory.createFor(server)
                val auth = SubsonicAuth.createAuthParams(server.username, server.password, server.useLegacyAuth).queryMap
                val resp = api.createPlaylist(auth, name = cleanName, songIds = initialTrackIds).response
                if (resp?.status == "ok") {
                    val created = resp.playlist
                    val playlistId = created?.id ?: "pl_${System.currentTimeMillis()}"
                    val entity = PlaylistEntity(
                        serverId = server.id,
                        id = playlistId,
                        name = created?.name ?: cleanName,
                        songCount = maxOf(created?.songCount ?: 0, initialTrackIds.size),
                        durationSec = created?.duration ?: 0,
                        coverArtId = created?.coverArt
                    )
                    libraryDao.upsertPlaylist(entity)
                    if (initialTrackIds.isNotEmpty()) {
                        libraryDao.replacePlaylistTracks(
                            server.id,
                            playlistId,
                            initialTrackIds.mapIndexed { idx, tid -> PlaylistTrackCrossRef(server.id, playlistId, tid, idx) }
                        )
                    }
                    if (created?.id != null) {
                        syncPlaylistDetail(server, created.id)
                    }
                    Result.success(entity)
                } else {
                    Result.failure(IllegalStateException(resp?.error?.message ?: "创建歌单失败"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun addTrackToPlaylist(playlistId: String, track: TrackEntity): Result<Unit> = withContext(Dispatchers.IO) {
        val server = serverDao.getServerById(track.serverId) ?: return@withContext Result.failure(IllegalStateException("无服务器"))

        // Ensure the track exists in local DB so INNER JOIN playlist queries never drop it
        if (libraryDao.getTrackById(server.id, track.id) == null) {
            libraryDao.upsertTracks(listOf(track))
        }

        val existingTracks = libraryDao.observePlaylistTracks(server.id, playlistId).first()
        val pl = libraryDao.observePlaylist(server.id, playlistId).first()
        val updatedIds = existingTracks.map { it.id } + track.id
        libraryDao.replacePlaylistTracks(
            server.id,
            playlistId,
            updatedIds.mapIndexed { idx, tid -> PlaylistTrackCrossRef(server.id, playlistId, tid, idx) }
        )
        if (pl != null) {
            val optimisticCount = maxOf(pl.songCount + 1, updatedIds.size)
            libraryDao.upsertPlaylist(
                pl.copy(
                    songCount = optimisticCount,
                    durationSec = pl.durationSec + track.durationSec,
                    coverArtId = pl.coverArtId ?: track.coverArtId
                )
            )
        }
        if (server.isDemo) return@withContext Result.success(Unit)

        try {
            val api = clientFactory.createFor(server)
            val auth = SubsonicAuth.createAuthParams(server.username, server.password, server.useLegacyAuth).queryMap
            val resp = api.updatePlaylist(auth, playlistId = playlistId, songIdsToAdd = listOf(track.id)).response
            if (resp?.status == "ok") {
                // Pull authoritative playlist entries & songCount from server
                syncPlaylistDetail(server, playlistId)
                Result.success(Unit)
            } else {
                // Restore authoritative server state on rejection
                syncPlaylistDetail(server, playlistId)
                Result.failure(IllegalStateException(resp?.error?.message ?: "添加到歌单失败"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeTrackFromPlaylist(serverId: String, playlistId: String, position: Int): Result<Unit> =
        withContext(Dispatchers.IO) {
            val server = serverDao.getServerById(serverId) ?: return@withContext Result.failure(IllegalStateException("无服务器"))
            val existingTracks = libraryDao.observePlaylistTracks(serverId, playlistId).first().toMutableList()
            if (position in existingTracks.indices) {
                val removed = existingTracks.removeAt(position)
                libraryDao.replacePlaylistTracks(
                    serverId,
                    playlistId,
                    existingTracks.mapIndexed { idx, t -> PlaylistTrackCrossRef(serverId, playlistId, t.id, idx) }
                )
                val pl = libraryDao.observePlaylist(serverId, playlistId).first()
                if (pl != null) {
                    libraryDao.upsertPlaylist(
                        pl.copy(
                            songCount = existingTracks.size,
                            durationSec = (pl.durationSec - removed.durationSec).coerceAtLeast(0)
                        )
                    )
                }
            }
            if (server.isDemo) return@withContext Result.success(Unit)
            runCatching {
                val api = clientFactory.createFor(server)
                val auth = SubsonicAuth.createAuthParams(server.username, server.password, server.useLegacyAuth).queryMap
                api.updatePlaylist(auth, playlistId = playlistId, songIndicesToRemove = listOf(position))
                syncPlaylistDetail(server, playlistId)
                Unit
            }
        }

    suspend fun deletePlaylist(serverId: String, playlistId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val server = serverDao.getServerById(serverId) ?: return@withContext Result.failure(IllegalStateException("无服务器"))
        libraryDao.clearPlaylistTracks(serverId, playlistId)
        libraryDao.deletePlaylist(serverId, playlistId)
        if (server.isDemo) return@withContext Result.success(Unit)
        runCatching {
            val api = clientFactory.createFor(server)
            val auth = SubsonicAuth.createAuthParams(server.username, server.password, server.useLegacyAuth).queryMap
            api.deletePlaylist(auth, id = playlistId)
            Unit
        }
    }

    suspend fun reportNowPlaying(track: TrackEntity) = withContext(Dispatchers.IO) {
        val server = serverDao.getServerById(track.serverId) ?: return@withContext
        if (server.isDemo || prefs.offlineModeOnly.first()) return@withContext
        runCatching {
            val api = clientFactory.createFor(server)
            val auth = SubsonicAuth.createAuthParams(server.username, server.password, server.useLegacyAuth).queryMap
            api.scrobble(auth, id = track.id, timeMs = System.currentTimeMillis(), submission = false)
        }
    }

    suspend fun scrobbleTrack(track: TrackEntity) = withContext(Dispatchers.IO) {
        libraryDao.incrementPlayCount(track.serverId, track.id)
        if (track.albumId.isNotBlank()) {
            libraryDao.incrementAlbumPlayCount(track.serverId, track.albumId)
        }
        val server = serverDao.getServerById(track.serverId) ?: return@withContext
        if (server.isDemo) return@withContext
        val now = System.currentTimeMillis()
        val ok = pushScrobble(server, track.id, now)
        if (!ok) {
            libraryDao.insertPendingAction(
                PendingSyncActionEntity(
                    serverId = server.id,
                    actionType = "SCROBBLE",
                    targetId = track.id,
                    payload = now.toString()
                )
            )
        }
    }

    suspend fun fetchLyrics(track: TrackEntity): TrackLyrics = withContext(Dispatchers.IO) {
        val cached = libraryDao.getLyrics(track.serverId, track.id)
        if (cached != null) {
            return@withContext TrackLyrics(
                trackId = track.id,
                isSynced = cached.isSynced,
                lines = LyricsParser.deserialize(cached.serializedLines),
                source = cached.source
            )
        }
        val server = serverDao.getServerById(track.serverId)
        if (server == null || server.isDemo || prefs.offlineModeOnly.first()) {
            return@withContext TrackLyrics(track.id, false, emptyList())
        }

        val api = clientFactory.createFor(server)
        val auth = { SubsonicAuth.createAuthParams(server.username, server.password, server.useLegacyAuth).queryMap }

        // 1. Try OpenSubsonic structured synced lyrics first
        val structured = runCatching {
            api.getLyricsBySongId(auth(), track.id).response?.lyricsList?.structuredLyrics?.firstOrNull()
        }.getOrNull()

        if (structured != null && !structured.line.isNullOrEmpty()) {
            val lines = structured.line
                .filter { it.value.isNotBlank() }
                .map { LyricLine(timestampMs = if (structured.synced) it.start else null, text = it.value.trim()) }
            if (lines.isNotEmpty()) {
                libraryDao.upsertLyrics(
                    LyricsCacheEntity(
                        serverId = server.id,
                        trackId = track.id,
                        isSynced = structured.synced,
                        serializedLines = LyricsParser.serialize(lines),
                        source = "OpenSubsonic"
                    )
                )
                return@withContext TrackLyrics(track.id, structured.synced, lines, "OpenSubsonic")
            }
        }

        // 2. Fallback to standard Subsonic getLyrics.view
        val plain = runCatching {
            api.getLyrics(auth(), artist = track.artistName, title = track.title).response?.lyrics?.value
        }.getOrNull()

        if (!plain.isNullOrBlank()) {
            val (synced, parsed) = LyricsParser.parseRawText(plain)
            if (parsed.isNotEmpty()) {
                libraryDao.upsertLyrics(
                    LyricsCacheEntity(
                        serverId = server.id,
                        trackId = track.id,
                        isSynced = synced,
                        serializedLines = LyricsParser.serialize(parsed),
                        source = "Subsonic"
                    )
                )
                return@withContext TrackLyrics(track.id, synced, parsed, "Subsonic")
            }
        }
        TrackLyrics(track.id, false, emptyList())
    }

    // ==================== Helpers ====================

    private suspend fun upsertTracksPreservingDownloads(
        serverId: String,
        dtos: List<SubsonicTrackDto>,
        starredIds: Set<String>,
        forcedAlbumId: String? = null,
        forcedAlbumName: String? = null
    ) {
        val validDtos = dtos.filter { !it.id.isNullOrBlank() && it.isDir != true }
        if (validDtos.isEmpty()) return
        val ids = validDtos.map { it.id!! }
        val existingMap = libraryDao.getTracksByIds(serverId, ids).associateBy { it.id }
        val entities = validDtos.map { dto ->
            val trackId = dto.id!!
            val old = existingMap[trackId]
            val resolvedAlbumId = forcedAlbumId?.takeIf { it.isNotBlank() }
                ?: dto.albumId?.takeIf { it.isNotBlank() }
                ?: old?.albumId.orEmpty()
            val resolvedAlbumName = dto.album?.takeIf { it.isNotBlank() }
                ?: forcedAlbumName?.takeIf { it.isNotBlank() }
                ?: old?.albumName.orEmpty()
            TrackEntity(
                serverId = serverId,
                id = trackId,
                albumId = resolvedAlbumId,
                artistId = dto.artistId?.takeIf { it.isNotBlank() } ?: old?.artistId.orEmpty(),
                title = dto.title?.takeIf { it.isNotBlank() } ?: old?.title ?: "未知曲目",
                albumName = resolvedAlbumName,
                artistName = dto.artist?.takeIf { it.isNotBlank() } ?: old?.artistName.orEmpty(),
                trackNumber = dto.track ?: old?.trackNumber ?: 0,
                discNumber = dto.discNumber ?: old?.discNumber ?: 1,
                durationSec = dto.duration ?: old?.durationSec ?: 0,
                bitRate = dto.bitRate ?: old?.bitRate,
                suffix = dto.suffix ?: old?.suffix,
                sizeBytes = dto.size ?: old?.sizeBytes ?: 0L,
                coverArtId = dto.coverArt ?: old?.coverArtId,
                isStarred = !dto.starred.isNullOrBlank() || trackId in starredIds,
                playCount = maxOf(dto.playCount ?: 0, old?.playCount ?: 0),
                downloadState = old?.downloadState ?: DownloadState.NOT_DOWNLOADED.value,
                downloadProgress = old?.downloadProgress ?: 0f,
                localFilePath = old?.localFilePath,
                localFileSize = old?.localFileSize ?: 0L
            )
        }
        libraryDao.upsertTracks(entities)
    }

    private suspend fun flushPendingSyncActions(server: ServerProfileEntity) {
        val pending = libraryDao.getPendingActions(server.id)
        for (action in pending) {
            val ok = when (action.actionType) {
                "STAR_TRACK" -> pushStarTrack(server, action.targetId, true)
                "UNSTAR_TRACK" -> pushStarTrack(server, action.targetId, false)
                "STAR_ALBUM" -> pushStarAlbum(server, action.targetId, true)
                "UNSTAR_ALBUM" -> pushStarAlbum(server, action.targetId, false)
                "SCROBBLE" -> pushScrobble(server, action.targetId, action.payload.toLongOrNull() ?: action.createdAt)
                else -> true
            }
            if (ok) {
                libraryDao.deletePendingAction(action.actionId)
            }
        }
    }

    private suspend fun pushStarTrack(server: ServerProfileEntity, trackId: String, starred: Boolean): Boolean {
        return runCatching {
            val api = clientFactory.createFor(server)
            val auth = SubsonicAuth.createAuthParams(server.username, server.password, server.useLegacyAuth).queryMap
            val resp = if (starred) api.star(auth, songId = trackId) else api.unstar(auth, songId = trackId)
            resp.response?.status == "ok"
        }.getOrDefault(false)
    }

    private suspend fun pushStarAlbum(server: ServerProfileEntity, albumId: String, starred: Boolean): Boolean {
        return runCatching {
            val api = clientFactory.createFor(server)
            val auth = SubsonicAuth.createAuthParams(server.username, server.password, server.useLegacyAuth).queryMap
            val resp = if (starred) api.star(auth, albumId = albumId) else api.unstar(auth, albumId = albumId)
            resp.response?.status == "ok"
        }.getOrDefault(false)
    }

    private suspend fun pushScrobble(server: ServerProfileEntity, trackId: String, timeMs: Long): Boolean {
        return runCatching {
            val api = clientFactory.createFor(server)
            val auth = SubsonicAuth.createAuthParams(server.username, server.password, server.useLegacyAuth).queryMap
            api.scrobble(auth, id = trackId, timeMs = timeMs, submission = true).response?.status == "ok"
        }.getOrDefault(false)
    }
}
