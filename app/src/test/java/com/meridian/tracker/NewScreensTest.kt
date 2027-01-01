package com.meridian.tracker

import com.meridian.tracker.data.Gear
import com.meridian.tracker.data.GearType
import com.meridian.tracker.data.GearUsage
import com.meridian.tracker.data.HeartRate
import com.meridian.tracker.data.Badges
import com.meridian.tracker.ui.Format
import com.meridian.tracker.ui.screens.gearLeft
import com.meridian.tracker.ui.screens.gearSoFar
import com.meridian.tracker.ui.screens.medalText
import com.meridian.tracker.ui.screens.monthSummary
import com.meridian.tracker.ui.screens.nextDistance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The words and numbers on the plan steps, route planner, gear, sensors and badges. */
class NewScreensTest {

    private val range = 1_000.0..100_000.0
    private fun next(km: Double, up: Boolean) = nextDistance(km * 1000, up, 1000.0, range) / 1000
    private fun shoes(usedKm: Double, limitKm: Double?, retired: Boolean = false, times: Int = 84) =
        GearUsage(Gear("g", "Shoes", GearType.SHOES, limitKm?.times(1000), 0.0, retired, 0L), usedKm * 1000, times)

    @Test fun plannerStepsGrowWithTheDistance() {
        assertEquals(5.5, next(5.0, true), 1e-6)
        assertEquals(4.5, next(5.0, false), 1e-6)
        assertEquals(11.0, next(10.0, true), 1e-6)
        assertEquals(9.5, next(10.0, false), 1e-6)
        assertEquals(35.0, next(30.0, true), 1e-6)
        assertEquals(29.0, next(30.0, false), 1e-6)
    }

    @Test fun plannerStepsLandOnRoundNumbersAndStayInRange() {
        assertEquals(5.5, next(5.2, true), 1e-6)
        assertEquals(5.0, next(5.2, false), 1e-6)
        assertEquals(1.0, next(1.0, false), 1e-6)
        assertEquals(100.0, next(100.0, true), 1e-6)
        // In miles, 3 steps to 3.5 miles.
        assertEquals(3.5, nextDistance(3 * 1609.344, true, 1609.344, range) / 1609.344, 1e-6)
    }

    @Test fun monthIsSummedUpInOneLine() {
        assertEquals("12 sessions, 58 km, about 6 h 30 min. Week 4 is lighter.", monthSummary(12, 58_000.0, 390, 3))
        assertEquals("1 session, 5.5 km, about 35 min.", monthSummary(1, 5_500.0, 35, -1))
        assertEquals("1,284", Format.whole(1_284_300.0))
    }

    @Test fun gearSaysWhatIsLeft() {
        assertEquals("120" to "km left", gearLeft(shoes(580.0, 700.0)))
        assertEquals("70" to "km left", gearLeft(shoes(430.0, 500.0)))
        assertEquals("Time to replace" to "", gearLeft(shoes(712.0, 700.0)))
        assertEquals("1,284" to "km", gearLeft(shoes(1284.0, null)))
        // Retired shoes don't count down any more.
        assertEquals("689" to "km", gearLeft(shoes(689.0, 700.0, retired = true)))
    }

    @Test fun gearSaysHowFarItHasGone() {
        assertEquals("580 of 700 km, 84 activities", gearSoFar(shoes(580.0, 700.0)))
        assertEquals("No limit set, 1 activity", gearSoFar(shoes(20.0, null, times = 1)))
        assertEquals("689 km, 84 activities", gearSoFar(shoes(689.0, 700.0, retired = true)))
    }

    @Test fun zonesReadAsWords() {
        assertEquals(
            listOf("Up to 113", "114 to 132", "133 to 151", "152 to 170", "171 and up"),
            HeartRate.ZONES.map { HeartRate.zoneWords(it, 190) },
        )
    }

    @Test fun badgesAboutANumberShowIt() {
        assertEquals("100", medalText("count-100"))
        assertEquals("1,000", medalText("total-1000"))
        assertEquals("21K", medalText("d-half"))
        assertNull(medalText("streak-7"))
        assertEquals(30, Badges.ALL.size)
        assertEquals("1,000 km club", Badges.ALL.first { it.id == "total-1000" }.title)
    }
}
