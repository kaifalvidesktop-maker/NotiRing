package com.codone.notiring

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatcherTest {
    private val wa = Messenger.WHATSAPP.pkg
    private val tg = Messenger.TELEGRAM.pkg

    private fun rule(
        name: String = "Mom", kw: String = "", apps: Set<String> = setOf(wa),
        s: Int = 0, e: Int = 0, on: Boolean = true, days: Int = ALL_DAYS
    ) = Rule(1L, name, kw, apps, s, e, on, days)

    private fun hm(h: Int, m: Int = 0) = h * 60 + m

    // ---- time windows
    @Test fun allDayWhenStartEqualsEnd() {
        assertTrue(Matcher.inWindow(hm(3), 100, 100))
        assertTrue(Matcher.inWindow(0, 0, 0))
    }

    @Test fun normalWindowIncludesStartExcludesEnd() {
        assertTrue(Matcher.inWindow(hm(9), hm(9), hm(17)))
        assertTrue(Matcher.inWindow(hm(16, 59), hm(9), hm(17)))
        assertFalse(Matcher.inWindow(hm(17), hm(9), hm(17)))
        assertFalse(Matcher.inWindow(hm(8, 59), hm(9), hm(17)))
    }

    @Test fun windowCrossingMidnight() {
        assertTrue(Matcher.inWindow(hm(23), hm(22), hm(6)))
        assertTrue(Matcher.inWindow(hm(2), hm(22), hm(6)))
        assertTrue(Matcher.inWindow(hm(22), hm(22), hm(6)))
        assertFalse(Matcher.inWindow(hm(6), hm(22), hm(6)))
        assertFalse(Matcher.inWindow(hm(12), hm(22), hm(6)))
    }

    // ---- matching
    @Test fun matchesNameCaseInsensitiveAndPartial() {
        assertNotNull(Matcher.match(listOf(rule()), wa, "MOM: hello", "hi", 100))
        assertNotNull(Matcher.match(listOf(rule(name = "family group")), wa, "Family Group (3 messages)", "", 100))
    }

    @Test fun ignoresOtherAppDisabledOrWrongName() {
        assertNull(Matcher.match(listOf(rule()), tg, "Mom", "hi", 100))
        assertNull(Matcher.match(listOf(rule(on = false)), wa, "Mom", "hi", 100))
        assertNull(Matcher.match(listOf(rule()), wa, "Dad", "hi", 100))
    }

    @Test fun keywordMustAppearInTextOrTitle() {
        val r = rule(kw = "urgent")
        assertNull(Matcher.match(listOf(r), wa, "Mom", "dinner?", 100))
        assertNotNull(Matcher.match(listOf(r), wa, "Mom", "URGENT call me", 100))
        assertNotNull(Matcher.match(listOf(r), wa, "Mom urgent", "x", 100))
    }

    @Test fun respectsTimeWindow() {
        val r = rule(s = hm(22), e = hm(6))
        assertNotNull(Matcher.match(listOf(r), wa, "Mom", "x", hm(1)))
        assertNull(Matcher.match(listOf(r), wa, "Mom", "x", hm(12)))
    }

    @Test fun respectsWeekdays() {
        val weekdaysOnly = rule(days = 0b0011111) // Mon-Fri
        assertNotNull(Matcher.match(listOf(weekdaysOnly), wa, "Mom", "x", 100, day = 0))
        assertNull(Matcher.match(listOf(weekdaysOnly), wa, "Mom", "x", 100, day = 6)) // Sunday
        assertNotNull(Matcher.match(listOf(weekdaysOnly), wa, "Mom", "x", 100)) // day unknown = ignore filter
    }

    @Test fun firstMatchingRuleWins() {
        val a = rule(name = "Mom").copy(id = 1)
        val b = rule(name = "Mo").copy(id = 2)
        assertEquals(1L, Matcher.match(listOf(a, b), wa, "Mom", "x", 0)?.id)
    }

    // ---- day index + json
    @Test fun dayIndexMapsCalendarToMondayFirst() {
        assertEquals(0, dayIndex(java.util.Calendar.MONDAY))
        assertEquals(5, dayIndex(java.util.Calendar.SATURDAY))
        assertEquals(6, dayIndex(java.util.Calendar.SUNDAY))
    }

    @Test fun ruleJsonRoundTrip() {
        val r = rule(kw = "x", apps = setOf(wa, tg), s = 60, e = 120, days = 0b1010101)
        assertEquals(r, Rule.from(r.toJson()))
    }

    @Test fun oldSavesWithoutDaysMeanEveryDay() {
        val json = rule().toJson().apply { remove("d") }
        assertEquals(ALL_DAYS, Rule.from(json).days)
    }

    @Test fun daysText() {
        assertEquals("Every day", rule().daysText())
        assertEquals("Mon Wed", rule(days = 0b101).daysText())
    }

    // ---- explain
    @Test fun explainGivesUsefulReasons() {
        assertEquals("No rules yet", Matcher.explain(emptyList(), wa, "Mom", "x", 0))
        assertEquals("No rule for this name", Matcher.explain(listOf(rule()), wa, "Dad", "x", 0))
        assertEquals("Rule is off or set for another app", Matcher.explain(listOf(rule(on = false)), wa, "Mom", "x", 0))
        assertEquals("Rule is off or set for another app", Matcher.explain(listOf(rule()), tg, "Mom", "x", 0))
        assertEquals("Keyword not found", Matcher.explain(listOf(rule(kw = "urgent")), wa, "Mom", "x", 0))
        assertEquals("Rule not active today", Matcher.explain(listOf(rule(days = 0b1)), wa, "Mom", "x", 0, day = 3))
        assertEquals("Outside the time window", Matcher.explain(listOf(rule(s = 600, e = 700)), wa, "Mom", "x", 0))
    }

    @Test fun logEntryJsonRoundTripAndLegacy() {
        val e = LogEntry(5L, "WhatsApp", "Mom", "hi", false, "", "Outside the time window")
        assertEquals(e, LogEntry.from(e.toJson()))
        val legacy = e.toJson().apply { remove("w") }
        assertEquals("", LogEntry.from(legacy).why)
    }
}
