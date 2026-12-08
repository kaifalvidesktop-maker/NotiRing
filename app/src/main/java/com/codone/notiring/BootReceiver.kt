package com.codone.notiring

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.notification.NotificationListenerService

/** After reboot or app update, nudge the system to bind our notification listener again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!Perms.listenerOn(context)) return
        try {
            NotificationListenerService.requestRebind(ComponentName(context, NotiListener::class.java))
        } catch (_: Exception) {}
    }
}
