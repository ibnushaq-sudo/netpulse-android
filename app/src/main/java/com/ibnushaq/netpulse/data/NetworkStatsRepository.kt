package com.ibnushaq.netpulse.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads hourly, daily, weekly, today, and 30-day statistics from the local SQLite database.
 * Completely permissionless & safe: does NOT use NetworkStatsManager or PACKAGE_USAGE_STATS.
 */
class NetworkStatsRepository(
    private val database: TrafficDatabase,
    private val localStore: LocalTrafficStore
) {

    suspend fun loadAllStats(nowMs: Long = System.currentTimeMillis()): StatsBundle =
        withContext(Dispatchers.IO) {
            val todayStart = BucketAggregator.startOfTodayMs(nowMs)
            val yesterdayStart = todayStart - DAY_MS
            val monthStart = todayStart - 29L * DAY_MS

            // Today & yesterday totals
            val (todayWifi, todayMobile) = database.queryTotals(todayStart, nowMs + HOUR_MS)
            val (yWifi, yMobile) = database.queryTotals(yesterdayStart, todayStart)
            val (monthWifi, monthMobile) = database.queryTotals(monthStart, nowMs + HOUR_MS)

            // Hourly (last 24 hours)
            val hourlySlots = BucketAggregator.buildHourlySlots(nowMs, 24)
            val (hourlyWifiRaw, hourlyMobileRaw) =
                database.queryRange(hourlySlots.first().startMs, hourlySlots.last().endMs)
            val hourlyBuckets = BucketAggregator.aggregateIntoSlots(
                slots = hourlySlots,
                wifiRaw = hourlyWifiRaw,
                mobileRaw = hourlyMobileRaw
            )

            // Daily (last 7 days)
            val dailySlots = BucketAggregator.buildDailySlots(nowMs, 7)
            val (dailyWifiRaw, dailyMobileRaw) =
                database.queryRange(dailySlots.first().startMs, dailySlots.last().endMs)
            val dailyBuckets = BucketAggregator.aggregateIntoSlots(
                slots = dailySlots,
                wifiRaw = dailyWifiRaw,
                mobileRaw = dailyMobileRaw
            )

            // Weekly (last 8 weeks)
            val weeklySlots = BucketAggregator.buildWeeklySlots(nowMs, 8)
            val (weeklyWifiRaw, weeklyMobileRaw) =
                database.queryRange(weeklySlots.first().startMs, weeklySlots.last().endMs)
            val weeklyBuckets = BucketAggregator.aggregateIntoSlots(
                slots = weeklySlots,
                wifiRaw = weeklyWifiRaw,
                mobileRaw = weeklyMobileRaw
            )

            StatsBundle(
                todaySummary = TodaySummary(
                    wifi = todayWifi,
                    mobile = todayMobile,
                    yesterdayTotal = yWifi.totalBytes + yMobile.totalBytes
                ),
                monthWifi = monthWifi,
                monthMobile = monthMobile,
                trackingSinceMs = localStore.getTrackingSinceMs(),
                hourly = hourlyBuckets,
                daily = dailyBuckets,
                weekly = weeklyBuckets
            )
        }

    suspend fun resetAllHistory() = withContext(Dispatchers.IO) {
        database.clearAll()
        localStore.resetTrackingSinceMs()
    }

    data class StatsBundle(
        val todaySummary: TodaySummary,
        val monthWifi: TrafficBytes,
        val monthMobile: TrafficBytes,
        val trackingSinceMs: Long,
        val hourly: List<TrafficBucket>,
        val daily: List<TrafficBucket>,
        val weekly: List<TrafficBucket>
    )

    companion object {
        private const val HOUR_MS = 60L * 60L * 1000L
        private const val DAY_MS = 24L * HOUR_MS
    }
}
