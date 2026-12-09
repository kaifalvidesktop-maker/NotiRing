package com.codone.notiring

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class FeaturesTest {
    private val wa = Messenger.WHATSAPP.pkg
    private fun hm(h: Int, m: Int = 0) = h * 60 + m
    private fun rule(
        name: String = "Mom", kw: String = "", ex: String = "", s: Int = 0, e: Int = 0,
        extra: List<Slot> = emptyList(), days: Int = ALL_DAYS
    ) = Rule(1L, name, kw, setOf(wa), s, e, true, days, extra, ex)

    // ---- multiple windows
    @Test fun extraSlotsExtendTheActiveHours() {
        val r = rule(s = hm(22), e = hm(23), extra = listOf(Slot(hm(6), hm(8))))
        assertTrue(Matcher.inAnyWindow(r, hm(22, 30)))
        assertTrue(Matcher.inAnyWindow(r, hm(7)))
        assertFalse(Matcher.inAnyWindow(r, hm(12)))
    }

    @Test fun allDayIgnoresExtraSlots() {
        assertTrue(Matcher.inAnyWindow(rule(s = 0, e = 0, extra = listOf(Slot(60, 120))), hm(15)))
    }

    @Test fun windowTextListsAllSlots() {
        assertEquals("22:00–23:00, 06:00–08:00", rule(s = hm(22), e = hm(23), extra = listOf(Slot(hm(6), hm(8)))).windowText())
        assertEquals("All day", rule().windowText())
    }

    // ---- keywords & exclude
    @Test fun termsSplitsAndTrims() {
        assertEquals(listOf("a", "b", "c"), Matcher.terms(" a, b ,,c "))
        assertTrue(Matcher.terms("  ").isEmpty())
    }

    @Test fun anyOfSeveralKeywordsIsEnough() {
        val r = rule(kw = "urgent, emergency")
        assertNotNull(Matcher.match(listOf(r), wa, "Mom", "this is an EMERGENCY", 0))
        assertNull(Matcher.match(listOf(r), wa, "Mom", "lunch?", 0))
    }

    @Test fun excludeWordsBlockTheAlarm() {
        val r = rule(ex = "good morning, forwarded")
        assertNull(Matcher.match(listOf(r), wa, "Mom", "Good Morning everyone", 0))
        assertNotNull(Matcher.match(listOf(r), wa, "Mom", "call me now", 0))
        assertEquals("Blocked by an exclude word", Matcher.explain(listOf(r), wa, "Mom", "forwarded msg", 0))
    }

    // ---- check()
    @Test fun checkReturnsFirstFailingReason() {
        assertNull(Matcher.check(rule(), wa, "Mom", "hi", 0))
        assertEquals("Rule is off", Matcher.check(rule().copy(enabled = false), wa, "Mom", "hi", 0))
        assertEquals("Different app", Matcher.check(rule(), Messenger.IMO.pkg, "Mom", "hi", 0))
        assertEquals("Name not found", Matcher.check(rule(), wa, "Dad", "hi", 0))
        assertEquals("Keyword not found", Matcher.check(rule(kw = "x"), wa, "Mom", "hi", 0))
        assertEquals("Exclude word found", Matcher.check(rule(ex = "hi"), wa, "Mom", "hi", 0))
        assertEquals("Not active this day", Matcher.check(rule(days = 1), wa, "Mom", "hi", 0, day = 2))
        assertEquals("Outside time window", Matcher.check(rule(s = 100, e = 200), wa, "Mom", "hi", 500))
    }

    // ---- JSON
    @Test fun newRuleFieldsSurviveJsonRoundTrip() {
        val r = rule(kw = "k", ex = "e", extra = listOf(Slot(1, 2), Slot(3, 4)), days = 5)
            .copy(tone = "content://tone/1", vibrate = false, volume = 55, snooze = 7, vibPattern = 2)
        assertEquals(r, Rule.from(r.toJson()))
    }

    @Test fun legacyRuleJsonGetsDefaults() {
        val j = rule().toJson().apply { remove("x"); remove("ex"); remove("tn"); remove("vb"); remove("vol") }
        val r = Rule.from(j)
        assertTrue(r.extra.isEmpty()); assertEquals("", r.exclude); assertTrue(r.vibrate); assertEquals(100, r.volume)
    }

    @Test fun optionsTextSummarisesNonDefaults() {
        assertEquals("", rule().optionsText())
        assertEquals("no vibration • volume 40%", rule().copy(vibrate = false, volume = 40).optionsText())
    }

    @Test fun dumpJsonRoundTrip() {
        val d = Dump(9L, wa, "T", "x", "Conv", "A, B", true, "msg")
        assertEquals(d, Dump.from(d.toJson()))
    }

    // ---- stats
    private fun entry(time: Long, rang: Boolean, rule: String = "", app: String = "WhatsApp", title: String = "T") =
        LogEntry(time, app, title, "", rang, rule)

    private fun at(daysAgo: Int, hour: Int, now: Calendar): Long =
        (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -daysAgo); set(Calendar.HOUR_OF_DAY, hour) }.timeInMillis

    @Test fun lastDaysBucketsByCalendarDay() {
        val now = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 12) }
        val log = listOf(
            entry(at(0, 9, now), true), entry(at(0, 10, now), false), entry(at(1, 23, now), true),
            entry(at(6, 1, now), false), entry(at(9, 1, now), true) // older than 7 days → ignored
        )
        val week = Stats.lastDays(log, now.timeInMillis)
        assertEquals(7, week.size)
        assertEquals(1, week.last().rang); assertEquals(1, week.last().silent)
        assertEquals(1, week[5].rang)
        assertEquals(1, week.first().silent)
        assertEquals(4, week.sumOf { it.total })
    }

    @Test fun topRulesCountsOnlyAlarmsAndFallsBackToTitle() {
        val log = listOf(
            entry(1, true, "Mom"), entry(2, true, "Mom"), entry(3, true, "", title = "Work: Sam"),
            entry(4, false, "Mom")
        )
        assertEquals(listOf("Mom" to 2, "Work" to 1), Stats.topRules(log))
    }

    @Test fun ringPercentAndByApp() {
        assertEquals(0, Stats.ringPercent(emptyList()))
        val log = listOf(entry(1, true), entry(2, false), entry(3, false, app = "Telegram"), entry(4, false))
        assertEquals(25, Stats.ringPercent(log))
        assertEquals(listOf("WhatsApp" to 3, "Telegram" to 1), Stats.byApp(log))
    }

    @Test fun guessNameStripsSenderAndCounts() {
        assertEquals("Family", guessName("Family: Dad"))
        assertEquals("Family", guessName("Family (3 messages)"))
        assertEquals("Mom", guessName("Mom"))
    }

    // ---- quiet hours & templates
    @Test fun quietHours() {
        assertFalse(Matcher.inQuiet(false, hm(13), hm(14), hm(13, 30)))
        assertTrue(Matcher.inQuiet(true, hm(13), hm(14), hm(13, 30)))
        assertFalse(Matcher.inQuiet(true, hm(13), hm(14), hm(14)))
        assertTrue(Matcher.inQuiet(true, hm(23), hm(2), hm(1)))
        assertFalse(Matcher.inQuiet(true, hm(5), hm(5), hm(5))) // start==end is never quiet, unlike rules
    }

    @Test fun templatesAreSane() {
        assertTrue(Templates.all.isNotEmpty())
        Templates.all.forEach { t ->
            val r = t.build()
            assertTrue(t.title, r.days != 0 && r.apps.isNotEmpty())
        }
        val work = Templates.all.first { it.title == "Work hours" }.build()
        assertTrue(work.runsOn(0)); assertFalse(work.runsOn(6))
    }

    @Test fun perRuleSnoozeIsOptionalAndShown() {
        assertEquals(0, Rule.from(rule().toJson().apply { remove("sn") }).snooze)
        assertEquals("snooze 3 min", rule().copy(snooze = 3).optionsText())
    }

    @Test fun vibrationPatternDefaultsAndText() {
        assertEquals(0, Rule.from(rule().toJson().apply { remove("vp") }).vibPattern)
        assertEquals("vibration long", rule().copy(vibPattern = 1).optionsText())
        assertEquals("no vibration", rule().copy(vibrate = false, vibPattern = 2).optionsText())
        assertEquals(VIB_NAMES.size, VIB_PATTERNS.size)
    }

    @Test fun minutesLeftUntilWindowEnds() {
        val night = rule(s = hm(22), e = hm(6))
        assertEquals(420, Matcher.minutesLeft(night, hm(23)))
        assertEquals(240, Matcher.minutesLeft(night, hm(2)))
        assertEquals(0, Matcher.minutesLeft(night, hm(12)))          // outside window
        assertEquals(0, Matcher.minutesLeft(rule(), hm(5)))          // all day
        val two = rule(s = hm(22), e = hm(23), extra = listOf(Slot(hm(6), hm(8))))
        assertEquals(60, Matcher.minutesLeft(two, hm(7)))
        assertEquals(1, Matcher.minutesLeft(rule(s = hm(9), e = hm(10)), hm(9, 59)))
    }

    @Test fun voiceModeJsonAndText() {
        assertEquals(0, Rule.from(rule().toJson().apply { remove("vo") }).voice)
        val r = rule().copy(voice = 2)
        assertEquals(2, Rule.from(r.toJson()).voice)
        assertEquals("voice only", r.optionsText())
        assertEquals("ringtone + voice", rule().copy(voice = 1).optionsText())
    }
}
