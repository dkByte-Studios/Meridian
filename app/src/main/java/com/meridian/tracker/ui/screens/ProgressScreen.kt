package com.meridian.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meridian.tracker.data.ActivityStore
import com.meridian.tracker.data.Badges
import com.meridian.tracker.data.EarnedBadge
import com.meridian.tracker.data.Effort
import com.meridian.tracker.data.ExtrasStore
import com.meridian.tracker.data.Fitness
import com.meridian.tracker.data.FitnessDay
import com.meridian.tracker.data.Goal
import com.meridian.tracker.data.GoalMetric
import com.meridian.tracker.data.Goals
import com.meridian.tracker.data.Prediction
import com.meridian.tracker.data.RacePredictor
import com.meridian.tracker.ui.components.FitnessChart
import com.meridian.tracker.ui.components.LoadBars
import com.meridian.tracker.data.BestResult
import com.meridian.tracker.data.Period
import com.meridian.tracker.data.PeriodSummary
import com.meridian.tracker.data.Stats
import com.meridian.tracker.tracking.Sport
import com.meridian.tracker.ui.Format
import com.meridian.tracker.ui.components.CircleIconButton
import com.meridian.tracker.ui.components.HorizontalHairline
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.PeriodBars
import com.meridian.tracker.ui.components.Segmented
import com.meridian.tracker.ui.components.SectionCard
import com.meridian.tracker.ui.components.SportFilterRow
import com.meridian.tracker.ui.components.StatCell
import com.meridian.tracker.ui.components.VerticalHairline
import com.meridian.tracker.ui.display
import com.meridian.tracker.ui.shortDateLabel
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.meridian.tracker.data.ActivityRecord
import com.meridian.tracker.data.Calories
import com.meridian.tracker.data.Prefs
import com.meridian.tracker.data.Coach
import com.meridian.tracker.ui.components.Ring
import com.meridian.tracker.ui.components.pineHill
import com.meridian.tracker.ui.components.tightDot
import java.time.ZoneId
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(
    onOpenActivity: (String) -> Unit,
    onOpenReview: (Period, LocalDate) -> Unit,
    onOpenBadges: () -> Unit,
    onOpenHeatmap: () -> Unit,
) {
    val all by ActivityStore.activities.collectAsStateWithLifecycle()
    val today = LocalDate.now()

    var period by rememberSaveable { mutableStateOf(Period.WEEK) }
    var startDay by rememberSaveable { mutableLongStateOf(Stats.periodStart(Period.WEEK, today).toEpochDay()) }
    var filterName by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedBar by remember(period, startDay, filterName) { mutableStateOf<Int?>(null) }

    val start = LocalDate.ofEpochDay(startDay)
    val filter = filterName?.let { runCatching { Sport.valueOf(it) }.getOrNull() }
    val records = remember(all, filter) { if (filter == null) all else all.filter { it.sport == filter } }
    val summary = remember(records, period, startDay) { Stats.summarize(records, period, start) }
    val nextStart = Stats.shift(period, start, 1)
    val canGoNext = !nextStart.isAfter(today)

    val todayIndex = if (!today.isBefore(start) && today.isBefore(summary.endExclusive)) {
        when (period) {
            Period.YEAR -> today.monthValue - 1
            else -> (today.toEpochDay() - start.toEpochDay()).toInt()
        }
    } else {
        null
    }

    // Personal bests take a moment for long histories, so work them out off the main thread.
    val bests by produceState(initialValue = emptyList<Pair<Sport, List<BestResult>>>(), all, filter) {
        value = withContext(Dispatchers.Default) {
            (filter?.let { listOf(it) } ?: Sport.entries)
                .map { it to Stats.personalBests(all, it) }
                .filter { it.second.isNotEmpty() }
        }
    }
    val goals by ExtrasStore.goals.collectAsStateWithLifecycle()
    val planDone by ExtrasStore.planCompletedMs.collectAsStateWithLifecycle()
    val restDays by ExtrasStore.restDays.collectAsStateWithLifecycle()
    var addingGoal by remember { mutableStateOf(false) }

    // Training insights are heavier to work out, so they're computed off the main thread.
    val insights by produceState<Insights?>(initialValue = null, all, filter, planDone, restDays) {
        value = withContext(Dispatchers.Default) {
            val thresholds = Effort.thresholds(all)
            val fitnessDays = Fitness.series(records, today, thresholds = thresholds)
            val predictSport = if (filter?.isWalking == true) Sport.WALK else Sport.RUN
            Insights(
                fitness = fitnessDays.takeLast(90),
                weekly = Fitness.weeklyLoads(fitnessDays, today, 8),
                predictions = RacePredictor.predict(all, predictSport, today),
                predictSport = predictSport,
                badges = Badges.earned(all, planCompletedMs = planDone, rest = restDays),
                // The coach looks at all sports, whatever the filter, since rest is rest.
                coachDays = if (filter == null) fitnessDays else Fitness.series(all, today, thresholds = thresholds),
                thresholds = thresholds,
            )
        }
    }
    val body by Prefs.body.collectAsStateWithLifecycle()
    // Reads every heart rate sample of the period, so not on the main thread.
    val kcal by produceState(0, records, summary, body) {
        value = withContext(Dispatchers.Default) {
            Calories.total(Stats.inRange(records, summary.start, summary.endExclusive, ZoneId.systemDefault()), body)
        }
    }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MColors.Bg)
            .statusBarsPadding(),
    ) {
        Text("Progress", style = MType.Title.copy(fontSize = 30.sp, lineHeight = 34.sp), modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 12.dp))
        Segmented(listOf("Overview", "Fitness", "Records"), tab, onSelect = { tab = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))

        // Each tab starts at its own top.
        key(tab) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
            ) {
                val filterRow: @Composable () -> Unit = {
                    SportFilterRow(filter, onSelect = { filterName = it?.name })
                }
                when (tab) {
                    0 -> {
                        StreakCard(all, restDays, today)
                        Spacer(Modifier.height(18.dp))
                        PeriodPanel(
                            summary = summary,
                            current = todayIndex != null,
                            selectedBar = selectedBar,
                            onSelectBar = { selectedBar = it },
                            highlight = todayIndex,
                            onPeriod = { p ->
                                period = p
                                startDay = Stats.periodStart(p, today).toEpochDay()
                            },
                            onPrevious = { startDay = Stats.shift(period, start, -1).toEpochDay() },
                            onNext = if (canGoNext) ({ startDay = nextStart.toEpochDay() }) else null,
                        )
                        Spacer(Modifier.height(6.dp))
                        filterRow()
                        Spacer(Modifier.height(14.dp))
                        SectionCard(Modifier.fillMaxWidth()) {
                            Column {
                                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(20.dp)) {
                                    StatCell("Activities", "${summary.count}", null, Modifier.weight(1f))
                                    VerticalHairline(Modifier.padding(horizontal = 14.dp))
                                    StatCell("Moving time", Format.duration(summary.movingMs), null, Modifier.weight(1f))
                                }
                                HorizontalHairline()
                                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(20.dp)) {
                                    StatCell("Climb", Format.meters(summary.elevationM), "m", Modifier.weight(1f))
                                    VerticalHairline(Modifier.padding(horizontal = 14.dp))
                                    StatCell("Active days", "${summary.activeDays}", null, Modifier.weight(1f))
                                }
                                if (kcal > 0) {
                                    HorizontalHairline()
                                    StatCell("Calories, estimated", Format.count(kcal), "kcal", Modifier.padding(20.dp))
                                }
                            }
                        }


                        SectionTitle("Goals")
                        GoalsGrid(goals, all, onAdd = { addingGoal = true }, onDelete = { ExtrasStore.deleteGoal(it) })
                        Spacer(Modifier.height(16.dp))
                        NextBadge(all, onOpenBadges)

                        SectionTitle("Reviews")
                        val reviewMonth = when (period) {
                            Period.MONTH -> start
                            Period.WEEK -> Stats.periodStart(Period.MONTH, start)
                            // A past year opens its December; this year opens the current month.
                            Period.YEAR -> if (start.year == today.year) Stats.periodStart(Period.MONTH, today) else start.plusMonths(11)
                        }
                        val reviewYear = if (period == Period.YEAR) start else Stats.periodStart(Period.YEAR, start)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ReviewCard(
                                eyebrow = "Month in review",
                                title = reviewMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                                subtitle = "${reviewMonth.year}",
                                filled = false,
                                onClick = { onOpenReview(Period.MONTH, reviewMonth) },
                                modifier = Modifier.weight(1f),
                            )
                            ReviewCard(
                                eyebrow = "Year in review",
                                title = "${reviewYear.year}",
                                subtitle = "Your year in motion",
                                filled = true,
                                onClick = { onOpenReview(Period.YEAR, reviewYear) },
                                modifier = Modifier.weight(1f),
                            )
                        }

                    }

                    1 -> {
                        filterRow()
                        val ins = insights
                        if (ins == null) Text("Working out your fitness.", style = MType.Small, modifier = Modifier.padding(start = 8.dp, top = 20.dp))
                        else {
                            val gear by ExtrasStore.gear.collectAsStateWithLifecycle()
                            val coachSection: @Composable (Insights) -> Unit = {
                                SectionTitle("Coach")
                                CoachCard(all, it.coachDays, it.weekly, gear, it.thresholds)
                            }
                            if (ins.fitness.size >= 2) {
                                SectionTitle("Fitness and freshness")
                                SectionCard(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(20.dp)) {
                                        val form = ins.fitness.last().form
                                        Row(verticalAlignment = Alignment.Bottom) {
                                            Text(Fitness.formLabel(form), style = MType.Title)
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                "Form ${if (form >= 0) "+" else ""}${form.roundToInt()}",
                                                style = MType.Small.copy(color = MColors.Accent),
                                                modifier = Modifier.padding(bottom = 6.dp),
                                            )
                                        }
                                        Text(
                                            when (Fitness.formLabel(form)) {
                                                "Fresh" -> "Well rested. A good time for a hard session or an event."
                                                "Neutral" -> "Balanced. Training and recovery are in step."
                                                "Building" -> "You're training hard, so fitness is building. Keep easy days easy."
                                                else -> "Lots of load lately. A couple of easy or rest days will pay off."
                                            },
                                            style = MType.Body.copy(fontSize = MType.Body.fontSize * 0.9f),
                                        )
                                        Spacer(Modifier.height(18.dp))
                                        FitnessChart(ins.fitness)
                                    }
                                }
                                coachSection(ins)
                                SectionTitle("Weekly effort")
                                SectionCard(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(20.dp)) {
                                        val range = Fitness.targetRange(ins.weekly)
                                        val thisWeek = ins.weekly.lastOrNull()?.second ?: 0.0
                                        Row(verticalAlignment = Alignment.Bottom) {
                                            Text("${thisWeek.roundToInt()}", style = MType.Figure.copy(fontSize = 28.sp, lineHeight = 34.sp, color = MColors.Ember))
                                            Spacer(Modifier.width(6.dp))
                                            Text("relative effort this week", style = MType.Unit, modifier = Modifier.padding(bottom = 4.dp))
                                        }
                                        if (range != null) {
                                            Text(
                                                "Suggested range ${range.start.roundToInt()}–${range.endInclusive.roundToInt()}, based on your last 3 weeks. " +
                                                    when {
                                                        thisWeek < range.start -> "Room for more."
                                                        thisWeek > range.endInclusive -> "Above your usual: go easy."
                                                        else -> "Right on track."
                                                    },
                                                style = MType.Body.copy(fontSize = MType.Body.fontSize * 0.9f),
                                            )
                                        }
                                        Spacer(Modifier.height(16.dp))
                                        LoadBars(ins.weekly, range)
                                    }
                                }
                            } else {
                                // New users, or too little history for the chart: the coach still has a welcome.
                                coachSection(ins)
                            }

                            SectionTitle("Race predictor, ${ins.predictSport.label.lowercase()}")
                            SectionCard(Modifier.fillMaxWidth()) {
                                if (ins.predictions.isEmpty()) {
                                    Text(
                                        "Do a ${ins.predictSport.label.lowercase()} of 1 ${Format.distUnit} or more in the last 4 months and your predicted times appear here.",
                                        style = MType.Body,
                                        modifier = Modifier.padding(20.dp),
                                    )
                                } else {
                                    Column {
                                        ins.predictions.forEachIndexed { i, p ->
                                            if (i > 0) HorizontalHairline()
                                            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(p.label, style = MType.Heading.copy(fontSize = MType.Heading.fontSize * 0.92f))
                                                    Text(p.basedOn, style = MType.Small)
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(Format.duration(p.timeMs), style = MType.Figure.copy(fontSize = 19.sp))
                                                    Text("${Format.pace((p.timeMs / 1000.0) / (p.distanceM / 1000.0))} ${Format.paceUnit}", style = MType.Small)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                        }
                    }

                    else -> {
                        val weekStreak = remember(all) { Stats.currentWeekStreak(all, today) }
                        val dayStreak = remember(all, restDays) { Stats.longestDayStreak(all, rest = restDays) }
                        SectionCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(20.dp)) {
                                StatCell("Weeks in a row", "$weekStreak", if (weekStreak == 1) "week" else "weeks", Modifier.weight(1f))
                                VerticalHairline(Modifier.padding(horizontal = 14.dp))
                                StatCell("Longest day streak", "$dayStreak", if (dayStreak == 1) "day" else "days", Modifier.weight(1f))
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            val badges = insights?.badges
                            ReviewCard(
                                eyebrow = "Badges",
                                title = "${badges?.size ?: "–"} of ${Badges.ALL.size}",
                                subtitle = if (badges == null) "" else badges.maxByOrNull { it.dateMs }?.def?.title ?: "Earn your first",
                                filled = false,
                                onClick = onOpenBadges,
                                modifier = Modifier.weight(1f),
                            )
                            ReviewCard(
                                eyebrow = "Heatmap",
                                title = "Your map",
                                subtitle = "All your routes",
                                filled = false,
                                onClick = onOpenHeatmap,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(20.dp))
                        filterRow()
                        // Personal bests
                        if (bests.isEmpty()) {
                            SectionTitle("Personal bests")
                            Text(
                                "Record a few activities and your bests will appear here.",
                                style = MType.Body,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                        bests.forEach { (sport, list) ->
                            SectionTitle("${sport.label} bests")
                            SectionCard(Modifier.fillMaxWidth()) {
                                Column {
                                    list.forEachIndexed { i, best ->
                                        if (i > 0) HorizontalHairline()
                                        BestRow(best, onClick = { onOpenActivity(best.recordId) })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (addingGoal) {
        GoalDialog(onSave = { ExtrasStore.saveGoal(it); addingGoal = false }, onDismiss = { addingGoal = false })
    }
}

private data class Insights(
    val fitness: List<FitnessDay>,
    val weekly: List<Pair<LocalDate, Double>>,
    val predictions: List<Prediction>,
    val predictSport: Sport,
    val badges: List<EarnedBadge>,
    val coachDays: List<FitnessDay>,
    val thresholds: Map<Sport, Double>,
)

/** Your streak on the pine hill, with a mark for each day of this week. */
@Composable
private fun StreakCard(all: List<ActivityRecord>, rest: Set<LocalDate>, today: LocalDate) {
    val days = remember(all) { all.map { Stats.localDate(it.startTimeMs, ZoneId.systemDefault()) }.toSet() }
    val streak = remember(all, rest, today) { Coach.currentDayStreak(all, today, rest = rest) }
    val longest = remember(all, rest) { Stats.longestDayStreak(all, rest = rest) }
    Column(
        Modifier
            .fillMaxWidth()
            .pineHill(RoundedCornerShape(28.dp), seed = 3)
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (streak > 0) {
                Text("$streak", style = MType.Figure.copy(color = MColors.Sun, fontSize = if (streak > 99) 52.sp else 72.sp, lineHeight = 74.sp, letterSpacing = (-0.06).em), maxLines = 1)
            } else {
                Icon(MIcons.Flame, contentDescription = null, tint = MColors.Sun, modifier = Modifier.size(48.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    if (streak == 0) "Start a streak today" else "day streak",
                    style = MType.Heading.copy(color = MColors.OnPine, fontSize = 21.sp, lineHeight = 26.sp),
                )
                val more = longest - streak + 1
                Text(
                    when {
                        longest == 0 -> "One activity a day keeps it going."
                        streak == longest -> "This is your best yet."
                        else -> "Your best is $longest days. ${if (more == 1) "One more day beats" else "$more more days beat"} it."
                    },
                    style = MType.Body.copy(color = MColors.OnPineMuted),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        val monday = Stats.periodStart(Period.WEEK, today)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            (0L..6L).map(monday::plusDays).forEach { d ->
                val hit = d in days
                val resting = !hit && d in rest
                val name = d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
                Column(
                    Modifier.clearAndSetSemantics { contentDescription = "$name, ${if (hit) "active" else if (resting) "rest day" else if (d.isAfter(today)) "still to come" else "no activity"}" },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .size(30.dp)
                            .drawBehind {
                                if (hit) drawCircle(MColors.Sun)
                                else {
                                    // Dashed while the day can still be won, a quiet line once it has passed.
                                    val dash = if (d.isBefore(today)) null else PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
                                    drawCircle(MColors.OnPineMuted.copy(alpha = if (d == today) 0.9f else 0.45f), size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx(), pathEffect = dash))
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (hit) Icon(MIcons.Check, contentDescription = null, tint = MColors.OnSun, modifier = Modifier.size(16.dp))
                        else if (resting) Icon(MIcons.Pause, contentDescription = null, tint = MColors.OnPineMuted, modifier = Modifier.size(14.dp))
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        style = MType.Small.copy(color = MColors.OnPine, fontSize = 13.sp, fontWeight = if (d == today) FontWeight.Bold else FontWeight.Normal),
                    )
                }
            }
        }
    }
}

/** The distance for a week, month or year, with its bars. */
@Composable
private fun PeriodPanel(
    summary: PeriodSummary,
    current: Boolean,
    selectedBar: Int?,
    onSelectBar: (Int?) -> Unit,
    highlight: Int?,
    onPeriod: (Period) -> Unit,
    onPrevious: () -> Unit,
    onNext: (() -> Unit)?,
) {
    val period = summary.period
    val sel = selectedBar?.let { summary.buckets.getOrNull(it) }
    var choosing by remember { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(sel?.fullLabel ?: if (current) "This ${period.label.lowercase()}" else periodTitle(summary), style = MType.Body)
                Row {
                    Text(
                        tightDot(Format.dist1(sel?.distanceM ?: summary.distanceM)),
                        style = MType.Figure.copy(fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-0.06).em),
                        modifier = Modifier.alignByBaseline(),
                    )
                    Text(" ${Format.distUnit}", style = MType.Unit.copy(color = MColors.Text, fontSize = 17.sp), modifier = Modifier.alignByBaseline())
                }
            }
            Box {
                Row(
                    Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.DropdownList, onClickLabel = "Choose week, month or year") { choosing = true }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(period.label, style = MType.Button.copy(color = MColors.Text))
                    Spacer(Modifier.width(4.dp))
                    Icon(MIcons.ChevronRight, contentDescription = null, tint = MColors.Text, modifier = Modifier.size(16.dp).rotate(90f))
                }
                DropdownMenu(choosing, onDismissRequest = { choosing = false }, containerColor = MColors.Surface) {
                    Period.entries.forEach { p ->
                        DropdownMenuItem(
                            text = { Text(p.label, style = MType.Button.copy(color = if (p == period) MColors.Accent else MColors.Text)) },
                            onClick = { onPeriod(p); choosing = false },
                        )
                    }
                }
            }
        }
        Text(
            if (sel != null) "${sel.count} ${if (sel.count == 1) "activity" else "activities"}" else comparison(summary, current),
            style = MType.Body.copy(color = if (sel == null && summary.distanceM > summary.previousDistanceM) MColors.Accent else MColors.Muted, fontWeight = FontWeight.Bold),
        )
        Spacer(Modifier.height(8.dp))
        PeriodBars(
            values = summary.buckets.map { it.distanceM },
            labels = summary.buckets.map { it.label },
            selected = selectedBar,
            onSelect = onSelectBar,
            highlight = highlight,
            labelEvery = if (period == Period.MONTH) 5 else 1,
            valueLabel = Format::dist1,
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(MIcons.ChevronLeft, "Previous ${period.label.lowercase()}", onClick = onPrevious, size = 48.dp)
            Text(periodTitle(summary), style = MType.Button.copy(color = MColors.Text), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            CircleIconButton(
                MIcons.ChevronRight,
                "Next ${period.label.lowercase()}",
                onClick = { onNext?.invoke() },
                size = 48.dp,
                modifier = Modifier.alpha(if (onNext != null) 1f else 0.3f).semantics { if (onNext == null) disabled() },
            )
        }
    }
}

/** "2.1 km more than last week". A week that's still going is never told it's behind, only what would match. */
internal fun comparison(s: PeriodSummary, current: Boolean): String {
    val unit = s.period.label.lowercase()
    val before = if (current) "last $unit" else "the $unit before"
    val by = Format.dist1(abs(s.distanceM - s.previousDistanceM))
    return when {
        s.previousDistanceM <= 0 -> if (s.distanceM > 0) "Nothing in $before to compare with" else if (current) "Nothing recorded yet" else "Nothing recorded"
        by == Format.dist1(0.0) -> "The same as $before"
        s.distanceM > s.previousDistanceM -> "$by ${Format.distUnit} more than $before"
        current -> "$by ${Format.distUnit} to match $before"
        else -> "$by ${Format.distUnit} less than $before"
    }
}

/** Your goals two by two. Tap one to remove it. */
@Composable
private fun GoalsGrid(goals: List<Goal>, all: List<ActivityRecord>, onAdd: () -> Unit, onDelete: (String) -> Unit) {
    val today = LocalDate.now()
    var removing by remember { mutableStateOf<Goal?>(null) }
    Column {
        goals.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { g ->
                    val p = Goals.progress(g, all, today)
                    Row(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 60.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(role = Role.Button, onClickLabel = "Remove goal") { removing = g }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            Ring(p.fraction.toFloat(), MColors.Chart, MColors.Stroke, Modifier.fillMaxSize(), width = 0.14f)
                            if (p.done) Icon(MIcons.Check, contentDescription = "Done", tint = MColors.Accent, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(goalTitle(g), style = MType.Small.copy(color = MColors.Text, fontWeight = FontWeight.Bold))
                            Text("${goalValue(g, p.value, unit = false)} of ${goalValue(g, g.target)}", style = MType.Small)
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Row(
            Modifier
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onAdd)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(MIcons.Plus, contentDescription = null, tint = MColors.Accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (goals.isEmpty()) "Set a weekly, monthly or yearly goal" else "Add a goal", style = MType.Button.copy(color = MColors.Accent))
        }
    }
    removing?.let { g ->
        AlertDialog(
            onDismissRequest = { removing = null },
            containerColor = MColors.Surface2,
            title = { Text("Remove this goal?", style = MType.Heading) },
            text = { Text("${goalTitle(g)}, ${goalValue(g, g.target)}. Your activities stay as they are.", style = MType.Body) },
            confirmButton = { TextButton(onClick = { onDelete(g.id); removing = null }) { Text("Remove", style = MType.Button.copy(color = MColors.Danger)) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Keep", style = MType.Button.copy(color = MColors.Text)) } },
        )
    }
}

/** The next distance badge and how far off it is. Opens all badges. */
@Composable
private fun NextBadge(all: List<ActivityRecord>, onOpen: () -> Unit) {
    val next = remember(all) { Badges.nextTotal(all) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MColors.Surface)
            .clickable(role = Role.Button, onClickLabel = "Open badges", onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(MIcons.Trophy, contentDescription = null, tint = MColors.Chart, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(next?.let { "Next badge: ${it.first.title}" } ?: "Your badges", style = MType.Body.copy(color = MColors.Text, fontWeight = FontWeight.Bold))
            Text(
                next?.let { (_, km) ->
                    val done = (all.sumOf { it.distanceM } / 1000).toInt()
                    "$done km so far, ${km - done} to go"
                } ?: "You have every distance badge",
                style = MType.Small,
            )
        }
        Icon(MIcons.ChevronRight, contentDescription = null, tint = MColors.Text, modifier = Modifier.size(20.dp))
    }
}

private fun goalTitle(g: Goal): String {
    val period = when (g.period) {
        Period.WEEK -> "Weekly"
        Period.MONTH -> "Monthly"
        Period.YEAR -> "Yearly"
    }
    return "$period ${g.sport?.label?.lowercase()?.let { "$it " } ?: ""}goal"
}

private fun goalValue(g: Goal, v: Double, unit: Boolean = true): String = when (g.metric) {
    GoalMetric.DISTANCE -> Format.dist1(v).removeSuffix(".0") + if (unit) " ${Format.distUnit}" else ""
    GoalMetric.TIME -> "${(v / 60).toInt()}h ${(v % 60).toInt()}m"
    GoalMetric.COUNT -> "${v.toInt()}" + if (!unit) "" else if (v.toInt() == 1) " activity" else " activities"
}

@Composable
private fun GoalDialog(onSave: (Goal) -> Unit, onDismiss: () -> Unit) {
    var period by remember { mutableStateOf(Period.WEEK) }
    var metric by remember { mutableStateOf(GoalMetric.DISTANCE) }
    var sport by remember { mutableStateOf<Sport?>(null) }
    var amount by remember { mutableStateOf("20") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MColors.Surface2,
        title = { Text("New goal", style = MType.Heading) },
        text = {
            Column {
                Segmented(Period.entries.map { it.label }, period.ordinal, { period = Period.entries[it] }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Segmented(GoalMetric.entries.map { it.label }, metric.ordinal, { metric = GoalMetric.entries[it] }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                SportFilterRow(sport, onSelect = { sport = it })
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.text.BasicTextField(
                        value = amount,
                        onValueChange = { v -> if (v.length <= 6 && v.all { it.isDigit() || it == '.' }) amount = v },
                        textStyle = MType.BigNumber,
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(MColors.Accent),
                        modifier = Modifier.width(120.dp),
                    )
                    Text(
                        when (metric) {
                            GoalMetric.DISTANCE -> Format.distUnit
                            GoalMetric.TIME -> "hours"
                            GoalMetric.COUNT -> "activities"
                        },
                        style = MType.Unit,
                    )
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                val n = amount.toDoubleOrNull()
                if (n != null && n > 0) {
                    val target = when (metric) {
                        GoalMetric.DISTANCE -> n * Format.unitMeters
                        GoalMetric.TIME -> n * 60
                        GoalMetric.COUNT -> kotlin.math.ceil(n)
                    }
                    onSave(Goal(java.util.UUID.randomUUID().toString(), period, metric, target, sport))
                }
            }) { Text("Save", style = MType.Button.copy(color = MColors.Accent)) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel", style = MType.Button.copy(color = MColors.Text)) }
        },
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MType.Heading,
        modifier = Modifier.padding(start = 8.dp, top = 28.dp, bottom = 12.dp),
    )
}

@Composable
private fun ReviewCard(
    eyebrow: String,
    title: String,
    subtitle: String,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    val fg = if (filled) MColors.OnPine else MColors.Text
    Column(
        modifier
            .height(136.dp)
            .clip(shape)
            .background(if (filled) MColors.Pine else MColors.Surface)
            .clickable(role = Role.Button, onClickLabel = "Open $eyebrow", onClick = onClick)
            .padding(18.dp),
    ) {
        Text(eyebrow, style = MType.Small.copy(color = if (filled) MColors.OnPineMuted else MColors.Muted))
        Spacer(Modifier.weight(1f))
        Text(title, style = MType.Title.copy(color = fg), maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(subtitle, style = MType.Body.copy(color = if (filled) MColors.OnPineMuted else MColors.Muted, fontSize = MType.Body.fontSize * 0.9f), modifier = Modifier.weight(1f), maxLines = 1)
            Icon(MIcons.ChevronRight, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun BestRow(best: BestResult, onClick: () -> Unit) {
    val (value, unit) = best.display()
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Open activity", onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MColors.Accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(MIcons.Trophy, contentDescription = null, tint = MColors.Accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(best.spec.title, style = MType.Heading.copy(fontSize = MType.Heading.fontSize * 0.92f))
            Text(shortDateLabel(best.dateMs), style = MType.Small)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MType.Figure.copy(fontSize = 19.sp))
            if (unit != null) Text(" $unit", style = MType.Unit)
        }
    }
}

private val weekFmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())

private fun periodTitle(s: PeriodSummary): String = when (s.period) {
    Period.WEEK -> "${s.start.format(weekFmt)} – ${s.endExclusive.minusDays(1).format(weekFmt)}"
    Period.MONTH -> s.start.format(monthFmt)
    Period.YEAR -> "${s.start.year}"
}
