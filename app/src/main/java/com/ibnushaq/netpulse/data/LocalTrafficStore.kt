package com.ibnushaq.netpulse.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Lightweight SharedPreferences store for user theme preference and live hourly deltas
 * so the current hour stays responsive even when Android batches NetworkStats writes.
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

    fun addLiveDelta(
        nowMs: Long,
        wifiDelta: TrafficBytes,
        mobileDelta: TrafficBytes
    ) {
        if (wifiDelta.totalBytes <= 0L && mobileDelta.totalBytes <= 0L) return
        val hourKey = BucketAggregator.startOfHourMs(nowMs)
        val storedHour = prefs.getLong(KEY_HOUR_START, -1L)

        val editor = prefs.edit()
        if (storedHour != hourKey) {
            // Roll over to a fresh hour slot
            editor.putLong(KEY_HOUR_START, hourKey)
            editor.putLong(KEY_WIFI_RX, wifiDelta.rxBytes)
            editor.putLong(KEY_WIFI_TX, wifiDelta.txBytes)
            editor.putLong(KEY_MOBILE_RX, mobileDelta.rxBytes)
            editor.putLong(KEY_MOBILE_TX, mobileDelta.txBytes)
        } else {
            editor.putLong(KEY_WIFI_RX, prefs.getLong(KEY_WIFI_RX, 0L) + wifiDelta.rxBytes)
            editor.putLong(KEY_WIFI_TX, prefs.getLong(KEY_WIFI_TX, 0L) + wifiDelta.txBytes)
            editor.putLong(KEY_MOBILE_RX, prefs.getLong(KEY_MOBILE_RX, 0L) + mobileDelta.rxBytes)
            editor.putLong(KEY_MOBILE_TX, prefs.getLong(KEY_MOBILE_TX, 0L) + mobileDelta.txBytes)
        }
        editor.apply()
    }

    fun getCurrentHourWifi(): Pair<Long, TrafficBytes> {
        val hourStart = prefs.getLong(KEY_HOUR_START, -1L)
        return hourStart to TrafficBytes(
            rxBytes = prefs.getLong(KEY_WIFI_RX, 0L),
            txBytes = prefs.getLong(KEY_WIFI_TX, 0L)
        )
    }

    fun getCurrentHourMobile(): Pair<Long, TrafficBytes> {
        val hourStart = prefs.getLong(KEY_HOUR_START, -1L)
        return hourStart to TrafficBytes(
            rxBytes = prefs.getLong(KEY_MOBILE_RX, 0L),
            txBytes = prefs.getLong(KEY_MOBILE_TX, 0L)
        )
    }

    companion object {
        private const val PREFS_NAME = "netpulse_store"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_HOUR_START = "live_hour_start"
        private const val KEY_WIFI_RX = "live_wifi_rx"
        private const val KEY_WIFI_TX = "live_wifi_tx"
        private const val KEY_MOBILE_RX = "live_mobile_rx"
        private const val KEY_MOBILE_TX = "live_mobile_tx"
    }
}
