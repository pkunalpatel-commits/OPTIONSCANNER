package com.nseoi.surgescanner.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Optional: restart scanner after reboot if user enabled persistent monitoring.
 * Keep minimal – respect Android restrictions.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            // User preference check + start service if enabled
        }
    }
}
