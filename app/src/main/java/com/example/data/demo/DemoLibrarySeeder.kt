package com.example.data.demo

import android.content.Context
import com.example.data.local.AlbumEntity
import com.example.data.local.ArtistEntity
import com.example.data.local.LibraryDao
import com.example.data.local.LyricsCacheEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackCrossRef
import com.example.data.local.ServerDao
import com.example.data.local.ServerProfileEntity
import com.example.data.local.TrackEntity
import com.example.data.model.DownloadState
import com.example.data.model.LyricLine
import com.example.data.repository.LyricsParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

object DemoLibrarySeeder {
    const val DEMO_SERVER_ID = "demo_navidrome_showcase"

    suspend fun ensureDemoLibrarySeeded(
        context: Context,
        serverDao: ServerDao,
        libraryDao: LibraryDao
    ): ServerProfileEntity = withContext(Dispatchers.IO) {
        val existing = serverDao.getServerById(DEMO_SERVER_ID)
        val server = existing ?: ServerProfileEntity(
            id = DEMO_SERVER_ID,
            name = "Navidrome · 示例曲库",
            baseUrl = "https://demo.sonicvault.local",
            username = "audiophile",
            password = "",
            useLegacyAuth = false,
            isDemo = true,
            serverType = "Navidrome (Demo)",
            serverVersion = "0.54.3",
            supportsOpenSubsonic = true,
            lastSyncedAt = System.currentTimeMillis()
        )
        serverDao.upsertServer(server)

        val artists = listOf(
            ArtistEntity(DEMO_SERVER_ID, "ar_1", "Klangwerk Ensemble", 2, "demo_art_1", true),
            ArtistEntity(DEMO_SERVER_ID, "ar_2", "Sora Takahashi", 2, "demo_art_2", true),
            ArtistEntity(DEMO_SERVER_ID, "ar_3", "Velvet Analog", 1, "demo_art_3", false),
            ArtistEntity(DEMO_SERVER_ID, "ar_4", "Nora & The Echoes", 1, "demo_art_4", false)
        )
        libraryDao.upsertArtists(artists)

        val albums = listOf(
            AlbumEntity(
                serverId = DEMO_SERVER_ID, id = "al_1", name = "Obsidian Resonance",
                artistId = "ar_1", artistName = "Klangwerk Ensemble", year = 2025, genre = "Ambient Jazz",
                songCount = 3, durationSec = 108, coverArtId = "demo_cover_amber", isStarred = true, isRecent = true, syncedOrder = 0,
                createdAt = "2025-11-18T10:00:00Z", playCount = 22
            ),
            AlbumEntity(
                serverId = DEMO_SERVER_ID, id = "al_2", name = "Tokyo After Rain",
                artistId = "ar_2", artistName = "Sora Takahashi", year = 2024, genre = "Lo-Fi Piano",
                songCount = 3, durationSec = 102, coverArtId = "demo_cover_teal", isStarred = true, isRecent = true, syncedOrder = 1,
                createdAt = "2025-07-04T14:30:00Z", playCount = 42
            ),
            AlbumEntity(
                serverId = DEMO_SERVER_ID, id = "al_3", name = "Warm Tape Sessions",
                artistId = "ar_3", artistName = "Velvet Analog", year = 2026, genre = "Indie Soul",
                songCount = 2, durationSec = 72, coverArtId = "demo_cover_coral", isStarred = false, isRecent = true, syncedOrder = 2,
                createdAt = "2026-03-22T09:15:00Z", playCount = 11
            ),
            AlbumEntity(
                serverId = DEMO_SERVER_ID, id = "al_4", name = "Nordic Light",
                artistId = "ar_4", artistName = "Nora & The Echoes", year = 2023, genre = "Chamber Pop",
                songCount = 2, durationSec = 68, coverArtId = "demo_cover_indigo", isStarred = false, isRecent = false, syncedOrder = 3,
                createdAt = "2024-02-10T18:45:00Z", playCount = 7
            )
        )
        libraryDao.upsertAlbums(albums)

        // Generate real playable local WAV preview files for offline-ready demo tracks
        val demoDir = File(context.filesDir, "demo_audio").apply { mkdirs() }
        val track1File = ensureAmbientWav(File(demoDir, "tr_1.wav"), doubleArrayOf(220.0, 277.18, 329.63, 440.0), 36)
        val track2File = ensureAmbientWav(File(demoDir, "tr_2.wav"), doubleArrayOf(196.0, 246.94, 293.66, 392.0), 36)
        val track4File = ensureAmbientWav(File(demoDir, "tr_4.wav"), doubleArrayOf(261.63, 329.63, 392.0, 493.88), 34)

        val tracks = listOf(
            TrackEntity(
                DEMO_SERVER_ID, "tr_1", "al_1", "ar_1", "Midnight Vinyl Prelude", "Obsidian Resonance", "Klangwerk Ensemble",
                1, 1, 36, 1411, "flac", track1File.length(), "demo_cover_amber", true, 12,
                DownloadState.DOWNLOADED.value, 1f, track1File.absolutePath, track1File.length()
            ),
            TrackEntity(
                DEMO_SERVER_ID, "tr_2", "al_1", "ar_1", "Amber Needle Drop", "Obsidian Resonance", "Klangwerk Ensemble",
                2, 1, 36, 1411, "flac", track2File.length(), "demo_cover_amber", false, 6,
                DownloadState.DOWNLOADED.value, 1f, track2File.absolutePath, track2File.length()
            ),
            TrackEntity(
                DEMO_SERVER_ID, "tr_3", "al_1", "ar_1", "Velvet Subharmonic", "Obsidian Resonance", "Klangwerk Ensemble",
                3, 1, 36, 980, "flac", 4_200_000L, "demo_cover_amber", true, 4,
                DownloadState.NOT_DOWNLOADED.value, 0f, null, 0L
            ),
            TrackEntity(
                DEMO_SERVER_ID, "tr_4", "al_2", "ar_2", "Shibuya Neon Mist", "Tokyo After Rain", "Sora Takahashi",
                1, 1, 34, 1411, "flac", track4File.length(), "demo_cover_teal", true, 19,
                DownloadState.DOWNLOADED.value, 1f, track4File.absolutePath, track4File.length()
            ),
            TrackEntity(
                DEMO_SERVER_ID, "tr_5", "al_2", "ar_2", "Paper Lantern Waltz", "Tokyo After Rain", "Sora Takahashi",
                2, 1, 34, 320, "mp3", 2_900_000L, "demo_cover_teal", false, 8,
                DownloadState.NOT_DOWNLOADED.value, 0f, null, 0L
            ),
            TrackEntity(
                DEMO_SERVER_ID, "tr_6", "al_2", "ar_2", "Last Train to Kichijoji", "Tokyo After Rain", "Sora Takahashi",
                3, 1, 34, 1411, "flac", 3_800_000L, "demo_cover_teal", true, 15,
                DownloadState.NOT_DOWNLOADED.value, 0f, null, 0L
            ),
            TrackEntity(
                DEMO_SERVER_ID, "tr_7", "al_3", "ar_3", "Cassette Warmth 1984", "Warm Tape Sessions", "Velvet Analog",
                1, 1, 36, 320, "mp3", 3_100_000L, "demo_cover_coral", false, 5,
                DownloadState.NOT_DOWNLOADED.value, 0f, null, 0L
            ),
            TrackEntity(
                DEMO_SERVER_ID, "tr_8", "al_3", "ar_3", "Golden Hour Rhodes", "Warm Tape Sessions", "Velvet Analog",
                2, 1, 36, 1411, "flac", 4_500_000L, "demo_cover_coral", true, 11,
                DownloadState.NOT_DOWNLOADED.value, 0f, null, 0L
            ),
            TrackEntity(
                DEMO_SERVER_ID, "tr_9", "al_4", "ar_4", "Fjord Morning", "Nordic Light", "Nora & The Echoes",
                1, 1, 34, 1411, "flac", 4_100_000L, "demo_cover_indigo", false, 3,
                DownloadState.NOT_DOWNLOADED.value, 0f, null, 0L
            ),
            TrackEntity(
                DEMO_SERVER_ID, "tr_10", "al_4", "ar_4", "Aurora Cello Drift", "Nordic Light", "Nora & The Echoes",
                2, 1, 34, 1411, "flac", 3_900_000L, "demo_cover_indigo", false, 2,
                DownloadState.NOT_DOWNLOADED.value, 0f, null, 0L
            )
        )
        libraryDao.upsertTracks(tracks)

        val playlists = listOf(
            PlaylistEntity(DEMO_SERVER_ID, "pl_1", "深夜黑胶精选", "适合独处与阅读的无损器乐", 4, 142, "demo_cover_amber"),
            PlaylistEntity(DEMO_SERVER_ID, "pl_2", "通勤离线必听", "已同步至本地，地铁断网畅听", 3, 106, "demo_cover_teal")
        )
        libraryDao.upsertPlaylists(playlists)
        libraryDao.replacePlaylistTracks(
            DEMO_SERVER_ID,
            "pl_1",
            listOf(
                PlaylistTrackCrossRef(DEMO_SERVER_ID, "pl_1", "tr_1", 0),
                PlaylistTrackCrossRef(DEMO_SERVER_ID, "pl_1", "tr_4", 1),
                PlaylistTrackCrossRef(DEMO_SERVER_ID, "pl_1", "tr_8", 2),
                PlaylistTrackCrossRef(DEMO_SERVER_ID, "pl_1", "tr_6", 3)
            )
        )
        libraryDao.replacePlaylistTracks(
            DEMO_SERVER_ID,
            "pl_2",
            listOf(
                PlaylistTrackCrossRef(DEMO_SERVER_ID, "pl_2", "tr_1", 0),
                PlaylistTrackCrossRef(DEMO_SERVER_ID, "pl_2", "tr_2", 1),
                PlaylistTrackCrossRef(DEMO_SERVER_ID, "pl_2", "tr_4", 2)
            )
        )

        // Seed rich synced LRC lyrics so scrolling & click-to-seek lyrics work immediately in demo mode
        val sampleLyrics1 = listOf(
            LyricLine(0L, "♪ 唱针轻落，午夜黑胶缓缓旋转 ♪"),
            LyricLine(4000L, "城市的喧嚣退至窗外微光"),
            LyricLine(8500L, "每一道纹路都珍藏着未眠的旋律"),
            LyricLine(13000L, "暖琥珀色在暗夜里静静流淌"),
            LyricLine(17500L, "Subsonic 云端曲库，此刻尽在掌心"),
            LyricLine(22000L, "无需等待缓冲，让声音穿越时间"),
            LyricLine(26500L, "点击任意一行歌词即可精准跳转进度"),
            LyricLine(31000L, "♪ 尾声渐隐，余韵悠长 ♪")
        )
        val sampleLyrics4 = listOf(
            LyricLine(0L, "♪ 雨后的涩谷街头，霓虹倒映水洼 ♪"),
            LyricLine(4500L, "钢琴声穿过潮湿的夜风"),
            LyricLine(9000L, "耳机里是刚同步完成的无损音轨"),
            LyricLine(13500L, "每一帧律动都清澈而从容"),
            LyricLine(18000L, "无论在线流式还是离线缓存"),
            LyricLine(23000L, "属于你的私藏音乐永不失联"),
            LyricLine(28000L, "♪ 晚安，东京的雨夜 ♪")
        )
        for (tr in tracks) {
            val lines = if (tr.albumId == "al_2") sampleLyrics4 else sampleLyrics1
            libraryDao.upsertLyrics(
                LyricsCacheEntity(
                    serverId = DEMO_SERVER_ID,
                    trackId = tr.id,
                    isSynced = true,
                    serializedLines = LyricsParser.serialize(lines),
                    source = "OpenSubsonic Synced LRC"
                )
            )
        }
        server
    }

    suspend fun ensureDemoTrackAudioFile(context: Context, trackId: String): File = withContext(Dispatchers.IO) {
        val demoDir = File(context.filesDir, "demo_audio").apply { mkdirs() }
        val chords = when (trackId) {
            "tr_1" -> doubleArrayOf(220.0, 277.18, 329.63, 440.0)
            "tr_2" -> doubleArrayOf(196.0, 246.94, 293.66, 392.0)
            "tr_3" -> doubleArrayOf(174.61, 220.0, 261.63, 349.23)
            "tr_4" -> doubleArrayOf(261.63, 329.63, 392.0, 493.88)
            "tr_5" -> doubleArrayOf(293.66, 369.99, 440.0, 554.37)
            "tr_6" -> doubleArrayOf(246.94, 311.13, 369.99, 493.88)
            else -> doubleArrayOf(233.08, 293.66, 349.23, 466.16)
        }
        val safeId = trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        ensureAmbientWav(File(demoDir, "$safeId.wav"), chords, 34)
    }

    /**
     * Synthesizes a soft warm ambient pad WAV file so demo playback produces real audible music.
     */
    private fun ensureAmbientWav(target: File, freqs: DoubleArray, durationSeconds: Int): File {
        if (target.exists() && target.length() > 1000L) return target
        val sampleRate = 22050
        val totalSamples = sampleRate * durationSeconds
        val dataSize = totalSamples * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2) // Byte rate
            putShort(2) // Block align
            putShort(16) // Bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        val pcmBytes = ByteArray(dataSize)
        val bb = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            // Gentle breathing LFO + fade-in/fade-out envelope
            val fadeIn = (t / 1.5).coerceAtMost(1.0)
            val fadeOut = ((durationSeconds - t) / 2.0).coerceIn(0.0, 1.0)
            val lfo = 0.72 + 0.28 * sin(2.0 * PI * 0.22 * t)
            var sample = 0.0
            for (idx in freqs.indices) {
                val detune = 1.0 + idx * 0.0012 * sin(2.0 * PI * 0.15 * t)
                val f = freqs[idx] * detune
                sample += sin(2.0 * PI * f * t) / freqs.size
            }
            // Add subtle warm melody chime every 4 seconds
            val beatPhase = t % 4.0
            val chimeEnv = if (beatPhase < 1.8) kotlin.math.exp(-beatPhase * 2.4) else 0.0
            val chimeFreq = freqs[(t.toInt() / 4) % freqs.size] * 2.0
            sample = sample * 0.65 + sin(2.0 * PI * chimeFreq * t) * chimeEnv * 0.25

            val value = (sample * lfo * fadeIn * fadeOut * 11000.0)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            bb.putShort(value)
        }
        FileOutputStream(target).use { fos ->
            fos.write(header)
            fos.write(pcmBytes)
        }
        return target
    }
}
