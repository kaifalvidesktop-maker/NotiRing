package com.codone.notiring

import android.content.Context
import org.json.JSONArray

/** Tiny persistence layer (SharedPreferences + JSON). Phase 2 plan: migrate to Room. */
class Store(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("notiring", Context.MODE_PRIVATE)

    var masterOn: Boolean
        get() = sp.getBoolean("on", true)
        set(v) = sp.edit().putBoolean("on", v).apply()

    var ringtone: String
        get() = sp.getString("tone", "") ?: ""
        set(v) = sp.edit().putString("tone", v).apply()

    var snoozeMin: Int
        get() = sp.getInt("snooze", 5)
        set(v) = sp.edit().putInt("snooze", v.coerceIn(1, 30)).apply()

    var ramp: Boolean
        get() = sp.getBoolean("ramp", false)
        set(v) = sp.edit().putBoolean("ramp", v).apply()

    /** Epoch millis until which alarms are muted (0 = not muted). */
    var mutedUntil: Long
        get() = sp.getLong("muted", 0L)
        set(v) = sp.edit().putLong("muted", v).apply()

    var quietOn: Boolean
        get() = sp.getBoolean("quiet_on", false)
        set(v) = sp.edit().putBoolean("quiet_on", v).apply()

    var quietStart: Int
        get() = sp.getInt("quiet_s", 13 * 60)
        set(v) = sp.edit().putInt("quiet_s", v).apply()

    var quietEnd: Int
        get() = sp.getInt("quiet_e", 14 * 60)
        set(v) = sp.edit().putInt("quiet_e", v).apply()

    fun inQuiet(nowMin: Int) = Matcher.inQuiet(quietOn, quietStart, quietEnd, nowMin)

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) = sp.edit().putBoolean("onboarded", v).apply()

    fun dumps(): List<Dump> = readArray("dumps") { Dump.from(it) }

    @Synchronized
    fun addDump(d: Dump) {
        val list = (listOf(d) + dumps()).take(25)
        sp.edit().putString("dumps", JSONArray(list.map { it.toJson() }).toString()).apply()
    }

    fun clearDumps() = sp.edit().remove("dumps").apply()

    fun isMuted() = mutedUntil > System.currentTimeMillis()

    fun exportJson(): String = org.json.JSONObject()
        .put("v", 1).put("snooze", snoozeMin).put("ramp", ramp)
        .put("rules", JSONArray(rules().map { it.toJson() })).toString(2)

    /** Merges rules from an exported file (same id = overwrite). Returns number of rules read. */
    fun importJson(text: String): Int {
        val o = org.json.JSONObject(text)
        val a = o.getJSONArray("rules")
        val list = (0 until a.length()).map { Rule.from(a.getJSONObject(it)) }
        list.forEach { upsert(it) }
        if (o.has("snooze")) snoozeMin = o.getInt("snooze")
        if (o.has("ramp")) ramp = o.getBoolean("ramp")
        return list.size
    }

    fun rules(): List<Rule> = readArray("rules") { Rule.from(it) }

    private fun saveRules(list: List<Rule>) =
        sp.edit().putString("rules", JSONArray(list.map { it.toJson() }).toString()).apply()

    fun upsert(rule: Rule) {
        val list = rules().toMutableList()
        val i = list.indexOfFirst { it.id == rule.id }
        if (i >= 0) list[i] = rule else list.add(rule)
        saveRules(list)
    }

    fun delete(id: Long) = saveRules(rules().filterNot { it.id == id })

    fun log(): List<LogEntry> = readArray("log") { LogEntry.from(it) }

    @Synchronized
    fun addLog(e: LogEntry) {
        val list = (listOf(e) + log()).take(500)
        sp.edit().putString("log", JSONArray(list.map { it.toJson() }).toString()).apply()
    }

    /** Wipes rules, log, diagnostics and settings (also resets onboarding). */
    fun resetAll() = sp.edit().clear().apply()

    fun clearLog() = sp.edit().remove("log").apply()

    private fun <T> readArray(key: String, f: (org.json.JSONObject) -> T): List<T> = try {
        val a = JSONArray(sp.getString(key, "[]"))
        (0 until a.length()).map { f(a.getJSONObject(it)) }
    } catch (e: Exception) {
        emptyList()
    }
}
