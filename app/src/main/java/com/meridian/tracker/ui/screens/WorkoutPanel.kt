package com.meridian.tracker.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.meridian.tracker.tracking.SessionTarget
import com.meridian.tracker.tracking.TrackingManager
import com.meridian.tracker.tracking.TrackingState
import com.meridian.tracker.tracking.WorkoutProgress
import com.meridian.tracker.ui.Format
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.pineHill
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType

private val CardShape = RoundedCornerShape(28.dp)

/** The current step of a guided workout: orange to push, green to ease off, quiet while paused. */
@Composable
internal fun StepCard(p: WorkoutProgress, target: SessionTarget?, state: TrackingState, now: Long, paused: Boolean, locked: Boolean) {
    val step = p.step
    val ink = if (paused) MColors.Text else Color.White
    val base = Modifier.fillMaxWidth()
    Column(
        when {
            paused -> base.clip(CardShape).background(MColors.Surface2)
            step?.hard == true -> base.clip(CardShape).background(MColors.Push)
            else -> base.pineHill(CardShape, seed = 2)
        }.padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 12.dp),
    ) {
        val strong = MType.Body.copy(color = ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Row(Modifier.fillMaxWidth().padding(end = 8.dp)) {
            Text(
                step?.name ?: "Workout done",
                style = MType.Title.copy(color = ink, fontSize = 27.sp, lineHeight = 32.sp),
                // Screen readers hear each change without hearing the countdown.
                modifier = Modifier.weight(1f).alignByBaseline().semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text(roundLabel(p), style = strong, modifier = Modifier.alignByBaseline())
        }
        if (step == null) {
            Spacer(Modifier.height(4.dp))
            Text(
                target?.leftText(state.distanceM, state.movingMs)?.let { "$it to go to reach today's target." } ?: "Finish whenever you're ready.",
                style = strong,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            return@Column
        }
        val left = Format.stepLeft(p, state.distanceM, state.elapsedMs(now))
        // The number is already huge, so it keeps its size when the phone's text is set larger.
        val big = with(LocalDensity.current) { 82.dp.toSp() }
        Row {
            Text(
                left.removeSuffix(" m"),
                style = MType.Figure.copy(color = ink, fontSize = big, lineHeight = big, letterSpacing = (-0.07).em),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                if (step.meters != null) "m left" else "left",
                style = MType.Heading.copy(color = ink, fontSize = 21.sp),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(start = 12.dp).alignByBaseline(),
            )
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                p.next?.let { "Next: ${it.name.lowercase()}, ${Format.stepAmount(it)}" } ?: "Last step",
                style = strong,
                modifier = Modifier.weight(1f),
            )
            if (!locked) {
                Row(
                    Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(if (paused) MColors.Surface else Color.Black.copy(alpha = 0.24f))
                        .clickable(role = Role.Button, onClickLabel = "Skip to the next step", onClick = TrackingManager::skipStep)
                        .padding(start = 14.dp, end = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(MIcons.Skip, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Skip", style = strong)
                }
            }
        }
    }
}

private fun roundLabel(p: WorkoutProgress): String {
    val s = p.step ?: return ""
    val w = p.workout
    return when {
        s.round == 0 || w.rounds == 1 -> ""
        w.rounds == 0 -> "Round ${s.round}"
        w.runWalk -> "Round ${s.round} of ${w.rounds}"
        s.hard -> "${s.round} of ${w.rounds}"
        else -> "${s.round} of ${w.rounds} ${w.steps.first { it.hard }.name.lowercase()} done"
    }
}

/** The whole workout. Each block is as wide as the time it takes; hard ones stand taller, so it reads without colour. */
@Composable
internal fun WorkoutStrip(p: WorkoutProgress, secPerM: Double, state: TrackingState, now: Long) {
    val steps = p.workout.steps
    val fraction = p.fraction(state.distanceM, state.elapsedMs(now)).toFloat()
    val label = if (p.step == null) "All ${steps.size} steps done" else "Step ${p.index + 1} of ${steps.size}"
    Canvas(Modifier.fillMaxWidth().height(30.dp).semantics { contentDescription = label }) {
        val gap = (if (steps.size > 40) 1.dp else 3.dp).toPx()
        val total = steps.sumOf { p.workout.stepMs(it, secPerM) }.toFloat()
        val scale = (size.width - gap * (steps.size - 1)) / total
        val base = 26.dp.toPx()
        var x = 0f
        steps.forEachIndexed { i, s ->
            val w = p.workout.stepMs(s, secPerM).toFloat() * scale
            val h = (if (s.hard) 22.dp else 11.dp).toPx()
            val done = if (s.hard) MColors.palette.route else MColors.Chart
            val ahead = if (s.hard) MColors.palette.route.copy(alpha = 0.36f) else MColors.Bar
            fun block(width: Float, color: Color) =
                drawRoundRect(color, Offset(x, base - h), Size(width, h), CornerRadius(minOf(3.dp.toPx(), width / 2)))
            if (i < p.index) block(w, done) else block(w, ahead)
            if (i == p.index) {
                val at = w * fraction
                if (at > 1f) block(at, done)
                drawLine(MColors.Text, Offset(x + at, 1.dp.toPx()), Offset(x + at, 29.dp.toPx()), 2.5.dp.toPx(), StrokeCap.Round)
            }
            x += w + gap
        }
    }
}
