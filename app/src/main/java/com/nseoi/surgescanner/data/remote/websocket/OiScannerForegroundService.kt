package com.nseoi.surgescanner.data.remote.websocket

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.nseoi.surgescanner.R
import com.nseoi.surgescanner.presentation.MainActivity
import com.nseoi.surgescanner.util.Constants

/**
 * Foreground service for continuous OI monitoring.
 * Respects Android battery & background execution limits.
 */
class OiScannerForegroundService : Service() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildNotification("OI Scanner running", "Monitoring selected contracts")
        startForeground(Constants.NOTIFICATION_ID_SCANNER, notification)
        // Actual WebSocket work is driven from ViewModel / Repository
        return START_STICKY
    }

    private fun buildNotification(title: String, text: String): Notification {
        val pending = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, Constants.CHANNEL_SCANNER)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(pending)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
