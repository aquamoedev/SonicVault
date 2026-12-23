package com.example.playback

import android.content.Context
import com.example.data.demo.DemoLibrarySeeder
import com.example.data.local.LibraryDao
import com.example.data.local.ServerDao
import com.example.data.local.TrackEntity
import com.example.data.model.DownloadState
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.SubsonicAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

class OfflineDownloadManager(
    private val context: Context,
    private val serverDao: ServerDao,
    private val libraryDao: LibraryDao,
    private val prefs: UserPreferencesRepository,
    private val okHttpClient: OkHttpClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val evictMutex = Mutex()

    @Volatile
    private var activePlayingTrackKey: String? = null

    private val cacheRoot: File
        get() = File(context.filesDir, "offline_cache").apply { mkdirs() }

    /**
     * Automatically caches a track when played, or refreshes its LRU access timestamp if already cached.
     */
    fun cacheTrackOnPlay(track: TrackEntity) {
        activePlayingTrackKey = "${track.serverId}:${track.id}"
        scope.launch {
            val fresh = libraryDao.getTrackById(track.serverId, track.id) ?: track
            val existingFile = fresh.localFilePath?.let { File(it) }
            if (fresh.downloadState == DownloadState.DOWNLOADED.value && existingFile != null && existingFile.exists()) {
                runCatching { existingFile.setLastModified(System.currentTimeMillis()) }
                return@launch
            }
            if (prefs.offlineModeOnly.first()) return@launch
            downloadTrack(fresh)
        }
    }

    /**
     * Automatically caches all starred tracks in the background (exempt from auto-cache LRU eviction).
     */
    fun cacheStarredTracks(tracks: List<TrackEntity>) {
        if (tracks.isEmpty()) return
        scope.launch {
            if (prefs.offlineModeOnly.first()) return@launch
            tracks.filter {
                it.isStarred &&
                    it.downloadState != DownloadState.DOWNLOADED.value &&
                    it.downloadState != DownloadState.DOWNLOADING.value
            }.forEach { downloadTrack(it) }
        }
    }

    fun downloadTrack(track: TrackEntity) {
        val key = "${track.serverId}:${track.id}"
        if (activeJobs[key]?.isActive == true) return

        val job = scope.launch {
            try {
                libraryDao.updateDownloadStatus(
                    serverId = track.serverId,
                    trackId = track.id,
                    state = DownloadState.DOWNLOADING.value,
                    progress = 0.05f,
                    path = track.localFilePath,
                    size = track.localFileSize
                )

                val server = serverDao.getServerById(track.serverId)
                if (server == null) {
                    markFailed(track)
                    return@launch
                }

                if (server.isDemo) {
                    val file = DemoLibrarySeeder.ensureDemoTrackAudioFile(context, track.id)
                    runCatching { file.setLastModified(System.currentTimeMillis()) }
                    libraryDao.updateDownloadStatus(
                        serverId = track.serverId,
                        trackId = track.id,
                        state = DownloadState.DOWNLOADED.value,
                        progress = 1f,
                        path = file.absolutePath,
                        size = file.length()
                    )
                    enforceAutoCacheLimitInternal()
                    return@launch
                }

                val url = SubsonicAuth.buildDownloadUrl(server, track.id)
                if (url == null) {
                    markFailed(track)
                    return@launch
                }

                val targetFile = resolveSafeTrackFile(track.serverId, track.id, track.suffix)
                val partFile = File(targetFile.parentFile, "${targetFile.name}.part")
                val request = Request.Builder().url(url).build()

                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        markFailed(track)
                        return@launch
                    }
                    val body = response.body ?: run {
                        markFailed(track)
                        return@launch
                    }
                    val totalBytes = body.contentLength().takeIf { it > 0L } ?: track.sizeBytes.coerceAtLeast(1L)
                    var downloaded = 0L
                    var lastReported = 0f

                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                output.write(buffer, 0, read)
                                downloaded += read
                                val progress = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0.05f, 0.99f)
                                if (progress - lastReported >= 0.08f) {
                                    lastReported = progress
                                    libraryDao.updateDownloadStatus(
                                        serverId = track.serverId,
                                        trackId = track.id,
                                        state = DownloadState.DOWNLOADING.value,
                                        progress = progress,
                                        path = null,
                                        size = downloaded
                                    )
                                }
                            }
                            output.flush()
                        }
                    }

                    if (targetFile.exists()) targetFile.delete()
                    val renamed = partFile.renameTo(targetFile)
                    if (!renamed) {
                        partFile.copyTo(targetFile, overwrite = true)
                        partFile.delete()
                    }
                    runCatching { targetFile.setLastModified(System.currentTimeMillis()) }
                    libraryDao.updateDownloadStatus(
                        serverId = track.serverId,
                        trackId = track.id,
                        state = DownloadState.DOWNLOADED.value,
                        progress = 1f,
                        path = targetFile.absolutePath,
                        size = targetFile.length()
                    )
                    enforceAutoCacheLimitInternal()
                }
            } catch (_: Exception) {
                markFailed(track)
            } finally {
                activeJobs.remove(key)
            }
        }
        activeJobs[key] = job
    }

    fun downloadTracks(tracks: List<TrackEntity>) {
        tracks.filter { it.downloadState != DownloadState.DOWNLOADED.value }
            .forEach { downloadTrack(it) }
    }

    /**
     * Enforces the user's configured cache size limit strictly on auto-cached (non-starred) tracks
     * using Least-Recently-Used (LRU) eviction. Starred tracks are always kept.
     */
    fun enforceAutoCacheLimit() {
        scope.launch {
            enforceAutoCacheLimitInternal()
        }
    }

    private suspend fun enforceAutoCacheLimitInternal() = evictMutex.withLock {
        val limitMb = prefs.autoCacheLimit.first().mb
        if (limitMb <= 0) return@withLock // Unlimited

        val limitBytes = limitMb.toLong() * 1024L * 1024L
        val allCached = libraryDao.getAllDownloadedTracks()

        // Starred tracks are exempt from the auto-cache size limit
        val autoCached = allCached.filter { !it.isStarred }
        var totalAutoBytes = autoCached.sumOf { track ->
            val f = track.localFilePath?.let { File(it) }
            if (f != null && f.exists()) f.length() else track.localFileSize
        }

        if (totalAutoBytes <= limitBytes) return@withLock

        // Sort oldest-accessed first (LRU); never evict the track currently playing
        val evictable = autoCached
            .filter { "${it.serverId}:${it.id}" != activePlayingTrackKey }
            .sortedBy { track ->
                val f = track.localFilePath?.let { File(it) }
                if (f != null && f.exists()) f.lastModified() else 0L
            }

        val canonicalRoot = cacheRoot.canonicalPath
        for (track in evictable) {
            if (totalAutoBytes <= limitBytes) break
            val f = track.localFilePath?.let { File(it) }
            val fileBytes = if (f != null && f.exists()) f.length() else track.localFileSize
            if (f != null && f.exists() && f.canonicalPath.startsWith(canonicalRoot + File.separator)) {
                f.delete()
            }
            libraryDao.updateDownloadStatus(
                serverId = track.serverId,
                trackId = track.id,
                state = DownloadState.NOT_DOWNLOADED.value,
                progress = 0f,
                path = null,
                size = 0L
            )
            totalAutoBytes = (totalAutoBytes - fileBytes).coerceAtLeast(0L)
        }
    }

    fun removeDownload(track: TrackEntity) {
        val key = "${track.serverId}:${track.id}"
        activeJobs.remove(key)?.cancel()
        scope.launch {
            track.localFilePath?.let { path ->
                val f = File(path)
                val canonicalRoot = cacheRoot.canonicalPath
                if (f.exists() && f.canonicalPath.startsWith(canonicalRoot + File.separator)) {
                    f.delete()
                }
            }
            libraryDao.updateDownloadStatus(
                serverId = track.serverId,
                trackId = track.id,
                state = DownloadState.NOT_DOWNLOADED.value,
                progress = 0f,
                path = null,
                size = 0L
            )
        }
    }

    fun clearDownloadsForServer(serverId: String) {
        scope.launch {
            val safeServer = sanitizeSegment(serverId)
            val serverDir = File(cacheRoot, safeServer)
            if (serverDir.exists() && serverDir.canonicalPath.startsWith(cacheRoot.canonicalPath + File.separator)) {
                serverDir.deleteRecursively()
            }
            libraryDao.clearAllDownloadsForServer(serverId)
        }
    }

    private suspend fun markFailed(track: TrackEntity) {
        libraryDao.updateDownloadStatus(
            serverId = track.serverId,
            trackId = track.id,
            state = DownloadState.FAILED.value,
            progress = 0f,
            path = null,
            size = 0L
        )
    }

    private fun resolveSafeTrackFile(serverId: String, trackId: String, suffix: String?): File {
        val safeServer = sanitizeSegment(serverId)
        val safeTrack = sanitizeSegment(trackId)
        val safeExt = sanitizeSegment(suffix?.lowercase() ?: "audio").take(8).ifEmpty { "audio" }
        val serverDir = File(cacheRoot, safeServer).apply { mkdirs() }
        val target = File(serverDir, "$safeTrack.$safeExt")
        require(target.canonicalPath.startsWith(cacheRoot.canonicalPath + File.separator)) {
            "Resolved offline file escapes cache directory"
        }
        return target
    }

    private fun sanitizeSegment(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifEmpty { "item" }
}
