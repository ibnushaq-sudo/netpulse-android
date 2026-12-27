package com.ibnushaq.netpulse.ui.components

import android.graphics.Paint
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ibnushaq.netpulse.data.FormatUtils
import com.ibnushaq.netpulse.data.NetworkFilter
import com.ibnushaq.netpulse.data.SpeedSample
import com.ibnushaq.netpulse.data.TrafficBucket
import com.ibnushaq.netpulse.ui.theme.LocalNetPulseColors
import kotlin.math.max
import kotlin.math.min

/**
 * Smooth dual-line real-time throughput sparkline showing Download vs Upload speed history.
 */
@Composable
fun LiveSpeedSparkline(
    history: List<SpeedSample>,
    modifier: Modifier = Modifier,
    height: Dp = 112.dp
) {
    val colors = LocalNetPulseColors.current
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    val density = LocalDensity.current

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        if (history.size < 2) return@Canvas

        val topPadding = with(density) { 16.dp.toPx() }
        val bottomPadding = with(density) { 6.dp.toPx() }
        val chartHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(10f)
        val chartWidth = size.width

        val rawMax = history.maxOf { max(it.downloadBps, it.uploadBps) }
        val maxBps = max(rawMax.toFloat() * 1.15f, 1024f * 32f) // Floor at 32 KB/s for clean visual scale

        // Subtle horizontal dashed grid lines
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        listOf(0f, 0.5f, 1f).forEach { fraction ->
            val y = topPadding + chartHeight * fraction
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(chartWidth, y),
                strokeWidth = 1.2f,
                pathEffect = if (fraction < 1f) dashEffect else null
            )
        }

        // Max scale label in top-right
        drawContext.canvas.nativeCanvas.apply {
            val paint = Paint().apply {
                isAntiAlias = true
                textSize = with(density) { 10.sp.toPx() }
                color = labelColor.toArgb()
                textAlign = Paint.Align.RIGHT
            }
            drawText(
                FormatUtils.formatSpeed(maxBps.toLong()),
                chartWidth,
                topPadding - with(density) { 4.dp.toPx() },
                paint
            )
        }

        val stepX = chartWidth / (history.size - 1).toFloat()

        fun buildPoints(selector: (SpeedSample) -> Long): List<Offset> =
            history.mapIndexed { idx, sample ->
                val x = idx * stepX
                val ratio = (selector(sample).toFloat() / maxBps).coerceIn(0f, 1f)
                val y = topPadding + chartHeight * (1f - ratio)
                Offset(x, y)
            }

        fun drawSmoothSeries(points: List<Offset>, lineColor: Color, fillAlpha: Float) {
            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) {
                    val prev = points[i - 1]
                    val curr = points[i]
                    val cx = (prev.x + curr.x) / 2f
                    cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                }
            }

            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(points.last().x, topPadding + chartHeight)
                lineTo(points.first().x, topPadding + chartHeight)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lineColor.copy(alpha = fillAlpha),
                        lineColor.copy(alpha = 0.0f)
                    ),
                    startY = topPadding,
                    endY = topPadding + chartHeight
                )
            )

            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(
                    width = with(density) { 2.2.dp.toPx() },
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Live pulsing endpoint dot
            val last = points.last()
            drawCircle(color = lineColor.copy(alpha = 0.25f), radius = with(density) { 5.5.dp.toPx() }, center = last)
            drawCircle(color = lineColor, radius = with(density) { 3.dp.toPx() }, center = last)
        }

        val uploadPoints = buildPoints { it.uploadBps }
        val downloadPoints = buildPoints { it.downloadBps }

        drawSmoothSeries(uploadPoints, colors.upload, fillAlpha = 0.16f)
        drawSmoothSeries(downloadPoints, colors.download, fillAlpha = 0.26f)
    }
}

/**
 * Interactive stacked bar chart for hourly (24), daily (7), and weekly (8) statistics.
 * Tap any bar to inspect exact breakdown.
 */
@Composable
fun InteractiveStackedBarChart(
    buckets: List<TrafficBucket>,
    filter: NetworkFilter,
    selectedIndex: Int?,
    onSelectBucket: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 216.dp
) {
    val colors = LocalNetPulseColors.current
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val activeLabelColor = MaterialTheme.colorScheme.onSurface
    val density = LocalDensity.current

    val animationProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "barGrowth"
    )

    val maxVal = buckets.maxOfOrNull { it.bytesFor(filter).totalBytes } ?: 0L
    val chartMax = if (maxVal <= 0L) 1024L * 1024L else (maxVal * 1.15).toLong()

    // Determine label stride so x-axis text never overlaps on narrow phones
    val labelStep = when {
        buckets.size >= 20 -> 4
        buckets.size >= 10 -> 2
        else -> 1
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .pointerInput(buckets) {
                detectTapGestures { offset ->
                    if (buckets.isEmpty()) return@detectTapGestures
                    val yAxisWidth = with(density) { 42.dp.toPx() }
                    val chartLeft = yAxisWidth
                    val chartWidth = (size.width - chartLeft).coerceAtLeast(1f)
                    if (offset.x < chartLeft) return@detectTapGestures
                    val slotWidth = chartWidth / buckets.size.toFloat()
                    val tapped = ((offset.x - chartLeft) / slotWidth).toInt()
                        .coerceIn(0, buckets.lastIndex)
                    onSelectBucket(tapped)
                }
            }
    ) {
        if (buckets.isEmpty()) return@Canvas

        val yAxisWidth = with(density) { 42.dp.toPx() }
        val topPadding = with(density) { 12.dp.toPx() }
        val bottomPadding = with(density) { 26.dp.toPx() }
        val chartLeft = yAxisWidth
        val chartWidth = (size.width - chartLeft).coerceAtLeast(10f)
        val chartHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(20f)
        val baselineY = topPadding + chartHeight

        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
        val yPaint = Paint().apply {
            isAntiAlias = true
            textSize = with(density) { 10.sp.toPx() }
            color = labelColor.copy(alpha = 0.78f).toArgb()
            textAlign = Paint.Align.RIGHT
        }

        // 3 horizontal grid steps: 0, 50%, 100%
        listOf(0f, 0.5f, 1f).forEach { fraction ->
            val y = topPadding + chartHeight * (1f - fraction)
            drawLine(
                color = if (fraction == 0f) gridColor.copy(alpha = 0.8f) else gridColor,
                start = Offset(chartLeft, y),
                end = Offset(size.width, y),
                strokeWidth = 1f,
                pathEffect = if (fraction > 0f) dashEffect else null
            )
            val tickBytes = (chartMax * fraction).toLong()
            val text = if (fraction == 0f) "0" else FormatUtils.formatBytesCompact(tickBytes)
            drawContext.canvas.nativeCanvas.drawText(
                text,
                chartLeft - with(density) { 6.dp.toPx() },
                y + with(density) { 3.5.dp.toPx() },
                yPaint
            )
        }

        val slotWidth = chartWidth / buckets.size.toFloat()
        val barWidthRatio = when {
            buckets.size >= 20 -> 0.58f
            buckets.size >= 10 -> 0.52f
            else -> 0.44f
        }
        val barWidth = (slotWidth * barWidthRatio).coerceAtLeast(with(density) { 5.dp.toPx() })
        val maxCorner = min(barWidth / 2f, with(density) { 6.dp.toPx() })
        val gapPx = with(density) { 1.5.dp.toPx() }

        val xPaint = Paint().apply {
            isAntiAlias = true
            textSize = with(density) { 10.sp.toPx() }
            textAlign = Paint.Align.CENTER
        }

        buckets.forEachIndexed { idx, bucket ->
            val centerX = chartLeft + slotWidth * idx + slotWidth / 2f
            val barLeft = centerX - barWidth / 2f
            val isSelected = selectedIndex == idx
            val hasSelection = selectedIndex != null
            val alpha = when {
                isSelected -> 1f
                hasSelection -> 0.42f
                bucket.isCurrent -> 1f
                else -> 0.88f
            }

            // Subtle background track for selected or current bar
            if (isSelected) {
                drawRoundRect(
                    color = colors.wifi.copy(alpha = 0.08f),
                    topLeft = Offset(centerX - slotWidth * 0.44f, topPadding),
                    size = Size(slotWidth * 0.88f, chartHeight),
                    cornerRadius = CornerRadius(maxCorner, maxCorner)
                )
            } else if (maxVal <= 0L) {
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(barLeft, topPadding + chartHeight * 0.85f),
                    size = Size(barWidth, chartHeight * 0.15f),
                    cornerRadius = CornerRadius(maxCorner, maxCorner)
                )
            }

            val wifiBytes = if (filter == NetworkFilter.MOBILE) 0L else bucket.wifi.totalBytes
            val mobileBytes = if (filter == NetworkFilter.WIFI) 0L else bucket.mobile.totalBytes

            val wifiH = ((wifiBytes.toFloat() / chartMax.toFloat()) * chartHeight * animationProgress)
                .coerceAtLeast(if (wifiBytes > 0L) with(density) { 2.5.dp.toPx() } else 0f)
            val mobileH = ((mobileBytes.toFloat() / chartMax.toFloat()) * chartHeight * animationProgress)
                .coerceAtLeast(if (mobileBytes > 0L) with(density) { 2.5.dp.toPx() } else 0f)

            // Draw WiFi segment (bottom)
            var currentBottom = baselineY
            if (wifiH > 0f) {
                val top = (currentBottom - wifiH).coerceAtLeast(topPadding)
                val h = (currentBottom - top).coerceAtLeast(0f)
                drawRoundRect(
                    color = colors.wifi.copy(alpha = alpha),
                    topLeft = Offset(barLeft, top),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(
                        x = if (mobileH > 0f) maxCorner * 0.45f else maxCorner,
                        y = if (mobileH > 0f) maxCorner * 0.45f else maxCorner
                    )
                )
                currentBottom = top - gapPx
            }

            // Draw Mobile Data segment (stacked above WiFi)
            if (mobileH > 0f && currentBottom > topPadding) {
                val top = (currentBottom - mobileH).coerceAtLeast(topPadding)
                val h = (currentBottom - top).coerceAtLeast(0f)
                drawRoundRect(
                    color = colors.mobile.copy(alpha = alpha),
                    topLeft = Offset(barLeft, top),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(maxCorner, maxCorner)
                )
                currentBottom = top
            }

            // Selected indicator dot above bar
            if (isSelected) {
                drawCircle(
                    color = activeLabelColor,
                    radius = with(density) { 2.5.dp.toPx() },
                    center = Offset(centerX, (currentBottom - with(density) { 6.dp.toPx() }).coerceAtLeast(4f))
                )
            }

            // X-axis label
            val showLabel = (idx % labelStep == 0) || idx == buckets.lastIndex || isSelected
            if (showLabel) {
                xPaint.color = when {
                    isSelected -> activeLabelColor.toArgb()
                    bucket.isCurrent -> colors.wifi.toArgb()
                    else -> labelColor.toArgb()
                }
                xPaint.isFakeBoldText = isSelected || bucket.isCurrent
                drawContext.canvas.nativeCanvas.drawText(
                    bucket.label,
                    centerX,
                    baselineY + with(density) { 17.dp.toPx() },
                    xPaint
                )
            }
        }
    }
}

/**
 * Clean thick donut ring displaying WiFi vs Mobile Data ratio with total in center.
 */
@Composable
fun NetworkSplitDonut(
    wifiBytes: Long,
    mobileBytes: Long,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    strokeWidth: Dp = 12.dp
) {
    val colors = LocalNetPulseColors.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val total = wifiBytes + mobileBytes

    val targetWifiSweep = if (total > 0L) {
        (wifiBytes.toFloat() / total.toFloat()) * 360f
    } else 0f
    val animatedWifiSweep by animateFloatAsState(
        targetValue = targetWifiSweep,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "donutWifi"
    )
    val animatedMobileSweep by animateFloatAsState(
        targetValue = if (total > 0L) 360f - targetWifiSweep else 0f,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "donutMobile"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            // Base track
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            if (total > 0L) {
                val gap = if (wifiBytes > 0L && mobileBytes > 0L) 6f else 0f
                if (animatedWifiSweep > 0.5f) {
                    drawArc(
                        color = colors.wifi,
                        startAngle = -90f + gap / 2f,
                        sweepAngle = (animatedWifiSweep - gap).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
                if (animatedMobileSweep > 0.5f) {
                    drawArc(
                        color = colors.mobile,
                        startAngle = -90f + animatedWifiSweep + gap / 2f,
                        sweepAngle = (animatedMobileSweep - gap).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = FormatUtils.formatBytesCompact(total),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Hari Ini",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
