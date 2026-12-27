package com.ibnushaq.netpulse.data

enum class ConnectionType(val label: String) {
    WIFI("WiFi"),
    MOBILE("Data Seluler"),
    OTHER("Lainnya"),
    NONE("Offline")
}

enum class StatsPeriod(val label: String, val subtitle: String) {
    HOURLY("Jam", "24 jam terakhir"),
    DAILY("Harian", "7 hari terakhir"),
    WEEKLY("Mingguan", "8 minggu terakhir")
}

enum class NetworkFilter(val label: String) {
    ALL("Semua"),
    WIFI("WiFi"),
    MOBILE("Data")
}

enum class ThemeMode(val label: String) {
    SYSTEM("Ikuti Sistem"),
    DARK("Gelap"),
    LIGHT("Terang")
}

data class TrafficBytes(
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L
) {
    val totalBytes: Long get() = rxBytes + txBytes

    operator fun plus(other: TrafficBytes): TrafficBytes =
        TrafficBytes(rxBytes + other.rxBytes, txBytes + other.txBytes)
}

data class RawBucket(
    val startTime: Long,
    val endTime: Long,
    val rxBytes: Long,
    val txBytes: Long
)

data class TrafficBucket(
    val index: Int,
    val label: String,
    val fullLabel: String,
    val startTime: Long,
    val endTime: Long,
    val wifi: TrafficBytes = TrafficBytes(),
    val mobile: TrafficBytes = TrafficBytes(),
    val isCurrent: Boolean = false
) {
    val total: TrafficBytes get() = wifi + mobile

    fun bytesFor(filter: NetworkFilter): TrafficBytes = when (filter) {
        NetworkFilter.ALL -> total
        NetworkFilter.WIFI -> wifi
        NetworkFilter.MOBILE -> mobile
    }
}

data class SpeedSample(
    val timestampMs: Long,
    val downloadBps: Long,
    val uploadBps: Long
)

data class BootCounterSnapshot(
    val timestampMs: Long,
    val elapsedRealtimeMs: Long,
    val totalRx: Long,
    val totalTx: Long,
    val mobileRx: Long,
    val mobileTx: Long
) {
    val wifiRx: Long get() = (totalRx - mobileRx).coerceAtLeast(0L)
    val wifiTx: Long get() = (totalTx - mobileTx).coerceAtLeast(0L)
}

data class BootTotals(
    val wifi: TrafficBytes = TrafficBytes(),
    val mobile: TrafficBytes = TrafficBytes(),
    val uptimeMs: Long = 0L
) {
    val totalBytes: Long get() = wifi.totalBytes + mobile.totalBytes
}

data class LiveTrafficSnapshot(
    val connectionType: ConnectionType = ConnectionType.NONE,
    val networkLabel: String = "Memeriksa jaringan...",
    val downloadBps: Long = 0L,
    val uploadBps: Long = 0L,
    val peakDownloadBps: Long = 0L,
    val peakUploadBps: Long = 0L,
    val sessionWifi: TrafficBytes = TrafficBytes(),
    val sessionMobile: TrafficBytes = TrafficBytes(),
    val bootTotals: BootTotals = BootTotals(),
    val linkDownstreamKbps: Int = 0,
    val history: List<SpeedSample> = emptyList()
) {
    val totalBps: Long get() = downloadBps + uploadBps
}

data class TodaySummary(
    val wifi: TrafficBytes = TrafficBytes(),
    val mobile: TrafficBytes = TrafficBytes(),
    val yesterdayTotal: Long = 0L
) {
    val totalBytes: Long get() = wifi.totalBytes + mobile.totalBytes
    val wifiShare: Float
        get() = if (totalBytes > 0L) wifi.totalBytes.toFloat() / totalBytes.toFloat() else 0.5f
}

data class PeriodStatsSummary(
    val totalBytes: Long = 0L,
    val downloadBytes: Long = 0L,
    val uploadBytes: Long = 0L,
    val averageBytes: Long = 0L,
    val peakBucket: TrafficBucket? = null,
    val peakBytes: Long = 0L,
    val trendPercent: Int? = null
)

data class NetPulseUiState(
    val isRefreshing: Boolean = false,
    val isBackgroundMonitorEnabled: Boolean = false,
    val isServiceRunning: Boolean = false,
    val autoStartOnBoot: Boolean = true,
    val lastUpdatedMs: Long = 0L,
    val live: LiveTrafficSnapshot = LiveTrafficSnapshot(),
    val todaySummary: TodaySummary = TodaySummary(),
    val monthTotalWifi: TrafficBytes = TrafficBytes(),
    val monthTotalMobile: TrafficBytes = TrafficBytes(),
    val trackingSinceMs: Long = 0L,
    val selectedPeriod: StatsPeriod = StatsPeriod.HOURLY,
    val selectedFilter: NetworkFilter = NetworkFilter.ALL,
    val hourlyBuckets: List<TrafficBucket> = emptyList(),
    val dailyBuckets: List<TrafficBucket> = emptyList(),
    val weeklyBuckets: List<TrafficBucket> = emptyList(),
    val selectedBucketIndex: Int? = null,
    val themeMode: ThemeMode = ThemeMode.DARK
) {
    val activeBuckets: List<TrafficBucket>
        get() = when (selectedPeriod) {
            StatsPeriod.HOURLY -> hourlyBuckets
            StatsPeriod.DAILY -> dailyBuckets
            StatsPeriod.WEEKLY -> weeklyBuckets
        }
}
