package com.flx_apps.digitaldetox.system_integration

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Hears that the ongoing notification was swiped away and puts it back, while the user has it
 * pinned, see [ReliabilitySettings.pinNotification].
 */
class NotificationDismissedReceiver : BroadcastReceiver() {
    companion object {
        fun intent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 0, Intent(context, NotificationDismissedReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (!ReliabilitySettings.pinNotification) return
        DetoxDroidAccessibilityService.instance?.updateForegroundNotification()
    }
}
