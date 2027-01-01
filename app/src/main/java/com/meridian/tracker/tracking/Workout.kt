package com.meridian.tracker.tracking

import com.meridian.tracker.data.TargetType
import com.meridian.tracker.ui.Format
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** One part of a guided workout: a distance ([meters]) or a time ([ms]), never both. */
data class WorkoutStep(
    val name: String,
    val hard: Boolean,
    val meters: Double? = null,
    val ms: Long? = null,
    /** Which repeat it belongs to, from 1. 0 for the warm-up and cool-down. */
    val round: Int = 0,
)

/** The steps of a plan session, read from the sentence the plan shows. */
data class Workout(
    val steps: List<WorkoutStep>,
    /** Number of repeats, or 0 when it goes on until [untilM]. */
    val rounds: Int,
    /** Run-walk for a distance: keep alternating until you have covered this much. */
    val untilM: Double? = null,
    val runWalk: Boolean = false,
) {
    /** How long each step takes at your usual pace. */
    fun stepMs(s: WorkoutStep, secPerM: Double): Double = s.ms?.toDouble() ?: ((s.meters ?: 0.0) * secPerM * 1000)

    fun totalM(secPerM: Double): Double = untilM ?: steps.sumOf { it.meters ?: ((it.ms ?: 0L) / 1000.0 / secPerM) }

    fun totalMinutes(secPerM: Double): Double = steps.sumOf { stepMs(it, secPerM) } / 60_000

    /** One more run and walk, for when you are slower than the plan guessed. */
    fun plusRound(): Workout {
        val next = (steps.lastOrNull()?.round ?: 0) + 1
        return copy(steps = steps + steps.take(2).map { it.copy(round = next) })
    }

    companion object {
        private const val WARM_MS = 5 * 60_000L
        private const val DOWNHILL_MS = 90_000L

        private val RUN_WALK = Regex("""Run (\d+) min, walk (\d+) min, and repeat""")
        private val RUN_WALK_REPS = Regex("""Run (\d+) min strong, walk (\d+) min\. Repeat (\d+) times""")
        private val TEMPO = Regex("""(\d+) min easy, (\d+) min comfortably hard, (\d+) min easy""")
        private val REPEATS = Regex("""(\d+) × (\d+) (m|min|s) (\w+)( uphill)?(?:(?: with|,) (\d+) (m|min|s) easy)?""")

        /**
         * Reads the session text. Null when it has no steps to guide, like an easy run.
         * @param distanceM set when the plan counts distance, so a run-walk lasts that far; otherwise it lasts [minutes].
         */
        fun parse(detail: String, distanceM: Double?, minutes: Int): Workout? {
            RUN_WALK_REPS.find(detail)?.let { m ->
                val (run, walk, reps) = m.ints(1, 2, 3) ?: return null
                return repeats(reps, WorkoutStep("Run", true, ms = run * 60_000L), WorkoutStep("Walk", false, ms = walk * 60_000L), warm = null, cool = "Walk")
                    .copy(runWalk = true)
            }
            RUN_WALK.find(detail)?.let { m ->
                val (run, walk) = m.ints(1, 2) ?: return null
                if (minutes <= 0) return null
                val rounds = ceil(minutes.toDouble() / (run + walk)).toInt()
                val all = (1..rounds).flatMap { r ->
                    listOf(WorkoutStep("Run", true, ms = run * 60_000L, round = r), WorkoutStep("Walk", false, ms = walk * 60_000L, round = r))
                }
                if (distanceM != null) return Workout(all, 0, untilM = distanceM, runWalk = true)
                // For a time, the last round is cut short so it ends exactly when the session does.
                var left = minutes * 60_000L
                val steps = all.mapNotNull { s ->
                    val ms = minOf(s.ms!!, left)
                    left -= ms
                    if (ms > 0) s.copy(ms = ms) else null
                }
                return Workout(steps, rounds, runWalk = true)
            }
            TEMPO.find(detail)?.let { m ->
                val (before, hard, after) = m.ints(1, 2, 3) ?: return null
                return Workout(
                    listOf(
                        WorkoutStep("Warm up", false, ms = before * 60_000L),
                        WorkoutStep("Hard", true, ms = hard * 60_000L, round = 1),
                        WorkoutStep("Cool down", false, ms = after * 60_000L),
                    ),
                    1,
                )
            }
            REPEATS.find(detail)?.let { m ->
                val (reps, amount) = m.ints(1, 2) ?: return null
                val uphill = m.groupValues[5].isNotEmpty()
                val name = if (uphill) "Uphill" else m.groupValues[4].replaceFirstChar { it.uppercase() }
                val easy = m.groupValues[6].toIntOrNull()?.takeIf { it > 0 }?.let { step("Easy", false, it, m.groupValues[7]) }
                    ?: if (uphill) WorkoutStep("Back down", false, ms = DOWNHILL_MS) else return null
                return repeats(reps, step(name, true, amount, m.groupValues[3]), easy, warm = "Warm up", cool = "Cool down")
            }
            return null
        }

        /** The last easy part is left out: the cool-down follows straight on. */
        private fun repeats(reps: Int, hard: WorkoutStep, easy: WorkoutStep, warm: String?, cool: String) = Workout(
            buildList {
                if (warm != null) add(WorkoutStep(warm, false, ms = WARM_MS))
                for (r in 1..reps) {
                    add(hard.copy(round = r))
                    if (r < reps) add(easy.copy(round = r))
                }
                add(WorkoutStep(cool, false, ms = WARM_MS))
            },
            reps,
        )

        private fun step(name: String, hard: Boolean, n: Int, unit: String) = when (unit) {
            "m" -> WorkoutStep(name, hard, meters = n.toDouble())
            "min" -> WorkoutStep(name, hard, ms = n * 60_000L)
            else -> WorkoutStep(name, hard, ms = n * 1_000L)
        }

        /** The numbers of these groups, or null if any is not a sensible amount. */
        private fun MatchResult.ints(vararg groups: Int): List<Int>? =
            groups.map { groupValues[it].toIntOrNull() ?: 0 }.takeIf { all -> all.all { it in 1..5_000 } }
    }
}

/** Where you are in a [workout]. Distance and time are those of the recording, so pausing it pauses the workout. */
data class WorkoutProgress(
    val workout: Workout,
    val index: Int = 0,
    private val startM: Double = 0.0,
    private val startMs: Long = 0L,
) {
    /** The current step, or null once the workout is done. */
    val step: WorkoutStep? get() = workout.steps.getOrNull(index)
    val next: WorkoutStep? get() = workout.steps.getOrNull(index + 1) ?: workout.steps.first().takeIf { workout.untilM != null }

    fun leftM(distanceM: Double): Double? = step?.meters?.let { (it - (distanceM - startM)).coerceIn(0.0, it) }

    fun leftMs(elapsedMs: Long): Long? = step?.ms?.let { (it - (elapsedMs - startMs)).coerceIn(0L, it) }

    /** How much of the current step is behind you, 0 to 1. */
    fun fraction(distanceM: Double, elapsedMs: Long): Double {
        val s = step ?: return 1.0
        return 1.0 - (if (s.meters != null) leftM(distanceM)!! / s.meters else leftMs(elapsedMs)!!.toDouble() / s.ms!!)
    }

    /** Moves on past every finished step. A late call catches up without losing time or distance. */
    fun update(distanceM: Double, elapsedMs: Long): WorkoutProgress {
        var p = this
        while (true) {
            val s = p.step ?: return p
            if (workout.untilM != null && distanceM >= workout.untilM) return p.copy(index = p.workout.steps.size)
            p = when {
                s.meters != null && distanceM - p.startM >= s.meters -> p.moveTo(p.startM + s.meters, elapsedMs)
                s.ms != null && elapsedMs - p.startMs >= s.ms -> p.moveTo(distanceM, p.startMs + s.ms)
                else -> return p
            }
        }
    }

    fun skip(distanceM: Double, elapsedMs: Long): WorkoutProgress = if (step == null) this else moveTo(distanceM, elapsedMs)

    private fun moveTo(m: Double, ms: Long): WorkoutProgress {
        val more = index + 1 >= workout.steps.size && workout.untilM != null
        return WorkoutProgress(if (more) workout.plusRound() else workout, index + 1, m, ms)
    }
}

/** Today's plan session: what it asks for, and the steps to guide you through when it has any. */
data class SessionTarget(
    val title: String,
    val distanceM: Double?,
    val minutes: Int?,
    val workout: Workout? = null,
    /** The pace the plan expects, to guess how long steps take. */
    val secPerM: Double = 0.36,
) {
    /** What to show before you start. Short interval days can add up to more than the plan's number. */
    val shownDistanceM: Double? get() = distanceM?.let { max(it, workout?.totalM(secPerM) ?: 0.0) }
    val shownMinutes: Int? get() = minutes?.let { max(it, workout?.totalMinutes(secPerM)?.let { m -> ceil(m - 0.01).toInt() } ?: 0) }

    /** True once the planned distance or moving time has been met. */
    fun reached(doneM: Double, movingMs: Long): Boolean = when {
        distanceM != null && distanceM > 0 -> doneM >= distanceM
        minutes != null && minutes > 0 -> movingMs / 60_000.0 >= minutes
        else -> false
    }

    /** What is left of the plan's own target, like "1.6 km" or "4 min". Null when it is met, or as good as. */
    fun leftText(doneM: Double, movingMs: Long): String? = when {
        distanceM != null -> (distanceM - doneM).takeIf { it >= 100 }?.let { "${Format.dist1(it)} ${Format.distUnit}" }
        minutes != null -> (minutes - movingMs / 60_000.0).takeIf { it >= 1 }?.let { "${it.roundToInt()} min" }
        else -> null
    }

    companion object {
        fun of(title: String, detail: String, distanceM: Double, minutes: Int, type: TargetType): SessionTarget {
            val byDistance = distanceM.takeIf { type == TargetType.DISTANCE }
            val pace = if (distanceM > 0 && minutes > 0) minutes * 60 / distanceM else 0.36
            return SessionTarget(title, byDistance, minutes.takeIf { type == TargetType.TIME }, Workout.parse(detail, byDistance, minutes), pace)
        }
    }
}
