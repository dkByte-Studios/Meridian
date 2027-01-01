package com.meridian.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meridian.tracker.data.ActivityStore
import com.meridian.tracker.data.CatchUp
import com.meridian.tracker.data.DayStatus
import com.meridian.tracker.data.ExtrasStore
import com.meridian.tracker.data.HoldWeek
import com.meridian.tracker.data.MonthConfig
import com.meridian.tracker.data.MonthDay
import com.meridian.tracker.data.MonthGoal
import com.meridian.tracker.data.MonthKind
import com.meridian.tracker.data.MonthReview
import com.meridian.tracker.data.MonthReviews
import com.meridian.tracker.data.MonthSport
import com.meridian.tracker.data.MonthTheme
import com.meridian.tracker.data.MonthlyCatchUp
import com.meridian.tracker.data.MonthlyEdits
import com.meridian.tracker.data.MonthlyPlan
import com.meridian.tracker.data.MonthlyPlanner
import com.meridian.tracker.data.MonthlyProgress
import com.meridian.tracker.data.MonthlyRoutes
import com.meridian.tracker.data.Pace
import com.meridian.tracker.data.RouteIdea
import com.meridian.tracker.data.TargetType
import com.meridian.tracker.data.TrainingPlan
import com.meridian.tracker.data.WeekStat
import com.meridian.tracker.tracking.SessionTarget
import com.meridian.tracker.tracking.TrackingManager
import com.meridian.tracker.ui.Format
import com.meridian.tracker.ui.components.HorizontalHairline
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.PillButton
import com.meridian.tracker.ui.components.SectionCard
import com.meridian.tracker.ui.components.Segmented
import com.meridian.tracker.ui.components.icon
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.random.Random

/** The Monthly side of the Plan tab: a month of mixed sessions, different every month. */
@Composable
fun MonthlyPlanTab(
    plan: MonthlyPlan?,
    eventPlan: TrainingPlan?,
    setup: Boolean,
    onTab: (Int) -> Unit,
    onSetup: (Boolean) -> Unit,
    onStartSession: () -> Unit,
    onSuggestRoute: (RouteIdea) -> Unit = {},
) {
    when {
        setup -> MonthlySetup(
            previous = plan,
            onCancel = { onSetup(false) },
            onCreate = { ExtrasStore.setMonthly(it); onSetup(false) },
        )
        plan == null -> MonthlyIntro(onCreate = { onSetup(true) })
        else -> MonthlyView(plan, eventPlan, onTab, onStartSession = onStartSession, onSuggestRoute = onSuggestRoute, onNewMonth = { onSetup(true) })
    }
}

// =================================================================================================
// Intro
// =================================================================================================

@Composable
private fun MonthlyIntro(onCreate: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
        Spacer(Modifier.height(22.dp))
        Text("A fresh plan,\nevery month.", style = MType.Title.copy(fontSize = 40.sp, lineHeight = 44.sp))
        Spacer(Modifier.height(16.dp))
        Text(
            "No event needed. Pick what you like to do and how often, and Meridian plans a month of walks, runs, " +
                "hikes and rides that fits your level, with an easier week to recover.",
            style = MType.Body,
        )
        Spacer(Modifier.height(24.dp))
        listOf(
            "Every month has its own theme, so it never feels the same",
            "Mix sports: walk, run, run-walk, hike and ride",
            "A calendar that fills in as you go",
            "Runs alongside your event plan",
        ).forEach {
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(MIcons.Check, contentDescription = null, tint = MColors.Accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(12.dp))
                Text(it, style = MType.Body.copy(color = MColors.Text))
            }
        }
        Spacer(Modifier.height(32.dp))
        PillButton("Create a monthly plan", onClick = onCreate, modifier = Modifier.fillMaxWidth())
    }
}

// =================================================================================================
// Setup
// =================================================================================================

private val THEME_CHIPS = listOf<Pair<String, MonthTheme?>>(
    "Auto" to null,
    "Base" to MonthTheme.BASE,
    "Speed" to MonthTheme.SPEED,
    "Long" to MonthTheme.DISTANCE,
    "Mixed" to MonthTheme.MIXED,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthlySetup(previous: MonthlyPlan?, onCancel: () -> Unit, onCreate: (MonthlyPlan) -> Unit) {
    val activities by ActivityStore.activities.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val prevCfg = previous?.config

    // This month (from today) or next month.
    val thisLeft = MonthlyPlanner.daysLeft(today)
    val canThis = thisLeft >= MonthlyPlanner.MIN_DAYS
    val nextStart = MonthlyPlanner.monthEnd(today).plusDays(1)
    var useNext by rememberSaveable {
        // After a finished or ending month, the next one is the natural choice.
        mutableStateOf(!canThis || thisLeft < 10 || (previous != null && !previous.config.endDate.isAfter(MonthlyPlanner.monthEnd(today))))
    }

    var step by rememberSaveable { mutableIntStateOf(0) }
    var moreChoices by rememberSaveable { mutableStateOf(false) }
    var goalName by rememberSaveable { mutableStateOf(prevCfg?.goal?.name ?: MonthGoal.FITTER.name) }
    var sportNames by rememberSaveable { mutableStateOf(prevCfg?.sports?.joinToString(",") { it.name } ?: "${MonthSport.WALK.name},${MonthSport.RUN.name}") }
    var themeName by rememberSaveable { mutableStateOf("") } // blank = auto
    var daysPerWeek by rememberSaveable { mutableIntStateOf(prevCfg?.daysPerWeek ?: 4) }
    var freeMask by rememberSaveable { mutableIntStateOf(prevCfg?.freeDays?.takeIf { it.isNotEmpty() }?.fold(0) { m, d -> m or (1 shl d.value) } ?: ALL_DAYS) }
    var longDayValue by rememberSaveable { mutableIntStateOf(prevCfg?.longDay?.value ?: DayOfWeek.SUNDAY.value) }
    var targetName by rememberSaveable { mutableStateOf(prevCfg?.targetType?.name ?: TargetType.DISTANCE.name) }
    var targetText by rememberSaveable { mutableStateOf("") }
    var seed by rememberSaveable { mutableLongStateOf(Random.nextLong()) }
    var remindOn by rememberSaveable { mutableStateOf(prevCfg?.remind ?: true) }
    var reminderMin by rememberSaveable { mutableIntStateOf((prevCfg?.reminderHour ?: 7) * 60 + (prevCfg?.reminderMinute ?: 0)) }
    var nudge by rememberSaveable { mutableStateOf(prevCfg?.eveningNudge ?: true) }
    var pickTime by remember { mutableStateOf(false) }

    val sports = sportNames.split(',').mapNotNull { n -> runCatching { MonthSport.valueOf(n) }.getOrNull() }.distinct()
    val goal = MonthGoal.valueOf(goalName)
    val targetType = TargetType.valueOf(targetName)
    val freeDays = DayOfWeek.entries.filter { freeMask and (1 shl it.value) != 0 }.toSet()

    val nowMs = remember { System.currentTimeMillis() }
    // How the last month went nudges the size of the next one (only once it's nearly over).
    val prevReview = remember(previous, activities, today) {
        previous?.let { MonthReviews.review(it, activities, MonthlyPlanner.status(it, activities, today)) }
    }
    val usual = remember(activities, sportNames, daysPerWeek, prevReview) {
        MonthReviews.nextWeekMinutes(MonthlyPlanner.usualWeekMinutes(activities, sports, daysPerWeek, nowMs), previous, prevReview, today)
    }
    var weeklyMin by rememberSaveable(sportNames) { mutableDoubleStateOf(usual) }
    val paces = remember(activities) { MonthlyPlanner.paces(activities, nowMs) }

    val start = if (useNext) nextStart else today
    val end = MonthlyPlanner.monthEnd(start)
    val monthIndex = (prevCfg?.monthIndex ?: -1) + 1
    val autoTheme = MonthlyPlanner.themeFor(goal, monthIndex, prevCfg?.theme)
    val theme = themeName.takeIf { it.isNotEmpty() }?.let { MonthTheme.valueOf(it) } ?: autoTheme
    // Hours for time targets, km or miles for distance targets.
    val target = targetText.toDoubleOrNull()?.takeIf { it > 0 && it < 10_000 }?.let {
        if (targetType == TargetType.TIME) it * 60.0 else it * Format.unitMeters
    }
    val longDay = DayOfWeek.of(longDayValue).let { if (freeDays.isEmpty() || it in freeDays) it else freeDays.max() }
    val valid = sports.isNotEmpty() && freeDays.isNotEmpty()

    val config = MonthConfig(
        startDate = start,
        endDate = end,
        goal = goal,
        theme = theme,
        sports = sports,
        daysPerWeek = daysPerWeek,
        freeDays = if (freeDays.size == 7) emptySet() else freeDays,
        longDay = longDay,
        targetType = targetType,
        weeklyMinutes = weeklyMin,
        monthTarget = target,
        paces = paces,
        monthIndex = monthIndex,
        seed = seed,
        prevTotalMin = previous?.totalMinutes?.toDouble()?.takeIf { it > 0 },
        remind = remindOn,
        reminderHour = reminderMin / 60,
        reminderMinute = reminderMin % 60,
        eveningNudge = nudge,
    )
    val preview = remember(config, valid) { if (valid) MonthlyPlanner.generate(config, "preview", 0L) else null }

    SetupPage(
        title = "New monthly plan",
        step = step,
        question = when (step) {
            0 -> "What do you want from it?"
            1 -> "When are you free?"
            else -> "How much is a usual week?"
        },
        button = when (step) {
            0 -> "Next: your week"
            1 -> "Next: your month"
            else -> "Create plan"
        },
        enabled = valid,
        onStep = { step = it },
        onCancel = onCancel,
        onCreate = { onCreate(MonthlyPlanner.generate(config, UUID.randomUUID().toString(), System.currentTimeMillis())) },
    ) {
        when (step) {
            0 -> {
                if (canThis) Segmented(listOf("Rest of ${monthName(today)}", monthName(nextStart)), if (useNext) 1 else 0, { useNext = it == 1 }, Modifier.fillMaxWidth())
                else PlanNote("${monthName(today)} is almost over, so this plans ${monthName(nextStart)}.", warn = false)
                Spacer(Modifier.height(14.dp))
                SectionCard(Modifier.fillMaxWidth()) {
                    Column {
                        MonthGoal.entries.forEachIndexed { i, g ->
                            if (i > 0) HorizontalHairline()
                            GoalRow(g, g == goal) { goalName = g.name }
                        }
                    }
                }
                PlanLabel("Sports you'd like")
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MonthSport.entries.forEach { s ->
                        val on = s in sports
                        PlanChip(s.label, selected = on, icon = if (on) MIcons.Check else s.sport.icon, multi = true) {
                            val next = if (on) sports - s else sports + s
                            if (next.isNotEmpty()) sportNames = next.joinToString(",") { it.name }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                PlanNote(
                    if (sports.size > 1) "${sports.first().label} is your main sport and gets the long session. The others mix in on easy days."
                    else "Add a second sport for variety. The first one you pick is your main sport.",
                    warn = false,
                )
            }

            1 -> {
                DayChips(DayOfWeek.entries, { it in freeDays }, multi = true) { d ->
                    val next = freeMask xor (1 shl d.value)
                    if (next != 0) freeMask = next
                }
                Spacer(Modifier.height(8.dp))
                val most = minOf(6, freeDays.size)
                PlanNote(
                    (if (freeDays.size == 7) "Free every day." else "Free on ${freeDays.size} ${if (freeDays.size == 1) "day" else "days"}.") +
                        if (daysPerWeek > most) " The plan uses $most ${if (most == 1) "session" else "sessions"} a week." else "",
                    warn = false,
                )
                PlanLabel("Sessions a week")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (2..6).forEach { n -> PlanChip("$n", selected = n == daysPerWeek, modifier = Modifier.weight(1f)) { daysPerWeek = n } }
                }
                PlanLabel("Longest session on")
                DayChips(DayOfWeek.entries.filter { it in freeDays }, { it == longDay }) { longDayValue = it.value }
                PlanLabel("Reminders")
                SectionCard(Modifier.fillMaxWidth()) {
                    Column {
                        ToggleRow("Remind me", "On days with a session", remindOn) { remindOn = it }
                        if (remindOn) {
                            HorizontalHairline()
                            PlanSettingRow("Morning reminder", planTimeLabel(reminderMin)) { pickTime = true }
                            HorizontalHairline()
                            ToggleRow("Evening nudge at 7 PM", "Only if you haven't gone yet", nudge) { nudge = it }
                        }
                    }
                }
            }

            else -> {
                Text(
                    if (activities.isEmpty()) "Your best guess. Being honest keeps the plan safe." else "From your last 4 weeks. Change it if that's off.",
                    style = MType.Body,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                Spacer(Modifier.height(12.dp))
                Stepper(
                    hoursMinutes(weeklyMin.roundToInt()), "",
                    onLess = { weeklyMin = (weeklyMin - 15).coerceAtLeast(40.0) },
                    onMore = { weeklyMin = (weeklyMin + 15).coerceAtMost(900.0) },
                )
                if (previous != null && prevReview != null && MonthReviews.due(previous, today)) {
                    Spacer(Modifier.height(10.dp))
                    PlanNote("${monthName(previous.config.startDate)}: ${prevReview.percent}% of sessions done. ${prevReview.note}", warn = false)
                }
                Spacer(Modifier.height(16.dp))
                Segmented(listOf("By distance", "By time"), if (targetType == TargetType.TIME) 1 else 0, {
                    targetName = if (it == 1) TargetType.TIME.name else TargetType.DISTANCE.name
                    targetText = ""
                }, Modifier.fillMaxWidth())

                if (preview != null) MonthPreview(preview) { seed = Random.nextLong() }
                preview?.targetShare?.takeIf { it < 0.97 }?.let { share ->
                    PlanNote("To keep it safe, this month reaches about ${(share * 100).roundToInt()}% of your target. Next month can go further.", warn = true)
                }
                if (previous != null && !today.isAfter(previous.config.endDate)) {
                    PlanNote("This replaces your ${monthName(previous.config.startDate)} plan right away. Your activities stay.", warn = true)
                }

                if (!moreChoices) TextLink("Theme and month target") { moreChoices = true }
                else {
                    PlanLabel("Theme")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        THEME_CHIPS.forEach { (label, t) ->
                            PlanChip(label, selected = (t?.name ?: "") == themeName, modifier = Modifier.weight(1f)) { themeName = t?.name ?: "" }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    PlanNote((if (themeName.isEmpty()) "Auto picks ${autoTheme.label.lowercase()} this time. " else "") + theme.tagline, warn = false)
                    Spacer(Modifier.height(12.dp))
                    LabeledField(
                        "Month target, if you have one", targetText,
                        { v -> if (v.length <= 5 && v.count { it == '.' } <= 1 && v.all { it.isDigit() || it == '.' }) targetText = v },
                        number = true, unit = if (targetType == TargetType.TIME) "hours" else Format.distUnit,
                    )
                }
                Spacer(Modifier.height(10.dp))
                PlanNote(HEALTH_NOTE, warn = false)
            }
        }
    }
    if (pickTime) PlanTimeDialog(reminderMin, { reminderMin = it; pickTime = false }, { pickTime = false })
}

private const val ALL_DAYS = 0b1111_1110 // bits 1..7, Monday to Sunday

@Composable
private fun GoalRow(goal: MonthGoal, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) MColors.Surface2 else Color.Transparent)
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(goal.label, style = MType.Heading.copy(fontSize = 16.5.sp))
            Text(goal.blurb, style = MType.Small)
        }
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .then(if (selected) Modifier.background(MColors.Chart) else Modifier.border(2.dp, MColors.Muted, CircleShape)),
            contentAlignment = Alignment.Center,
        ) { if (selected) Icon(MIcons.Check, contentDescription = null, tint = MColors.Surface, modifier = Modifier.size(16.dp)) }
    }
}

/** What the new month would look like, before you create it. */
@Composable
private fun MonthPreview(plan: MonthlyPlan, onShuffle: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(monthName(plan.config.startDate), style = MType.Title.copy(fontSize = 26.sp, lineHeight = 32.sp))
            Text(plan.config.theme.label, style = MType.Body)
        }
        TextLink("Shuffle", MIcons.Shuffle, onClick = onShuffle)
    }
    Spacer(Modifier.height(8.dp))
    MonthCalendar(plan, emptyMap(), emptyMap(), emptySet(), today = null, selected = null, onSelect = null)
    Text(
        monthSummary(plan.sessions.size, plan.totalM, plan.totalMinutes, plan.easyWeek),
        style = MType.Body.copy(color = MColors.Text),
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
    )
}

/** "16 sessions, 78.0 km, about 10 h. Week 4 is lighter." [easyWeek] counts from 0, -1 for none. */
internal fun monthSummary(sessions: Int, meters: Double, minutes: Int, easyWeek: Int): String =
    "$sessions ${if (sessions == 1) "session" else "sessions"}, ${Format.dist1(meters).removeSuffix(".0")} ${Format.distUnit}, about ${hoursMinutes(minutes)}." +
        if (easyWeek >= 0) " Week ${easyWeek + 1} is lighter." else ""

@Composable
private fun PreviewStat(value: String, unit: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MType.Number.copy(fontSize = MType.Number.fontSize * 1.2f))
        Text(unit, style = MType.Small)
    }
}

// =================================================================================================
// Plan view
// =================================================================================================

@Composable
private fun MonthlyView(plan: MonthlyPlan, eventPlan: TrainingPlan?, onTab: (Int) -> Unit, onStartSession: () -> Unit, onSuggestRoute: (RouteIdea) -> Unit, onNewMonth: () -> Unit) {
    val activities by ActivityStore.activities.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val status = remember(plan, activities, today) { MonthlyPlanner.status(plan, activities, today) }
    val progress = remember(plan, activities) { MonthlyPlanner.progress(plan, activities) }
    val (done, total) = MonthlyPlanner.completion(plan, status)
    val cfg = plan.config
    val weekStats = remember(plan, activities, status) { MonthlyProgress.weeks(plan, activities, status) }
    val pace = remember(plan, activities, status, today) { MonthlyProgress.paceCheck(plan, activities, status, today) }
    val catchUps = remember(plan, status, today) { MonthlyCatchUp.suggestions(plan, status, today) }
    val hold = remember(plan, status, today) { MonthlyCatchUp.hold(plan, status, today) }
    var selectedDay by rememberSaveable(plan.id) {
        mutableLongStateOf(today.clampTo(cfg.startDate, cfg.endDate).toEpochDay())
    }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmResetAll by remember { mutableStateOf(false) }
    var editingDay by rememberSaveable(plan.id) { mutableLongStateOf(-1L) }
    val ended = today.isAfter(cfg.endDate)
    val reviewDue = MonthReviews.due(plan, today) && !today.isBefore(cfg.startDate)
    val review = remember(plan, activities, status, reviewDue) { if (reviewDue) MonthReviews.review(plan, activities, status) else null }
    val upcoming = today.isBefore(cfg.startDate)

    // Days the event plan also has a session: it comes first.
    val eventDays = remember(eventPlan, plan) {
        eventPlan?.days.orEmpty().filter { !it.isRest && !it.date.isBefore(cfg.startDate) && !it.date.isAfter(cfg.endDate) }
            .associateBy { it.date }
    }

    val type = cfg.targetType
    val edits = plan.originals.size
    val options = listOfNotNull(
        PlanOption(if (reviewDue) "Plan next month" else "New month", MIcons.Plus) { onNewMonth() },
        if (edits > 0) PlanOption("Reset $edits edited ${if (edits == 1) "day" else "days"}", MIcons.Sync) { confirmResetAll = true } else null,
        PlanOption("Delete plan", MIcons.Trash, danger = true) { confirmDelete = true },
    )
    val todayDay = plan.day(today)

    PlanPage(
        hero = {
            val edit = { editingDay = today.toEpochDay() }
            val moved = todayDay?.let { movedTo(plan, it) }
            val sport = todayDay?.sport
            when {
                todayDay == null && ended -> PlanHero(1, onTab, options, "Finished", monthName(cfg.startDate), null, "$done of $total sessions done.")
                todayDay == null -> PlanHero(1, onTab, options, "Starts ${planDateLabel(cfg.startDate)}", cfg.theme.label, null, cfg.theme.tagline)
                todayDay.isRest || sport == null -> PlanHero(1, onTab, options, todayLabel(today), todayDay.title, null, todayDay.detail) {
                    HeroOutline("Add a session", MIcons.Plus, edit)
                }
                moved != null -> PlanHero(1, onTab, options, todayLabel(today), todayDay.title, amount(type, todayDay.distanceM, todayDay.minutes), "Moved to ${planDateLabel(moved)}. It won't count as missed.")
                status[today] == DayStatus.DONE -> PlanHero(1, onTab, options, "Today's session is done", todayDay.title, amount(type, todayDay.distanceM, todayDay.minutes), "Nice work. Anything more is a bonus.")
                else -> PlanHero(1, onTab, options, todayLabel(today), todayDay.title, amount(type, todayDay.distanceM, todayDay.minutes), todayDay.detail) {
                    HeroStart("Start ${sport.noun}", MIcons.Play) {
                        TrackingManager.setSport(sport.sport)
                        TrackingManager.setTarget(SessionTarget.of(todayDay.title, todayDay.detail, todayDay.distanceM, todayDay.minutes, type))
                        onStartSession()
                    }
                    MonthlyRoutes.idea(plan, todayDay)?.let { idea ->
                        HeroRound(MIcons.Route, "Suggest a route") {
                            TrackingManager.setSport(sport.sport)
                            onSuggestRoute(idea)
                        }
                    }
                    HeroRound(MIcons.Edit, "Change today's session", edit)
                }
            }
        },
    ) {
        eventDays[today]?.let {
            PlanNote("Event plan today: ${it.title}. Do that one first. This is a bonus if you feel fresh.", warn = false)
            Spacer(Modifier.height(14.dp))
        }
        if (catchUps.isNotEmpty() || hold != null) {
            CatchUpCard(
                items = catchUps,
                hold = hold,
                onMove = { c -> MonthlyCatchUp.apply(plan, c, today)?.let { ExtrasStore.setMonthly(it) } },
                onSkip = { c -> ExtrasStore.setMonthly(MonthlyCatchUp.dismiss(plan, c.missed.date)) },
                onHold = { h -> ExtrasStore.setMonthly(MonthlyCatchUp.applyHold(plan, h, today)) },
                onKeep = { h -> ExtrasStore.setMonthly(MonthlyCatchUp.dismiss(plan, h.key)) },
            )
            Spacer(Modifier.height(14.dp))
        }
        if (review != null) {
            ReviewCard(review, ended, onNext = onNewMonth)
            Spacer(Modifier.height(14.dp))
        }

        val (sum, unit) = amount(type, weekStats.sumOf { it.actualM }, weekStats.sumOf { it.actualMin })
        val (planned, plannedUnit) = amount(type, weekStats.sumOf { it.plannedM }, weekStats.sumOf { it.plannedMin })
        PlanGoal(
            title = monthName(cfg.startDate),
            text = "${cfg.theme.label}. ${paceText(pace.pace)}",
            value = if (unit.isEmpty() || unit == plannedUnit) sum else "$sum $unit",
            unit = "of ${planned.removeSuffix(".0")} $plannedUnit".trim(),
        )
        Spacer(Modifier.height(12.dp))
        MonthCalendar(
            plan = plan,
            status = status,
            progress = progress,
            eventDays = eventDays.keys,
            today = today,
            selected = LocalDate.ofEpochDay(selectedDay),
            onSelect = { selectedDay = it.toEpochDay() },
        )
        val picked = plan.day(LocalDate.ofEpochDay(selectedDay))
        if (picked != null && picked.date != today) {
            Spacer(Modifier.height(8.dp))
            DayCard(
                plan, picked, status[picked.date], eventDays[picked.date]?.title,
                onSuggestRoute = onSuggestRoute,
                movedTo = movedTo(plan, picked),
                onEdit = if (MonthlyEdits.canEdit(plan, picked.date, today) && status[picked.date] != DayStatus.DONE) ({ editingDay = picked.date.toEpochDay() }) else null,
            )
        }
        if (eventDays.keys.any { it != today }) {
            Spacer(Modifier.height(10.dp))
            PlanNote("Days with an orange dot also have an event session. Do that one first. The monthly one is optional.", warn = false)
        }

        PlanSection("Week by week", if (pace.pace == Pace.NOT_STARTED) "" else "${amountText(type, pace.planned)} planned so far")
        WeekByWeek(weekStats, type, today)
        Spacer(Modifier.height(28.dp))
    }

    val editDate = if (editingDay >= 0) LocalDate.ofEpochDay(editingDay) else null
    val editDay = editDate?.let { plan.day(it) }
    if (editDate != null && editDay != null && MonthlyEdits.canEdit(plan, editDate, today)) {
        val byTime = cfg.targetType == TargetType.TIME
        val main = cfg.sports.first()
        val startSport = editDay.sport ?: main
        val model = remember(plan, editDate) {
            DayEditModel(
                date = editDate,
                title = editDay.title,
                isRest = editDay.isRest,
                edited = editDay.edited,
                byTime = byTime,
                planned = plan.originals[editDate]?.takeIf { !it.isRest }?.let { if (byTime) it.minutes.toDouble() else it.distanceM },
                sports = cfg.sports.map { EditChoice(it.name, it.label) },
                sportKey = startSport.name,
                kinds = { key ->
                    MonthlyEdits.kinds(key?.let { MonthSport.valueOf(it) } ?: main).map { EditChoice(it.name, MonthlyEdits.label(it)) }
                },
                kindKey = MonthlyEdits.editableKind(editDay, startSport).name,
                amount = when {
                    editDay.isRest -> MonthlyEdits.defaultAmount(plan)
                    byTime -> editDay.minutes.toDouble()
                    else -> editDay.distanceM
                },
                range = { key, kind ->
                    MonthlyEdits.range(plan, key?.let { MonthSport.valueOf(it) } ?: main, MonthKind.valueOf(kind))
                },
                moveTargets = MonthlyEdits.moveTargets(plan, editDate, today),
                warnings = { key, kind, amount ->
                    MonthlyEdits.setSession(plan, editDate, key?.let { MonthSport.valueOf(it) } ?: main, MonthKind.valueOf(kind), amount, today)
                        ?.let { MonthlyEdits.warnings(it, editDate) }.orEmpty()
                },
            )
        }
        DayEditSheet(
            model = model,
            onSave = { key, kind, amount ->
                MonthlyEdits.setSession(plan, editDate, key?.let { MonthSport.valueOf(it) } ?: main, MonthKind.valueOf(kind), amount, today)
                    ?.let { ExtrasStore.setMonthly(it) }
                editingDay = -1L
            },
            onRest = { MonthlyEdits.makeRest(plan, editDate, today)?.let { ExtrasStore.setMonthly(it) }; editingDay = -1L },
            onMove = { to -> MonthlyEdits.move(plan, editDate, to, today)?.let { ExtrasStore.setMonthly(it) }; editingDay = -1L },
            onReset = { ExtrasStore.setMonthly(MonthlyEdits.reset(plan, editDate)); editingDay = -1L },
            onDismiss = { editingDay = -1L },
        )
    }
    if (confirmResetAll) {
        AlertDialog(
            onDismissRequest = { confirmResetAll = false },
            containerColor = MColors.Surface2,
            title = { Text("Reset all your edits?", style = MType.Heading) },
            text = { Text("Every edited day goes back to how Meridian planned it. Your activities stay.", style = MType.Body) },
            confirmButton = {
                TextButton(onClick = { ExtrasStore.setMonthly(MonthlyEdits.resetAll(plan)); confirmResetAll = false }) {
                    Text("Reset", style = MType.Button.copy(color = MColors.Danger))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetAll = false }) { Text("Cancel", style = MType.Button.copy(color = MColors.Text)) }
            },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = MColors.Surface2,
            title = { Text("Delete this monthly plan?", style = MType.Heading) },
            text = { Text("Your activities and your event plan stay. Only this month's plan is removed.", style = MType.Body) },
            confirmButton = {
                TextButton(onClick = { ExtrasStore.setMonthly(null); confirmDelete = false }) {
                    Text("Delete", style = MType.Button.copy(color = MColors.Danger))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", style = MType.Button.copy(color = MColors.Text)) }
            },
        )
    }
}

@Composable
private fun DayCard(
    plan: MonthlyPlan,
    day: MonthDay,
    status: DayStatus?,
    eventTitle: String?,
    onSuggestRoute: (RouteIdea) -> Unit = {},
    onEdit: (() -> Unit)? = null,
    movedTo: LocalDate? = null,
) {
    SectionCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(planDateLabel(day.date), style = MType.Small, modifier = Modifier.weight(1f))
                if (day.edited) Text("Edited", style = MType.Small, modifier = Modifier.padding(end = 10.dp))
                statusText(status)?.let { (t, c) -> Text(t, style = MType.Small.copy(color = c, fontWeight = FontWeight.Bold)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(day.title, style = MType.Title.copy(fontSize = 24.sp, lineHeight = 30.sp), modifier = Modifier.weight(1f).padding(end = 10.dp))
                if (!day.isRest) {
                    val (n, unit) = amount(plan.config.targetType, day.distanceM, day.minutes)
                    Text(n, style = (if (unit.isEmpty()) MType.Number else MType.Figure).copy(fontSize = 22.sp, lineHeight = 30.sp))
                    Text(" $unit", style = MType.Unit.copy(color = MColors.Text))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(day.detail, style = MType.Body)
            if (movedTo != null) {
                Spacer(Modifier.height(10.dp))
                PlanNote("Moved to ${planDateLabel(movedTo)}. It won't count as missed.", warn = false)
            }
            if (eventTitle != null) {
                Spacer(Modifier.height(10.dp))
                PlanNote("Event plan that day: $eventTitle. Do that one first. This is a bonus if you feel fresh.", warn = false)
            }
            // Not for sessions already done or days gone by: there's no point planning a route for those.
            val idea = if (status == DayStatus.DONE || day.date.isBefore(LocalDate.now())) null else MonthlyRoutes.idea(plan, day)
            if (idea != null && day.sport != null) {
                Spacer(Modifier.height(16.dp))
                PillButton(
                    "Suggest a route",
                    icon = MIcons.Route,
                    onClick = {
                        TrackingManager.setSport(day.sport.sport)
                        onSuggestRoute(idea)
                    },
                    filled = false,
                    modifier = Modifier.fillMaxWidth(),
                    height = 52.dp,
                )
            }
            if (onEdit != null) {
                Spacer(Modifier.height(14.dp))
                PillButton(
                    if (day.isRest) "Add a session" else "Change this day",
                    icon = if (day.isRest) MIcons.Plus else MIcons.Edit,
                    onClick = onEdit,
                    filled = false,
                    modifier = Modifier.fillMaxWidth(),
                    height = 52.dp,
                )
            }
        }
    }
}

@Composable
private fun ReviewCard(review: MonthReview, ended: Boolean, onNext: () -> Unit) {
    SectionCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text(if (ended) "Month review" else "Month so far", style = MType.Small)
            Text(review.verdict.label, style = MType.Title)
            Spacer(Modifier.height(12.dp))
            Row {
                PreviewStat("${review.percent}%", "sessions done", Modifier.weight(1f))
                PreviewStat(hoursMinutes(review.minutes), "moving", Modifier.weight(1.3f))
                PreviewStat(Format.dist1(review.distanceM), Format.distUnit, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Text(review.note, style = MType.Body)
            Spacer(Modifier.height(14.dp))
            // One yellow button at a time: during the month that is today's session.
            PillButton("Plan next month", icon = MIcons.Plus, onClick = onNext, filled = ended, modifier = Modifier.fillMaxWidth())
        }
    }
}

private fun statusText(status: DayStatus?): Pair<String, Color>? = when (status) {
    DayStatus.DONE -> "Done" to MColors.Accent
    DayStatus.PARTIAL -> "Part done" to MColors.Text
    DayStatus.MISSED -> "Missed" to MColors.Danger
    DayStatus.REST -> "Rest" to MColors.Muted
    DayStatus.MOVED -> "Moved" to MColors.Muted
    else -> null
}

/** A month grid: a tick where you've been, the sport where there is something to come. Smaller and only to look at without [onSelect]. */
@Composable
private fun MonthCalendar(
    plan: MonthlyPlan,
    status: Map<LocalDate, DayStatus>,
    progress: Map<LocalDate, Float>,
    eventDays: Set<LocalDate>,
    today: LocalDate?,
    selected: LocalDate?,
    onSelect: ((LocalDate) -> Unit)?,
) {
    val first = plan.config.startDate.withDayOfMonth(1)
    val firstDow = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val lead = Math.floorMod(first.dayOfWeek.value - firstDow.value, 7)
    val length = first.lengthOfMonth()
    val cells = lead + length
    val rows = (cells + 6) / 7
    val byDate = remember(plan) { plan.days.associateBy { it.date } }

    Row(Modifier.fillMaxWidth()) {
        (0 until 7).forEach { i ->
            Text(
                firstDow.plus(i.toLong()).getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                style = MType.Small.copy(fontSize = 13.sp),
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
    Spacer(Modifier.height(6.dp))
    for (r in 0 until rows) {
        // A plan started mid-month has nothing to show for the weeks before it.
        if ((0 until 7).none { first.plusDays((r * 7 + it - lead).toLong()) in byDate }) continue
        Row(Modifier.fillMaxWidth()) {
            for (c in 0 until 7) {
                val index = r * 7 + c - lead
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (index in 0 until length) {
                        val date = first.plusDays(index.toLong())
                        val day = byDate[date]
                        CalendarCell(
                            date = date,
                            day = day,
                            status = status[date],
                            progress = progress[date] ?: 0f,
                            event = date in eventDays,
                            isToday = date == today,
                            isSelected = date == selected,
                            onClick = onSelect?.let { pick -> { if (day != null) pick(date) } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarCell(
    date: LocalDate,
    day: MonthDay?,
    status: DayStatus?,
    progress: Float,
    event: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: (() -> Unit)?,
) {
    val sport = day?.sport
    val label = buildString {
        append(planDateLabel(date)).append(": ").append(day?.title ?: "Not in this plan")
        if (isToday) append(", today")
        statusText(status)?.let { if (it.first != day?.title) append(", ").append(it.first.lowercase()) }
        if (event) append(", event session too")
    }
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            // Today already stands out, so only another picked day gets a frame.
            .then(if (isSelected && !isToday) Modifier.border(1.5.dp, MColors.Text, shape) else Modifier)
            .then(if (onClick != null) Modifier.clickable(enabled = day != null, role = Role.Button, onClick = onClick) else Modifier)
            .clearAndSetSemantics { contentDescription = label }
            .padding(vertical = if (onClick != null) 4.dp else 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${date.dayOfMonth}",
                style = MType.Figure.copy(
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    color = if (sport != null) MColors.Text else if (day != null) MColors.Muted else MColors.Faint.copy(alpha = 0.6f),
                ),
            )
            if (event) Box(Modifier.padding(start = 3.dp).size(6.dp).clip(CircleShape).background(MColors.Ember))
        }
        Spacer(Modifier.height(3.dp))
        val done = status == DayStatus.DONE
        val missed = status == DayStatus.MISSED
        Box(
            Modifier
                .size(if (onClick != null) 36.dp else 30.dp)
                .drawBehind {
                    if (sport == null) return@drawBehind
                    val r = size.minDimension / 2
                    fun ring(color: Color, sweep: Float = 360f) {
                        val w = 2.dp.toPx()
                        drawArc(color, -90f, sweep, false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
                    }
                    when {
                        done -> drawCircle(MColors.Chart, if (isToday) r - 4.dp.toPx() else r - 1.dp.toPx())
                        isToday -> drawCircle(MColors.Pine, r - 4.dp.toPx())
                        missed -> ring(MColors.Danger)
                        status == DayStatus.MOVED -> Unit
                        else -> drawCircle(MColors.Surface2, r - 1.dp.toPx())
                    }
                    if (isToday) ring(MColors.Chart) else if (!done && !missed && progress > 0f) ring(MColors.Chart, 360f * progress.coerceAtMost(1f))
                },
            contentAlignment = Alignment.Center,
        ) {
            if (sport != null) Icon(
                if (done) MIcons.Check else sport.sport.icon,
                contentDescription = null,
                tint = when {
                    done -> MColors.Surface
                    isToday -> MColors.OnPine
                    missed -> MColors.Danger
                    status == DayStatus.MOVED -> MColors.Faint
                    else -> MColors.Text
                },
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

// =================================================================================================
// Catch-up and planned vs done
// =================================================================================================

/** The day a missed session was moved to, if it was. */
private fun movedTo(plan: MonthlyPlan, day: MonthDay): LocalDate? =
    plan.days.firstOrNull { !it.isRest && it.catchUpOf == day.date }?.date

@Composable
private fun CatchUpCard(
    items: List<CatchUp>,
    hold: HoldWeek?,
    onMove: (CatchUp) -> Unit,
    onSkip: (CatchUp) -> Unit,
    onHold: (HoldWeek) -> Unit,
    onKeep: (HoldWeek) -> Unit,
) {
    SectionCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text("Catch up", style = MType.Small)
            items.forEachIndexed { i, c ->
                if (i > 0) {
                    Spacer(Modifier.height(14.dp))
                    HorizontalHairline()
                }
                Spacer(Modifier.height(10.dp))
                Text("You missed ${c.missed.title.lowercase()} on ${planDateLabel(c.missed.date)}.", style = MType.Heading)
                Spacer(Modifier.height(4.dp))
                Text("Do it on ${planDateLabel(c.target)} instead?", style = MType.Body)
                if (c.nextToHardDay) {
                    Spacer(Modifier.height(8.dp))
                    PlanNote("That day is next to another hard session. Skip it if your legs are tired.", warn = true)
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("Move it", icon = MIcons.Check, onClick = { onMove(c) }, modifier = Modifier.weight(1f), height = 48.dp)
                    PillButton("Skip it", onClick = { onSkip(c) }, filled = false, modifier = Modifier.weight(1f), height = 48.dp)
                }
            }
            if (hold != null) {
                if (items.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    HorizontalHairline()
                }
                Spacer(Modifier.height(10.dp))
                Text("You missed ${hold.missedCount} sessions in week ${hold.week + 1}.", style = MType.Heading)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Week ${hold.nextWeek + 1} is planned at ${hoursMinutes(hold.toMin)}, more than that week's ${hoursMinutes(hold.fromMin)}. " +
                        "Keep it closer to the same level so you don't jump?",
                    style = MType.Body,
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("Keep it lighter", icon = MIcons.Check, onClick = { onHold(hold) }, modifier = Modifier.weight(1f), height = 48.dp)
                    PillButton("No thanks", onClick = { onKeep(hold) }, filled = false, modifier = Modifier.weight(1f), height = 48.dp)
                }
            }
        }
    }
}

private fun amountText(type: TargetType, v: Double): String =
    if (type == TargetType.TIME) hoursMinutes(v.roundToInt()) else "${Format.dist1(v)} ${Format.distUnit}"

private fun paceText(pace: Pace): String = when (pace) {
    Pace.NOT_STARTED -> "Nothing is due yet."
    Pace.AHEAD -> "You're ahead."
    Pace.ON_TRACK -> "You're on track."
    Pace.BEHIND -> "You're a bit behind."
    Pace.WAY_BEHIND -> "You're behind."
}

/** "4 of 4 sessions", "1 of 4 done, 3 missed", or "4 sessions" for a week to come. */
internal fun weekSessions(w: WeekStat, today: LocalDate): String {
    val noun = if (w.sessions == 1) "session" else "sessions"
    val text = when {
        w.start.isAfter(today) -> "${w.sessions} $noun"
        w.missed > 0 -> "${w.done} of ${w.sessions} done, ${w.missed} missed"
        else -> "${w.done} of ${w.sessions} $noun"
    }
    return if (w.isEasy) "Lighter, $text" else text
}

/** Each week's plan as a bar as long as the plan is big, filled by what you did. */
@Composable
private fun WeekByWeek(weeks: List<WeekStat>, type: TargetType, today: LocalDate) {
    val max = weeks.maxOfOrNull { it.planned(type) }?.takeIf { it > 0.0 } ?: 1.0
    // Large text needs the room the bars take.
    val bars = LocalDensity.current.fontScale <= 1.3f
    SectionCard(Modifier.fillMaxWidth()) {
        Column {
            weeks.forEachIndexed { i, w ->
                if (i > 0) HorizontalHairline()
                val planned = w.planned(type)
                val actual = w.actual(type)
                val now = !today.isBefore(w.start) && !today.isAfter(w.end)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .semantics(mergeDescendants = true) {}
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(if (now) "This week" else "Week ${w.week + 1}", style = MType.Body.copy(color = MColors.Text, fontWeight = FontWeight.Bold))
                        Text(weekSessions(w, today), style = MType.Small)
                    }
                    if (bars) {
                        Box(Modifier.width(76.dp)) {
                            Box(
                                Modifier
                                    .fillMaxWidth((planned / max).toFloat().coerceIn(0.1f, 1f))
                                    .height(12.dp)
                                    .clip(CircleShape)
                                    .background(MColors.Surface2)
                            ) {
                                val f = if (planned > 0) (actual / planned).toFloat().coerceIn(0f, 1f) else if (actual > 0) 1f else 0f
                                if (f > 0f) Box(Modifier.fillMaxWidth(f.coerceAtLeast(0.12f)).height(12.dp).clip(CircleShape).background(MColors.Chart))
                            }
                        }
                    }
                    val right = Modifier.widthIn(min = 104.dp).padding(start = 8.dp)
                    val (n, unit) = amount(type, w.actualM, w.actualMin)
                    val (p, pUnit) = amount(type, w.plannedM, w.plannedMin)
                    val of = "${p.removeSuffix(".0")} $pUnit".trim()
                    when {
                        actual <= 0.0 && w.start.isAfter(today) -> Text(of, style = MType.Small, textAlign = TextAlign.End, modifier = right)
                        // Hours and minutes don't fit beside each other.
                        type == TargetType.TIME -> Column(right, horizontalAlignment = Alignment.End) {
                            Text("$n $unit".trim(), style = MType.Body.copy(color = MColors.Text, fontWeight = FontWeight.Bold))
                            Text("of $of", style = MType.Small)
                        }
                        else -> Row(right, horizontalArrangement = Arrangement.End) {
                            Text(n, style = MType.Figure.copy(fontSize = 15.sp), modifier = Modifier.alignByBaseline())
                            Text(" of $of", style = MType.Small, modifier = Modifier.alignByBaseline())
                        }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// Pieces
// =================================================================================================

internal fun hoursMinutes(totalMin: Int): String {
    val m = totalMin.coerceAtLeast(0)
    return when {
        m < 60 -> "$m min"
        m % 60 == 0 -> "${m / 60} h"
        else -> "${m / 60} h ${m % 60} min"
    }
}

private fun shortDay(d: DayOfWeek) = d.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3)

private val monthFmt = DateTimeFormatter.ofPattern("LLLL", Locale.getDefault())
private fun monthName(d: LocalDate) = d.format(monthFmt).replaceFirstChar { it.titlecase(Locale.getDefault()) }

private fun LocalDate.clampTo(min: LocalDate, max: LocalDate): LocalDate = when {
    isBefore(min) -> min
    isAfter(max) -> max
    else -> this
}
