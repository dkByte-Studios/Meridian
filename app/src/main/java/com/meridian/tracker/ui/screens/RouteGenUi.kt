package com.meridian.tracker.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meridian.tracker.data.PlanResult
import com.meridian.tracker.data.RouteGen
import com.meridian.tracker.data.RouteGenService
import com.meridian.tracker.data.RouteIdea
import com.meridian.tracker.data.RouteProfile
import com.meridian.tracker.data.RouteRequest
import com.meridian.tracker.data.RouteShape
import com.meridian.tracker.ui.Format
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.Segmented
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** One planned route: its points, a name, the real distance and whether it landed within 10% of the target. */
class GeneratedRoute(val points: List<Pair<Double, Double>>, val name: String, val distanceM: Double, val onTarget: Boolean)

/** What you asked the planner for, and what it found. Nothing is sent until [plan] is called. */
internal class RoutePlanner(private val context: Context, private val scope: CoroutineScope, start: RouteIdea) {
    var ask by mutableStateOf(start)
    var choices by mutableStateOf<List<GeneratedRoute>>(emptyList())
        private set
    var busy by mutableStateOf(false)
        private set
    var found by mutableIntStateOf(0)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    private var answered by mutableStateOf<RouteIdea?>(null)
    private var job: Job? = null
    // Bumped by every plan and every cancel, so a late location fix or a cancelled run can't act.
    private var attempt = 0

    /** Whether [choices] are for what's asked now. */
    val upToDate: Boolean get() = answered == ask

    fun forget() {
        choices = emptyList()
        answered = null
    }

    fun cancel() {
        attempt++
        job?.cancel()
        busy = false
    }

    fun plan(onRoutes: () -> Unit) {
        val asked = ask
        busy = true
        found = 0
        message = null
        val mine = ++attempt
        currentLocation(context) { loc ->
            if (mine != attempt) return@currentLocation
            if (loc == null) {
                busy = false
                message = "Couldn't get your location. Try again outside."
                return@currentLocation
            }
            job = scope.launch {
                try {
                    val request = RouteRequest(loc.latitude, loc.longitude, asked.distanceM, asked.shape, asked.profile, bearingDeg = (0 until 360).random().toDouble())
                    val result = RouteGenService.planChoices(request) { found = it }
                    if (result.choices.isNotEmpty()) {
                        val name = "${asked.distanceText(Format.unitMeters)} ${Format.distUnit} ${asked.shape.label.lowercase()}"
                        choices = result.choices.map {
                            GeneratedRoute(it.points, name, it.distanceM, abs(it.distanceM - asked.distanceM) <= asked.distanceM * RouteGen.TOLERANCE)
                        }
                        answered = asked
                        onRoutes()
                    } else {
                        message = when (result.failure) {
                            PlanResult.Offline -> "Couldn't reach the routing service. Check your connection and try again."
                            PlanResult.Invalid -> "That request doesn't look right. Check the distance."
                            else -> "No path found from here. Try another distance, or start somewhere with more roads or paths."
                        }
                    }
                } finally {
                    if (mine == attempt) {
                        busy = false
                        job = null
                    }
                }
            }
        }
    }

    /** What to tell you right now, and whether it needs care. Null when the routes speak for themselves. */
    fun summary(): Pair<String, Boolean>? {
        val best = choices.firstOrNull()
        return when {
            busy && found > 0 -> "Found $found of ${RouteGen.WANTED_CHOICES} routes. This takes a few seconds." to false
            busy -> "Finding your location and planning." to false
            message != null -> message!! to true
            best == null || !upToDate -> null
            !best.onTarget -> "${Format.km(best.distanceM)} ${Format.distUnit} is the closest I could find from here." to true
            choices.size == 1 -> "${Format.km(best.distanceM)} ${Format.distUnit}. Only one route fit this area." to false
            else -> null
        }
    }
}

@Composable
internal fun rememberRoutePlanner(idea: RouteIdea?): RoutePlanner {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember { RoutePlanner(context, scope, idea ?: RouteIdea(5 * Format.unitMeters, RouteProfile.FOOT, RouteShape.LOOP)) }
}

/** The next round distance from [meters]: by halves while it's short, by fives when it's long. */
internal fun nextDistance(meters: Double, up: Boolean, unit: Double, range: ClosedFloatingPointRange<Double>): Double {
    val v = meters / unit
    val step = when {
        v < 10 || (!up && v <= 10) -> 0.5
        v < 30 || (!up && v <= 30) -> 1.0
        else -> 5.0
    }
    return (nextStep(v, step, up) * unit).coerceIn(range)
}

/** The next multiple of [step] above or below [v]. */
internal fun nextStep(v: Double, step: Double, up: Boolean): Double =
    if (up) floor(v / step + 1e-6) * step + step else ceil(v / step - 1e-6) * step - step

/** How far, what shape, and on foot or by bike. */
@Composable
internal fun RoutePlannerControls(planner: RoutePlanner) {
    val ask = planner.ask
    val range = RouteGen.distanceRange(ask.profile)
    var typing by rememberSaveable { mutableStateOf(false) }
    fun set(next: RouteIdea) { if (!planner.busy) planner.ask = next }

    Stepper(
        Format.dist1(ask.distanceM), Format.distUnit,
        onLess = { set(ask.copy(distanceM = nextDistance(ask.distanceM, false, Format.unitMeters, range))) },
        onMore = { set(ask.copy(distanceM = nextDistance(ask.distanceM, true, Format.unitMeters, range))) },
        less = "Shorter", more = "Longer",
        onType = { typing = true },
    )
    Spacer(Modifier.height(12.dp))
    Segmented(RouteShape.entries.map { it.label }, ask.shape.ordinal, { set(ask.copy(shape = RouteShape.entries[it])) }, Modifier.fillMaxWidth())
    Spacer(Modifier.height(10.dp))
    Segmented(
        RouteProfile.entries.map { it.label }, ask.profile.ordinal,
        {
            val profile = RouteProfile.entries[it]
            set(ask.copy(profile = profile, distanceM = ask.distanceM.coerceIn(RouteGen.distanceRange(profile))))
        },
        Modifier.fillMaxWidth(),
    )
    if (typing) NumberDialog(
        "How far?", "Distance", ask.distanceText(Format.unitMeters), Format.distUnit,
        check = { v -> if (v * Format.unitMeters in range) null else "Enter a distance from ${Format.km(range.start)} to ${Format.km(range.endInclusive)} ${Format.distUnit}." },
        onSet = { set(ask.copy(distanceM = it * Format.unitMeters)); typing = false },
        onDismiss = { typing = false },
    )
}

/** Types an exact number. [check] says what's wrong with it, or null. */
@Composable
internal fun NumberDialog(title: String, label: String, initial: String, unit: String, check: (Double) -> String?, onSet: (Double) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val value = text.replace(',', '.').toDoubleOrNull()
    val problem = if (value == null) null else check(value)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MColors.Surface2,
        title = { Text(title, style = MType.Heading) },
        text = {
            Column {
                LabeledField(label, text, { v -> if (v.length <= 7 && v.all { it.isDigit() || it == '.' || it == ',' }) text = v }, number = true, unit = unit)
                if (problem != null) {
                    Spacer(Modifier.height(8.dp))
                    PlanNote(problem, warn = true)
                }
            }
        },
        confirmButton = {
            val ok = value != null && problem == null
            TextButton(enabled = ok, onClick = { value?.let(onSet) }) { Text("Set", style = MType.Button.copy(color = if (ok) MColors.Accent else MColors.Faint)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", style = MType.Button.copy(color = MColors.Text)) } },
    )
}

/** Says plainly what leaves the phone, before anything does. */
@Composable
internal fun LocationNotice() {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 12.dp)) {
        Icon(MIcons.Pin, contentDescription = null, tint = MColors.Muted, modifier = Modifier.padding(end = 8.dp).size(20.dp))
        Text(
            "To find paths, Meridian sends your location and the route shape to a free OpenStreetMap service " +
                "(routing.openstreetmap.de). Nothing else is sent, and routes are saved only on this phone.",
            style = MType.Small.copy(fontSize = 13.sp, lineHeight = 18.sp),
        )
    }
}
