package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.data.demo.DemoLibrarySeeder
import com.example.data.local.ServerProfileEntity
import com.example.data.local.TrackEntity
import com.example.data.model.BluetoothLyricsMode
import com.example.data.model.TrackLyrics
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.SubsonicAuth
import com.example.data.repository.SubsonicRepository
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class PlaybackState(
    val queue: List<TrackEntity> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val lyrics: TrackLyrics? = null,
    val isLoadingLyrics: Boolean = false,
    val errorMessage: String? = null
) {
    val currentTrack: TrackEntity?
        get() = queue.getOrNull(currentIndex)
}

class PlaybackController(
    private val context: Context,
    private val repository: SubsonicRepository,
    private val prefs: UserPreferencesRepository,
    private val downloadManager: OfflineDownloadManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val bluetoothAudioMonitor = BluetoothAudioMonitor(context)
    val isBluetoothAudioConnected: StateFlow<Boolean> = bluetoothAudioMonitor.isBluetoothAudioConnected

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var positionTickerJob: Job? = null
    private var lyricsJob: Job? = null
    private var scrobbledTrackKey: String? = null
    private var bluetoothLyricsMode: BluetoothLyricsMode = BluetoothLyricsMode.BLUETOOTH_ONLY
    private var bluetoothLyricsOffsetMs: Int = 1000
    private var lastPushedLyricSignature: String? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startPositionTicker() else stopPositionTicker()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val ctrl = mediaController ?: return
            _state.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    durationMs = ctrl.duration.coerceAtLeast(0L)
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val ctrl = mediaController ?: return
            val idx = ctrl.currentMediaItemIndex
            _state.update {
                it.copy(
                    currentIndex = idx,
                    positionMs = 0L,
                    durationMs = ctrl.duration.coerceAtLeast(0L),
                    errorMessage = null
                )
            }
            scrobbledTrackKey = null
            onCurrentTrackChanged()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _state.update { it.copy(repeatMode = repeatMode) }
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "播放出错：${error.localizedMessage ?: "无法解码或连接音频流"}"
                )
            }
        }
    }

    init {
        connectToService()
        observeBluetoothLyricsTriggers()
    }

    private fun observeBluetoothLyricsTriggers() {
        scope.launch {
            prefs.bluetoothLyricsMode.collect { mode ->
                bluetoothLyricsMode = mode
                syncBluetoothCarLyrics()
            }
        }
        scope.launch {
            prefs.bluetoothLyricsOffsetMs.collect { offsetMs ->
                bluetoothLyricsOffsetMs = offsetMs
                syncBluetoothCarLyrics()
            }
        }
        scope.launch {
            bluetoothAudioMonitor.isBluetoothAudioConnected.collect {
                syncBluetoothCarLyrics()
            }
        }
    }

    private fun connectToService() {
        val token = SessionToken(context, ComponentName(context, SonicPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val ctrl = future.get()
                mediaController = ctrl
                ctrl.addListener(playerListener)
                _state.update {
                    it.copy(
                        isPlaying = ctrl.isPlaying,
                        shuffleEnabled = ctrl.shuffleModeEnabled,
                        repeatMode = ctrl.repeatMode,
                        positionMs = ctrl.currentPosition.coerceAtLeast(0L),
                        durationMs = ctrl.duration.coerceAtLeast(0L)
                    )
                }
                if (ctrl.isPlaying) startPositionTicker()
                syncBluetoothCarLyrics(ctrl.currentPosition.coerceAtLeast(0L))
            }
        }, MoreExecutors.directExecutor())
    }

    fun playTracks(tracks: List<TrackEntity>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        scope.launch {
            val server = repository.getActiveServerNow()
            val offlineOnly = prefs.offlineModeOnly.first()
            val bitrateKbps = prefs.streamBitrate.first().kbps

            val mediaItems = withContext(Dispatchers.IO) {
                tracks.mapNotNull { track ->
                    buildMediaItem(track, server, offlineOnly, bitrateKbps)?.let { track to it }
                }
            }
            if (mediaItems.isEmpty()) {
                _state.update { it.copy(errorMessage = "当前处于离线模式，所选曲目尚未下载缓存") }
                return@launch
            }
            val targetTrack = tracks[safeIndex]
            val resolvedIndex = mediaItems.indexOfFirst { it.first.id == targetTrack.id }.coerceAtLeast(0)
            val resolvedTracks = mediaItems.map { it.first }
            val resolvedItems = mediaItems.map { it.second }

            _state.update {
                it.copy(
                    queue = resolvedTracks,
                    currentIndex = resolvedIndex,
                    positionMs = 0L,
                    durationMs = (resolvedTracks[resolvedIndex].durationSec * 1000L),
                    errorMessage = null
                )
            }
            scrobbledTrackKey = null

            val ctrl = mediaController
            if (ctrl != null) {
                ctrl.setMediaItems(resolvedItems, resolvedIndex, 0L)
                ctrl.prepare()
                ctrl.play()
            }
            onCurrentTrackChanged()
        }
    }

    fun playNext(track: TrackEntity) {
        scope.launch {
            val currentQueue = _state.value.queue.toMutableList()
            if (currentQueue.isEmpty()) {
                playTracks(listOf(track), 0)
                return@launch
            }
            val server = repository.getActiveServerNow()
            val offlineOnly = prefs.offlineModeOnly.first()
            val bitrateKbps = prefs.streamBitrate.first().kbps
            val item = withContext(Dispatchers.IO) { buildMediaItem(track, server, offlineOnly, bitrateKbps) }
            if (item == null) {
                _state.update { it.copy(errorMessage = "离线模式下无法添加未缓存曲目") }
                return@launch
            }
            val insertIndex = (_state.value.currentIndex + 1).coerceIn(0, currentQueue.size)
            currentQueue.add(insertIndex, track)
            _state.update { it.copy(queue = currentQueue) }
            mediaController?.addMediaItem(insertIndex, item)
        }
    }

    fun appendToQueue(track: TrackEntity) {
        scope.launch {
            val currentQueue = _state.value.queue.toMutableList()
            if (currentQueue.isEmpty()) {
                playTracks(listOf(track), 0)
                return@launch
            }
            val server = repository.getActiveServerNow()
            val offlineOnly = prefs.offlineModeOnly.first()
            val bitrateKbps = prefs.streamBitrate.first().kbps
            val item = withContext(Dispatchers.IO) { buildMediaItem(track, server, offlineOnly, bitrateKbps) }
            if (item == null) {
                _state.update { it.copy(errorMessage = "离线模式下无法添加未缓存曲目") }
                return@launch
            }
            currentQueue.add(track)
            _state.update { it.copy(queue = currentQueue) }
            mediaController?.addMediaItem(item)
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val currentQueue = _state.value.queue.toMutableList()
        if (fromIndex !in currentQueue.indices || toIndex !in currentQueue.indices || fromIndex == toIndex) return
        val moved = currentQueue.removeAt(fromIndex)
        currentQueue.add(toIndex, moved)

        val currentIdx = _state.value.currentIndex
        val newCurrentIdx = when {
            currentIdx == fromIndex -> toIndex
            fromIndex < currentIdx && toIndex >= currentIdx -> currentIdx - 1
            fromIndex > currentIdx && toIndex <= currentIdx -> currentIdx + 1
            else -> currentIdx
        }

        _state.update { it.copy(queue = currentQueue, currentIndex = newCurrentIdx) }
        mediaController?.moveMediaItem(fromIndex, toIndex)
    }

    fun removeQueueItem(index: Int) {
        val currentQueue = _state.value.queue.toMutableList()
        if (index !in currentQueue.indices) return
        currentQueue.removeAt(index)
        val oldCurrent = _state.value.currentIndex
        val newCurrent = when {
            currentQueue.isEmpty() -> -1
            index < oldCurrent -> oldCurrent - 1
            index == oldCurrent -> oldCurrent.coerceAtMost(currentQueue.lastIndex)
            else -> oldCurrent
        }
        _state.update { it.copy(queue = currentQueue, currentIndex = newCurrent) }
        mediaController?.removeMediaItem(index)
    }

    fun clearQueue() {
        clearBluetoothCarLyrics()
        _state.update {
            it.copy(
                queue = emptyList(),
                currentIndex = -1,
                isPlaying = false,
                positionMs = 0L,
                durationMs = 0L,
                lyrics = null
            )
        }
        mediaController?.stop()
        mediaController?.clearMediaItems()
    }

    fun skipToQueueIndex(index: Int) {
        if (index !in _state.value.queue.indices) return
        mediaController?.seekTo(index, 0L)
        mediaController?.play()
    }

    fun togglePlayPause() {
        val ctrl = mediaController ?: return
        if (ctrl.isPlaying) {
            ctrl.pause()
        } else {
            if (ctrl.playbackState == Player.STATE_IDLE && _state.value.queue.isNotEmpty()) {
                ctrl.prepare()
            }
            ctrl.play()
        }
    }

    fun skipNext() {
        val ctrl = mediaController ?: return
        if (ctrl.hasNextMediaItem()) {
            ctrl.seekToNextMediaItem()
            ctrl.play()
        }
    }

    fun skipPrevious(forcePrevious: Boolean = false) {
        val ctrl = mediaController ?: return
        if (!forcePrevious && ctrl.currentPosition > 3500L) {
            ctrl.seekTo(0L)
        } else if (ctrl.hasPreviousMediaItem()) {
            ctrl.seekToPreviousMediaItem()
            ctrl.play()
        } else {
            ctrl.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        mediaController?.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
        syncBluetoothCarLyrics(clamped)
    }

    fun toggleShuffle() {
        val ctrl = mediaController ?: return
        ctrl.shuffleModeEnabled = !ctrl.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val ctrl = mediaController ?: return
        ctrl.repeatMode = when (ctrl.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun syncTrackStateInQueue(trackId: String, updater: (TrackEntity) -> TrackEntity) {
        _state.update { st ->
            st.copy(queue = st.queue.map { if (it.id == trackId) updater(it) else it })
        }
    }

    fun dismissError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun onCurrentTrackChanged() {
        clearBluetoothCarLyrics()
        val track = _state.value.currentTrack ?: return
        // Automatically cache played track (and refresh LRU timestamp if already cached)
        downloadManager.cacheTrackOnPlay(track)
        // Report now playing to Subsonic
        scope.launch { repository.reportNowPlaying(track) }
        // Load synced / plain lyrics
        lyricsJob?.cancel()
        lyricsJob = scope.launch {
            _state.update { it.copy(isLoadingLyrics = true, lyrics = null) }
            val loaded = repository.fetchLyrics(track)
            _state.update { it.copy(isLoadingLyrics = false, lyrics = loaded) }
            syncBluetoothCarLyrics()
        }
    }

    private fun startPositionTicker() {
        if (positionTickerJob?.isActive == true) return
        positionTickerJob = scope.launch {
            while (isActive) {
                val ctrl = mediaController
                if (ctrl != null) {
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.coerceAtLeast(
                        (_state.value.currentTrack?.durationSec ?: 0) * 1000L
                    )
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }
                    syncBluetoothCarLyrics(pos)
                    maybeScrobble(pos, dur)
                }
                delay(250L)
            }
        }
    }

    private fun syncBluetoothCarLyrics(positionOverrideMs: Long? = null) {
        val currentState = _state.value
        val track = currentState.currentTrack
        val lyrics = currentState.lyrics
        val shouldPush = when (bluetoothLyricsMode) {
            BluetoothLyricsMode.OFF -> false
            BluetoothLyricsMode.ALWAYS -> true
            BluetoothLyricsMode.BLUETOOTH_ONLY -> bluetoothAudioMonitor.isBluetoothAudioConnected.value
        }

        if (!shouldPush || track == null || lyrics == null || !lyrics.isSynced || lyrics.lines.isEmpty() || lyrics.trackId != track.id) {
            clearBluetoothCarLyrics()
            return
        }

        val posMs = positionOverrideMs
            ?: mediaController?.currentPosition?.coerceAtLeast(0L)
            ?: currentState.positionMs
        // Positive offset advances lyrics earlier to offset car Bluetooth AVRCP lag; negative delays lyrics.
        val effectivePosMs = (posMs + bluetoothLyricsOffsetMs.toLong()).coerceAtLeast(0L)
        val activeIdx = lyrics.lines.indexOfLast { (it.timestampMs ?: Long.MAX_VALUE) <= effectivePosMs }
        val activeLine = lyrics.lines.getOrNull(activeIdx)?.text?.trim()?.takeIf { it.isNotBlank() }

        val signature = "${track.id}|${activeLine.orEmpty()}"
        if (signature == lastPushedLyricSignature) return
        lastPushedLyricSignature = signature

        sendLyricOverlay(
            trackId = track.id,
            lyricLine = activeLine,
            originalTitle = track.title,
            originalArtist = track.artistName
        )
    }

    private fun clearBluetoothCarLyrics() {
        if (lastPushedLyricSignature == null) return
        lastPushedLyricSignature = null
        sendLyricOverlay(
            trackId = null,
            lyricLine = null,
            originalTitle = null,
            originalArtist = null
        )
    }

    private fun sendLyricOverlay(
        trackId: String?,
        lyricLine: String?,
        originalTitle: String?,
        originalArtist: String?
    ) {
        val ctrl = mediaController ?: return
        val args = Bundle().apply {
            putString(BluetoothLyricsContract.EXTRA_TRACK_ID, trackId)
            putString(BluetoothLyricsContract.EXTRA_LYRIC_LINE, lyricLine)
            putString(BluetoothLyricsContract.EXTRA_ORIGINAL_TITLE, originalTitle)
            putString(BluetoothLyricsContract.EXTRA_ORIGINAL_ARTIST, originalArtist)
        }
        runCatching {
            ctrl.sendCustomCommand(
                SessionCommand(BluetoothLyricsContract.ACTION_UPDATE_LYRIC_METADATA, Bundle.EMPTY),
                args
            )
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun maybeScrobble(posMs: Long, durationMs: Long) {
        val track = _state.value.currentTrack ?: return
        val key = "${track.serverId}:${track.id}:${_state.value.currentIndex}"
        if (scrobbledTrackKey == key || durationMs <= 0L) return
        val thresholdMs = minOf(durationMs / 2L, 240_000L).coerceAtLeast(10_000L)
        if (posMs >= thresholdMs) {
            scrobbledTrackKey = key
            scope.launch { repository.scrobbleTrack(track) }
        }
    }

    private suspend fun buildMediaItem(
        track: TrackEntity,
        server: ServerProfileEntity?,
        offlineOnly: Boolean,
        bitrateKbps: Int
    ): MediaItem? {
        val localFile = track.localFilePath?.let { File(it) }
        val uri: Uri = when {
            localFile != null && localFile.exists() -> Uri.fromFile(localFile)
            server?.isDemo == true -> Uri.fromFile(DemoLibrarySeeder.ensureDemoTrackAudioFile(context, track.id))
            offlineOnly -> return null
            server != null -> {
                val streamUrl = SubsonicAuth.buildStreamUrl(server, track.id, bitrateKbps) ?: return null
                Uri.parse(streamUrl)
            }
            else -> return null
        }

        val artworkUri = if (server != null && !server.isDemo) {
            SubsonicAuth.buildCoverArtUrl(server, track.coverArtId, 512)?.let { Uri.parse(it) }
        } else {
            null
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artistName)
            .setAlbumTitle(track.albumName)
            .setArtworkUri(artworkUri)
            .build()

        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }
}
