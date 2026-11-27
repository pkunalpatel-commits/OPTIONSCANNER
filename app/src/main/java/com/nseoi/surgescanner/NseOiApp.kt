package com.nseoi.surgescanner

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.nseoi.surgescanner.util.Constants

class NseOiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)

            val scannerChannel = NotificationChannel(
                Constants.CHANNEL_SCANNER,
                "OI Scanner Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Persistent notification for live OI monitoring"
            }

            val alertChannel = NotificationChannel(
                Constants.CHANNEL_ALERTS,
                "OI Surge Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for unusual OI activity"
                enableVibration(true)
            }

            manager.createNotificationChannel(scannerChannel)
            manager.createNotificationChannel(alertChannel)
        }
    }
}
