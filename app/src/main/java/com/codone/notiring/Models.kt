package com.codone.notiring

import org.json.JSONArray
import org.json.JSONObject

enum class Messenger(val label: String, val pkg: String) {
    WHATSAPP("WhatsApp", "com.whatsapp"),
    WHATSAPP_BIZ("WA Business", "com.whatsapp.w4b"),
    MESSENGER("Messenger", "com.facebook.orca"),
    TELEGRAM("Telegram", "org.telegram.messenger"),
    IMO("imo", "com.imo.android.imoim");

    companion object {
        fun fromPkg(pkg: String): Messenger? = entries.firstOrNull { it.pkg == pkg }
    }
}

const val ALL_DAYS = 127
val VOICE_NAMES = listOf("Ringtone only", "Ringtone + voice", "Voice only")
val VIB_NAMES = listOf("Pulse", "Long", "Rapid")
val VIB_PATTERNS = listOf(longArrayOf(0, 800, 400), longArrayOf(0, 1500, 300), longArrayOf(0, 200, 150))
val DAY_NAMES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** Calendar.DAY_OF_WEEK (Sun=1..Sat=7) → index with Mon=0..Sun=6. */
fun dayIndex(calendarDow: Int) = (calendarDow + 5) % 7

fun fmtMin(m: Int) = "%02d:%02d".format(m / 60, m % 60)

/** One alarm rule: a person/group name (matched against notification title), apps, and a daily time window. */
data class Rule(
    val id: Long,
    val name: String,
    val keyword: String,
    val apps: Set<String>,
    val startMin: Int,
    val endMin: Int,
    val enabled: Boolean,
    val days: Int = ALL_DAYS, // bitmask: bit0=Mon ... bit6=Sun
    val extra: List<Slot> = emptyList(), // additional daily time windows
    val exclude: String = "",            // comma-separated words that block the alarm
    val tone: String = "",               // "" = use the global ringtone
    val vibrate: Boolean = true,
    val volume: Int = 100,               // percent of max alarm volume
    val snooze: Int = 0,                 // minutes; 0 = use the global snooze
    val vibPattern: Int = 0,             // index into VIB_PATTERNS
    val voice: Int = 0                   // 0 ringtone only, 1 ringtone + spoken message, 2 spoken message only
) {
    fun windows(): List<Slot> = listOf(Slot(startMin, endMin)) + extra
    fun optionsText(): String = listOfNotNull(
        if (tone.isNotBlank()) "custom tone" else null,
        if (!vibrate) "no vibration" else null,
        if (vibrate && vibPattern != 0) "vibration ${VIB_NAMES[vibPattern.coerceIn(0, VIB_NAMES.lastIndex)].lowercase()}" else null,
        if (volume < 100) "volume $volume%" else null,
        if (snooze > 0) "snooze $snooze min" else null,
        if (voice != 0) VOICE_NAMES[voice.coerceIn(0, VOICE_NAMES.lastIndex)].lowercase() else null,
        if (exclude.isNotBlank()) "ignore: $exclude" else null
    ).joinToString(" • ")
    val allDay get() = startMin == endMin
    fun runsOn(dayIdx: Int) = days and (1 shl dayIdx) != 0
    fun daysText() = if (days == ALL_DAYS) "Every day"
    else DAY_NAMES.filterIndexed { i, _ -> runsOn(i) }.joinToString(" ")
    fun windowText() = if (allDay) "All day" else windows().joinToString(", ") { "${fmtMin(it.s)}–${fmtMin(it.e)}" }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("kw", keyword)
        .put("apps", JSONArray(apps.toList()))
        .put("s", startMin).put("e", endMin).put("on", enabled).put("d", days)
        .put("x", JSONArray(extra.map { JSONObject().put("s", it.s).put("e", it.e) }))
        .put("ex", exclude).put("tn", tone).put("vb", vibrate).put("vol", volume).put("sn", snooze).put("vp", vibPattern).put("vo", voice)

    companion object {
        fun blank() = Rule(System.currentTimeMillis(), "", "", setOf(Messenger.WHATSAPP.pkg), 0, 0, true) // all day by default
        fun from(o: JSONObject): Rule {
            val a = o.getJSONArray("apps")
            return Rule(
                o.getLong("id"), o.getString("name"), o.optString("kw"),
                (0 until a.length()).map { a.getString(it) }.toSet(),
                o.getInt("s"), o.getInt("e"), o.optBoolean("on", true),
                o.optInt("d", ALL_DAYS), // old saves have no "d" → every day
                o.optJSONArray("x")?.let { x -> (0 until x.length()).map { Slot(x.getJSONObject(it).getInt("s"), x.getJSONObject(it).getInt("e")) } }.orEmpty(),
                o.optString("ex"), o.optString("tn"), o.optBoolean("vb", true), o.optInt("vol", 100), o.optInt("sn", 0), o.optInt("vp", 0), o.optInt("vo", 0)
            )
        }
    }
}

data class LogEntry(
    val time: Long, val app: String, val title: String, val text: String,
    val rang: Boolean, val rule: String, val why: String = ""
) {
    fun toJson(): JSONObject = JSONObject()
        .put("t", time).put("a", app).put("ti", title).put("tx", text).put("r", rang).put("ru", rule).put("w", why)

    companion object {
        fun from(o: JSONObject) = LogEntry(o.getLong("t"), o.getString("a"), o.getString("ti"), o.getString("tx"), o.getBoolean("r"), o.optString("ru"), o.optString("w"))
    }
}

/** A daily time window in minutes since midnight. start==end means all day; start>end crosses midnight. */
data class Slot(val s: Int, val e: Int)

/** Raw capture of one messenger notification, used by the Diagnostics screen to tune parsing. */
data class Dump(
    val time: Long, val pkg: String, val title: String, val text: String,
    val conv: String, val senders: String, val summary: Boolean, val category: String
) {
    fun toJson(): JSONObject = JSONObject()
        .put("t", time).put("p", pkg).put("ti", title).put("tx", text)
        .put("c", conv).put("s", senders).put("g", summary).put("k", category)

    companion object {
        fun from(o: JSONObject) = Dump(
            o.getLong("t"), o.getString("p"), o.getString("ti"), o.getString("tx"),
            o.optString("c"), o.optString("s"), o.optBoolean("g"), o.optString("k")
        )
    }
}
