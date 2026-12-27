package com.ibnushaq.netpulse.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ibnushaq.netpulse.MainActivity
import com.ibnushaq.netpulse.NetPulseApp
import com.ibnushaq.netpulse.data.BucketAggregator
import com.ibnushaq.netpulse.data.FormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight, safe foreground service that records WiFi & Mobile Data deltas into SQLite
 * using Android's TrafficStats API — ZERO restricted permissions required.
 */
class TrafficMonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null

    private lateinit var notificationManager: NotificationManager
    private lateinit var powerManager: PowerManager

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopMonitoring()
            return START_NOT_STICKY
        }

        val initialNotification = buildNotification(
            title = "NetPulse Aktif",
            content = "Memantau lalu lintas WiFi & Data secara aman..."
        )
        startForegroundSafely(initialNotification)

        val app = application as NetPulseApp
        app.trafficMonitor.setServiceRunning(true)

        if (monitorJob?.isActive != true) {
            monitorJob = scope.launch {
                while (isActive) {
                    val outcome = app.trafficMonitor.captureAndRecordSample()

                    // Save battery: only redraw notification when screen is interactive
                    if (powerManager.isInteractive) {
                        val todayStart = BucketAggregator.startOfTodayMs(System.currentTimeMillis())
                        val (wifiToday, mobileToday) =
                            app.trafficDatabase.queryTotals(todayStart, System.currentTimeMillis() + 3_600_000L)

                        val title = "${outcome.networkType.label}  ↓ ${FormatUtils.formatSpeed(outcome.downloadBps)}  ↑ ${FormatUtils.formatSpeed(outcome.uploadBps)}"
                        val content = "Hari ini • WiFi: ${FormatUtils.formatBytes(wifiToday.totalBytes)}  •  Data: ${FormatUtils.formatBytes(mobileToday.totalBytes)}"
                        notificationManager.notify(NOTIFICATION_ID, buildNotification(title, content))
                    }

                    val nextDelay = if (powerManager.isInteractive) 3_000L else 15_000L
                    delay(nextDelay)
                }
            }
        }

        return START_STICKY
    }

    private fun startForegroundSafely(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopMonitoring() {
        val app = application as NetPulseApp
        app.trafficMonitor.setServiceRunning(false)
        monitorJob?.cancel()
        monitorJob = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        (application as? NetPulseApp)?.trafficMonitor?.setServiceRunning(false)
        monitorJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Pemantauan Lalu Lintas",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Menampilkan kecepatan WiFi & Data real-time saat pemantauan latar belakang aktif."
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun buildNotification(title: String, content: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, TrafficMonitorService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(content)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPending)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Hentikan", stopPending)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "netpulse_monitor_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.ibnushaq.netpulse.action.STOP_MONITOR"

        fun start(context: Context): Boolean {
            return try {
                val intent = Intent(context, TrafficMonitorService::class.java)
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (_: Exception) {
                false
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, TrafficMonitorService::class.java))
            } catch (_: Exception) {
                // Ignore if already stopped
            }
        }
    }
}
