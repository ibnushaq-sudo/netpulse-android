package com.ibnushaq.netpulse.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Local SQLite database storing hourly WiFi & Mobile Data RX/TX totals.
 * Requires zero special Android permissions and keeps all data strictly on-device.
 */
class TrafficDatabase(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_HOURLY (
                $COL_HOUR_START INTEGER PRIMARY KEY,
                $COL_WIFI_RX INTEGER NOT NULL DEFAULT 0,
                $COL_WIFI_TX INTEGER NOT NULL DEFAULT 0,
                $COL_MOBILE_RX INTEGER NOT NULL DEFAULT 0,
                $COL_MOBILE_TX INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Keep data intact on future upgrades
        onCreate(db)
    }

    @Synchronized
    fun addHourlyTraffic(slices: Map<Long, Pair<TrafficBytes, TrafficBytes>>) {
        if (slices.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for ((hourStart, pair) in slices) {
                val (wifi, mobile) = pair
                if (wifi.totalBytes <= 0L && mobile.totalBytes <= 0L) continue
                db.execSQL(
                    """
                    INSERT INTO $TABLE_HOURLY ($COL_HOUR_START, $COL_WIFI_RX, $COL_WIFI_TX, $COL_MOBILE_RX, $COL_MOBILE_TX)
                    VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT($COL_HOUR_START) DO UPDATE SET
                        $COL_WIFI_RX = $COL_WIFI_RX + excluded.$COL_WIFI_RX,
                        $COL_WIFI_TX = $COL_WIFI_TX + excluded.$COL_WIFI_TX,
                        $COL_MOBILE_RX = $COL_MOBILE_RX + excluded.$COL_MOBILE_RX,
                        $COL_MOBILE_TX = $COL_MOBILE_TX + excluded.$COL_MOBILE_TX
                    """.trimIndent(),
                    arrayOf<Any>(hourStart, wifi.rxBytes, wifi.txBytes, mobile.rxBytes, mobile.txBytes)
                )
            }
            // Prune rows older than 120 days to keep database tiny
            val cutoff = System.currentTimeMillis() - RETENTION_MS
            db.delete(TABLE_HOURLY, "$COL_HOUR_START < ?", arrayOf(cutoff.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun queryRange(startMs: Long, endMs: Long): Pair<List<RawBucket>, List<RawBucket>> {
        val wifiBuckets = mutableListOf<RawBucket>()
        val mobileBuckets = mutableListOf<RawBucket>()
        val db = readableDatabase

        db.rawQuery(
            """
            SELECT $COL_HOUR_START, $COL_WIFI_RX, $COL_WIFI_TX, $COL_MOBILE_RX, $COL_MOBILE_TX
            FROM $TABLE_HOURLY
            WHERE $COL_HOUR_START >= ? AND $COL_HOUR_START < ?
            ORDER BY $COL_HOUR_START ASC
            """.trimIndent(),
            arrayOf(startMs.toString(), endMs.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val hourStart = cursor.getLong(0)
                val hourEnd = hourStart + HOUR_MS
                val wRx = cursor.getLong(1)
                val wTx = cursor.getLong(2)
                val mRx = cursor.getLong(3)
                val mTx = cursor.getLong(4)

                if (wRx > 0L || wTx > 0L) {
                    wifiBuckets.add(RawBucket(hourStart, hourEnd, wRx, wTx))
                }
                if (mRx > 0L || mTx > 0L) {
                    mobileBuckets.add(RawBucket(hourStart, hourEnd, mRx, mTx))
                }
            }
        }
        return wifiBuckets to mobileBuckets
    }

    @Synchronized
    fun queryTotals(startMs: Long, endMs: Long): Pair<TrafficBytes, TrafficBytes> {
        val db = readableDatabase
        db.rawQuery(
            """
            SELECT COALESCE(SUM($COL_WIFI_RX), 0),
                   COALESCE(SUM($COL_WIFI_TX), 0),
                   COALESCE(SUM($COL_MOBILE_RX), 0),
                   COALESCE(SUM($COL_MOBILE_TX), 0)
            FROM $TABLE_HOURLY
            WHERE $COL_HOUR_START >= ? AND $COL_HOUR_START < ?
            """.trimIndent(),
            arrayOf(startMs.toString(), endMs.toString())
        ).use { cursor ->
            return if (cursor.moveToFirst()) {
                TrafficBytes(cursor.getLong(0), cursor.getLong(1)) to
                    TrafficBytes(cursor.getLong(2), cursor.getLong(3))
            } else {
                TrafficBytes() to TrafficBytes()
            }
        }
    }

    @Synchronized
    fun clearAll() {
        writableDatabase.delete(TABLE_HOURLY, null, null)
    }

    companion object {
        private const val DB_NAME = "netpulse_traffic.db"
        private const val DB_VERSION = 1

        private const val TABLE_HOURLY = "hourly_traffic"
        private const val COL_HOUR_START = "hour_start_ms"
        private const val COL_WIFI_RX = "wifi_rx"
        private const val COL_WIFI_TX = "wifi_tx"
        private const val COL_MOBILE_RX = "mobile_rx"
        private const val COL_MOBILE_TX = "mobile_tx"

        private const val HOUR_MS = 60L * 60L * 1000L
        private const val RETENTION_MS = 120L * 24L * HOUR_MS
    }
}
