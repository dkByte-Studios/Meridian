package com.meridian.tracker.data

import com.meridian.tracker.tracking.SessionTarget
import com.meridian.tracker.tracking.Sport
import java.time.LocalDate
import java.time.ZoneId

/** What your plans ask of you today, for the Record screen and the page after a run. */
data class TodaySession(
    val title: String,
    val detail: String,
    /** Planned distance, also filled in for time-based plans. */
    val distanceM: Double,
    val target: SessionTarget?,
    /** Sports that count toward it. Empty on a rest day. */
    val sports: Set<Sport>,
    val done: Boolean,
) {
    val isRest: Boolean get() = sports.isEmpty()

    companion object {
        /** Days your plans leave free: a rest day in one plan, and no session in the other. */
        fun restDays(plan: TrainingPlan?, monthly: MonthlyPlan?): Set<LocalDate> {
            val rest = plan?.days.orEmpty().filter { it.isRest }.map { it.date } + monthly?.days.orEmpty().filter { it.isRest }.map { it.date }
            val busy = plan?.days.orEmpty().filter { !it.isRest }.map { it.date } + monthly?.days.orEmpty().filter { !it.isRest }.map { it.date }
            return rest.toSet() - busy.toSet()
        }

        /** The event plan's session comes first, then the monthly plan's, then a rest day. Null without a plan for today. */
        fun of(
            plan: TrainingPlan?,
            monthly: MonthlyPlan?,
            records: List<ActivityRecord>,
            today: LocalDate,
            zone: ZoneId = ZoneId.systemDefault(),
        ): TodaySession? {
            val event = plan?.let { p ->
                val status = PlanGenerator.status(p, records, today, zone)
                PlanGenerator.adjusted(p, status).firstOrNull { it.date == today }?.let { d ->
                    session(
                        d.title, d.detail, d.distanceM, d.minutes, p.config.targetType,
                        if (d.isRest) emptySet() else Sport.entries.filter { PlanGenerator.countsFor(p.config.mode, it) }.toSet(),
                        status[today] == DayStatus.DONE,
                    )
                }
            }
            if (event != null && !event.isRest) return event
            val month = monthly?.let { p ->
                val status = MonthlyPlanner.status(p, records, today, zone)[today]
                // A session you moved to another day asks nothing of today.
                p.day(today)?.takeIf { status != DayStatus.MOVED }?.let { d ->
                    session(
                        d.title, d.detail, d.distanceM, d.minutes, p.config.targetType,
                        d.sport?.takeIf { !d.isRest }?.let { s -> Sport.entries.filter { s.counts(it) }.toSet() } ?: emptySet(),
                        status == DayStatus.DONE,
                    )
                }
            }
            return if (month != null && !month.isRest) month else event ?: month
        }

        private fun session(title: String, detail: String, distanceM: Double, minutes: Int, type: TargetType, sports: Set<Sport>, done: Boolean) =
            TodaySession(
                title, detail, distanceM,
                if (sports.isEmpty()) null
                else SessionTarget.of(title, detail, distanceM, minutes, type),
                sports, done,
            )
    }
}
