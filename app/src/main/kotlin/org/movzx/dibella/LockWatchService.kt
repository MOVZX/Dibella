package org.movzx.dibella

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

class LockWatchService : Service() {

    private val lockReceiver = LockReceiver()

    override fun onCreate() {
        super.onCreate()
        registerReceiver(lockReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                "Screen lock protection",
                NotificationManager.IMPORTANCE_MIN,
            ).apply {
                description = "Keeps Dibella locked when the screen locks"
                setShowBadge(false)
            }
        manager.createNotificationChannel(channel)
        val notification =
            Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_shield)
                .setContentTitle("Dibella")
                .setContentText("Screen lock protection is active")
                .setOngoing(true)
                .build()
        startForegroundCompat(notification)
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT < 34) {
            startForeground(NOTIFICATION_ID, notification)
            return
        }
        val types =
            listOf(
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
            )
        for (type in types) {
            try {
                startForeground(NOTIFICATION_ID, notification, type)
                return
            } catch (e: SecurityException) {
            }
        }
        stopSelf()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterReceiver(lockReceiver)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "lock_watch"
        private const val NOTIFICATION_ID = 1001
    }
}