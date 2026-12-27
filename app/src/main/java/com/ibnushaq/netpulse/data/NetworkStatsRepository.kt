package com.ibnushaq.netpulse.data

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import android.os.RemoteException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Queries Android's NetworkStatsManager for historical WiFi & Mobile Data usage across
 * hourly, daily, weekly, and per-app breakdowns.
 */
class NetworkStatsRepository(
    private val context: Context,
    private val localStore: LocalTrafficStore
) {

    private val networkStatsManager: NetworkStatsManager? =
        context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager

    private val packageManager: PackageManager = context.packageManager

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun loadAllStats(nowMs: Long = System.currentTimeMillis()): StatsBundle =
        withContext(Dispatchers.IO) {
            val todayStart = BucketAggregator.startOfTodayMs(nowMs)
            val yesterdayStart = todayStart - DAY_MS

            // Today & yesterday totals
            val todayWifi = queryDeviceTotal(TYPE_WIFI, todayStart, nowMs)
            val todayMobile = queryDeviceTotal(TYPE_MOBILE, todayStart, nowMs)
            val yesterdayWifi = queryDeviceTotal(TYPE_WIFI, yesterdayStart, todayStart)
            val yesterdayMobile = queryDeviceTotal(TYPE_MOBILE, yesterdayStart, todayStart)

            // Local real-time overrides for the current hour
            val (localWifiHour, localWifiBytes) = localStore.getCurrentHourWifi()
            val (localMobileHour, localMobileBytes) = localStore.getCurrentHourMobile()
            val wifiOverride = if (localWifiHour > 0L) mapOf(localWifiHour to localWifiBytes) else emptyMap()
            val mobileOverride = if (localMobileHour > 0L) mapOf(localMobileHour to localMobileBytes) else emptyMap()

            // Hourly (last 24 hours)
            val hourlySlots = BucketAggregator.buildHourlySlots(nowMs, 24)
            val hourlyWifiRaw = queryRawSummary(TYPE_WIFI, hourlySlots.first().startMs, nowMs)
            val hourlyMobileRaw = queryRawSummary(TYPE_MOBILE, hourlySlots.first().startMs, nowMs)
            val hourlyBuckets = BucketAggregator.aggregateIntoSlots(
                slots = hourlySlots,
                wifiRaw = hourlyWifiRaw,
                mobileRaw = hourlyMobileRaw,
                localWifiOverrides = wifiOverride,
                localMobileOverrides = mobileOverride
            )

            // Daily (last 7 days)
            val dailySlots = BucketAggregator.buildDailySlots(nowMs, 7)
            val dailyWifiRaw = queryRawSummary(TYPE_WIFI, dailySlots.first().startMs, nowMs)
            val dailyMobileRaw = queryRawSummary(TYPE_MOBILE, dailySlots.first().startMs, nowMs)
            val dailyBuckets = BucketAggregator.aggregateIntoSlots(
                slots = dailySlots,
                wifiRaw = dailyWifiRaw,
                mobileRaw = dailyMobileRaw
            )

            // Weekly (last 8 weeks)
            val weeklySlots = BucketAggregator.buildWeeklySlots(nowMs, 8)
            val weeklyWifiRaw = queryRawSummary(TYPE_WIFI, weeklySlots.first().startMs, nowMs)
            val weeklyMobileRaw = queryRawSummary(TYPE_MOBILE, weeklySlots.first().startMs, nowMs)
            val weeklyBuckets = BucketAggregator.aggregateIntoSlots(
                slots = weeklySlots,
                wifiRaw = weeklyWifiRaw,
                mobileRaw = weeklyMobileRaw
            )

            StatsBundle(
                todaySummary = TodaySummary(
                    wifi = todayWifi,
                    mobile = todayMobile,
                    yesterdayTotal = yesterdayWifi.totalBytes + yesterdayMobile.totalBytes
                ),
                hourly = hourlyBuckets,
                daily = dailyBuckets,
                weekly = weeklyBuckets
            )
        }

    suspend fun loadAppUsage(
        period: AppUsagePeriod,
        nowMs: Long = System.currentTimeMillis()
    ): List<AppTrafficItem> = withContext(Dispatchers.IO) {
        val manager = networkStatsManager ?: return@withContext emptyList()
        val startMs = when (period) {
            AppUsagePeriod.TODAY -> BucketAggregator.startOfTodayMs(nowMs)
            AppUsagePeriod.WEEK -> BucketAggregator.startOfTodayMs(nowMs) - 6L * DAY_MS
            AppUsagePeriod.MONTH -> BucketAggregator.startOfTodayMs(nowMs) - 29L * DAY_MS
        }

        val wifiMap = queryUidTotals(manager, TYPE_WIFI, startMs, nowMs)
        val mobileMap = queryUidTotals(manager, TYPE_MOBILE, startMs, nowMs)
        val allUids = (wifiMap.keys + mobileMap.keys).filter { it >= 0 }

        allUids.mapNotNull { uid ->
            val wifi = wifiMap[uid] ?: TrafficBytes()
            val mobile = mobileMap[uid] ?: TrafficBytes()
            if (wifi.totalBytes + mobile.totalBytes <= 0L) return@mapNotNull null

            val resolved = resolveUidMetadata(uid)
            AppTrafficItem(
                uid = uid,
                packageName = resolved.packageName,
                appName = resolved.label,
                icon = resolved.icon,
                wifi = wifi,
                mobile = mobile
            )
        }.sortedByDescending { it.total.totalBytes }
            .take(50)
    }

    private fun queryDeviceTotal(networkType: Int, startMs: Long, endMs: Long): TrafficBytes {
        val manager = networkStatsManager ?: return TrafficBytes()
        if (endMs <= startMs) return TrafficBytes()
        return try {
            val bucket = manager.querySummaryForDevice(networkType, null, startMs, endMs)
            TrafficBytes(
                rxBytes = bucket.rxBytes.coerceAtLeast(0L),
                txBytes = bucket.txBytes.coerceAtLeast(0L)
            )
        } catch (_: SecurityException) {
            TrafficBytes()
        } catch (_: RemoteException) {
            TrafficBytes()
        } catch (_: Exception) {
            TrafficBytes()
        }
    }

    private fun queryRawSummary(networkType: Int, startMs: Long, endMs: Long): List<RawBucket> {
        val manager = networkStatsManager ?: return emptyList()
        if (endMs <= startMs) return emptyList()
        val result = mutableListOf<RawBucket>()
        var stats: NetworkStats? = null
        return try {
            stats = manager.querySummary(networkType, null, startMs, endMs)
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                if (bucket.rxBytes > 0L || bucket.txBytes > 0L) {
                    result.add(
                        RawBucket(
                            startTime = bucket.startTimeStamp,
                            endTime = bucket.endTimeStamp,
                            rxBytes = bucket.rxBytes.coerceAtLeast(0L),
                            txBytes = bucket.txBytes.coerceAtLeast(0L)
                        )
                    )
                }
            }
            result
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: RemoteException) {
            emptyList()
        } catch (_: Exception) {
            emptyList()
        } finally {
            stats?.close()
        }
    }

    private fun queryUidTotals(
        manager: NetworkStatsManager,
        networkType: Int,
        startMs: Long,
        endMs: Long
    ): Map<Int, TrafficBytes> {
        val map = mutableMapOf<Int, TrafficBytes>()
        var stats: NetworkStats? = null
        return try {
            stats = manager.querySummary(networkType, null, startMs, endMs)
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                val uid = bucket.uid
                val current = map[uid] ?: TrafficBytes()
                map[uid] = TrafficBytes(
                    rxBytes = current.rxBytes + bucket.rxBytes.coerceAtLeast(0L),
                    txBytes = current.txBytes + bucket.txBytes.coerceAtLeast(0L)
                )
            }
            map
        } catch (_: SecurityException) {
            emptyMap()
        } catch (_: RemoteException) {
            emptyMap()
        } catch (_: Exception) {
            emptyMap()
        } finally {
            stats?.close()
        }
    }

    private data class UidMetadata(
        val packageName: String,
        val label: String,
        val icon: android.graphics.drawable.Drawable?
    )

    private fun resolveUidMetadata(uid: Int): UidMetadata {
        return when (uid) {
            NetworkStats.Bucket.UID_TETHERING -> UidMetadata(
                "android.tethering",
                "Hotspot & Tethering",
                null
            )
            NetworkStats.Bucket.UID_REMOVED -> UidMetadata(
                "android.removed",
                "Aplikasi Dihapus",
                null
            )
            Process.SYSTEM_UID -> UidMetadata(
                "android.system",
                "Sistem Android",
                null
            )
            else -> {
                val packages = packageManager.getPackagesForUid(uid)
                val pkg = packages?.firstOrNull()
                if (pkg == null) {
                    UidMetadata("uid.$uid", "Layanan Sistem ($uid)", null)
                } else {
                    try {
                        val appInfo = packageManager.getApplicationInfo(pkg, 0)
                        val label = packageManager.getApplicationLabel(appInfo).toString()
                        val icon = packageManager.getApplicationIcon(appInfo)
                        UidMetadata(pkg, label, icon)
                    } catch (_: Exception) {
                        UidMetadata(pkg, pkg.substringAfterLast('.'), null)
                    }
                }
            }
        }
    }

    data class StatsBundle(
        val todaySummary: TodaySummary,
        val hourly: List<TrafficBucket>,
        val daily: List<TrafficBucket>,
        val weekly: List<TrafficBucket>
    )

    companion object {
        private const val DAY_MS = 24L * 60L * 60L * 1000L

        @Suppress("DEPRECATION")
        private const val TYPE_WIFI = ConnectivityManager.TYPE_WIFI

        @Suppress("DEPRECATION")
        private const val TYPE_MOBILE = ConnectivityManager.TYPE_MOBILE
    }
}
