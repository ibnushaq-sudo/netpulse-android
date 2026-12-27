package com.ibnushaq.netpulse.data

/**
 * Pure Kotlin helper for safely computing WiFi & Mobile Data byte deltas from Android's
 * boot-cumulative TrafficStats counters, including reboot detection and multi-hour gap splitting.
 */
object TrafficDeltaTracker {

    data class DeltaResult(
        val wifiDelta: TrafficBytes,
        val mobileDelta: TrafficBytes,
        val didReboot: Boolean
    ) {
        val hasTraffic: Boolean get() = wifiDelta.totalBytes > 0L || mobileDelta.totalBytes > 0L
    }

    /**
     * Computes traffic delta between previous checkpoint and current snapshot.
     * Detects device reboot via either decreasing elapsedRealtime OR decreasing cumulative counters.
     */
    fun computeDelta(
        previous: BootCounterSnapshot?,
        current: BootCounterSnapshot
    ): DeltaResult {
        if (previous == null) {
            // First ever sample: start counting cleanly from now without dumping full uptime into 1 hour
            return DeltaResult(TrafficBytes(), TrafficBytes(), didReboot = false)
        }

        val rebooted = current.elapsedRealtimeMs < previous.elapsedRealtimeMs ||
            current.totalRx < previous.totalRx ||
            current.totalTx < previous.totalTx ||
            current.mobileRx < previous.mobileRx ||
            current.mobileTx < previous.mobileTx

        if (rebooted) {
            // After a reboot, TrafficStats resets to 0 so current values represent new traffic since boot.
            val mobileRx = current.mobileRx.coerceAtLeast(0L)
            val mobileTx = current.mobileTx.coerceAtLeast(0L)
            val wifiRx = (current.totalRx - mobileRx).coerceAtLeast(0L)
            val wifiTx = (current.totalTx - mobileTx).coerceAtLeast(0L)
            return DeltaResult(
                wifiDelta = TrafficBytes(wifiRx, wifiTx),
                mobileDelta = TrafficBytes(mobileRx, mobileTx),
                didReboot = true
            )
        }

        val dTotalRx = (current.totalRx - previous.totalRx).coerceAtLeast(0L)
        val dTotalTx = (current.totalTx - previous.totalTx).coerceAtLeast(0L)
        val dMobileRx = (current.mobileRx - previous.mobileRx).coerceAtLeast(0L)
        val dMobileTx = (current.mobileTx - previous.mobileTx).coerceAtLeast(0L)

        // Guard against any minor race/mismatch between total and mobile kernel counters
        val clampedMobileRx = dMobileRx.coerceAtMost(dTotalRx)
        val clampedMobileTx = dMobileTx.coerceAtMost(dTotalTx)
        val dWifiRx = (dTotalRx - clampedMobileRx).coerceAtLeast(0L)
        val dWifiTx = (dTotalTx - clampedMobileTx).coerceAtLeast(0L)

        return DeltaResult(
            wifiDelta = TrafficBytes(dWifiRx, dWifiTx),
            mobileDelta = TrafficBytes(clampedMobileRx, clampedMobileTx),
            didReboot = false
        )
    }

    /**
     * Splits a single delta across exact hour buckets between [startMs, endMs].
     * When the service runs continuously, startMs and endMs fall in the same hour (100% exact).
     * If the app was closed across multiple hours, bytes are distributed proportionally by time overlap.
     */
    fun splitAcrossHours(
        startMs: Long,
        endMs: Long,
        wifiDelta: TrafficBytes,
        mobileDelta: TrafficBytes
    ): Map<Long, Pair<TrafficBytes, TrafficBytes>> {
        if (wifiDelta.totalBytes <= 0L && mobileDelta.totalBytes <= 0L) return emptyMap()
        val safeStart = startMs.coerceAtMost(endMs)
        val startHour = BucketAggregator.startOfHourMs(safeStart)
        val endHour = BucketAggregator.startOfHourMs(endMs)

        if (startHour == endHour || endMs <= safeStart) {
            return mapOf(endHour to (wifiDelta to mobileDelta))
        }

        val hourMs = 60L * 60L * 1000L
        val totalSpan = (endMs - safeStart).coerceAtLeast(1L).toDouble()
        val result = linkedMapOf<Long, Pair<TrafficBytes, TrafficBytes>>()

        var cursor = startHour
        var remainingWifiRx = wifiDelta.rxBytes
        var remainingWifiTx = wifiDelta.txBytes
        var remainingMobRx = mobileDelta.rxBytes
        var remainingMobTx = mobileDelta.txBytes

        while (cursor <= endHour) {
            val isLast = cursor == endHour
            val segStart = maxOf(safeStart, cursor)
            val segEnd = minOf(endMs, cursor + hourMs)
            val overlap = (segEnd - segStart).coerceAtLeast(0L)

            val wRx: Long
            val wTx: Long
            val mRx: Long
            val mTx: Long

            if (isLast) {
                wRx = remainingWifiRx
                wTx = remainingWifiTx
                mRx = remainingMobRx
                mTx = remainingMobTx
            } else {
                val ratio = overlap.toDouble() / totalSpan
                wRx = (wifiDelta.rxBytes * ratio).toLong().coerceAtMost(remainingWifiRx)
                wTx = (wifiDelta.txBytes * ratio).toLong().coerceAtMost(remainingWifiTx)
                mRx = (mobileDelta.rxBytes * ratio).toLong().coerceAtMost(remainingMobRx)
                mTx = (mobileDelta.txBytes * ratio).toLong().coerceAtMost(remainingMobTx)
                remainingWifiRx -= wRx
                remainingWifiTx -= wTx
                remainingMobRx -= mRx
                remainingMobTx -= mTx
            }

            if (wRx + wTx + mRx + mTx > 0L) {
                result[cursor] = TrafficBytes(wRx, wTx) to TrafficBytes(mRx, mTx)
            }
            cursor += hourMs
        }

        return result
    }
}
