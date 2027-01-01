package com.meridian.tracker

import com.meridian.tracker.tracking.SessionTarget
import com.meridian.tracker.tracking.Spoken
import com.meridian.tracker.tracking.SplitWatch
import com.meridian.tracker.tracking.WorkoutStep
import com.meridian.tracker.ui.Format
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpokenTest {
    private val fiveK = SessionTarget("Easy run", 5000.0, null)

    @After fun metric() { Format.imperial = false }

    @Test fun stepsAreShortAndNatural() {
        assertEquals("Fast, 400 meters.", Spoken.step(WorkoutStep("Fast", true, meters = 400.0)))
        assertEquals("Walk, 1 minute.", Spoken.step(WorkoutStep("Walk", false, ms = 60_000)))
        assertEquals("Back down, 1 minute 30.", Spoken.step(WorkoutStep("Back down", false, ms = 90_000)))
        assertEquals("Uphill, 45 seconds.", Spoken.step(WorkoutStep("Uphill", true, ms = 45_000)))
    }

    @Test fun eachKilometreOnceWithItsOwnPace() {
        val w = SplitWatch(1000.0)
        assertNull(w.update(999.0, 340_000))
        assertEquals("1 kilometer. 5:40 pace. 4 to go.", Spoken.split(w.update(1000.0, 340_000)!!, false, fiveK, 1000.0, 340_000))
        assertNull(w.update(1500.0, 500_000))
        assertEquals("2 kilometers. 5:00 pace. 3 to go.", Spoken.split(w.update(2000.0, 640_000)!!, false, fiveK, 2000.0, 640_000))
        assertEquals("5 kilometers. 6:00 pace.", Spoken.split(SplitWatch.Split(5, 360.0), false, fiveK, 5000.0, 1_800_000))
    }

    @Test fun milesRidesAndTimeTargets() {
        assertEquals("3 kilometers. 24.0 kilometers an hour.", Spoken.split(SplitWatch.Split(3, 150.0), true, null, 3000.0, 450_000))
        assertEquals("2 kilometers. 6:00 pace. 18 minutes to go.", Spoken.split(SplitWatch.Split(2, 360.0), false, SessionTarget("Run", null, 30), 2000.0, 720_000))
        Format.imperial = true
        assertEquals("1 mile. 10:00 pace.", Spoken.split(SplitWatch(Format.unitMeters).update(1609.5, 600_000)!!, false, null, 1609.5, 600_000))
    }

    @Test fun theEndSaysWhatIsLeftOfThePlan() {
        assertEquals("Workout done.", Spoken.workoutDone(fiveK, 5000.0, 0))
        assertEquals("Workout done. 1.6 kilometers to go.", Spoken.workoutDone(fiveK, 3400.0, 0))
        assertEquals("Workout done. 4 minutes to go.", Spoken.workoutDone(SessionTarget("Run", null, 30), 0.0, 26 * 60_000L))
    }
}
