package com.ibnushaq.netpulse.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.SystemClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Monitors real-time WiFi and Mobile Data throughput using Android's TrafficStats API
 * combined with ConnectivityManager to classify the active transport type.
 */
class TrafficMonitor(
    context: Context,
    private val localStore: LocalTrafficStore
) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun observeLiveTraffic(intervalMs: Long = 1000L): Flow<LiveTrafficSnapshot> = flow {
        var prevTotalRx = safeStat(TrafficStats.getTotalRxBytes())
        var prevTotalTx = safeStat(TrafficStats.getTotalTxBytes())
        var prevMobileRx = safeStat(TrafficStats.getMobileRxBytes())
        var prevMobileTx = safeStat(TrafficStats.getMobileTxBytes())
        var prevElapsedMs = SystemClock.elapsedRealtime()

        var peakDown = 0L
        var peakUp = 0L
        var sessionWifi = TrafficBytes()
        var sessionMobile = TrafficBytes()
        val history = ArrayDeque<SpeedSample>(MAX_HISTORY)

        // Pre-fill sparkline so the chart always has a smooth baseline.
        val nowInit = System.currentTimeMillis()
        repeat(MAX_HISTORY) { idx ->
            history.addLast(SpeedSample(nowInit - (MAX_HISTORY - idx) * intervalMs, 0L, 0L))
        }

        val initialNetwork = readNetworkInfo()
        emit(
            LiveTrafficSnapshot(
                connectionType = initialNetwork.type,
                networkLabel = initialNetwork.label,
                linkDownstreamKbps = initialNetwork.downstreamKbps,
                history = history.toList()
            )
        )

        while (true) {
            delay(intervalMs)

            val nowElapsedMs = SystemClock.elapsedRealtime()
            val dtSec = ((nowElapsedMs - prevElapsedMs).coerceAtLeast(200L)) / 1000.0
            prevElapsedMs = nowElapsedMs

            val totalRx = safeStat(TrafficStats.getTotalRxBytes())
            val totalTx = safeStat(TrafficStats.getTotalTxBytes())
            val mobileRx = safeStat(TrafficStats.getMobileRxBytes())
            val mobileTx = safeStat(TrafficStats.getMobileTxBytes())

            val dTotalRx = (totalRx - prevTotalRx).coerceAtLeast(0L)
            val dTotalTx = (totalTx - prevTotalTx).coerceAtLeast(0L)
            val dMobileRx = (mobileRx - prevMobileRx).coerceAtLeast(0L)
            val dMobileTx = (mobileTx - prevMobileTx).coerceAtLeast(0L)

            val dWifiRx = (dTotalRx - dMobileRx).coerceAtLeast(0L)
            val dWifiTx = (dTotalTx - dMobileTx).coerceAtLeast(0L)

            prevTotalRx = totalRx
            prevTotalTx = totalTx
            prevMobileRx = mobileRx
            prevMobileTx = mobileTx

            val netInfo = readNetworkInfo()

            val downBps = (dTotalRx / dtSec).toLong()
            val upBps = (dTotalTx / dtSec).toLong()
            if (downBps > peakDown) peakDown = downBps
            if (upBps > peakUp) peakUp = upBps

            val wifiDelta = TrafficBytes(dWifiRx, dWifiTx)
            val mobileDelta = TrafficBytes(dMobileRx, dMobileTx)
            sessionWifi += wifiDelta
            sessionMobile += mobileDelta

            localStore.addLiveDelta(
                nowMs = System.currentTimeMillis(),
                wifiDelta = wifiDelta,
                mobileDelta = mobileDelta
            )

            if (history.size >= MAX_HISTORY) history.removeFirst()
            history.addLast(
                SpeedSample(
                    timestampMs = System.currentTimeMillis(),
                    downloadBps = downBps,
                    uploadBps = upBps
                )
            )

            emit(
                LiveTrafficSnapshot(
                    connectionType = netInfo.type,
                    networkLabel = netInfo.label,
                    downloadBps = downBps,
                    uploadBps = upBps,
                    peakDownloadBps = peakDown,
                    peakUploadBps = peakUp,
                    sessionWifi = sessionWifi,
                    sessionMobile = sessionMobile,
                    linkDownstreamKbps = netInfo.downstreamKbps,
                    history = history.toList()
                )
            )
        }
    }

    private fun safeStat(value: Long): Long = if (value == TrafficStats.UNSUPPORTED.toLong()) 0L else value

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
