package com.ibnushaq.netpulse.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.SystemClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow

/**
 * Thread-safe TrafficStats collector that safely monitors WiFi and Mobile Data WITHOUT
 * requiring PACKAGE_USAGE_STATS or any restricted Android permission.
 *
 * Shared between the UI ViewModel and TrafficMonitorService so deltas are recorded
 * exactly once into SQLite and never double-counted.
 */
class TrafficMonitor(
    context: Context,
    private val localStore: LocalTrafficStore,
    private val database: TrafficDatabase
) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val lock = Any()
    private val _serviceRunning = MutableStateFlow(false)
    val serviceRunning: StateFlow<Boolean> = _serviceRunning.asStateFlow()

    private val _historyChangedVersion = MutableStateFlow(0L)
    val historyChangedVersion: StateFlow<Long> = _historyChangedVersion.asStateFlow()

    fun setServiceRunning(running: Boolean) {
        _serviceRunning.value = running
    }

    /**
     * Reads current OS TrafficStats counters and records any delta since the last checkpoint
     * directly into the local SQLite hourly table.
     */
    fun captureAndRecordSample(): SampleOutcome {
        synchronized(lock) {
            val nowMs = System.currentTimeMillis()
            val elapsedMs = SystemClock.elapsedRealtime()
            val current = BootCounterSnapshot(
                timestampMs = nowMs,
                elapsedRealtimeMs = elapsedMs,
                totalRx = safeStat(TrafficStats.getTotalRxBytes()),
                totalTx = safeStat(TrafficStats.getTotalTxBytes()),
                mobileRx = safeStat(TrafficStats.getMobileRxBytes()),
                mobileTx = safeStat(TrafficStats.getMobileTxBytes())
            )

            // Ensure trackingStart is initialized on first sample
            localStore.getTrackingSinceMs()

            val previous = localStore.getLastSnapshot()
            val delta = TrafficDeltaTracker.computeDelta(previous, current)
            val dtSec = if (previous != null && !delta.didReboot) {
                ((elapsedMs - previous.elapsedRealtimeMs).coerceAtLeast(250L)) / 1000.0
            } else {
                1.0
            }

            if (delta.hasTraffic) {
                val slices = TrafficDeltaTracker.splitAcrossHours(
                    startMs = previous?.timestampMs ?: nowMs,
                    endMs = nowMs,
                    wifiDelta = delta.wifiDelta,
                    mobileDelta = delta.mobileDelta
                )
                database.addHourlyTraffic(slices)
                _historyChangedVersion.value = _historyChangedVersion.value + 1L
            }

            localStore.saveLastSnapshot(current)

            val netInfo = readNetworkInfo()
            val downBps = if (previous != null && !delta.didReboot) {
                ((delta.wifiDelta.rxBytes + delta.mobileDelta.rxBytes) / dtSec).toLong()
            } else 0L
            val upBps = if (previous != null && !delta.didReboot) {
                ((delta.wifiDelta.txBytes + delta.mobileDelta.txBytes) / dtSec).toLong()
            } else 0L

            return SampleOutcome(
                networkType = netInfo.type,
                networkLabel = netInfo.label,
                downstreamKbps = netInfo.downstreamKbps,
                downloadBps = downBps,
                uploadBps = upBps,
                wifiDelta = delta.wifiDelta,
                mobileDelta = delta.mobileDelta,
                bootTotals = BootTotals(
                    wifi = TrafficBytes(current.wifiRx, current.wifiTx),
                    mobile = TrafficBytes(current.mobileRx, current.mobileTx),
                    uptimeMs = elapsedMs
                )
            )
        }
    }

    fun observeLiveTraffic(intervalMs: Long = 1000L): Flow<LiveTrafficSnapshot> = flow {
        var peakDown = 0L
        var peakUp = 0L
        var sessionWifi = TrafficBytes()
        var sessionMobile = TrafficBytes()
        val history = ArrayDeque<SpeedSample>(MAX_HISTORY)

        val nowInit = System.currentTimeMillis()
        repeat(MAX_HISTORY) { idx ->
            history.addLast(SpeedSample(nowInit - (MAX_HISTORY - idx) * intervalMs, 0L, 0L))
        }

        val initial = captureAndRecordSample()
        emit(
            LiveTrafficSnapshot(
                connectionType = initial.networkType,
                networkLabel = initial.networkLabel,
                downloadBps = initial.downloadBps,
                uploadBps = initial.uploadBps,
                bootTotals = initial.bootTotals,
                linkDownstreamKbps = initial.downstreamKbps,
                history = history.toList()
            )
        )

        while (true) {
            delay(intervalMs)

            val sample = captureAndRecordSample()
            if (sample.downloadBps > peakDown) peakDown = sample.downloadBps
            if (sample.uploadBps > peakUp) peakUp = sample.uploadBps

            sessionWifi += sample.wifiDelta
            sessionMobile += sample.mobileDelta

            if (history.size >= MAX_HISTORY) history.removeFirst()
            history.addLast(
                SpeedSample(
                    timestampMs = System.currentTimeMillis(),
                    downloadBps = sample.downloadBps,
                    uploadBps = sample.uploadBps
                )
            )

            emit(
                LiveTrafficSnapshot(
                    connectionType = sample.networkType,
                    networkLabel = sample.networkLabel,
                    downloadBps = sample.downloadBps,
                    uploadBps = sample.uploadBps,
                    peakDownloadBps = peakDown,
                    peakUploadBps = peakUp,
                    sessionWifi = sessionWifi,
                    sessionMobile = sessionMobile,
                    bootTotals = sample.bootTotals,
                    linkDownstreamKbps = sample.downstreamKbps,
                    history = history.toList()
                )
            )
        }
    }

    fun readCurrentBootTotals(): BootTotals {
        val totalRx = safeStat(TrafficStats.getTotalRxBytes())
        val totalTx = safeStat(TrafficStats.getTotalTxBytes())
        val mobileRx = safeStat(TrafficStats.getMobileRxBytes())
        val mobileTx = safeStat(TrafficStats.getMobileTxBytes())
        return BootTotals(
            wifi = TrafficBytes((totalRx - mobileRx).coerceAtLeast(0L), (totalTx - mobileTx).coerceAtLeast(0L)),
            mobile = TrafficBytes(mobileRx, mobileTx),
            uptimeMs = SystemClock.elapsedRealtime()
        )
    }

    private fun safeStat(value: Long): Long = if (value == TrafficStats.UNSUPPORTED.toLong()) 0L else value

    data class SampleOutcome(
        val networkType: ConnectionType,
        val networkLabel: String,
        val downstreamKbps: Int,
        val downloadBps: Long,
        val uploadBps: Long,
        val wifiDelta: TrafficBytes,
        val mobileDelta: TrafficBytes,
        val bootTotals: BootTotals
    )

    private data class NetworkInfo(
        val type: ConnectionType,
        val label: String,
        val downstreamKbps: Int
    )

    private fun readNetworkInfo(): NetworkInfo {
        val network: Network = connectivityManager.activeNetwork
            ?: return NetworkInfo(ConnectionType.NONE, "Tidak ada koneksi internet", 0)
        val caps = connectivityManager.getNetworkCapabilities(network)
            ?: return NetworkInfo(ConnectionType.NONE, "Tidak ada koneksi internet", 0)

        val downstream = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0)
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                val linkText = if (downstream > 0) "WiFi • Est. ${downstream / 1000} Mbps" else "WiFi Terhubung"
                NetworkInfo(ConnectionType.WIFI, linkText, downstream)
            }
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                val linkText = if (downstream > 0) "Data Seluler • Est. ${downstream / 1000} Mbps" else "Data Seluler Aktif"
                NetworkInfo(ConnectionType.MOBILE, linkText, downstream)
            }
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> {
                NetworkInfo(ConnectionType.OTHER, "Ethernet Terhubung", downstream)
            }
            else -> {
                NetworkInfo(ConnectionType.OTHER, "Jaringan Lainnya", downstream)
            }
        }
    }

    companion object {
        private const val MAX_HISTORY = 32
    }
}
