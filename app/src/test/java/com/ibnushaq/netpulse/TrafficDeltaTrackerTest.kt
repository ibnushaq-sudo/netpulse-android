package com.ibnushaq.netpulse

import com.ibnushaq.netpulse.data.BootCounterSnapshot
import com.ibnushaq.netpulse.data.BucketAggregator
import com.ibnushaq.netpulse.data.FormatUtils
import com.ibnushaq.netpulse.data.TrafficBytes
import com.ibnushaq.netpulse.data.TrafficDeltaTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrafficDeltaTrackerTest {

    @Test
    fun firstSample_returnsZeroDeltaWithoutDumpingBootTotal() {
        val current = BootCounterSnapshot(
            timestampMs = 1_767_000_000_000L,
            elapsedRealtimeMs = 500_000L,
            totalRx = 900_000_000L,
            totalTx = 100_000_000L,
            mobileRx = 200_000_000L,
            mobileTx = 20_000_000L
        )
        val result = TrafficDeltaTracker.computeDelta(null, current)
        assertFalse(result.didReboot)
        assertFalse(result.hasTraffic)
        assertEquals(0L, result.wifiDelta.totalBytes)
        assertEquals(0L, result.mobileDelta.totalBytes)
    }

    @Test
    fun normalDelta_splitsWifiAndMobileAccurately() {
        val prev = BootCounterSnapshot(
            timestampMs = 1_767_000_000_000L,
            elapsedRealtimeMs = 100_000L,
            totalRx = 10_000L,
            totalTx = 5_000L,
            mobileRx = 2_000L,
            mobileTx = 1_000L
        )
        val curr = BootCounterSnapshot(
            timestampMs = 1_767_000_001_000L,
            elapsedRealtimeMs = 101_000L,
            totalRx = 15_000L,  // +5000 total (+1500 mobile => +3500 wifi)
            totalTx = 7_000L,   // +2000 total (+500 mobile => +1500 wifi)
            mobileRx = 3_500L,
            mobileTx = 1_500L
        )
        val result = TrafficDeltaTracker.computeDelta(prev, curr)
        assertFalse(result.didReboot)
        assertEquals(3_500L, result.wifiDelta.rxBytes)
        assertEquals(1_500L, result.wifiDelta.txBytes)
        assertEquals(1_500L, result.mobileDelta.rxBytes)
        assertEquals(500L, result.mobileDelta.txBytes)
    }

    @Test
    fun deviceReboot_resetsBaselineAndCountsNewBootBytes() {
        val prev = BootCounterSnapshot(
            timestampMs = 1_767_000_000_000L,
            elapsedRealtimeMs = 800_000L,
            totalRx = 500_000L,
            totalTx = 100_000L,
            mobileRx = 200_000L,
            mobileTx = 50_000L
        )
        val curr = BootCounterSnapshot(
            timestampMs = 1_767_000_120_000L,
            elapsedRealtimeMs = 20_000L, // smaller => reboot happened
            totalRx = 4_000L,
            totalTx = 1_000L,
            mobileRx = 1_000L,
            mobileTx = 200L
        )
        val result = TrafficDeltaTracker.computeDelta(prev, curr)
        assertTrue(result.didReboot)
        assertEquals(3_000L, result.wifiDelta.rxBytes)
        assertEquals(800L, result.wifiDelta.txBytes)
        assertEquals(1_000L, result.mobileDelta.rxBytes)
        assertEquals(200L, result.mobileDelta.txBytes)
    }

    @Test
    fun splitAcrossHours_conservesExactTotalBytesAcrossMidnightOrHours() {
        val hourStart = BucketAggregator.startOfHourMs(1_767_000_000_000L)
        val startMs = hourStart + 30L * 60_000L // XX:30
        val endMs = hourStart + 90L * 60_000L   // (XX+1):30 — 50% in each hour

        val slices = TrafficDeltaTracker.splitAcrossHours(
            startMs = startMs,
            endMs = endMs,
            wifiDelta = TrafficBytes(1000L, 400L),
            mobileDelta = TrafficBytes(200L, 100L)
        )
        assertEquals(2, slices.size)
        val totalWifiRx = slices.values.sumOf { it.first.rxBytes }
        val totalWifiTx = slices.values.sumOf { it.first.txBytes }
        val totalMobRx = slices.values.sumOf { it.second.rxBytes }
        val totalMobTx = slices.values.sumOf { it.second.txBytes }
        assertEquals(1000L, totalWifiRx)
        assertEquals(400L, totalWifiTx)
        assertEquals(200L, totalMobRx)
        assertEquals(100L, totalMobTx)
    }

    @Test
    fun formatDuration_formatsMinutesHoursAndDays() {
        assertEquals("45m", FormatUtils.formatDuration(45L * 60_000L))
        assertEquals("2j 15m", FormatUtils.formatDuration((2L * 60L + 15L) * 60_000L))
        assertEquals("1h 3j", FormatUtils.formatDuration((27L * 60L) * 60_000L))
    }
}
