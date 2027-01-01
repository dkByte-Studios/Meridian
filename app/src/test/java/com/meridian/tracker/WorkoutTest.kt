package com.meridian.tracker

import com.meridian.tracker.data.MonthConfig
import com.meridian.tracker.data.MonthGoal
import com.meridian.tracker.data.MonthKind
import com.meridian.tracker.data.MonthSport
import com.meridian.tracker.data.MonthTheme
import com.meridian.tracker.data.MonthlyPlanner
import com.meridian.tracker.data.PlanConfig
import com.meridian.tracker.data.PlanGenerator
import com.meridian.tracker.data.PlanMode
import com.meridian.tracker.data.TargetType
import com.meridian.tracker.tracking.SessionTarget
import com.meridian.tracker.tracking.Workout
import com.meridian.tracker.tracking.WorkoutProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class WorkoutTest {
    private val day = LocalDate.of(2026, 10, 14)
    private val min = 60_000L

    /** Sentences that describe steps. Anything else must stay unguided. */
    private fun hasSteps(detail: String) = "×" in detail || "and repeat" in detail || "Repeat" in detail || "comfortably hard" in detail

    private fun check(detail: String, distanceM: Double, minutes: Int) {
        for (d in listOf(distanceM, null)) {
            val w = Workout.parse(detail, d, minutes)
            if (!hasSteps(detail)) { assertNull(detail, w); continue }
            assertNotNull(detail, w)
            assertTrue(detail, w!!.steps.any { it.hard } && w.steps.size >= 2)
            w.steps.forEach { s ->
                assertTrue(detail, (s.meters == null) != (s.ms == null))
                assertTrue(detail, (s.meters ?: 1.0) > 0 && (s.ms ?: 1L) > 0)
            }
        }
    }

    @Test fun everyMonthlySessionIsReadOrLeftAlone() {
        for (theme in MonthTheme.entries) for (index in listOf(0, 3, 11)) {
            val c = MonthConfig(day, day.plusDays(27), MonthGoal.FITTER, theme, MonthSport.entries, 5, emptySet(), DayOfWeek.SUNDAY, TargetType.DISTANCE, 150.0, monthIndex = index)
            for (s in MonthSport.entries) for (k in MonthKind.entries) for (week in 0..4) for (v in 0..2) for (m in listOf(10, 30, 75)) {
                check(MonthlyPlanner.describe(c, s, k, m, week, v).second, 5000.0, m)
            }
        }
    }

    @Test fun everyEventSessionIsReadOrLeftAlone() {
        for (mode in PlanMode.entries) for (type in TargetType.entries) for (weeks in listOf(3L, 8L, 16L)) {
            val p = PlanGenerator.generate(PlanConfig("Race", mode, type, 10_000.0, day, day.plusWeeks(weeks), 5, DayOfWeek.SUNDAY, 4000.0, 400.0), "p", 0L)
            p.sessions.forEach { check(it.detail, it.distanceM, it.minutes) }
        }
    }

    @Test fun intervalsHaveAWarmUpRepeatsAndACoolDown() {
        val w = Workout.parse("Warm up, then 6 × 400 m fast with 200 m easy between. Cool down.", 5000.0, 30)!!
        assertEquals(1 + 6 + 5 + 1, w.steps.size)
        assertEquals(listOf("Warm up", "Fast", "Easy", "Fast"), w.steps.take(4).map { it.name })
        assertEquals(400.0, w.steps[1].meters!!, 0.0)
        assertEquals(200.0, w.steps[2].meters!!, 0.0)
        assertEquals("Fast" to "Cool down", w.steps[11].name to w.steps[12].name)
        assertEquals(6, w.steps[11].round)
    }

    @Test fun hillsAndTempoAndStrongRunWalk() {
        val hill = Workout.parse("Warm up, then 5 × 60 s strong uphill, jog or walk down. Cool down.", null, 40)!!
        assertEquals("Uphill" to 60_000L, hill.steps[1].name to hill.steps[1].ms)
        assertEquals("Back down" to 90_000L, hill.steps[2].name to hill.steps[2].ms)
        assertEquals(listOf(10 * min, 25 * min, 10 * min), Workout.parse("10 min easy, 25 min comfortably hard, 10 min easy.", null, 45)!!.steps.map { it.ms })
        val rw = Workout.parse("Run 1 min strong, walk 2 min. Repeat 4 times, then walk it out.", null, 30)!!
        assertEquals(listOf("Run", "Walk", "Run", "Walk", "Run", "Walk", "Run", "Walk"), rw.steps.map { it.name })
        assertEquals(5 * min, rw.steps.last().ms)
    }

    @Test fun timedRunWalkEndsExactlyOnTime() {
        val w = Workout.parse("Run 3 min, walk 1 min, and repeat.", null, 30)!!
        assertEquals(30 * min, w.steps.sumOf { it.ms!! })
        assertEquals(8, w.rounds)
    }

    @Test fun distanceRunWalkKeepsGoingUntilTheDistanceIsDone() {
        // The plan guessed 8 minutes for 2 km; this walker needs far longer.
        var p = WorkoutProgress(Workout.parse("Run 3 min, walk 1 min, and repeat.", 2000.0, 8)!!)
        p = p.update(900.0, 8 * min)
        assertEquals("Run" to 3, p.step!!.name to p.step!!.round)
        p = p.update(1900.0, 15 * min)
        assertEquals("Walk" to 4, p.step!!.name to p.step!!.round)
        assertNull(p.update(2000.0, 15 * min + 1).step)
    }

    @Test fun stepsMoveOnByDistanceAndTimeWithoutDrifting() {
        var p = WorkoutProgress(Workout.parse("Warm up, then 2 × 400 m fast with 200 m easy between. Cool down.", null, 30)!!)
        assertEquals(1000L, p.update(800.0, 5 * min - 1000).leftMs(5 * min - 1000))
        p = p.update(900.0, 5 * min + 500)
        assertEquals("Fast", p.step!!.name)
        assertEquals(260.0, p.update(1040.0, 6 * min).leftM(1040.0)!!, 0.001)
        // GPS jumps past the end: the extra 7 m count toward the next step.
        p = p.update(1307.0, 7 * min)
        assertEquals("Easy", p.step!!.name)
        assertEquals(193.0, p.leftM(1307.0)!!, 0.001)
        assertEquals(0.035, p.fraction(1307.0, 7 * min), 0.001)
    }

    @Test fun aLateUpdateCatchesUpAndPausingHoldsStill() {
        val p = WorkoutProgress(Workout.parse("Warm up, then 6 × 1 min fast, 1 min easy. Cool down.", null, 30)!!)
        val late = p.update(0.0, 7 * min + 20_000)
        assertEquals("Fast" to 2, late.step!!.name to late.step!!.round)
        assertEquals(40_000L, late.leftMs(7 * min + 20_000))
        assertEquals(late, late.update(0.0, 7 * min + 20_000))
        assertNull(p.update(0.0, 60 * min).step)
    }

    @Test fun skipStartsTheNextStepFromHere() {
        val p = WorkoutProgress(Workout.parse("Warm up, then 2 × 400 m fast with 200 m easy between. Cool down.", null, 30)!!).skip(120.0, min)
        assertEquals(400.0, p.leftM(120.0)!!, 0.0)
        var q = p
        repeat(9) { q = q.skip(120.0, min) }
        assertNull(q.step)
        assertEquals(1.0, q.fraction(120.0, min), 0.0)
    }

    @Test fun shortIntervalDaysShowTheirRealLength() {
        val text = "Warm up, then 4 × 400 m fast with 200 m easy between. Cool down."
        val short = SessionTarget.of("Intervals", text, 2000.0, 12, TargetType.DISTANCE)
        assertEquals(2000.0, short.distanceM!!, 0.0)
        assertEquals(1600 + 600 + 600 / 0.36, short.shownDistanceM!!, 1.0)
        assertEquals(8000.0, SessionTarget.of("Intervals", text, 8000.0, 48, TargetType.DISTANCE).shownDistanceM!!, 0.0)
        assertEquals(24, SessionTarget.of("Intervals", text, 2000.0, 12, TargetType.TIME).shownMinutes)
        assertEquals(5000.0, SessionTarget.of("Easy run", "Relaxed.", 5000.0, 30, TargetType.DISTANCE).shownDistanceM!!, 0.0)
    }

    @Test fun nonsenseIsNotGuided() {
        for (t in listOf("", "0 × 400 m fast with 200 m easy", "4 × 400 m fast", "99999 × 400 m fast with 200 m easy", "Run 0 min, walk 1 min, and repeat.")) {
            assertNull(t, Workout.parse(t, null, 30))
        }
    }
}
