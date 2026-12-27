package com.ibnushaq.netpulse.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ibnushaq.netpulse.BuildConfig
import com.ibnushaq.netpulse.data.AppTrafficItem
import com.ibnushaq.netpulse.data.AppUsagePeriod
import com.ibnushaq.netpulse.data.FormatUtils
import com.ibnushaq.netpulse.data.NetPulseUiState
import com.ibnushaq.netpulse.data.NetworkFilter
import com.ibnushaq.netpulse.data.ThemeMode
import com.ibnushaq.netpulse.ui.components.GlassCard
import com.ibnushaq.netpulse.ui.components.MiniRatioBar
import com.ibnushaq.netpulse.ui.components.NetworkFilterRow
import com.ibnushaq.netpulse.ui.components.PermissionBannerCard
import com.ibnushaq.netpulse.ui.components.SegmentedPillSelector
import com.ibnushaq.netpulse.ui.theme.LocalNetPulseColors

@Composable
fun AppsScreen(
    state: NetPulseUiState,
    onSelectAppPeriod: (AppUsagePeriod) -> Unit,
    onSelectAppFilter: (NetworkFilter) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onGrantPermission: () -> Unit,
    onRefreshApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNetPulseColors.current

    // Load apps lazily the first time this tab is opened with permission granted
    LaunchedEffect(state.hasUsagePermission) {
        if (state.hasUsagePermission && state.appUsageList.isEmpty() && !state.isLoadingApps) {
            onRefreshApps()
        }
    }

    val filteredApps = remember(state.appUsageList, state.selectedAppFilter) {
        state.appUsageList
            .filter { it.bytesFor(state.selectedAppFilter) > 0L }
            .sortedByDescending { it.bytesFor(state.selectedAppFilter) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Aplikasi & Pengaturan",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Pemakaian WiFi & Data per aplikasi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onRefreshApps, enabled = !state.isLoadingApps) {
                    if (state.isLoadingApps) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.wifi
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Muat ulang aplikasi",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (!state.hasUsagePermission) {
            item {
                PermissionBannerCard(onGrantClick = onGrantPermission)
            }
        }

        // Period selector
        item {
            SegmentedPillSelector(
                options = AppUsagePeriod.entries,
                selectedOption = state.selectedAppPeriod,
                labelProvider = { it.label },
                onSelect = onSelectAppPeriod
            )
        }

        // Filter chips
        item {
            NetworkFilterRow(
                selectedFilter = state.selectedAppFilter,
                onSelect = onSelectAppFilter
            )
        }

        if (filteredApps.isEmpty() && !state.isLoadingApps) {
            item {
                GlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (state.hasUsagePermission) {
                                "Belum ada data aplikasi pada periode ini."
                            } else {
                                "Berikan izin Akses Penggunaan untuk melihat konsumsi per aplikasi."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(items = filteredApps, key = { it.uid }) { item ->
                AppTrafficRow(
                    item = item,
                    filter = state.selectedAppFilter
                )
            }
        }

        // Settings & About section
        item {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Pengaturan",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Tema Tampilan",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SegmentedPillSelector(
                        options = ThemeMode.entries,
                        selectedOption = state.themeMode,
                        labelProvider = { it.label },
                        onSelect = onSetThemeMode
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (state.hasUsagePermission) colors.download else colors.warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Izin Akses Penggunaan",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = if (state.hasUsagePermission) "Aktif" else "Belum Aktif",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (state.hasUsagePermission) colors.download else colors.warning
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Versi Aplikasi",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "NetPulse v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun AppTrafficRow(
    item: AppTrafficItem,
    filter: NetworkFilter
) {
    val colors = LocalNetPulseColors.current
    val shownBytes = item.bytesFor(filter)

    GlassCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconBadge(drawable = item.icon, label = item.appName)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = FormatUtils.formatBytes(shownBytes),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.height(6.dp))
                MiniRatioBar(
                    wifiBytes = if (filter == NetworkFilter.MOBILE) 0L else item.wifi.totalBytes,
                    mobileBytes = if (filter == NetworkFilter.WIFI) 0L else item.mobile.totalBytes
                )
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (filter != NetworkFilter.MOBILE) {
                        Text(
                            text = "WiFi ${FormatUtils.formatBytes(item.wifi.totalBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.wifi
                        )
                    }
                    if (filter != NetworkFilter.WIFI) {
                        Text(
                            text = "Data ${FormatUtils.formatBytes(item.mobile.totalBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mobile
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIconBadge(
    drawable: Drawable?,
    label: String
) {
    val colors = LocalNetPulseColors.current
    val bitmap = remember(drawable) {
        drawable?.let {
            try {
                val bmp = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                it.setBounds(0, 0, canvas.width, canvas.height)
                it.draw(canvas)
                bmp.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = label,
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.wifi.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.wifi
            )
        }
    }
}
