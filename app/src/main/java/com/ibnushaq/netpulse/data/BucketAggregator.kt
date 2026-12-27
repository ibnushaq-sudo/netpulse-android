package com.ibnushaq.netpulse.data

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure Kotlin helper for splitting OS NetworkStats buckets into exact hourly/daily/weekly slots
 * and computing summary metrics. Kept free of Android framework dependencies for unit testing.
 */
object BucketAggregator {

    private const val HOUR_MS = 60L * 60L * 1000L
    private const val DAY_MS = 24L * HOUR_MS
    private const val WEEK_MS = 7L * DAY_MS

    data class TimeSlot(
        val index: Int,
        val startMs: Long,
        val endMs: Long,
        val label: String,
        val fullLabel: String,
        val isCurrent: Boolean
    )

    fun buildHourlySlots(nowMs: Long, count: Int = 24, tz: TimeZone = TimeZone.getDefault()): List<TimeSlot> {
        val cal = Calendar.getInstance(tz).apply {
            timeInMillis = nowMs
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val currentHourStart = cal.timeInMillis
        val firstHourStart = currentHourStart - (count - 1) * HOUR_MS

        return (0 until count).map { i ->
            val start = firstHourStart + i * HOUR_MS
            val end = start + HOUR_MS
            TimeSlot(
                index = i,
                startMs = start,
                endMs = end,
                label = FormatUtils.formatHourLabel(start),
                fullLabel = FormatUtils.formatHourFullLabel(start, end),
                isCurrent = i == count - 1
            )
        }
    }

    fun buildDailySlots(nowMs: Long, count: Int = 7, tz: TimeZone = TimeZone.getDefault()): List<TimeSlot> {
        val cal = Calendar.getInstance(tz).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val currentDayStart = cal.timeInMillis
        val firstDayStart = currentDayStart - (count - 1) * DAY_MS

        return (0 until count).map { i ->
            val start = firstDayStart + i * DAY_MS
            val end = start + DAY_MS
            val isToday = i == count - 1
            TimeSlot(
                index = i,
                startMs = start,
                endMs = end,
                label = if (isToday) "Hari Ini" else FormatUtils.formatDayShortLabel(start),
                fullLabel = FormatUtils.formatDayFullLabel(start),
                isCurrent = isToday
            )
        }
    }

    fun buildWeeklySlots(nowMs: Long, count: Int = 8, tz: TimeZone = TimeZone.getDefault()): List<TimeSlot> {
        val cal = Calendar.getInstance(tz).apply {
            timeInMillis = nowMs
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            val dayOfWeek = get(Calendar.DAY_OF_WEEK)
            val daysFromMonday = (dayOfWeek - Calendar.MONDAY + 7) % 7
            add(Calendar.DAY_OF_YEAR, -daysFromMonday)
        }
        val currentWeekStart = cal.timeInMillis
        val firstWeekStart = currentWeekStart - (count - 1) * WEEK_MS

        return (0 until count).map { i ->
            val start = firstWeekStart + i * WEEK_MS
            val end = start + WEEK_MS
            val isThisWeek = i == count - 1
            TimeSlot(
                index = i,
                startMs = start,
                endMs = end,
                label = if (isThisWeek) "Mgg Ini" else "Mgg ${i + 1}",
                fullLabel = FormatUtils.formatWeekRangeLabel(start, end),
                isCurrent = isThisWeek
            )
        }
    }

    /**
     * Distributes raw buckets across target time slots proportionally to time overlap.
     * Handles OS buckets that span multiple hours (e.g., Android's 2-hour NetworkStats buckets).
     */
    fun aggregateIntoSlots(
        slots: List<TimeSlot>,
        wifiRaw: List<RawBucket>,
        mobileRaw: List<RawBucket>,
        localWifiOverrides: Map<Long, TrafficBytes> = emptyMap(),
        localMobileOverrides: Map<Long, TrafficBytes> = emptyMap()
    ): List<TrafficBucket> {
        if (slots.isEmpty()) return emptyList()

        val wifiRx = LongArray(slots.size)
        val wifiTx = LongArray(slots.size)
        val mobileRx = LongArray(slots.size)
        val mobileTx = LongArray(slots.size)

        distribute(slots, wifiRaw, wifiRx, wifiTx)
        distribute(slots, mobileRaw, mobileRx, mobileTx)

        return slots.mapIndexed { idx, slot ->
            var wRx = wifiRx[idx]
            var wTx = wifiTx[idx]
            var mRx = mobileRx[idx]
            var mTx = mobileTx[idx]

            // Ensure current live hourly delta is never lower than what we directly observed.
            localWifiOverrides[slot.startMs]?.let { local ->
                wRx = max(wRx, local.rxBytes)
                wTx = max(wTx, local.txBytes)
            }
            localMobileOverrides[slot.startMs]?.let { local ->
                mRx = max(mRx, local.rxBytes)
                mTx = max(mTx, local.txBytes)
            }

            TrafficBucket(
                index = slot.index,
                label = slot.label,
                fullLabel = slot.fullLabel,
                startTime = slot.startMs,
                endTime = slot.endMs,
                wifi = TrafficBytes(wRx, wTx),
                mobile = TrafficBytes(mRx, mTx),
                isCurrent = slot.isCurrent
            )
        }
    }

    private fun distribute(
        slots: List<TimeSlot>,
        rawBuckets: List<RawBucket>,
        rxOut: LongArray,
        txOut: LongArray
    ) {
        for (raw in rawBuckets) {
            if (raw.rxBytes <= 0L && raw.txBytes <= 0L) continue
            val duration = (raw.endTime - raw.startTime).coerceAtLeast(1L)

            for (i in slots.indices) {
                val slot = slots[i]
                val overlapStart = max(raw.startTime, slot.startMs)
                val overlapEnd = min(raw.endTime, slot.endMs)
                val overlap = overlapEnd - overlapStart
                if (overlap <= 0L) continue

                val ratio = if (raw.endTime <= raw.startTime) {
                    1.0
                } else {
                    overlap.toDouble() / duration.toDouble()
                }
                rxOut[i] += (raw.rxBytes * ratio).toLong()
                txOut[i] += (raw.txBytes * ratio).toLong()
            }
        }
    }

    fun summarize(buckets: List<TrafficBucket>, filter: NetworkFilter): PeriodStatsSummary {
        if (buckets.isEmpty()) return PeriodStatsSummary()

        var totalRx = 0L
        var totalTx = 0L
        var peakBucket: TrafficBucket? = null
        var peakBytes = 0L

        for (bucket in buckets) {
            val bytes = bucket.bytesFor(filter)
            totalRx += bytes.rxBytes
            totalTx += bytes.txBytes
            if (bytes.totalBytes >= peakBytes) {
                peakBytes = bytes.totalBytes
                peakBucket = bucket
            }
        }

        val total = totalRx + totalTx
        val average = total / buckets.size

        // Compare last slot vs previous slot if available and non-zero
        val trendPercent = if (buckets.size >= 2) {
            val last = buckets.last().bytesFor(filter).totalBytes
            val prev = buckets[buckets.lastIndex - 1].bytesFor(filter).totalBytes
            if (prev > 0L) {
                (((last - prev).toDouble() / prev.toDouble()) * 100.0).roundToInt()
                    .coerceIn(-999, 999)
            } else null
        } else null

        return PeriodStatsSummary(
            totalBytes = total,
            downloadBytes = totalRx,
            uploadBytes = totalTx,
            averageBytes = average,
            peakBucket = peakBucket,
            peakBytes = peakBytes,
            trendPercent = trendPercent
        )
    }

    fun startOfTodayMs(nowMs: Long, tz: TimeZone = TimeZone.getDefault()): Long {
        return Calendar.getInstance(tz).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun startOfHourMs(nowMs: Long, tz: TimeZone = TimeZone.getDefault()): Long {
        return Calendar.getInstance(tz).apply {
            timeInMillis = nowMs
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
