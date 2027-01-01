package com.meridian.tracker.ui

import com.meridian.tracker.tracking.WorkoutProgress
import com.meridian.tracker.tracking.WorkoutStep
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Number formatting shared by the UI, share images and the notification. Pure Kotlin.
 * Distances, paces and speeds follow the km / miles setting ([imperial]).
 */
object Format {

    private const val DASH_PACE = "–:––"
    private const val METERS_PER_MILE = 1609.344

    /** Set from Settings. false = kilometres, true = miles. */
    @Volatile
    var imperial: Boolean = false

    val distUnit: String get() = if (imperial) "mi" else "km"
    val paceUnit: String get() = if (imperial) "/mi" else "/km"
    val speedUnit: String get() = if (imperial) "mph" else "km/h"
    val distWord: String get() = if (imperial) "miles" else "kilometres"
    /** Metres in one display unit (1000 or 1609.344). */
    val unitMeters: Double get() = if (imperial) METERS_PER_MILE else 1000.0

    /** Distance in the chosen unit: 4271.3 m -> "4.27" (km) or "2.65" (mi). */
    fun km(meters: Double): String =
        String.format(Locale.US, "%.2f", meters / (if (imperial) METERS_PER_MILE else 1000.0))

    /** Same, with one decimal: "4.3". */
    fun dist1(meters: Double): String =
        String.format(Locale.US, "%.1f", meters / (if (imperial) METERS_PER_MILE else 1000.0))

    /** Long totals, with no decimals: "842", "1,284". */
    fun whole(meters: Double): String = count((meters / unitMeters).roundToInt())

    /** 1458000 ms -> "24:18", 4980000 -> "1:23:00" */
    fun duration(ms: Long): String {
        val total = (ms / 1000L).coerceAtLeast(0L)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%d:%02d", m, s)
        }
    }

    /** Seconds per km -> "5:41" per km, or per mile when [imperial]. */
    fun pace(secPerKm: Double?): String {
        if (secPerKm == null || secPerKm.isNaN() || secPerKm <= 0.0) return DASH_PACE
        val perUnit = if (imperial) secPerKm * METERS_PER_MILE / 1000.0 else secPerKm
        if (perUnit > 99 * 60) return DASH_PACE
        val rounded = perUnit.roundToLong()
        return String.format(Locale.US, "%d:%02d", rounded / 60, rounded % 60)
    }

    /** Speed in m/s -> pace "m:ss" per km (or mile). */
    fun paceFromSpeed(speed: Double): String =
        if (speed < 0.3) DASH_PACE else pace(1000.0 / speed)

    /** Speed in m/s -> "23.4" in km/h (or mph). */
    fun speedKmh(speed: Double): String =
        String.format(Locale.US, "%.1f", if (imperial) speed * 3600.0 / METERS_PER_MILE else speed * 3.6)

    /** A step's length: "400 m", "3 min", "90 s". */
    fun stepAmount(s: WorkoutStep): String {
        val sec = (s.ms ?: 0L) / 1000
        return if (s.meters != null) "${meters(s.meters)} m" else if (sec % 60 == 0L) "${sec / 60} min" else "$sec s"
    }

    /** What is left of the current step: "260 m" in steps of ten, or "0:42". */
    fun stepLeft(p: WorkoutProgress, distanceM: Double, elapsedMs: Long): String =
        p.leftM(distanceM)?.let { "${(ceil(it / 10) * 10).toInt().coerceAtLeast(10)} m" } ?: duration((p.leftMs(elapsedMs) ?: 0L) + 999)

    /** 12345 -> "12,345". */
    fun count(n: Int): String = String.format(Locale.US, "%,d", n)

    /** Metres -> "38" (elevation always in metres). */
    fun meters(m: Double): String = String.format(Locale.US, "%.0f", m)
}
