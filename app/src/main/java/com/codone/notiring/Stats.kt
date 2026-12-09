package com.codone.notiring

import java.util.Calendar

data class DayStat(val label: String, val rang: Int, val silent: Int) { val total get() = rang + silent }

/** Pure statistics over the activity log (unit tested). */
object Stats {
    fun lastDays(log: List<LogEntry>, now: Long, days: Int = 7): List<DayStat> {
        val today = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        return (days - 1 downTo 0).map { back ->
            val from = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -back) }
            val to = (from.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
            val inDay = log.filter { it.time >= from.timeInMillis && it.time < to.timeInMillis }
            DayStat(DAY_NAMES[dayIndex(from.get(Calendar.DAY_OF_WEEK))], inDay.count { it.rang }, inDay.count { !it.rang })
        }
    }

    fun topRules(log: List<LogEntry>, limit: Int = 5): List<Pair<String, Int>> =
        log.filter { it.rang }.groupingBy { it.rule.ifBlank { guessName(it.title) } }.eachCount()
            .toList().sortedByDescending { it.second }.take(limit)

    fun byApp(log: List<LogEntry>): List<Pair<String, Int>> =
        log.groupingBy { it.app }.eachCount().toList().sortedByDescending { it.second }

    /** Share of captured messages that rang, 0..100. */
    fun ringPercent(log: List<LogEntry>): Int = if (log.isEmpty()) 0 else log.count { it.rang } * 100 / log.size
}

/** "Group: Sender" / "Group (3 messages)" → "Group" — best guess of the name to use in a rule. */
fun guessName(title: String) = title.substringBefore(":").substringBefore(" (").trim()
