package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    DARK("dark"),
    LIGHT("light");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: DARK
    }
}

enum class StreamBitrate(val kbps: Int, val label: String) {
    ORIGINAL(0, "无损"),
    HIGH_320(320, "极高 320 kbps"),
    MEDIUM_192(192, "标准 192 kbps"),
    LOW_128(128, "省流 128 kbps");

    companion object {
        fun fromKbps(kbps: Int): StreamBitrate = entries.firstOrNull { it.kbps == kbps } ?: ORIGINAL
    }
}

enum class CacheSizeLimit(val mb: Int, val label: String) {
    MB_500(500, "500 MB"),
    GB_1(1024, "1 GB"),
    GB_2(2048, "2 GB"),
    GB_5(5120, "5 GB"),
    UNLIMITED(0, "无限制");

    companion object {
        fun fromMb(mb: Int): CacheSizeLimit = entries.firstOrNull { it.mb == mb } ?: GB_1
    }
}

enum class BluetoothLyricsMode(val key: String, val label: String) {
    BLUETOOTH_ONLY("bluetooth_only", "仅蓝牙设备"),
    ALWAYS("always", "始终开启"),
    OFF("off", "关闭");

    companion object {
        fun fromKey(key: String?): BluetoothLyricsMode =
            entries.firstOrNull { it.key == key } ?: BLUETOOTH_ONLY
    }
}

enum class AlbumSortOrder(val key: String, val label: String) {
    NAME("name", "名称"),
    DATE_ADDED("date_added", "加入时间"),
    PLAY_COUNT("play_count", "收听次数");

    companion object {
        fun fromKey(key: String?): AlbumSortOrder =
            entries.firstOrNull { it.key == key } ?: NAME
    }
}

enum class DownloadState(val value: Int) {
    NOT_DOWNLOADED(0),
    DOWNLOADING(1),
    DOWNLOADED(2),
    FAILED(3);

    companion object {
        fun fromValue(v: Int): DownloadState = entries.firstOrNull { it.value == v } ?: NOT_DOWNLOADED
    }
}

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data class Syncing(val message: String) : SyncStatus
    data class Success(val summary: String, val timestamp: Long = System.currentTimeMillis()) : SyncStatus
    data class Error(val message: String) : SyncStatus
}

data class LyricLine(
    val timestampMs: Long?,
    val text: String
)

data class TrackLyrics(
    val trackId: String,
    val isSynced: Boolean,
    val lines: List<LyricLine>,
    val source: String = ""
)

data class PingResult(
    val ok: Boolean,
    val serverVersion: String = "",
    val type: String = "",
    val isOpenSubsonic: Boolean = false,
    val errorMessage: String? = null
)

// ==================== Subsonic JSON DTOs ====================

@JsonClass(generateAdapter = true)
data class SubsonicEnvelope(
    @Json(name = "subsonic-response") val response: SubsonicResponse?
)

@JsonClass(generateAdapter = true)
data class SubsonicResponse(
    val status: String = "",
    val version: String = "",
    val type: String? = null,
    val serverVersion: String? = null,
    val openSubsonic: Boolean? = null,
    val error: SubsonicError? = null,
    val albumList2: SubsonicAlbumList2? = null,
    val artists: SubsonicArtistsWrapper? = null,
    val artist: SubsonicArtistDetail? = null,
    val album: SubsonicAlbumDetail? = null,
    val directory: SubsonicDirectory? = null,
    val playlists: SubsonicPlaylistsWrapper? = null,
    val playlist: SubsonicPlaylistDetail? = null,
    val starred2: SubsonicStarred2? = null,
    val searchResult3: SubsonicSearchResult3? = null,
    val lyrics: SubsonicPlainLyrics? = null,
    val lyricsList: SubsonicLyricsList? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicError(
    val code: Int? = null,
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicAlbumList2(
    val album: List<SubsonicAlbumDto>? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicAlbumDto(
    val id: String = "",
    val name: String = "",
    val title: String? = null,
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val songCount: Int = 0,
    val duration: Int = 0,
    val year: Int? = null,
    val genre: String? = null,
    val starred: String? = null,
    val created: String? = null,
    val playCount: Int? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicAlbumDetail(
    val id: String? = null,
    val name: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val songCount: Int? = null,
    val duration: Int? = null,
    val year: Int? = null,
    val genre: String? = null,
    val starred: String? = null,
    val song: List<SubsonicTrackDto>? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicDirectory(
    val id: String? = null,
    val name: String? = null,
    val child: List<SubsonicTrackDto>? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicArtistsWrapper(
    val index: List<SubsonicArtistIndex>? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicArtistIndex(
    val name: String = "",
    val artist: List<SubsonicArtistDto>? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicArtistDto(
    val id: String = "",
    val name: String = "",
    val coverArt: String? = null,
    val albumCount: Int = 0,
    val starred: String? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicArtistDetail(
    val id: String = "",
    val name: String = "",
    val coverArt: String? = null,
    val albumCount: Int = 0,
    val starred: String? = null,
    val album: List<SubsonicAlbumDto>? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicTrackDto(
    val id: String? = null,
    val title: String? = null,
    val isDir: Boolean? = null,
    val album: String? = null,
    val albumId: String? = null,
    val artist: String? = null,
    val artistId: String? = null,
    val track: Int? = null,
    val discNumber: Int? = null,
    val year: Int? = null,
    val genre: String? = null,
    val coverArt: String? = null,
    val size: Long? = null,
    val suffix: String? = null,
    val duration: Int? = null,
    val bitRate: Int? = null,
    val starred: String? = null,
    val playCount: Int? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicPlaylistsWrapper(
    val playlist: List<SubsonicPlaylistDto>? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicPlaylistDto(
    val id: String = "",
    val name: String = "",
    val comment: String? = null,
    val songCount: Int = 0,
    val duration: Int = 0,
    val coverArt: String? = null,
    val changed: String? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicPlaylistDetail(
    val id: String = "",
    val name: String = "",
    val comment: String? = null,
    val songCount: Int = 0,
    val duration: Int = 0,
    val coverArt: String? = null,
    val changed: String? = null,
    val entry: List<SubsonicTrackDto>? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicStarred2(
    val artist: List<SubsonicArtistDto>? = null,
    val album: List<SubsonicAlbumDto>? = null,
    val song: List<SubsonicTrackDto>? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicSearchResult3(
    val artist: List<SubsonicArtistDto>? = null,
    val album: List<SubsonicAlbumDto>? = null,
    val song: List<SubsonicTrackDto>? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicPlainLyrics(
    val artist: String? = null,
    val title: String? = null,
    val value: String? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicLyricsList(
    val structuredLyrics: List<SubsonicStructuredLyrics>? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicStructuredLyrics(
    val displayArtist: String? = null,
    val displayTitle: String? = null,
    val lang: String? = null,
    val synced: Boolean = false,
    val line: List<SubsonicStructuredLyricLine>? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicStructuredLyricLine(
    val value: String = "",
    val start: Long? = null
)
