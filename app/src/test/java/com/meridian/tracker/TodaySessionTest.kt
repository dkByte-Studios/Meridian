package com.meridian.tracker

import com.meridian.tracker.data.ActivityRecord
import com.meridian.tracker.data.MonthConfig
import com.meridian.tracker.data.MonthDay
import com.meridian.tracker.data.MonthGoal
import com.meridian.tracker.data.MonthKind
import com.meridian.tracker.data.MonthSport
import com.meridian.tracker.data.MonthTheme
import com.meridian.tracker.data.MonthlyPlan
import com.meridian.tracker.data.PlanConfig
import com.meridian.tracker.data.PlanDay
import com.meridian.tracker.data.PlanMode
import com.meridian.tracker.data.SessionKind
import com.meridian.tracker.data.TargetType
import com.meridian.tracker.data.TodaySession
import com.meridian.tracker.data.TrainingPlan
import com.meridian.tracker.tracking.Sport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

class TodaySessionTest {
    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 10, 14)

    private fun plan(kind: SessionKind, type: TargetType = TargetType.DISTANCE) = TrainingPlan(
        id = "p",
        config = PlanConfig("10K", PlanMode.RUN, type, 10_000.0, today.minusDays(2), today.plusDays(30), 4, DayOfWeek.SUNDAY, 5000.0, 360.0),
        days = listOf(
            PlanDay(today, kind, if (kind == SessionKind.REST) 0.0 else 5000.0, if (kind == SessionKind.REST) 0 else 30, "Session", "Detail", 0),
            PlanDay(today.plusDays(1), SessionKind.EASY, 4000.0, 24, "Tomorrow", "Detail", 0),
        ),
        createdMs = 0L,
        compressed = false,
    )

    private fun record(sport: Sport) = ActivityRecord(
        id = "r", title = "r", sport = sport,
        startTimeMs = today.atTime(7, 0).atZone(zone).toInstant().toEpochMilli(),
        distanceM = 5000.0, movingMs = 1_800_000, elapsedMs = 1_800_000,
        elevationGainM = 0.0, splitsMs = emptyList(), partialSplitM = 0.0, partialSplitMs = 0L, points = emptyList(),
    )

    @Test fun aRestDayIsOnlyOneWhenNoPlanHasASession() {
        val event = plan(SessionKind.REST)
        assertEquals(setOf(today), TodaySession.restDays(event, null))
        assertEquals(emptySet<LocalDate>(), TodaySession.restDays(null, null))
        fun monthly(kind: MonthKind) = MonthlyPlan(
            "m",
            MonthConfig(today, today.plusDays(27), MonthGoal.FITTER, MonthTheme.BASE, listOf(MonthSport.WALK), 3, emptySet(), DayOfWeek.SUNDAY, TargetType.DISTANCE, 100.0),
            listOf(MonthDay(today, MonthSport.WALK.takeIf { kind != MonthKind.REST }, kind, 30, 3000.0, "t", "d", 0)),
            0L, -1,
        )
        assertEquals(emptySet<LocalDate>(), TodaySession.restDays(event, monthly(MonthKind.EASY)))
        assertEquals(setOf(today), TodaySession.restDays(event, monthly(MonthKind.REST)))
    }

    @Test fun noPlanOrNoDayMeansNothingToday() {
        assertNull(TodaySession.of(null, null, emptyList(), today, zone))
        assertNull(TodaySession.of(plan(SessionKind.EASY), null, emptyList(), today.plusDays(9), zone))
    }

    @Test fun onlyMatchingSportsCountTowardTheSession() {
        val s = TodaySession.of(plan(SessionKind.EASY), null, emptyList(), today, zone)!!
        assertTrue(Sport.RUN in s.sports)
        assertFalse(Sport.RIDE in s.sports)
        assertFalse(s.done)
        assertEquals(5000.0, s.target!!.distanceM!!, 0.1)
        assertNull(s.target!!.minutes)
        assertTrue(TodaySession.of(plan(SessionKind.EASY), null, listOf(record(Sport.RUN)), today, zone)!!.done)
        assertFalse(TodaySession.of(plan(SessionKind.EASY), null, listOf(record(Sport.RIDE)), today, zone)!!.done)
    }

    @Test fun timePlansTargetMinutesAndRestDaysHaveNoTarget() {
        val timed = TodaySession.of(plan(SessionKind.EASY, TargetType.TIME), null, emptyList(), today, zone)!!
        assertNull(timed.target!!.distanceM)
        assertEquals(30, timed.target!!.minutes)
        val rest = TodaySession.of(plan(SessionKind.REST), null, emptyList(), today, zone)!!
        assertTrue(rest.isRest)
        assertNull(rest.target)
    }
}
