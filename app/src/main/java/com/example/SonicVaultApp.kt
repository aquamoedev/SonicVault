package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.SonicDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.SubsonicClientFactory
import com.example.data.repository.SubsonicRepository
import com.example.playback.OfflineDownloadManager
import com.example.playback.PlaybackController
import java.io.File

class SonicVaultApp : Application(), ImageLoaderFactory {

    lateinit var database: SonicDatabase
        private set
    lateinit var preferences: UserPreferencesRepository
        private set
    lateinit var clientFactory: SubsonicClientFactory
        private set
    lateinit var repository: SubsonicRepository
        private set
    lateinit var downloadManager: OfflineDownloadManager
        private set
    lateinit var playbackController: PlaybackController
        private set

    override fun onCreate() {
        super.onCreate()
        database = SonicDatabase.getInstance(this)
        preferences = UserPreferencesRepository(this)
        clientFactory = SubsonicClientFactory()
        repository = SubsonicRepository(
            context = this,
            serverDao = database.serverDao(),
            libraryDao = database.libraryDao(),
            prefs = preferences,
            clientFactory = clientFactory
        )
        downloadManager = OfflineDownloadManager(
            context = this,
            serverDao = database.serverDao(),
            libraryDao = database.libraryDao(),
            prefs = preferences,
            okHttpClient = clientFactory.okHttpClient
        )
        playbackController = PlaybackController(
            context = this,
            repository = repository,
            prefs = preferences,
            downloadManager = downloadManager
        )
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(clientFactory.okHttpClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.28)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "cover_art_cache"))
                    .maxSizeBytes(120L * 1024L * 1024L)
                    .build()
            }
            // Subsonic servers frequently omit Cache-Control headers; caching locally prevents cover flashes
            .respectCacheHeaders(false)
            .crossfade(false)
            .build()
    }
}
