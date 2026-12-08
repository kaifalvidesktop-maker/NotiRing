package com.codone.notiring

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

object Perms {
    fun listenerOn(c: Context) = NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName)
    fun postOn(c: Context) = NotificationManagerCompat.from(c).areNotificationsEnabled()
    fun fullScreenOn(c: Context) =
        if (Build.VERSION.SDK_INT >= 34) c.getSystemService(NotificationManager::class.java).canUseFullScreenIntent() else true
    fun batteryOk(c: Context) = c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)

    private fun go(c: Context, i: Intent) = try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
    private fun pkgUri(c: Context) = Uri.parse("package:${c.packageName}")

    fun openListener(c: Context) = go(c, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    fun openPost(c: Context) = go(c, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName))
    fun openBattery(c: Context) = go(c, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri(c)))
    fun openFullScreen(c: Context) {
        if (Build.VERSION.SDK_INT >= 34) go(c, Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkgUri(c)))
    }
}
