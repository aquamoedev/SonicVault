package com.example.playback

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.FlagSet
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArraySet

object BluetoothLyricsContract {
    const val ACTION_UPDATE_LYRIC_METADATA = "com.example.playback.ACTION_UPDATE_LYRIC_METADATA"
    const val EXTRA_TRACK_ID = "extra_track_id"
    const val EXTRA_LYRIC_LINE = "extra_lyric_line"
    const val EXTRA_ORIGINAL_TITLE = "extra_original_title"
    const val EXTRA_ORIGINAL_ARTIST = "extra_original_artist"
}

/**
 * Monitors active Bluetooth audio output devices (A2DP car stereos, BLE audio, SCO)
 * via [AudioManager.AudioDeviceCallback] without requiring runtime Bluetooth permissions.
 */
class BluetoothAudioMonitor(context: Context) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _isBluetoothAudioConnected = MutableStateFlow(checkConnected())
    val isBluetoothAudioConnected: StateFlow<Boolean> = _isBluetoothAudioConnected.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            refresh()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            refresh()
        }
    }

    init {
        runCatching {
            audioManager?.registerAudioDeviceCallback(deviceCallback, mainHandler)
        }
    }

    fun refresh() {
        _isBluetoothAudioConnected.value = checkConnected()
    }

    private fun checkConnected(): Boolean {
        val manager = audioManager ?: return false
        val outputs = runCatching {
            manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrNull() ?: return false
        return outputs.any { isBluetoothOutputType(it.type) }
    }

    private fun isBluetoothOutputType(type: Int): Boolean {
        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        ) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                type == AudioDeviceInfo.TYPE_BLE_SPEAKER
            ) {
                return true
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (type == AudioDeviceInfo.TYPE_BLE_BROADCAST) {
                return true
            }
        }
        return false
    }
}

/**
 * Wraps the ExoPlayer inside [SonicPlaybackService] so synchronized lyric lines can be
 * dynamically injected into [MediaMetadata] for Bluetooth AVRCP car head units without
 * modifying the underlying MediaItem or causing audio playback glitches.
 */
@OptIn(UnstableApi::class)
class BluetoothLyricsForwardingPlayer(player: Player) : ForwardingPlayer(player) {

    private val mainHandler = Handler(player.applicationLooper)
    private val externalListeners = CopyOnWriteArraySet<Player.Listener>()

    private var activeTrackId: String? = null
    private var activeLyricLine: String? = null
    private var activeOriginalTitle: String? = null
    private var activeOriginalArtist: String? = null

    private val internalListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (activeTrackId != null && mediaItem?.mediaId != activeTrackId) {
                activeTrackId = null
                activeLyricLine = null
                activeOriginalTitle = null
                activeOriginalArtist = null
            }
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            // If ID3/Vorbis metadata arrives while a lyric line is active for this track,
            // re-emit the lyric-overlaid metadata on the next tick so AVRCP keeps the lyric.
            if (!activeLyricLine.isNullOrBlank()) {
                mainHandler.post { notifyMetadataChanged() }
            }
        }
    }

    init {
        player.addListener(internalListener)
    }

    override fun addListener(listener: Player.Listener) {
        externalListeners.add(listener)
        super.addListener(listener)
    }

    override fun removeListener(listener: Player.Listener) {
        externalListeners.remove(listener)
        super.removeListener(listener)
    }

    override fun getMediaMetadata(): MediaMetadata {
        val base = super.getMediaMetadata()
        val lyric = activeLyricLine?.takeIf { it.isNotBlank() } ?: return base
        val currentId = wrappedPlayer.currentMediaItem?.mediaId
        if (activeTrackId != null && currentId != null && currentId != activeTrackId) {
            return base
        }

        val origTitle = activeOriginalTitle?.takeIf { it.isNotBlank() }
            ?: base.title?.toString().orEmpty()
        val origArtist = activeOriginalArtist?.takeIf { it.isNotBlank() }
            ?: base.artist?.toString().orEmpty()
        val songAndArtist = listOf(origTitle, origArtist)
            .filter { it.isNotBlank() }
            .joinToString(" - ")

        return base.buildUpon()
            .setTitle(lyric)
            .setDisplayTitle(lyric)
            .setArtist(songAndArtist.ifBlank { base.artist })
            .setSubtitle(songAndArtist.ifBlank { base.subtitle })
            .build()
    }

    fun updateLyricOverlay(
        trackId: String?,
        lyricLine: String?,
        originalTitle: String?,
        originalArtist: String?
    ) {
        val cleanLine = lyricLine?.trim()?.takeIf { it.isNotBlank() }
        if (activeTrackId == trackId &&
            activeLyricLine == cleanLine &&
            activeOriginalTitle == originalTitle &&
            activeOriginalArtist == originalArtist
        ) {
            return
        }
        activeTrackId = trackId
        activeLyricLine = cleanLine
        activeOriginalTitle = originalTitle
        activeOriginalArtist = originalArtist
        notifyMetadataChanged()
    }

    private fun notifyMetadataChanged() {
        val updated = mediaMetadata
        val events = Player.Events(
            FlagSet.Builder()
                .add(Player.EVENT_MEDIA_METADATA_CHANGED)
                .build()
        )
        for (listener in externalListeners) {
            listener.onMediaMetadataChanged(updated)
            listener.onEvents(this, events)
        }
    }

    override fun release() {
        wrappedPlayer.removeListener(internalListener)
        externalListeners.clear()
        super.release()
    }
}
