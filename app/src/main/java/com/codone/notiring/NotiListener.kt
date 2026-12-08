package com.codone.notiring

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import java.util.Calendar

class NotiListener : NotificationListenerService() {
    private val seen = LinkedHashSet<String>()

    /** [who] = everything that may contain the person/group name (title, conversation, senders). */
    private data class Parsed(val title: String, val text: String, val who: String, val conv: String, val senders: String)

    override fun onListenerDisconnected() {
        // System killed/unbound us: ask to be bound again.
        requestRebind(ComponentName(this, NotiListener::class.java))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val store = Store(this)
        if (!store.masterOn) return
        val app = Messenger.fromPkg(sbn.packageName) ?: return
        val n = sbn.notification
        val p = parse(n) ?: return

        // Same notification is often re-posted by the app; handle only once per post.
        val id = "${sbn.key}|${sbn.postTime}"
        synchronized(seen) {
            if (!seen.add(id)) return
            if (seen.size > 80) seen.remove(seen.first())
        }

        val summary = n.flags and Notification.FLAG_GROUP_SUMMARY != 0
        store.addDump(Dump(System.currentTimeMillis(), sbn.packageName, p.title, p.text, p.conv, p.senders, summary, n.category.orEmpty()))
        if (summary) return

        val c = Calendar.getInstance()
        val nowMin = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
        val day = dayIndex(c.get(Calendar.DAY_OF_WEEK))
        val quiet = store.inQuiet(nowMin)
        val rule = if (store.isMuted() || quiet) null
        else Matcher.match(store.rules(), sbn.packageName, p.who, p.text, nowMin, day)

        val why = when {
            rule != null -> ""
            store.isMuted() -> "Muted until ${fmtClock(store.mutedUntil)}"
            quiet -> "Quiet hours ${fmtMin(store.quietStart)}–${fmtMin(store.quietEnd)}"
            else -> Matcher.explain(store.rules(), sbn.packageName, p.who, p.text, nowMin, day)
        }
        store.addLog(LogEntry(System.currentTimeMillis(), app.label, p.title, p.text, rule != null, rule?.name.orEmpty(), why))
        if (rule != null) AlarmService.start(this, app.label, p.title, p.text, rule)
    }

    /**
     * Prefers MessagingStyle (exact conversation title + sender names, used by WhatsApp/Telegram/Messenger),
     * falls back to plain title/text extras.
     */
    private fun parse(n: Notification): Parsed? {
        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        var text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val who = mutableListOf(title)
        var conv = ""
        var senders = ""

        val style = try { NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n) } catch (_: Exception) { null }
        if (style != null) {
            conv = style.conversationTitle?.toString().orEmpty()
            val names = style.messages.mapNotNull { it.person?.name?.toString() }.distinct()
            senders = names.joinToString(", ")
            if (conv.isNotBlank()) who += conv
            who += names
            if (text.isBlank()) text = style.messages.lastOrNull()?.text?.toString().orEmpty()
        }
        ex.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.let { who += it }

        val joined = who.filter { it.isNotBlank() }.distinct().joinToString(" | ")
        if (joined.isBlank()) return null
        return Parsed(title.ifBlank { joined }, text, joined, conv, senders)
    }
}
