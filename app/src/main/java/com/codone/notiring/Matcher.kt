package com.codone.notiring

/** Pure matching logic. No Android dependencies, easy to unit test. */
object Matcher {
    /** start==end means all day; start>end means the window crosses midnight (e.g. 22:00–06:00). */
    fun inWindow(now: Int, start: Int, end: Int): Boolean = when {
        start == end -> true
        start < end -> now in start until end
        else -> now >= start || now < end
    }

    /** Global "never ring" window (e.g. exams, meetings). Off or start==end means never quiet. */
    fun inQuiet(on: Boolean, start: Int, end: Int, now: Int): Boolean = on && start != end && inWindow(now, start, end)

    /** Minutes until the active window containing [now] ends. 0 = all day / unknown, otherwise at least 1. */
    fun minutesLeft(r: Rule, now: Int): Int {
        if (r.allDay) return 0
        val slot = r.windows().firstOrNull { inWindow(now, it.s, it.e) } ?: return 0
        if (slot.s == slot.e) return 0
        return (((slot.e - now) + 1440) % 1440).coerceAtLeast(1)
    }

    fun inAnyWindow(r: Rule, now: Int): Boolean = r.allDay || r.windows().any { inWindow(now, it.s, it.e) }

    /** "a, b ,c" → ["a","b","c"] */
    fun terms(s: String): List<String> = s.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    private fun has(term: String, who: String, text: String) =
        who.contains(term, ignoreCase = true) || text.contains(term, ignoreCase = true)

    fun keywordOk(r: Rule, who: String, text: String): Boolean {
        val t = terms(r.keyword)
        return t.isEmpty() || t.any { has(it, who, text) }
    }

    fun excluded(r: Rule, who: String, text: String): Boolean = terms(r.exclude).any { has(it, who, text) }

    /** null = this rule rings for the notification; otherwise a short reason why it does not. */
    fun check(r: Rule, pkg: String, who: String, text: String, nowMin: Int, day: Int = -1): String? = when {
        !r.enabled -> "Rule is off"
        pkg !in r.apps -> "Different app"
        !who.contains(r.name, ignoreCase = true) -> "Name not found"
        !keywordOk(r, who, text) -> "Keyword not found"
        excluded(r, who, text) -> "Exclude word found"
        day >= 0 && !r.runsOn(day) -> "Not active this day"
        !inAnyWindow(r, nowMin) -> "Outside time window"
        else -> null
    }

    /** Human-readable reason why nothing matched (shown in the log for silent entries). */
    fun explain(rules: List<Rule>, pkg: String, title: String, text: String, nowMin: Int, day: Int = -1): String {
        val named = rules.filter { it.enabled && pkg in it.apps && title.contains(it.name, ignoreCase = true) }
        return when {
            rules.isEmpty() -> "No rules yet"
            rules.none { title.contains(it.name, ignoreCase = true) } -> "No rule for this name"
            named.isEmpty() -> "Rule is off or set for another app"
            named.none { keywordOk(it, title, text) } -> "Keyword not found"
            named.all { excluded(it, title, text) } -> "Blocked by an exclude word"
            named.none { day < 0 || it.runsOn(day) } -> "Rule not active today"
            else -> "Outside the time window"
        }
    }

    fun match(rules: List<Rule>, pkg: String, title: String, text: String, nowMin: Int, day: Int = -1): Rule? =
        rules.firstOrNull { check(it, pkg, title, text, nowMin, day) == null }
}
