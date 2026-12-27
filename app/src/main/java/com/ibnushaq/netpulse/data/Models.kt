package com.ibnushaq.netpulse.data

import android.graphics.drawable.Drawable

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

enum class AppUsagePeriod(val label: String, val days: Int) {
    TODAY("Hari Ini", 1),
    WEEK("7 Hari", 7),
    MONTH("30 Hari", 30)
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

data class LiveTrafficSnapshot(
    val connectionType: ConnectionType = ConnectionType.NONE,
    val networkLabel: String = "Memeriksa jaringan...",
    val downloadBps: Long = 0L,
    val uploadBps: Long = 0L,
    val peakDownloadBps: Long = 0L,
    val peakUploadBps: Long = 0L,
    val sessionWifi: TrafficBytes = TrafficBytes(),
    val sessionMobile: TrafficBytes = TrafficBytes(),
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

data class AppTrafficItem(
    val uid: Int,
    val packageName: String,
    val appName: String,
    val icon: Drawable? = null,
    val wifi: TrafficBytes = TrafficBytes(),
    val mobile: TrafficBytes = TrafficBytes()
) {
    val total: TrafficBytes get() = wifi + mobile

    fun bytesFor(filter: NetworkFilter): Long = when (filter) {
        NetworkFilter.ALL -> total.totalBytes
        NetworkFilter.WIFI -> wifi.totalBytes
        NetworkFilter.MOBILE -> mobile.totalBytes
    }
}

data class NetPulseUiState(
    val hasUsagePermission: Boolean = false,
    val isRefreshing: Boolean = false,
    val lastUpdatedMs: Long = 0L,
    val live: LiveTrafficSnapshot = LiveTrafficSnapshot(),
    val todaySummary: TodaySummary = TodaySummary(),
    val selectedPeriod: StatsPeriod = StatsPeriod.HOURLY,
    val selectedFilter: NetworkFilter = NetworkFilter.ALL,
    val hourlyBuckets: List<TrafficBucket> = emptyList(),
    val dailyBuckets: List<TrafficBucket> = emptyList(),
    val weeklyBuckets: List<TrafficBucket> = emptyList(),
    val selectedBucketIndex: Int? = null,
    val selectedAppPeriod: AppUsagePeriod = AppUsagePeriod.TODAY,
    val selectedAppFilter: NetworkFilter = NetworkFilter.ALL,
    val appUsageList: List<AppTrafficItem> = emptyList(),
    val isLoadingApps: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val errorMessage: String? = null
) {
    val activeBuckets: List<TrafficBucket>
        get() = when (selectedPeriod) {
            StatsPeriod.HOURLY -> hourlyBuckets
            StatsPeriod.DAILY -> dailyBuckets
            StatsPeriod.WEEKLY -> weeklyBuckets
        }
}
