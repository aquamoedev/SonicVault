package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BluetoothLyricsMode
import com.example.data.model.CacheSizeLimit
import com.example.data.model.StreamBitrate
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sonicDataStore: DataStore<Preferences> by preferencesDataStore(name = "sonicvault_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACTIVE_SERVER_ID = stringPreferencesKey("active_server_id")
        val OFFLINE_MODE = booleanPreferencesKey("offline_mode")
        val STREAM_BITRATE = intPreferencesKey("stream_bitrate_kbps")
        val ALBUM_GRID_COLUMNS = intPreferencesKey("album_grid_columns")
        val AUTO_CACHE_LIMIT_MB = intPreferencesKey("auto_cache_limit_mb")
        val BLUETOOTH_LYRICS_MODE = stringPreferencesKey("bluetooth_lyrics_mode")
    }

    val themeMode: Flow<ThemeMode> = context.sonicDataStore.data.map { prefs ->
        ThemeMode.fromKey(prefs[Keys.THEME_MODE])
    }

    val activeServerId: Flow<String?> = context.sonicDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_SERVER_ID]
    }

    val offlineModeOnly: Flow<Boolean> = context.sonicDataStore.data.map { prefs ->
        prefs[Keys.OFFLINE_MODE] ?: false
    }

    val streamBitrate: Flow<StreamBitrate> = context.sonicDataStore.data.map { prefs ->
        StreamBitrate.fromKbps(prefs[Keys.STREAM_BITRATE] ?: 0)
    }

    val albumGridColumns: Flow<Int> = context.sonicDataStore.data.map { prefs ->
        (prefs[Keys.ALBUM_GRID_COLUMNS] ?: 2).coerceIn(2, 4)
    }

    val autoCacheLimit: Flow<CacheSizeLimit> = context.sonicDataStore.data.map { prefs ->
        CacheSizeLimit.fromMb(prefs[Keys.AUTO_CACHE_LIMIT_MB] ?: CacheSizeLimit.GB_1.mb)
    }

    val bluetoothLyricsMode: Flow<BluetoothLyricsMode> = context.sonicDataStore.data.map { prefs ->
        BluetoothLyricsMode.fromKey(prefs[Keys.BLUETOOTH_LYRICS_MODE])
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.sonicDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setActiveServerId(serverId: String?) {
        context.sonicDataStore.edit { prefs ->
            if (serverId == null) {
                prefs.remove(Keys.ACTIVE_SERVER_ID)
            } else {
                prefs[Keys.ACTIVE_SERVER_ID] = serverId
            }
        }
    }

    suspend fun setOfflineModeOnly(enabled: Boolean) {
        context.sonicDataStore.edit { it[Keys.OFFLINE_MODE] = enabled }
    }

    suspend fun setStreamBitrate(bitrate: StreamBitrate) {
        context.sonicDataStore.edit { it[Keys.STREAM_BITRATE] = bitrate.kbps }
    }

    suspend fun setAlbumGridColumns(columns: Int) {
        context.sonicDataStore.edit { it[Keys.ALBUM_GRID_COLUMNS] = columns.coerceIn(2, 4) }
    }

    suspend fun setAutoCacheLimit(limit: CacheSizeLimit) {
        context.sonicDataStore.edit { it[Keys.AUTO_CACHE_LIMIT_MB] = limit.mb }
    }

    suspend fun setBluetoothLyricsMode(mode: BluetoothLyricsMode) {
        context.sonicDataStore.edit { it[Keys.BLUETOOTH_LYRICS_MODE] = mode.key }
    }
}
