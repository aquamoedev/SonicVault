package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "server_profiles")
data class ServerProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val baseUrl: String,
    val username: String,
    val password: String,
    val useLegacyAuth: Boolean = false,
    val isDemo: Boolean = false,
    val serverType: String = "Subsonic",
    val serverVersion: String = "",
    val supportsOpenSubsonic: Boolean = false,
    val lastSyncedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "artists",
    primaryKeys = ["serverId", "id"],
    indices = [Index("serverId")]
)
data class ArtistEntity(
    val serverId: String,
    val id: String,
    val name: String,
    val albumCount: Int = 0,
    val coverArtId: String? = null,
    val isStarred: Boolean = false
)

@Entity(
    tableName = "albums",
    primaryKeys = ["serverId", "id"],
    indices = [Index("serverId"), Index("artistId")]
)
data class AlbumEntity(
    val serverId: String,
    val id: String,
    val name: String,
    val artistId: String = "",
    val artistName: String = "",
    val year: Int? = null,
    val genre: String? = null,
    val songCount: Int = 0,
    val durationSec: Int = 0,
    val coverArtId: String? = null,
    val isStarred: Boolean = false,
    val isRecent: Boolean = false,
    val syncedOrder: Int = 0,
    val createdAt: String = "",
    val playCount: Int = 0
)

@Entity(
    tableName = "tracks",
    primaryKeys = ["serverId", "id"],
    indices = [Index("serverId"), Index("albumId"), Index("artistId")]
)
data class TrackEntity(
    val serverId: String,
    val id: String,
    val albumId: String = "",
    val artistId: String = "",
    val title: String,
    val albumName: String = "",
    val artistName: String = "",
    val trackNumber: Int = 0,
    val discNumber: Int = 1,
    val durationSec: Int = 0,
    val bitRate: Int? = null,
    val suffix: String? = null,
    val sizeBytes: Long = 0L,
    val coverArtId: String? = null,
    val isStarred: Boolean = false,
    val playCount: Int = 0,
    val downloadState: Int = 0, // DownloadState.value
    val downloadProgress: Float = 0f,
    val localFilePath: String? = null,
    val localFileSize: Long = 0L
)

@Entity(
    tableName = "playlists",
    primaryKeys = ["serverId", "id"],
    indices = [Index("serverId")]
)
data class PlaylistEntity(
    val serverId: String,
    val id: String,
    val name: String,
    val comment: String = "",
    val songCount: Int = 0,
    val durationSec: Int = 0,
    val coverArtId: String? = null,
    val changedAt: String = ""
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["serverId", "playlistId", "position"],
    indices = [Index("serverId"), Index("playlistId"), Index("trackId")]
)
data class PlaylistTrackCrossRef(
    val serverId: String,
    val playlistId: String,
    val trackId: String,
    val position: Int
)

@Entity(
    tableName = "lyrics_cache",
    primaryKeys = ["serverId", "trackId"]
)
data class LyricsCacheEntity(
    val serverId: String,
    val trackId: String,
    val isSynced: Boolean,
    val serializedLines: String,
    val source: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "pending_sync_actions")
data class PendingSyncActionEntity(
    @PrimaryKey(autoGenerate = true) val actionId: Long = 0,
    val serverId: String,
    val actionType: String, // STAR_TRACK, UNSTAR_TRACK, STAR_ALBUM, UNSTAR_ALBUM, SCROBBLE
    val targetId: String,
    val payload: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
