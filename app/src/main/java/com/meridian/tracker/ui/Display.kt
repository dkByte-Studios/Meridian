package com.meridian.tracker.ui

import com.meridian.tracker.data.BestKind
import com.meridian.tracker.data.BestResult
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Value and unit for a personal best, e.g. "26:12" or "12.40" + Format.distUnit. */
fun BestResult.display(): Pair<String, String?> = when (spec.kind) {
    BestKind.EFFORT, BestKind.DURATION -> Format.duration(value.toLong()) to null
    BestKind.DISTANCE -> Format.km(value) to Format.distUnit
    BestKind.CLIMB -> Format.meters(value) to "m"
}

/** "Your fastest 5K: 28:22" */
fun BestResult.headline(): String {
    val (value, unit) = display()
    return "Your ${spec.title.replaceFirstChar { it.lowercase() }}: $value${unit?.let { " $it" } ?: ""}"
}

/** "31 seconds quicker than before" */
fun BestResult.improvement(): String {
    val before = previous ?: return "Your first one"
    val by = abs(value - before)
    fun time() = (by / 1000).roundToInt().let { s -> if (s < 60) "$s ${if (s == 1) "second" else "seconds"}" else Format.duration(s * 1000L) }
    return when (spec.kind) {
        BestKind.EFFORT -> "${time()} quicker than before"
        BestKind.DURATION -> "${time()} longer than before"
        BestKind.DISTANCE -> "${Format.km(by)} ${Format.distUnit} further than before"
        BestKind.CLIMB -> "${Format.meters(by)} m more than before"
    }
}

private val shortDate: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

fun shortDateLabel(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(shortDate)
