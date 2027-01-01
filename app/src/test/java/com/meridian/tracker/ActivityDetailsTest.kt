package com.meridian.tracker

import com.meridian.tracker.data.ActivityDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityDetailsTest {

    @Test fun effortOutsideOneToTenIsDropped() {
        assertNull(ActivityDetails.cleanEffort(0))
        assertNull(ActivityDetails.cleanEffort(11))
        assertNull(ActivityDetails.cleanEffort(-3))
        assertNull(ActivityDetails.cleanEffort(null))
        assertEquals(1, ActivityDetails.cleanEffort(1))
        assertEquals(10, ActivityDetails.cleanEffort(10))
    }

    @Test fun notesAreTrimmedAndCapped() {
        assertEquals("hello", ActivityDetails.cleanNote("  hello \n"))
        assertEquals(ActivityDetails.MAX_NOTE, ActivityDetails.cleanNote("x".repeat(2_000)).length)
        assertEquals("", ActivityDetails.cleanNote("   "))
    }

    @Test fun everyRatingHasAWord() {
        // Ratings saved before the five steps still land on one, and each step maps back to itself.
        (1..10).forEach { assertTrue(ActivityDetails.effortIndex(it) in ActivityDetails.EFFORTS.indices) }
        ActivityDetails.EFFORTS.forEachIndexed { i, (_, rating) -> assertEquals(i, ActivityDetails.effortIndex(rating)) }
    }
}
