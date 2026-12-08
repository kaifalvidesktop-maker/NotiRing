package com.codone.notiring

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Quick Settings tile: tap = mute alarms for 1 hour, tap again = unmute. */
class MuteTile : TileService() {
    override fun onStartListening() = refresh()

    override fun onClick() {
        val s = Store(this)
        s.mutedUntil = if (s.isMuted()) 0L else System.currentTimeMillis() + 60 * 60_000L
        refresh()
    }

    private fun refresh() {
        val t = qsTile ?: return
        val s = Store(this)
        val muted = s.isMuted()
        t.state = if (muted) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = if (muted) "NotiRing muted" else "Mute NotiRing"
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = if (muted) "until ${fmtClock(s.mutedUntil)}" else "tap for 1 hour"
        t.updateTile()
    }
}

fun fmtClock(millis: Long): String =
    java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(millis))
