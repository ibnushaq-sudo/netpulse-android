package com.ibnushaq.netpulse.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Lightweight SharedPreferences store for user preferences and the last TrafficStats
 * boot-counter checkpoint so deltas are never lost or double-counted across restarts.
 */
class LocalTrafficStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME, ThemeMode.DARK.name)
        return ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.DARK
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    fun isBackgroundMonitorEnabled(): Boolean =
        prefs.getBoolean(KEY_BG_MONITOR, true)

    fun setBackgroundMonitorEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BG_MONITOR, enabled).apply()
    }

    fun isAutoStartOnBoot(): Boolean =
        prefs.getBoolean(KEY_AUTO_START, true)

    fun setAutoStartOnBoot(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_START, enabled).apply()
    }

    fun getTrackingSinceMs(): Long {
        val existing = prefs.getLong(KEY_TRACKING_SINCE, 0L)
        if (existing > 0L) return existing
        val now = System.currentTimeMillis()
        prefs.edit().putLong(KEY_TRACKING_SINCE, now).apply()
        return now
    }

    fun resetTrackingSinceMs() {
        prefs.edit()
            .putLong(KEY_TRACKING_SINCE, System.currentTimeMillis())
            .remove(KEY_LAST_TIMESTAMP)
            .remove(KEY_LAST_ELAPSED)
            .remove(KEY_LAST_TOTAL_RX)
            .remove(KEY_LAST_TOTAL_TX)
            .remove(KEY_LAST_MOBILE_RX)
            .remove(KEY_LAST_MOBILE_TX)
            .apply()
    }

    @Synchronized
    fun getLastSnapshot(): BootCounterSnapshot? {
        val ts = prefs.getLong(KEY_LAST_TIMESTAMP, -1L)
        if (ts <= 0L) return null
        return BootCounterSnapshot(
            timestampMs = ts,
            elapsedRealtimeMs = prefs.getLong(KEY_LAST_ELAPSED, 0L),
            totalRx = prefs.getLong(KEY_LAST_TOTAL_RX, 0L),
            totalTx = prefs.getLong(KEY_LAST_TOTAL_TX, 0L),
            mobileRx = prefs.getLong(KEY_LAST_MOBILE_RX, 0L),
            mobileTx = prefs.getLong(KEY_LAST_MOBILE_TX, 0L)
        )
    }

    @Synchronized
    fun saveLastSnapshot(snapshot: BootCounterSnapshot) {
        prefs.edit()
            .putLong(KEY_LAST_TIMESTAMP, snapshot.timestampMs)
            .putLong(KEY_LAST_ELAPSED, snapshot.elapsedRealtimeMs)
            .putLong(KEY_LAST_TOTAL_RX, snapshot.totalRx)
            .putLong(KEY_LAST_TOTAL_TX, snapshot.totalTx)
            .putLong(KEY_LAST_MOBILE_RX, snapshot.mobileRx)
            .putLong(KEY_LAST_MOBILE_TX, snapshot.mobileTx)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "netpulse_store_v2"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_BG_MONITOR = "bg_monitor_enabled"
        private const val KEY_AUTO_START = "auto_start_boot"
        private const val KEY_TRACKING_SINCE = "tracking_since_ms"

        private const val KEY_LAST_TIMESTAMP = "last_sample_ts"
        private const val KEY_LAST_ELAPSED = "last_sample_elapsed"
        private const val KEY_LAST_TOTAL_RX = "last_total_rx"
        private const val KEY_LAST_TOTAL_TX = "last_total_tx"
        private const val KEY_LAST_MOBILE_RX = "last_mobile_rx"
        private const val KEY_LAST_MOBILE_TX = "last_mobile_tx"
    }
}
