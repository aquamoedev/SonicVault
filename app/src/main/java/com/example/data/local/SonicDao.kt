package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ServerDao {
    @Query("SELECT * FROM server_profiles ORDER BY createdAt ASC")
    fun observeAllServers(): Flow<List<ServerProfileEntity>>

    @Query("SELECT * FROM server_profiles ORDER BY createdAt ASC")
    suspend fun getAllServers(): List<ServerProfileEntity>

    @Query("SELECT * FROM server_profiles WHERE id = :id LIMIT 1")
    suspend fun getServerById(id: String): ServerProfileEntity?

    @Query("SELECT * FROM server_profiles WHERE id = :id LIMIT 1")
    fun observeServerById(id: String): Flow<ServerProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertServer(server: ServerProfileEntity)

    @Query("UPDATE server_profiles SET lastSyncedAt = :timestamp, serverVersion = :version, serverType = :type, supportsOpenSubsonic = :openSubsonic WHERE id = :id")
    suspend fun updateServerSyncInfo(
        id: String,
        timestamp: Long,
        version: String,
        type: String,
        openSubsonic: Boolean
    )

    @Query("DELETE FROM server_profiles WHERE id = :id")
    suspend fun deleteServer(id: String)
}

@Dao
interface LibraryDao {

    // ---- Artists ----
    @Query("SELECT * FROM artists WHERE serverId = :serverId ORDER BY name COLLATE NOCASE ASC")
    fun observeArtists(serverId: String): Flow<List<ArtistEntity>>

    @Query("SELECT * FROM artists WHERE serverId = :serverId")
    suspend fun getArtistsByServer(serverId: String): List<ArtistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArtists(artists: List<ArtistEntity>)

    @Query("DELETE FROM artists WHERE serverId = :serverId AND id IN (:ids)")
    suspend fun deleteArtistsByIds(serverId: String, ids: List<String>)

    @Transaction
    suspend fun reconcileArtists(serverId: String, syncedArtists: List<ArtistEntity>) {
        if (syncedArtists.isNotEmpty()) {
            upsertArtists(syncedArtists)
        }
        val syncedIds = syncedArtists.mapTo(HashSet(syncedArtists.size)) { it.id }
        val staleIds = getArtistsByServer(serverId)
            .map { it.id }
            .filterNot { it in syncedIds }
        staleIds.chunked(500).forEach { chunk ->
            deleteArtistsByIds(serverId, chunk)
        }
    }

    @Query("UPDATE artists SET isStarred = :starred WHERE serverId = :serverId AND id = :artistId")
    suspend fun updateArtistStarred(serverId: String, artistId: String, starred: Boolean)

    // ---- Albums ----
    @Query("SELECT * FROM albums WHERE serverId = :serverId ORDER BY syncedOrder ASC, name COLLATE NOCASE ASC")
    fun observeAlbums(serverId: String): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM albums WHERE serverId = :serverId AND isRecent = 1 ORDER BY syncedOrder ASC LIMIT 16")
    fun observeRecentAlbums(serverId: String): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM albums WHERE serverId = :serverId AND isStarred = 1 ORDER BY name COLLATE NOCASE ASC")
    fun observeStarredAlbums(serverId: String): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM albums WHERE serverId = :serverId AND artistId = :artistId ORDER BY year DESC, name COLLATE NOCASE ASC")
    fun observeAlbumsByArtist(serverId: String, artistId: String): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM albums WHERE serverId = :serverId AND id = :albumId LIMIT 1")
    fun observeAlbum(serverId: String, albumId: String): Flow<AlbumEntity?>

    @Query("SELECT * FROM albums WHERE serverId = :serverId")
    suspend fun getAlbumsByServer(serverId: String): List<AlbumEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlbums(albums: List<AlbumEntity>)

    @Query("DELETE FROM albums WHERE serverId = :serverId AND id IN (:ids)")
    suspend fun deleteAlbumsByIds(serverId: String, ids: List<String>)

    @Query("DELETE FROM tracks WHERE serverId = :serverId AND albumId IN (:albumIds) AND downloadState != 2")
    suspend fun deleteUncachedTracksByAlbumIds(serverId: String, albumIds: List<String>)

    @Transaction
    suspend fun reconcileAlbums(serverId: String, syncedAlbums: List<AlbumEntity>) {
        if (syncedAlbums.isNotEmpty()) {
            upsertAlbums(syncedAlbums)
        }
        val syncedIds = syncedAlbums.mapTo(HashSet(syncedAlbums.size)) { it.id }
        val staleIds = getAlbumsByServer(serverId)
            .map { it.id }
            .filterNot { it in syncedIds }
        staleIds.chunked(500).forEach { chunk ->
            deleteAlbumsByIds(serverId, chunk)
            deleteUncachedTracksByAlbumIds(serverId, chunk)
        }
    }

    @Query("UPDATE albums SET isStarred = :starred WHERE serverId = :serverId AND id = :albumId")
    suspend fun updateAlbumStarred(serverId: String, albumId: String, starred: Boolean)

    @Query("UPDATE albums SET playCount = playCount + 1 WHERE serverId = :serverId AND id = :albumId")
    suspend fun incrementAlbumPlayCount(serverId: String, albumId: String)

    // ---- Tracks ----
    @Query("SELECT * FROM tracks WHERE serverId = :serverId ORDER BY albumName COLLATE NOCASE ASC, discNumber ASC, trackNumber ASC")
    fun observeAllTracks(serverId: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE serverId = :serverId AND albumId = :albumId ORDER BY discNumber ASC, trackNumber ASC, title COLLATE NOCASE ASC")
    fun observeTracksByAlbum(serverId: String, albumId: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE serverId = :serverId AND albumId = :albumId ORDER BY discNumber ASC, trackNumber ASC")
    suspend fun getTracksByAlbum(serverId: String, albumId: String): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE serverId = :serverId AND isStarred = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeStarredTracks(serverId: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE serverId = :serverId AND downloadState IN (1, 2) ORDER BY downloadState ASC, title COLLATE NOCASE ASC")
    fun observeOfflineTracks(serverId: String): Flow<List<TrackEntity>>

    @Query("SELECT COALESCE(SUM(localFileSize), 0) FROM tracks WHERE serverId = :serverId AND downloadState = 2")
    fun observeOfflineBytes(serverId: String): Flow<Long>

    @Query("SELECT * FROM tracks WHERE downloadState = 2")
    suspend fun getAllDownloadedTracks(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE serverId = :serverId AND id = :trackId LIMIT 1")
    suspend fun getTrackById(serverId: String, trackId: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE serverId = :serverId AND id IN (:ids)")
    suspend fun getTracksByIds(serverId: String, ids: List<String>): List<TrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<TrackEntity>)

    @Query("UPDATE tracks SET isStarred = :starred WHERE serverId = :serverId AND id = :trackId")
    suspend fun updateTrackStarred(serverId: String, trackId: String, starred: Boolean)

    @Query("UPDATE tracks SET playCount = playCount + 1 WHERE serverId = :serverId AND id = :trackId")
    suspend fun incrementPlayCount(serverId: String, trackId: String)

    @Query("UPDATE tracks SET downloadState = :state, downloadProgress = :progress, localFilePath = :path, localFileSize = :size WHERE serverId = :serverId AND id = :trackId")
    suspend fun updateDownloadStatus(
        serverId: String,
        trackId: String,
        state: Int,
        progress: Float,
        path: String?,
        size: Long
    )

    @Query("UPDATE tracks SET downloadState = 0, downloadProgress = 0, localFilePath = NULL, localFileSize = 0 WHERE serverId = :serverId")
    suspend fun clearAllDownloadsForServer(serverId: String)

    // ---- Local Search ----
    @Query("SELECT * FROM albums WHERE serverId = :serverId AND (name LIKE '%' || :query || '%' OR artistName LIKE '%' || :query || '%') ORDER BY name COLLATE NOCASE ASC LIMIT 30")
    fun searchAlbumsLocal(serverId: String, query: String): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM artists WHERE serverId = :serverId AND name LIKE '%' || :query || '%' ORDER BY name COLLATE NOCASE ASC LIMIT 20")
    fun searchArtistsLocal(serverId: String, query: String): Flow<List<ArtistEntity>>

    @Query("SELECT * FROM tracks WHERE serverId = :serverId AND (title LIKE '%' || :query || '%' OR artistName LIKE '%' || :query || '%' OR albumName LIKE '%' || :query || '%') ORDER BY title COLLATE NOCASE ASC LIMIT 50")
    fun searchTracksLocal(serverId: String, query: String): Flow<List<TrackEntity>>

    // ---- Playlists ----
    @Query("SELECT * FROM playlists WHERE serverId = :serverId ORDER BY name COLLATE NOCASE ASC")
    fun observePlaylists(serverId: String): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE serverId = :serverId AND id = :playlistId LIMIT 1")
    fun observePlaylist(serverId: String, playlistId: String): Flow<PlaylistEntity?>

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN playlist_tracks pt
            ON t.serverId = pt.serverId AND t.id = pt.trackId
        WHERE pt.serverId = :serverId AND pt.playlistId = :playlistId
        ORDER BY pt.position ASC
        """
    )
    fun observePlaylistTracks(serverId: String, playlistId: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM playlists WHERE serverId = :serverId")
    suspend fun getPlaylistsByServer(serverId: String): List<PlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylists(playlists: List<PlaylistEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE serverId = :serverId AND id = :playlistId")
    suspend fun deletePlaylist(serverId: String, playlistId: String)

    @Query("DELETE FROM playlists WHERE serverId = :serverId AND id IN (:ids)")
    suspend fun deletePlaylistsByIds(serverId: String, ids: List<String>)

    @Query("DELETE FROM playlist_tracks WHERE serverId = :serverId AND playlistId = :playlistId")
    suspend fun clearPlaylistTracks(serverId: String, playlistId: String)

    @Query("DELETE FROM playlist_tracks WHERE serverId = :serverId AND playlistId IN (:playlistIds)")
    suspend fun deletePlaylistRefsByPlaylistIds(serverId: String, playlistIds: List<String>)

    @Transaction
    suspend fun reconcilePlaylists(serverId: String, syncedPlaylists: List<PlaylistEntity>) {
        if (syncedPlaylists.isNotEmpty()) {
            upsertPlaylists(syncedPlaylists)
        }
        val syncedIds = syncedPlaylists.mapTo(HashSet(syncedPlaylists.size)) { it.id }
        val staleIds = getPlaylistsByServer(serverId)
            .map { it.id }
            .filterNot { it in syncedIds }
        staleIds.chunked(500).forEach { chunk ->
            deletePlaylistRefsByPlaylistIds(serverId, chunk)
            deletePlaylistsByIds(serverId, chunk)
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTrackRefs(refs: List<PlaylistTrackCrossRef>)

    @Transaction
    suspend fun replacePlaylistTracks(
        serverId: String,
        playlistId: String,
        refs: List<PlaylistTrackCrossRef>
    ) {
        clearPlaylistTracks(serverId, playlistId)
        if (refs.isNotEmpty()) {
            insertPlaylistTrackRefs(refs)
        }
    }

    // ---- Lyrics Cache ----
    @Query("SELECT * FROM lyrics_cache WHERE serverId = :serverId AND trackId = :trackId LIMIT 1")
    suspend fun getLyrics(serverId: String, trackId: String): LyricsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyrics(lyrics: LyricsCacheEntity)

    // ---- Pending Sync Actions ----
    @Query("SELECT * FROM pending_sync_actions WHERE serverId = :serverId ORDER BY createdAt ASC")
    suspend fun getPendingActions(serverId: String): List<PendingSyncActionEntity>

    @Query("SELECT COUNT(*) FROM pending_sync_actions WHERE serverId = :serverId")
    fun observePendingActionsCount(serverId: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPendingAction(action: PendingSyncActionEntity)

    @Query("DELETE FROM pending_sync_actions WHERE actionId = :actionId")
    suspend fun deletePendingAction(actionId: Long)

    // ---- Server Cleanup ----
    @Query("DELETE FROM artists WHERE serverId = :serverId")
    suspend fun deleteArtistsByServer(serverId: String)

    @Query("DELETE FROM albums WHERE serverId = :serverId")
    suspend fun deleteAlbumsByServer(serverId: String)

    @Query("DELETE FROM tracks WHERE serverId = :serverId")
    suspend fun deleteTracksByServer(serverId: String)

    @Query("DELETE FROM playlists WHERE serverId = :serverId")
    suspend fun deletePlaylistsByServer(serverId: String)

    @Query("DELETE FROM playlist_tracks WHERE serverId = :serverId")
    suspend fun deletePlaylistRefsByServer(serverId: String)

    @Query("DELETE FROM lyrics_cache WHERE serverId = :serverId")
    suspend fun deleteLyricsByServer(serverId: String)

    @Query("DELETE FROM pending_sync_actions WHERE serverId = :serverId")
    suspend fun deletePendingActionsByServer(serverId: String)

    @Transaction
    suspend fun wipeServerData(serverId: String) {
        deletePlaylistRefsByServer(serverId)
        deletePlaylistsByServer(serverId)
        deleteTracksByServer(serverId)
        deleteAlbumsByServer(serverId)
        deleteArtistsByServer(serverId)
        deleteLyricsByServer(serverId)
        deletePendingActionsByServer(serverId)
    }
}
