package com.ibnushaq.netpulse

import com.ibnushaq.netpulse.data.BucketAggregator
import com.ibnushaq.netpulse.data.FormatUtils
import com.ibnushaq.netpulse.data.NetworkFilter
import com.ibnushaq.netpulse.data.RawBucket
import com.ibnushaq.netpulse.data.TrafficBytes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class BucketAggregatorTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val hourMs = 60L * 60L * 1000L

    @Test
    fun buildHourlySlots_returns24SequentialSlotsEndingAtCurrentHour() {
        val now = 1_767_000_000_000L
        val slots = BucketAggregator.buildHourlySlots(now, 24, utc)
        assertEquals(24, slots.size)
        assertTrue(slots.last().isCurrent)
        assertEquals(hourMs, slots[1].startMs - slots[0].startMs)
        assertTrue(now >= slots.last().startMs && now < slots.last().endMs)
    }

    @Test
    fun buildDailyAndWeeklySlots_returnExpectedCounts() {
        val now = 1_767_000_000_000L
        val daily = BucketAggregator.buildDailySlots(now, 7, utc)
        val weekly = BucketAggregator.buildWeeklySlots(now, 8, utc)
        assertEquals(7, daily.size)
        assertEquals(8, weekly.size)
        assertEquals("Hari Ini", daily.last().label)
        assertEquals("Mgg Ini", weekly.last().label)
    }

    @Test
    fun aggregateIntoSlots_splitsTwoHourRawBucketProportionally() {
        val now = 1_767_000_000_000L
        val slots = BucketAggregator.buildHourlySlots(now, 4, utc)
        val rawStart = slots[1].startMs
        val rawEnd = slots[2].endMs // spans 2 full hours
        val wifiRaw = listOf(RawBucket(rawStart, rawEnd, rxBytes = 2000L, txBytes = 1000L))

        val aggregated = BucketAggregator.aggregateIntoSlots(slots, wifiRaw, emptyList())
        assertEquals(0L, aggregated[0].wifi.totalBytes)
        assertEquals(1500L, aggregated[1].wifi.totalBytes)
        assertEquals(1500L, aggregated[2].wifi.totalBytes)
        assertEquals(0L, aggregated[3].wifi.totalBytes)
    }

    @Test
    fun aggregateIntoSlots_respectsLocalOverrideFloor() {
        val now = 1_767_000_000_000L
        val slots = BucketAggregator.buildHourlySlots(now, 2, utc)
        val currentStart = slots.last().startMs
        val wifiRaw = listOf(RawBucket(currentStart, currentStart + hourMs, 500L, 100L))
        val override = mapOf(currentStart to TrafficBytes(1200L, 300L))

        val aggregated = BucketAggregator.aggregateIntoSlots(
            slots = slots,
            wifiRaw = wifiRaw,
            mobileRaw = emptyList(),
            localWifiOverrides = override
        )
        assertEquals(1200L, aggregated.last().wifi.rxBytes)
        assertEquals(300L, aggregated.last().wifi.txBytes)
    }

    @Test
    fun summarize_calculatesTotalsPeakAndTrend() {
        val now = 1_767_000_000_000L
        val slots = BucketAggregator.buildHourlySlots(now, 3, utc)
        val wifiRaw = listOf(
            RawBucket(slots[0].startMs, slots[0].endMs, 100L, 0L),
            RawBucket(slots[1].startMs, slots[1].endMs, 200L, 0L),
            RawBucket(slots[2].startMs, slots[2].endMs, 300L, 0L)
        )
        val buckets = BucketAggregator.aggregateIntoSlots(slots, wifiRaw, emptyList())
        val summary = BucketAggregator.summarize(buckets, NetworkFilter.WIFI)

        assertEquals(600L, summary.totalBytes)
        assertEquals(200L, summary.averageBytes)
        assertEquals(300L, summary.peakBytes)
        assertNotNull(summary.peakBucket)
        assertEquals(slots[2].index, summary.peakBucket?.index)
        assertEquals(50, summary.trendPercent) // 300 vs 200 = +50%
    }

    @Test
    fun formatUtils_formatsCompactAndBytesCleanly() {
        assertEquals("0", FormatUtils.formatBytesCompact(0L))
        assertEquals("512B", FormatUtils.formatBytesCompact(512L))
        assertEquals("1.5M", FormatUtils.formatBytesCompact(1_572_864L))
        assertEquals("512 B", FormatUtils.formatBytes(512L))
    }
}
