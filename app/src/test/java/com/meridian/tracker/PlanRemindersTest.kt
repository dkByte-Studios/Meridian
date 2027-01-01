package com.meridian.tracker

import androidx.work.ExistingWorkPolicy.KEEP
import androidx.work.ExistingWorkPolicy.REPLACE
import com.meridian.tracker.data.PlanReminders
import org.junit.Assert.assertEquals
import org.junit.Test

class PlanRemindersTest {

    /** Android starts the app to deliver a due reminder, so opening must not touch what's waiting. */
    @Test
    fun startingTheAppKeepsWaitingReminders() {
        PlanReminders.ALL.forEach { assertEquals(KEEP, PlanReminders.policy(it, emptySet())) }
    }

    @Test
    fun aDeliveredReminderOnlyReschedulesItself() {
        val fired = setOf(PlanReminders.MORNING)
        assertEquals(REPLACE, PlanReminders.policy(PlanReminders.MORNING, fired))
        assertEquals(KEEP, PlanReminders.policy(PlanReminders.MONTH_MORNING, fired))
    }

    @Test
    fun changingThePlanReschedulesEverything() {
        PlanReminders.ALL.forEach { assertEquals(REPLACE, PlanReminders.policy(it, PlanReminders.ALL)) }
    }
}
