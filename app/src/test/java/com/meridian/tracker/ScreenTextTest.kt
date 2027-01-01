package com.meridian.tracker

import com.meridian.tracker.data.ActivityRecord
import com.meridian.tracker.data.Body
import com.meridian.tracker.data.Calories
import com.meridian.tracker.data.Feeling
import com.meridian.tracker.data.PlanConfig
import com.meridian.tracker.data.PlanGenerator
import com.meridian.tracker.data.PlanMode
import com.meridian.tracker.data.TargetType
import com.meridian.tracker.data.WeekStat
import com.meridian.tracker.tracking.Sport
import com.meridian.tracker.tracking.VoiceMode
import com.meridian.tracker.ui.screens.SettingsSummary
import com.meridian.tracker.ui.screens.amount
import com.meridian.tracker.ui.screens.doneOf
import com.meridian.tracker.ui.screens.monthTitle
import com.meridian.tracker.ui.screens.monthTotal
import com.meridian.tracker.ui.screens.trailHeights
import com.meridian.tracker.ui.screens.weekSessions
import com.meridian.tracker.ui.screens.whenLine
import com.meridian.tracker.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.Locale

/** The words and numbers on Plan, Activities and Settings. */
class ScreenTextTest {

    private val zone = ZoneOffset.ofHours(8)
    private val us = Locale.US
    private val today = LocalDate.of(2026, 10, 17)
    private fun ms(at: LocalDateTime) = at.toInstant(zone).toEpochMilli()
    private fun record(id: String, date: LocalDate, meters: Double, minutes: Int, sport: Sport = Sport.RUN) = ActivityRecord(
        id, id, sport, ms(date.atTime(7, 0)), meters, minutes * 60_000L, minutes * 60_000L, 0.0, emptyList(), 0.0, 0L, emptyList(),
    )

    // ---- Activities

    @Test fun monthsShowTheirYearOnlyWhenItIsNotThisOne() {
        assertEquals("October", monthTitle(YearMonth.of(2026, 10), today, us))
        assertEquals("October 2025", monthTitle(YearMonth.of(2025, 10), today, us))
        assertEquals("58.7 km in 13 activities", monthTotal(58_700.0, 13))
        assertEquals("5.0 km in 1 activity", monthTotal(5_000.0, 1))
    }

    @Test fun rowsSayWhenAndHowItFelt() {
        // Some Java versions put a narrow space before AM.
        fun line(at: LocalDateTime, f: Feeling?) = whenLine(ms(at), f, today, zone, us).replace('\u202f', ' ')
        assertEquals("Today, 6:24 AM. Felt good.", line(today.atTime(6, 24), Feeling.GOOD))
        assertEquals("Yesterday, 6:24 PM", line(today.minusDays(1).atTime(18, 24), null))
        assertEquals("Thu, Oct 15, 6:24 AM. Hurting.", line(LocalDate.of(2026, 10, 15).atTime(6, 24), Feeling.HURTING))
    }

    @Test fun caloriesAddUpAcrossActivities() {
        val body = Body(weightKg = 70.0, weightKnown = true)
        val a = record("a", today, 10_000.0, 60)
        val b = record("b", today, 5_000.0, 60, Sport.WALK)
        assertEquals(Calories.estimate(a, body)!!.kcal + Calories.estimate(b, body)!!.kcal, Calories.total(listOf(a, b), body))
        assertEquals(0, Calories.total(emptyList(), body))
    }

    // ---- Settings

    @Test fun settingsRowsSayWhatIsSet() {
        assertEquals("Best GPS, voice in headphones", SettingsSummary.recording(true, VoiceMode.HEADPHONES))
        assertEquals("Battery-saving GPS, voice off", SettingsSummary.recording(false, VoiceMode.OFF))
        assertEquals("Follows your phone, kilometres", SettingsSummary.look(ThemeMode.SYSTEM, false))
        assertEquals("Dark, miles", SettingsSummary.look(ThemeMode.DARK, true))
        assertEquals("Weight set, 1 privacy zone", SettingsSummary.you(true, 1))
        assertEquals("Weight not set, no privacy zones", SettingsSummary.you(false, 0))
        assertEquals("2 in use, heart rate strap paired", SettingsSummary.gear(2, true))
        assertEquals("No gear yet", SettingsSummary.gear(0, false))
    }

    @Test fun backupRowNeverHidesAFailure() {
        fun data(on: Boolean, failed: Boolean, at: Long) = SettingsSummary.data(on, failed, at, today, zone, us).replace('\u202f', ' ')
        assertEquals("Backed up today at 6:02 AM", data(true, false, ms(today.atTime(6, 2))))
        assertEquals("Backed up Oct 15 at 6:02 AM", data(true, false, ms(today.minusDays(2).atTime(6, 2))))
        assertEquals("The last backup didn't work", data(true, true, ms(today.atTime(6, 2))))
        assertEquals("Automatic backup is on", data(true, false, 0))
        assertEquals("Automatic backup is off", data(false, true, 0))
    }

    // ---- Plan

    @Test fun amountsFollowTheTarget() {
        assertEquals("5.0" to "km", amount(TargetType.DISTANCE, 5_000.0, 35))
        assertEquals("35" to "min", amount(TargetType.TIME, 5_000.0, 35))
        assertEquals("1 h 20 min" to "", amount(TargetType.TIME, 5_000.0, 80))
        assertEquals("9.0 of 22 km", doneOf(TargetType.DISTANCE, 9_000.0, 22_000.0))
        assertEquals("45 min of 3 h", doneOf(TargetType.TIME, 45.0, 180.0))
    }

    @Test fun weekTotalsCountOnlyWhatThePlanCounts() {
        val start = LocalDate.of(2026, 10, 5)
        val plan = PlanGenerator.generate(
            PlanConfig("Race", PlanMode.RUN, TargetType.DISTANCE, 10_000.0, start, start.plusWeeks(6), 4, DayOfWeek.SUNDAY, 5_000.0, 400.0),
            "p", 0L,
        )
        val first = plan.days.filter { it.week == 0 }
        val records = listOf(
            record("run", start, 4_000.0, 30),
            record("ride", start, 20_000.0, 60, Sport.RIDE),
            record("later", first.last().date.plusDays(1), 3_000.0, 20),
        )
        val (done, planned) = PlanGenerator.weekTotals(plan, plan.days, 0, records, zone)
        assertEquals(4_000.0, done, 0.1)
        assertEquals(first.filter { !it.isRest }.sumOf { it.distanceM }, planned, 0.1)
        assertEquals(30.0, PlanGenerator.weekTotals(plan.copy(config = plan.config.copy(targetType = TargetType.TIME)), plan.days, 0, records, zone).first, 0.1)
        assertEquals(0.0 to 0.0, PlanGenerator.weekTotals(plan, plan.days, 99, records, zone))

        assertEquals(0, PlanGenerator.weekOf(plan.days, start.minusDays(5)))
        assertEquals(1, PlanGenerator.weekOf(plan.days, first.last().date.plusDays(1)))
        assertEquals(plan.days.last().week, PlanGenerator.weekOf(plan.days, plan.config.eventDate.plusDays(30)))
    }

    @Test fun trailStaysOnItsHillAndEndsHighest() {
        for (n in 1..40) {
            val h = trailHeights(n)
            assertEquals(n, h.size)
            assertTrue(h.all { it in 0f..1f })
            assertEquals(1f, h.last(), 0f)
        }
    }

    @Test fun weeksSayDoneMissedAndLighter() {
        fun week(start: LocalDate, sessions: Int, done: Int, missed: Int, easy: Boolean) =
            WeekStat(0, start, start.plusDays(6), 0, 0.0, 0, 0.0, sessions, done, missed, easy)
        assertEquals("4 of 4 sessions", weekSessions(week(today.minusDays(7), 4, 4, 0, false), today))
        assertEquals("2 of 4 done, 1 missed", weekSessions(week(today.minusDays(3), 4, 2, 1, false), today))
        assertEquals("Lighter, 3 sessions", weekSessions(week(today.plusDays(4), 3, 0, 0, true), today))
        assertEquals("1 session", weekSessions(week(today.plusDays(4), 1, 0, 0, false), today))
    }
}
