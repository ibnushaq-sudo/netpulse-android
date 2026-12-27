package com.ibnushaq.netpulse.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ibnushaq.netpulse.data.BucketAggregator
import com.ibnushaq.netpulse.data.FormatUtils
import com.ibnushaq.netpulse.data.NetPulseUiState
import com.ibnushaq.netpulse.data.NetworkFilter
import com.ibnushaq.netpulse.data.StatsPeriod
import com.ibnushaq.netpulse.data.TrafficBucket
import com.ibnushaq.netpulse.ui.components.GlassCard
import com.ibnushaq.netpulse.ui.components.InteractiveStackedBarChart
import com.ibnushaq.netpulse.ui.components.LegendDot
import com.ibnushaq.netpulse.ui.components.MiniRatioBar
import com.ibnushaq.netpulse.ui.components.NetworkFilterRow
import com.ibnushaq.netpulse.ui.components.SegmentedPillSelector
import com.ibnushaq.netpulse.ui.theme.LocalNetPulseColors

@Composable
fun StatsScreen(
    state: NetPulseUiState,
    onSelectPeriod: (StatsPeriod) -> Unit,
    onSelectFilter: (NetworkFilter) -> Unit,
    onSelectBucket: (Int?) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNetPulseColors.current
    val buckets = state.activeBuckets
    val summary = remember(buckets, state.selectedFilter) {
        BucketAggregator.summarize(buckets, state.selectedFilter)
    }
    val selectedBucket = state.selectedBucketIndex?.let { buckets.getOrNull(it) }
    val reversedBuckets = remember(buckets) { buckets.asReversed() }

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
                    Text(
                        text = "Statistik Lalu Lintas",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = state.selectedPeriod.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            contentDescription = "Muat ulang statistik",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Subtle info note confirming safe local tracking
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.download.copy(alpha = if (colors.isDark) 0.10f else 0.08f))
                    .border(1.dp, colors.download.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = colors.download,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Dicatat lokal & aman tanpa izin sensitif sejak ${FormatUtils.formatDateTime(state.trackingSinceMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Period Selector: Jam / Harian / Mingguan
        item {
            SegmentedPillSelector(
                options = StatsPeriod.entries,
                selectedOption = state.selectedPeriod,
                labelProvider = { it.label },
                onSelect = onSelectPeriod
            )
        }

        // Network Filter Chips: Semua / WiFi / Data
        item {
            NetworkFilterRow(
                selectedFilter = state.selectedFilter,
                onSelect = onSelectFilter
            )
        }

        // Summary KPI Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryKpiBox(
                    label = "Total",
                    value = FormatUtils.formatBytes(summary.totalBytes),
                    sub = "↓ ${FormatUtils.formatBytesCompact(summary.downloadBytes)}  ↑ ${FormatUtils.formatBytesCompact(summary.uploadBytes)}",
                    accent = when (state.selectedFilter) {
                        NetworkFilter.WIFI -> colors.wifi
                        NetworkFilter.MOBILE -> colors.mobile
                        NetworkFilter.ALL -> colors.download
                    },
                    modifier = Modifier.weight(1f)
                )
                SummaryKpiBox(
                    label = when (state.selectedPeriod) {
                        StatsPeriod.HOURLY -> "Rata-rata/jam"
                        StatsPeriod.DAILY -> "Rata-rata/hari"
                        StatsPeriod.WEEKLY -> "Rata-rata/mgg"
                    },
                    value = FormatUtils.formatBytes(summary.averageBytes),
                    sub = summary.peakBucket?.let { "Puncak: ${it.label}" } ?: "-",
                    accent = colors.wifi,
                    modifier = Modifier.weight(1f)
                )
                SummaryKpiBox(
                    label = "Puncak",
                    value = FormatUtils.formatBytes(summary.peakBytes),
                    sub = summary.trendPercent?.let {
                        "${FormatUtils.formatTrend(it)} terakhir"
                    } ?: "Periode ini",
                    accent = colors.mobile,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Interactive Bar Chart Card
        item {
            GlassCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Grafik ${state.selectedPeriod.label}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (state.selectedFilter != NetworkFilter.MOBILE) {
                                LegendDot(color = colors.wifi, label = "WiFi")
                            }
                            if (state.selectedFilter != NetworkFilter.WIFI) {
                                LegendDot(color = colors.mobile, label = "Data")
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    AnimatedVisibility(visible = selectedBucket != null) {
                        selectedBucket?.let { bucket ->
                            SelectedBucketBanner(
                                bucket = bucket,
                                filter = state.selectedFilter,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                        }
                    }

                    if (selectedBucket == null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Ketuk batang grafik untuk melihat rincian Download & Upload",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                            )
                        }
                    }

                    InteractiveStackedBarChart(
                        buckets = buckets,
                        filter = state.selectedFilter,
                        selectedIndex = state.selectedBucketIndex,
                        onSelectBucket = { idx -> onSelectBucket(idx) }
                    )
                }
            }
        }

        // Breakdown list header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Rincian Waktu",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${buckets.size} periode",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(
            items = reversedBuckets,
            key = { "${state.selectedPeriod.name}_${it.startTime}" }
        ) { bucket ->
            BucketDetailRow(
                bucket = bucket,
                filter = state.selectedFilter,
                isSelected = state.selectedBucketIndex == bucket.index,
                onClick = { onSelectBucket(bucket.index) }
            )
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun SummaryKpiBox(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accent)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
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
}

@Composable
private fun SelectedBucketBanner(
    bucket: TrafficBucket,
    filter: NetworkFilter,
    modifier: Modifier = Modifier
) {
    val colors = LocalNetPulseColors.current
    val shown = bucket.bytesFor(filter)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.cardElevated)
            .border(1.dp, colors.wifi.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = bucket.fullLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = FormatUtils.formatBytes(shown.totalBytes),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.wifi
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filter != NetworkFilter.MOBILE) {
                Text(
                    text = "WiFi: ${FormatUtils.formatBytes(bucket.wifi.totalBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.wifi
                )
            }
            if (filter != NetworkFilter.WIFI) {
                Text(
                    text = "Data: ${FormatUtils.formatBytes(bucket.mobile.totalBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mobile
                )
            }
            Text(
                text = "↓ ${FormatUtils.formatBytes(shown.rxBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.download
            )
            Text(
                text = "↑ ${FormatUtils.formatBytes(shown.txBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.upload
            )
        }
    }
}

@Composable
private fun BucketDetailRow(
    bucket: TrafficBucket,
    filter: NetworkFilter,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalNetPulseColors.current
    val shown = bucket.bytesFor(filter)
    val borderColor = if (isSelected) colors.wifi.copy(alpha = 0.6f) else colors.cardBorder
    val bgColor = if (isSelected) colors.wifi.copy(alpha = if (colors.isDark) 0.12f else 0.08f)
    else MaterialTheme.colorScheme.surface

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = bucket.fullLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (bucket.isCurrent || isSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (bucket.isCurrent) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.wifi.copy(alpha = 0.16f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "Kini",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = colors.wifi
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = FormatUtils.formatBytes(shown.totalBytes),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(Modifier.height(8.dp))

        MiniRatioBar(
            wifiBytes = if (filter == NetworkFilter.MOBILE) 0L else bucket.wifi.totalBytes,
            mobileBytes = if (filter == NetworkFilter.WIFI) 0L else bucket.mobile.totalBytes
        )

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (filter != NetworkFilter.MOBILE) {
                    Text(
                        text = "WiFi ${FormatUtils.formatBytes(bucket.wifi.totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.wifi
                    )
                }
                if (filter != NetworkFilter.WIFI) {
                    Text(
                        text = "Data ${FormatUtils.formatBytes(bucket.mobile.totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mobile
                    )
                }
            }
            Text(
                text = "↓ ${FormatUtils.formatBytesCompact(shown.rxBytes)}  ↑ ${FormatUtils.formatBytesCompact(shown.txBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
