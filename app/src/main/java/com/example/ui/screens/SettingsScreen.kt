package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.ServerProfileEntity
import com.example.data.model.BluetoothLyricsMode
import com.example.data.model.CacheSizeLimit
import com.example.data.model.StreamBitrate
import com.example.data.model.SyncStatus
import com.example.data.model.ThemeMode
import com.example.ui.components.formatBytes
import com.example.ui.theme.SyncOnlineGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    servers: List<ServerProfileEntity>,
    activeServer: ServerProfileEntity?,
    syncStatus: SyncStatus = SyncStatus.Idle,
    offlineModeOnly: Boolean,
    streamBitrate: StreamBitrate,
    autoCacheLimit: CacheSizeLimit = CacheSizeLimit.GB_1,
    bluetoothLyricsMode: BluetoothLyricsMode = BluetoothLyricsMode.BLUETOOTH_ONLY,
    bluetoothLyricsOffsetMs: Int = 1000,
    lyricsKeepScreenOn: Boolean = true,
    isBluetoothAudioConnected: Boolean = false,
    offlineTrackCount: Int,
    offlineBytes: Long,
    pendingSyncCount: Int,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSelectServer: (String) -> Unit,
    onAddServer: () -> Unit,
    onEditServer: (ServerProfileEntity) -> Unit,
    onDeleteServer: (String) -> Unit,
    onEnableDemo: () -> Unit,
    onSyncNow: () -> Unit,
    onSetOfflineMode: (Boolean) -> Unit,
    onSetStreamBitrate: (StreamBitrate) -> Unit,
    onSetAutoCacheLimit: (CacheSizeLimit) -> Unit = {},
    onSetBluetoothLyricsMode: (BluetoothLyricsMode) -> Unit = {},
    onSetBluetoothLyricsOffsetMs: (Int) -> Unit = {},
    onSetLyricsKeepScreenOn: (Boolean) -> Unit = {},
    onClearOfflineCache: () -> Unit,
    contentBottomPadding: Dp
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 14.dp,
            bottom = contentBottomPadding + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "title") {
            Column {
                Text(text = "设置与多服务器", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "外观主题、Subsonic 服务管理与离线缓存策略",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 1. Dual Theme Selector (Dark / Light / System)
        item(key = "theme_section") {
            SettingsCard(title = "外观主题（深色 / 浅色自由切换）") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ThemeOptionTile(
                        label = "暗黑胶片",
                        subtitle = "Obsidian",
                        icon = Icons.Default.DarkMode,
                        selected = themeMode == ThemeMode.DARK,
                        onClick = { onSetThemeMode(ThemeMode.DARK) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_option_dark")
                    )
                    ThemeOptionTile(
                        label = "浅色画廊",
                        subtitle = "Gallery",
                        icon = Icons.Default.LightMode,
                        selected = themeMode == ThemeMode.LIGHT,
                        onClick = { onSetThemeMode(ThemeMode.LIGHT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_option_light")
                    )
                    ThemeOptionTile(
                        label = "跟随系统",
                        subtitle = "Auto",
                        icon = Icons.Default.BrightnessAuto,
                        selected = themeMode == ThemeMode.SYSTEM,
                        onClick = { onSetThemeMode(ThemeMode.SYSTEM) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_option_system")
                    )
                }
            }
        }

        // 2. Multi-Subsonic Server Management
        item(key = "servers_section") {
            SettingsCard(
                title = "Subsonic 服务器 (${servers.size})",
                headerAction = {
                    FilledTonalButton(
                        onClick = onAddServer,
                        modifier = Modifier.testTag("settings_add_server_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("添加")
                    }
                }
            ) {
                if (servers.isEmpty()) {
                    Text(
                        text = "尚未配置服务器。支持 Navidrome、Subsonic、Airsonic、Gonic 等标准服务端。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        servers.forEach { srv ->
                            val isActive = srv.id == activeServer?.id
                            Surface(
                                onClick = { if (!isActive) onSelectServer(srv.id) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = BorderStroke(
                                    width = if (isActive) 1.5.dp else 1.dp,
                                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Dns,
                                        contentDescription = null,
                                        tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = srv.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isActive) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "活跃",
                                                    tint = SyncOnlineGreen,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (srv.isDemo) {
                                                "内置示例曲库 · 含本地无损预览与歌词"
                                            } else {
                                                "${srv.baseUrl} · ${srv.serverType}" +
                                                    if (srv.serverVersion.isNotBlank()) " ${srv.serverVersion}" else ""
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (srv.lastSyncedAt > 0L) {
                                            val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
                                            Text(
                                                text = "上次同步：${fmt.format(Date(srv.lastSyncedAt))}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (!srv.isDemo) {
                                        IconButton(onClick = { onEditServer(srv) }) {
                                            Icon(Icons.Default.Edit, contentDescription = "编辑", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    IconButton(onClick = { onDeleteServer(srv.id) }) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "删除",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                val isSyncing = syncStatus is SyncStatus.Syncing
                val syncIconRotation = if (isSyncing) {
                    val infiniteTransition = rememberInfiniteTransition(label = "settings_sync_spin")
                    val angle by infiniteTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = -360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 900, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "settings_sync_rotation"
                    )
                    angle
                } else {
                    0f
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeServer != null) {
                        OutlinedButton(
                            onClick = onSyncNow,
                            enabled = !isSyncing,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_sync_now_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(16.dp)
                                    .rotate(syncIconRotation)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    isSyncing -> "正在同步…"
                                    pendingSyncCount > 0 -> "立即同步 ($pendingSyncCount 待回写)"
                                    else -> "立即同步曲库"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (servers.none { it.isDemo }) {
                        OutlinedButton(
                            onClick = onEnableDemo,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("添加示例曲库")
                        }
                    }
                }
                if (syncStatus is SyncStatus.Syncing) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = syncStatus.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 3. Offline Mode & Streaming Audio Quality
        item(key = "playback_offline_section") {
            SettingsCard(title = "离线播放与流媒体音质") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("仅离线模式", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "暂停云端请求，仅播放已缓存至本地的音频文件",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = offlineModeOnly,
                        onCheckedChange = onSetOfflineMode,
                        modifier = Modifier.testTag("offline_mode_switch")
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.HighQuality,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("在线流媒体最大码率", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StreamBitrate.entries.take(2).forEach { opt ->
                        FilterChip(
                            selected = streamBitrate == opt,
                            onClick = { onSetStreamBitrate(opt) },
                            label = { Text(opt.label, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StreamBitrate.entries.drop(2).forEach { opt ->
                        FilterChip(
                            selected = streamBitrate == opt,
                            onClick = { onSetStreamBitrate(opt) },
                            label = { Text(opt.label, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Storage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("自动缓存大小限制", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "红心歌曲默认全部缓存，上限仅限制播放过的自动缓存曲目",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CacheSizeLimit.entries.take(3).forEach { opt ->
                        FilterChip(
                            selected = autoCacheLimit == opt,
                            onClick = { onSetAutoCacheLimit(opt) },
                            label = { Text(opt.label, maxLines = 1) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cache_limit_${opt.mb}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CacheSizeLimit.entries.drop(3).forEach { opt ->
                        FilterChip(
                            selected = autoCacheLimit == opt,
                            onClick = { onSetAutoCacheLimit(opt) },
                            label = { Text(opt.label, maxLines = 1) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cache_limit_${opt.mb}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "本地已缓存 · ${formatBytes(offlineBytes)}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "当前服务器共 $offlineTrackCount 首 · 自动上限 ${autoCacheLimit.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (offlineTrackCount > 0) {
                        OutlinedButton(onClick = onClearOfflineCache) {
                            Text("清空")
                        }
                    }
                }
            }
        }

        // 4. Lyrics Display & Bluetooth Car Head Unit Lyrics (AVRCP)
        item(key = "bluetooth_car_lyrics_section") {
            SettingsCard(
                title = "歌词与蓝牙车机",
                headerAction = if (isBluetoothAudioConnected) {
                    {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = SyncOnlineGreen.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BluetoothAudio,
                                    contentDescription = null,
                                    tint = SyncOnlineGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "蓝牙已连接",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SyncOnlineGreen
                                )
                            }
                        }
                    }
                } else null
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lyrics,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("歌词界面保持屏幕常亮", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "打开全屏歌词时防止自动息屏，退出后恢复正常",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = lyricsKeepScreenOn,
                        onCheckedChange = onSetLyricsKeepScreenOn,
                        modifier = Modifier.testTag("lyrics_keep_screen_on_switch")
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.DirectionsCar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("蓝牙车机歌词推送", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "通过蓝牙 AVRCP 实时将同步歌词推送到车机曲名栏，歌手栏保留原歌名与歌手",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BluetoothLyricsMode.entries.forEach { mode ->
                        FilterChip(
                            selected = bluetoothLyricsMode == mode,
                            onClick = { onSetBluetoothLyricsMode(mode) },
                            label = {
                                Text(
                                    text = mode.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bluetooth_lyrics_${mode.key}")
                        )
                    }
                }

                if (bluetoothLyricsMode != BluetoothLyricsMode.OFF) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val offsetLabel = when {
                        bluetoothLyricsOffsetMs > 0 ->
                            "提前 ${String.format(Locale.US, "%.1f", bluetoothLyricsOffsetMs / 1000f)} 秒"
                        bluetoothLyricsOffsetMs < 0 ->
                            "延后 ${String.format(Locale.US, "%.1f", -bluetoothLyricsOffsetMs / 1000f)} 秒"
                        else -> "无偏移 (0.0 秒)"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "车机歌词时间补偿",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Text(
                            text = offsetLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("bluetooth_lyrics_offset_value")
                        )
                    }
                    Text(
                        text = "车机显示滞后时调为“提前”，显示偏快时调为“延后”",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                onSetBluetoothLyricsOffsetMs((bluetoothLyricsOffsetMs - 100).coerceAtLeast(-3000))
                            },
                            enabled = bluetoothLyricsOffsetMs > -3000,
                            modifier = Modifier.testTag("bluetooth_lyrics_offset_delay")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "延后 0.1 秒",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Slider(
                            value = bluetoothLyricsOffsetMs.toFloat(),
                            onValueChange = { raw ->
                                val snapped = ((raw / 100f).roundToInt() * 100).coerceIn(-3000, 3000)
                                onSetBluetoothLyricsOffsetMs(snapped)
                            },
                            valueRange = -3000f..3000f,
                            steps = 59,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bluetooth_lyrics_offset_slider")
                        )
                        IconButton(
                            onClick = {
                                onSetBluetoothLyricsOffsetMs((bluetoothLyricsOffsetMs + 100).coerceAtMost(3000))
                            },
                            enabled = bluetoothLyricsOffsetMs < 3000,
                            modifier = Modifier.testTag("bluetooth_lyrics_offset_advance")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "提前 0.1 秒",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "延后 3.0 秒",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (bluetoothLyricsOffsetMs != 0) {
                            TextButton(
                                onClick = { onSetBluetoothLyricsOffsetMs(0) },
                                modifier = Modifier.testTag("bluetooth_lyrics_offset_reset")
                            ) {
                                Text("归零", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Text(
                            text = "提前 3.0 秒",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                headerAction?.invoke()
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun ThemeOptionTile(
    label: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
