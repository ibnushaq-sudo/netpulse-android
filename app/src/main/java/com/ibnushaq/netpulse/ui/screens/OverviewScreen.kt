package com.ibnushaq.netpulse.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ibnushaq.netpulse.data.FormatUtils
import com.ibnushaq.netpulse.data.NetPulseUiState
import com.ibnushaq.netpulse.data.ThemeMode
import com.ibnushaq.netpulse.ui.components.ConnectionStatusPill
import com.ibnushaq.netpulse.ui.components.GlassCard
import com.ibnushaq.netpulse.ui.components.LegendDot
import com.ibnushaq.netpulse.ui.components.LiveSpeedSparkline
import com.ibnushaq.netpulse.ui.components.NetworkSplitDonut
import com.ibnushaq.netpulse.ui.components.SafeModeChip
import com.ibnushaq.netpulse.ui.theme.LocalNetPulseColors
import kotlin.math.roundToInt

@Composable
fun OverviewScreen(
    state: NetPulseUiState,
    onRefresh: () -> Unit,
    onCycleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNetPulseColors.current
    val (totalNum, totalUnit) = FormatUtils.formatSpeedParts(state.live.totalBps)

    val dayDeltaPct = if (state.todaySummary.yesterdayTotal > 0L) {
        (((state.todaySummary.totalBytes - state.todaySummary.yesterdayTotal).toDouble() /
            state.todaySummary.yesterdayTotal.toDouble()) * 100.0).roundToInt().coerceIn(-999, 999)
    } else null

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "NetPulse",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.wifi.copy(alpha = 0.16f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "LIVE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = colors.wifi
                            )
                        }
                    }
                    Text(
                        text = if (state.lastUpdatedMs > 0L) {
                            "Diperbarui ${FormatUtils.formatTime(state.lastUpdatedMs)}"
                        } else {
                            "Pemantau lalu lintas real-time"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCycleTheme) {
                        val icon = when (state.themeMode) {
                            ThemeMode.DARK -> Icons.Rounded.DarkMode
                            ThemeMode.LIGHT -> Icons.Rounded.LightMode
                            ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = "Ganti tema",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onRefresh, enabled = !state.isRefreshing) {
                        if (state.isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = colors.wifi
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Muat ulang",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Connection Status Pill + Safe Mode verified badge
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConnectionStatusPill(
                    type = state.live.connectionType,
                    label = state.live.networkLabel,
                    modifier = Modifier.weight(1f, fill = false)
                )
                SafeModeChip()
            }
        }

        // Hero Real-Time Speed Card
        item {
            GlassCard {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    colors.wifi.copy(alpha = if (colors.isDark) 0.10f else 0.06f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Text(
                                    text = "KECEPATAN SAAT INI",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 0.9.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = totalNum,
                                        style = MaterialTheme.typography.headlineLarge.copy(
                                            fontSize = 36.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = totalUnit,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.wifi,
                                        modifier = Modifier.padding(bottom = 5.dp)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.wifi.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = null,
                                    tint = colors.wifi,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SpeedMiniTile(
                                label = "Download",
                                value = FormatUtils.formatSpeed(state.live.downloadBps),
                                peak = "Puncak ${FormatUtils.formatSpeed(state.live.peakDownloadBps)}",
                                accent = colors.download,
                                isDownload = true,
                                modifier = Modifier.weight(1f)
                            )
                            SpeedMiniTile(
                                label = "Upload",
                                value = FormatUtils.formatSpeed(state.live.uploadBps),
                                peak = "Puncak ${FormatUtils.formatSpeed(state.live.peakUploadBps)}",
                                accent = colors.upload,
                                isDownload = false,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        LiveSpeedSparkline(history = state.live.history)

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                LegendDot(color = colors.download, label = "Download")
                                LegendDot(color = colors.upload, label = "Upload")
                            }
                            Text(
                                text = "30 detik terakhir",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Today Summary Donut Card (recorded safely via TrafficStats + local SQLite)
        item {
            GlassCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tercatat Hari Ini",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (dayDeltaPct != null) {
                            val isUp = dayDeltaPct > 0
                            val trendColor = if (isUp) colors.warning else colors.download
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(trendColor.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isUp) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
                                    contentDescription = null,
                                    tint = trendColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "${FormatUtils.formatTrend(dayDeltaPct)} vs kemarin",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = trendColor
                                )
                            }
                        } else if (state.isServiceRunning) {
                            Text(
                                text = "● Merekam otomatis",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.download
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NetworkSplitDonut(
                            wifiBytes = state.todaySummary.wifi.totalBytes,
                            mobileBytes = state.todaySummary.mobile.totalBytes,
                            size = 116.dp
                        )
                        Spacer(Modifier.width(20.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SplitLegendItem(
                                label = "WiFi",
                                value = FormatUtils.formatBytes(state.todaySummary.wifi.totalBytes),
                                share = if (state.todaySummary.totalBytes > 0L) {
                                    FormatUtils.formatPercent(state.todaySummary.wifiShare)
                                } else "0%",
                                color = colors.wifi
                            )
                            SplitLegendItem(
                                label = "Data Seluler",
                                value = FormatUtils.formatBytes(state.todaySummary.mobile.totalBytes),
                                share = if (state.todaySummary.totalBytes > 0L) {
                                    FormatUtils.formatPercent(1f - state.todaySummary.wifiShare)
                                } else "0%",
                                color = colors.mobile
                            )
                            Text(
                                text = "Kemarin: ${FormatUtils.formatBytes(state.todaySummary.yesterdayTotal)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Side-by-side WiFi & Data detail cards (today)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NetworkDetailTile(
                    title = "WiFi Hari Ini",
                    total = FormatUtils.formatBytes(state.todaySummary.wifi.totalBytes),
                    rx = FormatUtils.formatBytes(state.todaySummary.wifi.rxBytes),
                    tx = FormatUtils.formatBytes(state.todaySummary.wifi.txBytes),
                    accent = colors.wifi,
                    isWifi = true,
                    modifier = Modifier.weight(1f)
                )
                NetworkDetailTile(
                    title = "Data Hari Ini",
                    total = FormatUtils.formatBytes(state.todaySummary.mobile.totalBytes),
                    rx = FormatUtils.formatBytes(state.todaySummary.mobile.rxBytes),
                    tx = FormatUtils.formatBytes(state.todaySummary.mobile.txBytes),
                    accent = colors.mobile,
                    isWifi = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Total Since Boot card (instant real data from Android kernel TrafficStats — zero permission!)
        item {
            GlassCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = colors.wifi,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "Total Sejak HP Nyala",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Uptime ${FormatUtils.formatDuration(state.live.bootTotals.uptimeMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SessionPill(
                            label = "WiFi (Boot)",
                            value = FormatUtils.formatBytes(state.live.bootTotals.wifi.totalBytes),
                            sub = "↓ ${FormatUtils.formatBytesCompact(state.live.bootTotals.wifi.rxBytes)}  ↑ ${FormatUtils.formatBytesCompact(state.live.bootTotals.wifi.txBytes)}",
                            accent = colors.wifi,
                            modifier = Modifier.weight(1f)
                        )
                        SessionPill(
                            label = "Data (Boot)",
                            value = FormatUtils.formatBytes(state.live.bootTotals.mobile.totalBytes),
                            sub = "↓ ${FormatUtils.formatBytesCompact(state.live.bootTotals.mobile.rxBytes)}  ↑ ${FormatUtils.formatBytesCompact(state.live.bootTotals.mobile.txBytes)}",
                            accent = colors.mobile,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Active live session card
        item {
            GlassCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Sesi Aplikasi Saat Ini",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Real-time",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.download
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SessionPill(
                            label = "WiFi Sesi Ini",
                            value = FormatUtils.formatBytes(state.live.sessionWifi.totalBytes),
                            sub = "↓ ${FormatUtils.formatBytesCompact(state.live.sessionWifi.rxBytes)}  ↑ ${FormatUtils.formatBytesCompact(state.live.sessionWifi.txBytes)}",
                            accent = colors.wifi,
                            modifier = Modifier.weight(1f)
                        )
                        SessionPill(
                            label = "Data Sesi Ini",
                            value = FormatUtils.formatBytes(state.live.sessionMobile.totalBytes),
                            sub = "↓ ${FormatUtils.formatBytesCompact(state.live.sessionMobile.rxBytes)}  ↑ ${FormatUtils.formatBytesCompact(state.live.sessionMobile.txBytes)}",
                            accent = colors.mobile,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun SpeedMiniTile(
    label: String,
    value: String,
    peak: String,
    accent: Color,
    isDownload: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalNetPulseColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.cardElevated.copy(alpha = 0.72f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isDownload) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = peak,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SplitLegendItem(
    label: String,
    value: String,
    share: String,
    color: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(color)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Text(
            text = share,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = color
        )
    }
}

@Composable
private fun NetworkDetailTile(
    title: String,
    total: String,
    rx: String,
    tx: String,
    accent: Color,
    isWifi: Boolean,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isWifi) Icons.Rounded.Wifi else Icons.Rounded.CellTower,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = total,
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 20.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "↓ $rx",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "↑ $tx",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SessionPill(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalNetPulseColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.cardElevated.copy(alpha = 0.65f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
