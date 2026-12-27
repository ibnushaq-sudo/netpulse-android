package com.ibnushaq.netpulse.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object FormatUtils {
    private val localeId = Locale("id", "ID")

    fun formatBytes(bytes: Long): String {
        val value = bytes.coerceAtLeast(0L).toDouble()
        return when {
            value < 1024 -> "${value.toLong()} B"
            value < 1024.0 * 1024.0 -> String.format(localeId, "%.1f KB", value / 1024.0)
            value < 1024.0 * 1024.0 * 1024.0 -> String.format(localeId, "%.1f MB", value / (1024.0 * 1024.0))
            value < 1024.0 * 1024.0 * 1024.0 * 1024.0 -> String.format(localeId, "%.2f GB", value / (1024.0 * 1024.0 * 1024.0))
            else -> String.format(localeId, "%.2f TB", value / (1024.0 * 1024.0 * 1024.0 * 1024.0))
        }
    }

    fun formatBytesCompact(bytes: Long): String {
        val value = bytes.coerceAtLeast(0L).toDouble()
        return when {
            value == 0.0 -> "0"
            value < 1024 -> "${value.toLong()}B"
            value < 1024.0 * 1024.0 -> "${(value / 1024.0).toInt()}K"
            value < 1024.0 * 1024.0 * 1024.0 -> {
                val mb = value / (1024.0 * 1024.0)
                if (mb >= 100) "${mb.toInt()}M" else String.format(Locale.US, "%.1fM", mb)
            }
            else -> String.format(Locale.US, "%.1fG", value / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun formatSpeedParts(bytesPerSec: Long): Pair<String, String> {
        val bps = bytesPerSec.coerceAtLeast(0L).toDouble()
        return when {
            bps < 1024.0 -> "${bps.toLong()}" to "B/s"
            bps < 1024.0 * 1024.0 -> {
                val kb = bps / 1024.0
                val formatted = if (kb >= 100) "${kb.toInt()}" else String.format(localeId, "%.1f", kb)
                formatted to "KB/s"
            }
            bps < 1024.0 * 1024.0 * 1024.0 -> String.format(localeId, "%.2f", bps / (1024.0 * 1024.0)) to "MB/s"
            else -> String.format(localeId, "%.2f", bps / (1024.0 * 1024.0 * 1024.0)) to "GB/s"
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        val (num, unit) = formatSpeedParts(bytesPerSec)
        return "$num $unit"
    }

    fun formatPercent(fraction: Float): String {
        val pct = (fraction.coerceIn(0f, 1f) * 100f).toInt()
        return "$pct%"
    }

    fun formatTrend(percent: Int): String {
        val sign = if (percent > 0) "+" else if (percent < 0) "-" else ""
        return "$sign${abs(percent)}%"
    }

    fun formatTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return "-"
        return SimpleDateFormat("HH:mm:ss", localeId).format(Date(timestampMs))
    }

    fun formatHourLabel(timestampMs: Long): String {
        return SimpleDateFormat("HH", localeId).format(Date(timestampMs))
    }

    fun formatHourFullLabel(startMs: Long, endMs: Long): String {
        val dayFmt = SimpleDateFormat("EEE, d MMM", localeId)
        val hourFmt = SimpleDateFormat("HH:mm", localeId)
        return "${dayFmt.format(Date(startMs))} • ${hourFmt.format(Date(startMs))} - ${hourFmt.format(Date(endMs))}"
    }

    fun formatDayShortLabel(timestampMs: Long): String {
        return SimpleDateFormat("EEE", localeId).format(Date(timestampMs))
            .replace(".", "")
            .replaceFirstChar { it.uppercase(localeId) }
    }

    fun formatDayFullLabel(timestampMs: Long): String {
        return SimpleDateFormat("EEEE, d MMMM yyyy", localeId).format(Date(timestampMs))
    }

    fun formatWeekRangeLabel(startMs: Long, endMs: Long): String {
        val fmt = SimpleDateFormat("d MMM", localeId)
        val inclusiveEnd = (endMs - 1000L).coerceAtLeast(startMs)
        return "${fmt.format(Date(startMs))} - ${fmt.format(Date(inclusiveEnd))}"
    }

    fun formatDateTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return "-"
        return SimpleDateFormat("d MMM yyyy, HH:mm", localeId).format(Date(timestampMs))
    }

    fun formatDuration(durationMs: Long): String {
        val totalMinutes = (durationMs / 60_000L).coerceAtLeast(0L)
        val days = totalMinutes / (24L * 60L)
        val hours = (totalMinutes % (24L * 60L)) / 60L
        val minutes = totalMinutes % 60L
        return when {
            days > 0 -> "${days}h ${hours}j"
            hours > 0 -> "${hours}j ${minutes}m"
            else -> "${minutes}m"
        }
    }
}
