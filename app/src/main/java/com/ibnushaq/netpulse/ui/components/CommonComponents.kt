package com.ibnushaq.netpulse.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.SignalWifiOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ibnushaq.netpulse.data.ConnectionType
import com.ibnushaq.netpulse.data.NetworkFilter
import com.ibnushaq.netpulse.ui.theme.LocalNetPulseColors

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit
) {
    val colors = LocalNetPulseColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        content()
    }
}

@Composable
fun ConnectionStatusPill(
    type: ConnectionType,
    label: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalNetPulseColors.current
    val accent = when (type) {
        ConnectionType.WIFI -> colors.wifi
        ConnectionType.MOBILE -> colors.mobile
        ConnectionType.OTHER -> colors.download
        ConnectionType.NONE -> colors.warning
    }
    val icon: ImageVector = when (type) {
        ConnectionType.WIFI -> Icons.Rounded.Wifi
        ConnectionType.MOBILE -> Icons.Rounded.CellTower
        ConnectionType.OTHER -> Icons.Rounded.Wifi
        ConnectionType.NONE -> Icons.Rounded.SignalWifiOff
    }

    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .alpha(if (type == ConnectionType.NONE) 1f else pulseAlpha)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(Modifier.width(7.dp))
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = accent
        )
    }
}

@Composable
fun PermissionBannerCard(
    onGrantClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNetPulseColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.warning.copy(alpha = if (colors.isDark) 0.12f else 0.10f),
        border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.warning.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = colors.warning,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Aktifkan Akses Penggunaan",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Diperlukan agar statistik riwayat per jam, harian, mingguan, dan per aplikasi dapat dibaca dari sistem Android.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onGrantClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.warning,
                    contentColor = Color(0xFF1A1200)
                )
            ) {
                Text(
                    text = "Buka Pengaturan Izin",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
fun <T> SegmentedPillSelector(
    options: List<T>,
    selectedOption: T,
    labelProvider: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNetPulseColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { option ->
            val selected = option == selectedOption
            val bgColor by animateColorAsState(
                targetValue = if (selected) colors.wifi.copy(alpha = if (colors.isDark) 0.2f else 0.16f)
                else Color.Transparent,
                animationSpec = tween(180),
                label = "pillBg"
            )
            val txtColor by animateColorAsState(
                targetValue = if (selected) colors.wifi
                else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(180),
                label = "pillTxt"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bgColor)
                    .clickable { onSelect(option) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = labelProvider(option),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = txtColor
                )
            }
        }
    }
}

@Composable
fun NetworkFilterRow(
    selectedFilter: NetworkFilter,
    onSelect: (NetworkFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNetPulseColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NetworkFilter.entries.forEach { filter ->
            val selected = filter == selectedFilter
            val dotColor = when (filter) {
                NetworkFilter.ALL -> colors.download
                NetworkFilter.WIFI -> colors.wifi
                NetworkFilter.MOBILE -> colors.mobile
            }
            val bg = if (selected) dotColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface
            val border = if (selected) dotColor.copy(alpha = 0.6f) else colors.cardBorder
            val textColor = if (selected) dotColor else MaterialTheme.colorScheme.onSurfaceVariant

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .border(1.dp, border, RoundedCornerShape(50))
                    .clickable { onSelect(filter) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = filter.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = textColor
                )
            }
        }
    }
}

@Composable
fun LegendDot(
    color: Color,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun MiniRatioBar(
    wifiBytes: Long,
    mobileBytes: Long,
    modifier: Modifier = Modifier
) {
    val colors = LocalNetPulseColors.current
    val total = (wifiBytes + mobileBytes).coerceAtLeast(1L)
    val wifiFraction = (wifiBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    val mobileFraction = (mobileBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (wifiBytes > 0L) {
            Box(
                modifier = Modifier
                    .weight(wifiFraction.coerceAtLeast(0.01f))
                    .height(6.dp)
                    .background(colors.wifi)
            )
        }
        if (mobileBytes > 0L) {
            Box(
                modifier = Modifier
                    .weight(mobileFraction.coerceAtLeast(0.01f))
                    .height(6.dp)
                    .background(colors.mobile)
            )
        }
    }
}
