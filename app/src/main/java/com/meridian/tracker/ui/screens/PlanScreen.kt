package com.meridian.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meridian.tracker.data.ActivityStore
import com.meridian.tracker.data.DayStatus
import com.meridian.tracker.data.ExtrasStore
import com.meridian.tracker.data.PlanConfig
import com.meridian.tracker.data.PlanDay
import com.meridian.tracker.data.PlanEdits
import com.meridian.tracker.data.PlanGenerator
import com.meridian.tracker.data.PlanMode
import com.meridian.tracker.data.RouteIdea
import com.meridian.tracker.data.SessionKind
import com.meridian.tracker.data.TargetType
import com.meridian.tracker.data.TrainingPlan
import com.meridian.tracker.tracking.SessionTarget
import com.meridian.tracker.tracking.Sport
import com.meridian.tracker.tracking.TrackingManager
import com.meridian.tracker.ui.Format
import com.meridian.tracker.ui.components.HorizontalHairline
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.PillButton
import com.meridian.tracker.ui.components.SectionCard
import com.meridian.tracker.ui.components.Segmented
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

/**
 * The Plan tab: an event plan (train for a fun run or race) and a monthly plan (a month of mixed
 * sessions), kept separate so you can follow either or both.
 */
@Composable
fun PlanScreen(onStartSession: () -> Unit, onSuggestRoute: (RouteIdea) -> Unit = {}, onSetup: (Boolean) -> Unit = {}) {
    val plan by ExtrasStore.plan.collectAsStateWithLifecycle()
    val monthly by ExtrasStore.monthly.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
    var monthlySetup by rememberSaveable { mutableStateOf(false) }
    // -1 until you pick: then open whichever plan you have (event first).
    var tab by rememberSaveable { mutableIntStateOf(-1) }
    val selected = if (tab >= 0) tab else if (plan == null && monthly != null) 1 else 0
    val inSetup = if (selected == 0) editing else monthlySetup
    // The setup has its own way on and back, so the tab bar steps aside.
    DisposableEffect(inSetup) {
        onSetup(inSetup)
        onDispose { onSetup(false) }
    }

    // With a plan, its hill runs up behind the status bar and carries the title and tabs itself.
    val onHill = !inSetup && (if (selected == 0) plan != null else monthly != null)

    Box(
        Modifier
            .fillMaxSize()
            .background(MColors.Bg)
            .then(if (onHill) Modifier else Modifier.statusBarsPadding())
    ) {
        Column(Modifier.fillMaxSize()) {
            if (!inSetup && !onHill) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                    Text("Plan", style = MType.Title.copy(lineHeight = 34.sp), modifier = Modifier.padding(start = 8.dp))
                    Spacer(Modifier.height(12.dp))
                    Segmented(listOf("Event", "Monthly"), selected, { tab = it }, Modifier.fillMaxWidth())
                }
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val current = plan
                if (selected == 0) {
                    when {
                        editing -> PlanSetup(
                            onCancel = { editing = false },
                            onCreate = { ExtrasStore.setPlan(it); editing = false },
                        )
                        current == null -> PlanIntro(onCreate = { editing = true })
                        else -> PlanView(current, onTab = { tab = it }, onStartSession = onStartSession, onNewPlan = { editing = true })
                    }
                } else {
                    MonthlyPlanTab(
                        plan = monthly,
                        eventPlan = current,
                        setup = monthlySetup,
                        onTab = { tab = it },
                        onSetup = { monthlySetup = it },
                        onStartSession = onStartSession,
                        onSuggestRoute = onSuggestRoute,
                    )
                }
            }
        }
    }
}

// =================================================================================================
// Intro
// =================================================================================================

@Composable
private fun PlanIntro(onCreate: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
        Spacer(Modifier.height(22.dp))
        Text("Train for your\nnext event.", style = MType.Title.copy(fontSize = 40.sp, lineHeight = 44.sp))
        Spacer(Modifier.height(16.dp))
        Text(
            "Pick your event and its date. Meridian builds a plan that grows gently week by week, " +
                "with rest days, lighter recovery weeks and an easy final week so you arrive fresh.",
            style = MType.Body,
        )
        Spacer(Modifier.height(24.dp))
        listOf(
            "Run, walk, or run-walk: run a little, walk the rest",
            "Targets by distance or by time",
            "A reminder every morning, and a nudge if you haven't gone yet",
            "Your activities tick off sessions automatically",
        ).forEach {
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(MIcons.Check, contentDescription = null, tint = MColors.Accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(12.dp))
                Text(it, style = MType.Body.copy(color = MColors.Text))
            }
        }
        Spacer(Modifier.height(32.dp))
        PillButton("Create a training plan", onClick = onCreate, modifier = Modifier.fillMaxWidth())
    }
}

// =================================================================================================
// Setup
// =================================================================================================

private val EVENT_DISTANCES = listOf(3_000.0 to "3K", 5_000.0 to "5K", 10_000.0 to "10K", 21_097.5 to "21K", 42_195.0 to "42K")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanSetup(onCancel: () -> Unit, onCreate: (TrainingPlan) -> Unit) {
    val activities by ActivityStore.activities.collectAsStateWithLifecycle()
    val today = LocalDate.now()

    var step by rememberSaveable { mutableIntStateOf(0) }
    var otherDistance by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("Fun Run") }
    var eventM by rememberSaveable { mutableDoubleStateOf(10_000.0) }
    var customKm by rememberSaveable { mutableStateOf("") }
    var modeName by rememberSaveable { mutableStateOf(PlanMode.RUN_WALK.name) }
    var targetName by rememberSaveable { mutableStateOf(TargetType.DISTANCE.name) }
    var startDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var eventDay by rememberSaveable { mutableLongStateOf(today.plusWeeks(8).with(DayOfWeek.SUNDAY).toEpochDay()) }
    var daysPerWeek by rememberSaveable { mutableIntStateOf(4) }
    var longDayValue by rememberSaveable { mutableIntStateOf(DayOfWeek.SUNDAY.value) }
    var reminderMin by rememberSaveable { mutableIntStateOf(6 * 60) }
    var nudge by rememberSaveable { mutableStateOf(true) }
    var pickStart by remember { mutableStateOf(false) }
    var pickEvent by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }

    val mode = PlanMode.valueOf(modeName)
    // Sensible defaults from your history: how far and how fast you usually go.
    val relevant = remember(activities, mode) {
        val since = System.currentTimeMillis() - 45L * 86_400_000L
        activities.filter { it.startTimeMs >= since && (if (mode == PlanMode.RUN) it.sport.isRunning else it.sport != Sport.RIDE) }
    }
    var currentLongM by rememberSaveable(modeName) {
        mutableDoubleStateOf((relevant.maxOfOrNull { it.distanceM } ?: 2_000.0).coerceIn(1_000.0, 30_000.0).let { (it / 500).toInt() * 500.0 })
    }
    val pace = relevant.mapNotNull { it.avgPaceSecPerKm }.takeIf { it.size >= 2 }?.average()?.times(1.05)
        ?: PlanGenerator.defaultPace(mode)

    val effectiveEventM = customKm.toDoubleOrNull()?.takeIf { it in 1.0..200.0 }?.let { it * Format.unitMeters } ?: eventM
    val config = PlanConfig(
        name = name.trim().ifEmpty { "My event" },
        mode = mode,
        targetType = TargetType.valueOf(targetName),
        eventDistanceM = effectiveEventM,
        startDate = LocalDate.ofEpochDay(startDay),
        eventDate = LocalDate.ofEpochDay(eventDay),
        daysPerWeek = daysPerWeek,
        longDay = DayOfWeek.of(longDayValue),
        currentLongM = currentLongM,
        paceSecPerKm = pace,
        reminderHour = reminderMin / 60,
        reminderMinute = reminderMin % 60,
        eveningNudge = nudge,
    )
    val valid = config.eventDate.isAfter(config.startDate.plusDays(6))
    val preview = remember(config) { if (valid) PlanGenerator.generate(config, "preview", 0L) else null }

    SetupPage(
        title = "New event plan",
        step = step,
        question = when (step) {
            0 -> "What are you training for?"
            1 -> "What does your week look like?"
            else -> "How far can you go today?"
        },
        button = when (step) {
            0 -> "Next: your week"
            1 -> "Next: where you're starting"
            else -> "Create plan"
        },
        enabled = valid,
        onStep = { step = it },
        onCancel = onCancel,
        onCreate = { onCreate(PlanGenerator.generate(config, UUID.randomUUID().toString(), System.currentTimeMillis())) },
    ) {
        when (step) {
            0 -> {
                LabeledField("Event name", name, { if (it.length <= 40) name = it })
                PlanLabel("Distance")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EVENT_DISTANCES.forEach { (m, label) ->
                        PlanChip(label, selected = customKm.isBlank() && eventM == m, modifier = Modifier.weight(1f)) {
                            eventM = m
                            customKm = ""
                            otherDistance = false
                        }
                    }
                }
                if (otherDistance) {
                    Spacer(Modifier.height(10.dp))
                    LabeledField(
                        "Other distance", customKm,
                        { v -> if (v.length <= 5 && v.all { it.isDigit() || it == '.' }) customKm = v },
                        number = true, unit = Format.distUnit,
                    )
                } else TextLink("Other distance") { otherDistance = true }

                Text("How you'll do it", style = MType.Heading.copy(fontSize = 17.sp), modifier = Modifier.padding(start = 8.dp, top = if (otherDistance) 20.dp else 4.dp, bottom = 10.dp))
                val modes = listOf(PlanMode.RUN, PlanMode.RUN_WALK, PlanMode.WALK)
                Segmented(modes.map { it.label }, modes.indexOf(mode), { modeName = modes[it].name }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                PlanNote(
                    when (mode) {
                        PlanMode.RUN -> "Easy runs, a weekly long run and some faster workouts."
                        PlanMode.WALK -> "Easy walks, brisk walks and a weekly long walk."
                        PlanMode.RUN_WALK -> "Run a little, walk the rest. The run bits grow as you get fitter."
                    },
                    warn = false,
                )

                PlanLabel("Dates")
                SectionCard(Modifier.fillMaxWidth()) {
                    Column {
                        PlanSettingRow("Start training", planDateLabel(config.startDate)) { pickStart = true }
                        HorizontalHairline()
                        PlanSettingRow("Event day", planDateLabel(config.eventDate), preview?.let { "${it.weeks} weeks of training" }.orEmpty()) { pickEvent = true }
                    }
                }
                if (!valid) {
                    Spacer(Modifier.height(10.dp))
                    PlanNote("Pick an event day at least a week after you start.", warn = true)
                }
            }

            1 -> {
                PlanLabel("Sessions a week")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (3..6).forEach { n -> PlanChip("$n", selected = n == daysPerWeek, modifier = Modifier.weight(1f)) { daysPerWeek = n } }
                }
                PlanLabel("Longest session on")
                DayChips(DayOfWeek.entries, { it.value == longDayValue }) { longDayValue = it.value }
                PlanLabel("Count each session by")
                Segmented(listOf("Distance", "Time"), if (targetName == TargetType.TIME.name) 1 else 0, {
                    targetName = if (it == 1) TargetType.TIME.name else TargetType.DISTANCE.name
                }, Modifier.fillMaxWidth())
                PlanLabel("Reminders")
                SectionCard(Modifier.fillMaxWidth()) {
                    Column {
                        PlanSettingRow("Morning reminder", planTimeLabel(reminderMin), "On days with a session") { pickTime = true }
                        HorizontalHairline()
                        ToggleRow("Evening nudge at 7 PM", "Only if you haven't gone yet", nudge) { nudge = it }
                    }
                }
            }

            else -> {
                Text("The furthest you can comfortably cover now, without struggling.", style = MType.Body, modifier = Modifier.padding(horizontal = 8.dp))
                Spacer(Modifier.height(12.dp))
                Stepper(
                    Format.dist1(currentLongM), Format.distUnit,
                    onLess = { currentLongM = (currentLongM - 500).coerceAtLeast(500.0) },
                    onMore = { currentLongM = (currentLongM + 500).coerceAtMost(40_000.0) },
                )
                if (preview != null) {
                    Spacer(Modifier.height(24.dp))
                    PlanGoal(config.name, config.eventDate.format(eventFmt), null, "")
                    val n = preview.weeks
                    EventTrail(List(n) { "Week ${it + 1} of $n" }, current = -1, selected = -1, onSelect = null, caption = "")
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SetupFact("$n", "", "weeks", Modifier.weight(0.8f))
                        SetupFact("${preview.sessions.size}", "", "sessions", Modifier.weight(0.8f))
                        SetupFact(Format.dist1(preview.longestM), Format.distUnit, "longest before the event", Modifier.weight(1.4f))
                    }
                    if (preview.compressed) {
                        Spacer(Modifier.height(14.dp))
                        PlanNote(
                            "That's a short run-up for this distance. ${PlanGenerator.minWeeks(effectiveEventM)} weeks or more is better. " +
                                "The plan still works, but walk more of the event and take it easy.",
                            warn = true,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                PlanNote(HEALTH_NOTE, warn = false)
            }
        }
    }

    if (pickStart) PlanDateDialog(config.startDate, { startDay = it.toEpochDay(); pickStart = false }, { pickStart = false })
    if (pickEvent) PlanDateDialog(config.eventDate, { eventDay = it.toEpochDay(); pickEvent = false }, { pickEvent = false })
    if (pickTime) PlanTimeDialog(reminderMin, { reminderMin = it; pickTime = false }, { pickTime = false })
}

// =================================================================================================
// Plan view
// =================================================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanView(plan: TrainingPlan, onTab: (Int) -> Unit, onStartSession: () -> Unit, onNewPlan: () -> Unit) {
    val activities by ActivityStore.activities.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val status = remember(plan, activities, today) { PlanGenerator.status(plan, activities, today) }
    val days = remember(plan, status) { PlanGenerator.adjusted(plan, status) }
    val (done, total) = PlanGenerator.completion(plan, status)
    val cfg = plan.config
    val daysLeft = ChronoUnit.DAYS.between(today, cfg.eventDate)
    var confirmDelete by remember { mutableStateOf(false) }
    var editTime by remember { mutableStateOf(false) }
    var confirmResetAll by remember { mutableStateOf(false) }
    // The day open in the editor (epoch day), or -1.
    var editingDay by rememberSaveable(plan.id) { mutableLongStateOf(-1L) }

    // Plan finished: award the badge when most sessions and the event itself were done.
    LaunchedEffect(status) {
        val eventDone = status[cfg.eventDate] == DayStatus.DONE
        if (eventDone && total > 0 && done >= total * 0.8) ExtrasStore.markPlanCompleted(System.currentTimeMillis())
    }

    val thisWeek = PlanGenerator.weekOf(days, today)
    var week by rememberSaveable(plan.id, thisWeek) { mutableIntStateOf(thisWeek) }
    val edits = plan.originals.size
    val options = listOfNotNull(
        PlanOption("Reminder, ${planTimeLabel(cfg.reminderHour * 60 + cfg.reminderMinute)}", MIcons.Calendar) { editTime = true },
        if (edits > 0) PlanOption("Reset $edits edited ${if (edits == 1) "day" else "days"}", MIcons.Sync) { confirmResetAll = true } else null,
        PlanOption("Delete plan", MIcons.Trash, danger = true) { confirmDelete = true },
    )

    PlanPage(
        hero = {
            val day = days.firstOrNull { it.date == today }
            val edit = { editingDay = today.toEpochDay() }
            when {
                day == null && daysLeft < 0 -> PlanHero(0, onTab, options, "Finished", cfg.name, null, "$done of $total sessions done.") {
                    HeroStart("Plan your next event", MIcons.Plus, onNewPlan)
                }
                day == null -> PlanHero(0, onTab, options, "Starts ${planDateLabel(cfg.startDate)}", cfg.name, null, "Your first session will show here.")
                day.isRest -> PlanHero(0, onTab, options, todayLabel(today), day.title, null, day.detail) {
                    if (PlanEdits.canEdit(plan, today, today)) HeroOutline("Add a session", MIcons.Plus, edit)
                }
                status[today] == DayStatus.DONE -> PlanHero(0, onTab, options, "Today's session is done", day.title, amount(cfg.targetType, day.distanceM, day.minutes), "Nice work. Anything more is a bonus.")
                else -> PlanHero(0, onTab, options, todayLabel(today), day.title, amount(cfg.targetType, day.distanceM, day.minutes), day.detail) {
                    HeroStart("Start ${cfg.mode.label.lowercase()}", MIcons.Play) {
                        TrackingManager.setSport(if (cfg.mode == PlanMode.RUN) Sport.RUN else Sport.WALK)
                        TrackingManager.setTarget(SessionTarget.of(day.title, day.detail, day.distanceM, day.minutes, cfg.targetType))
                        onStartSession()
                    }
                    if (PlanEdits.canEdit(plan, today, today)) HeroRound(MIcons.Edit, "Change today's session", edit)
                }
            }
        },
    ) {
        PlanGoal(
            title = cfg.name,
            text = "${Format.dist1(cfg.eventDistanceM).removeSuffix(".0")} ${Format.distUnit} on ${cfg.eventDate.format(eventFmt)}",
            value = when {
                daysLeft > 0 -> "$daysLeft"
                daysLeft == 0L -> "Today"
                else -> null
            },
            unit = if (daysLeft == 1L) "day to go" else if (daysLeft > 0) "days to go" else "",
        )
        EventTrail(
            weeks = days.groupBy { it.week }.toSortedMap().map { (w, list) ->
                val sessions = list.filter { !it.isRest }
                "Week ${w + 1}, ${sessions.count { status[it.date] == DayStatus.DONE }} of ${sessions.size} sessions done"
            },
            current = if (daysLeft < 0) Int.MAX_VALUE else if (today.isBefore(cfg.startDate)) -1 else thisWeek,
            selected = week,
            onSelect = { week = it },
            caption = "$done of $total sessions done",
        )

        val weekDays = days.filter { it.week == week }
        val (weekDone, weekPlanned) = remember(plan, days, week, activities) { PlanGenerator.weekTotals(plan, days, week, activities) }
        PlanSection(
            "Week ${week + 1}" + if (weekDays.any { it.detail.contains("Recovery week") }) ", lighter" else "",
            doneOf(cfg.targetType, weekDone, weekPlanned),
        )
        SectionCard(Modifier.fillMaxWidth()) {
            Column {
                weekDays.forEachIndexed { i, d ->
                    if (i > 0) HorizontalHairline()
                    val st = status[d.date] ?: DayStatus.UPCOMING
                    val canEdit = PlanEdits.canEdit(plan, d.date, today) && st != DayStatus.DONE
                    DayRow(plan, d, st, isToday = d.date == today, onClick = if (canEdit) ({ editingDay = d.date.toEpochDay() }) else null)
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }

    if (editTime) {
        PlanTimeDialog(cfg.reminderHour * 60 + cfg.reminderMinute, { minutes ->
            // Only the reminder changes: keep every day, including the ones you edited.
            ExtrasStore.setPlan(plan.copy(config = cfg.copy(reminderHour = minutes / 60, reminderMinute = minutes % 60)))
            editTime = false
        }, { editTime = false })
    }
    val editDate = if (editingDay >= 0) LocalDate.ofEpochDay(editingDay) else null
    // The day as shown (a missed long session may have been held back), so the editor starts from what you see.
    val editDay = editDate?.let { d -> days.firstOrNull { it.date == d } }
    if (editDate != null && editDay != null && PlanEdits.canEdit(plan, editDate, today)) {
        val kinds = PlanEdits.kinds(cfg.mode)
        val byTime = cfg.targetType == TargetType.TIME
        val model = remember(plan, editDate) {
            DayEditModel(
                date = editDate,
                title = editDay.title,
                isRest = editDay.isRest,
                edited = editDay.edited,
                byTime = byTime,
                planned = plan.originals[editDate]?.takeIf { !it.isRest }?.let { if (byTime) it.minutes.toDouble() else it.distanceM },
                sports = emptyList(),
                sportKey = null,
                kinds = { kinds.map { EditChoice(it.name, PlanEdits.label(it, cfg.mode)) } },
                kindKey = (editDay.kind.takeIf { it in kinds } ?: kinds.first()).name,
                amount = when {
                    editDay.isRest -> PlanEdits.defaultAmount(plan)
                    byTime -> editDay.minutes.toDouble()
                    else -> editDay.distanceM
                },
                range = { _, _ -> PlanEdits.range(plan) },
                moveTargets = PlanEdits.moveTargets(plan, editDate, today),
                warnings = { _, kind, amount ->
                    PlanEdits.setSession(plan, editDate, SessionKind.valueOf(kind), amount, today)
                        ?.let { PlanEdits.warnings(it, editDate) }.orEmpty()
                },
            )
        }
        DayEditSheet(
            model = model,
            onSave = { _, kind, amount ->
                PlanEdits.setSession(plan, editDate, SessionKind.valueOf(kind), amount, today)?.let { ExtrasStore.setPlan(it) }
                editingDay = -1L
            },
            onRest = { PlanEdits.makeRest(plan, editDate, today)?.let { ExtrasStore.setPlan(it) }; editingDay = -1L },
            onMove = { to -> PlanEdits.move(plan, editDate, to, today)?.let { ExtrasStore.setPlan(it) }; editingDay = -1L },
            onReset = { ExtrasStore.setPlan(PlanEdits.reset(plan, editDate)); editingDay = -1L },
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
                TextButton(onClick = { ExtrasStore.setPlan(PlanEdits.resetAll(plan)); confirmResetAll = false }) {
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
            title = { Text("Delete this plan?", style = MType.Heading) },
            text = { Text("Your activities stay. Only the plan and its reminders are removed.", style = MType.Body) },
            confirmButton = {
                TextButton(onClick = { ExtrasStore.setPlan(null); confirmDelete = false }) {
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
private fun DayRow(plan: TrainingPlan, day: PlanDay, status: DayStatus, isToday: Boolean, onClick: (() -> Unit)? = null) {
    val race = day.kind == SessionKind.RACE
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = if (day.isRest) 48.dp else 54.dp)
            .background(if (isToday) MColors.Surface2 else Color.Transparent)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = "Change this day", onClick = onClick) else Modifier.semantics(mergeDescendants = true) {})
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.widthIn(min = with(LocalDensity.current) { 70.sp.toDp() })) {
            val color = if (isToday) MColors.Text else MColors.Muted
            Text(day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) + " ", style = MType.Body.copy(color = color), modifier = Modifier.alignByBaseline())
            Text("${day.date.dayOfMonth}", style = MType.Figure.copy(color = color), modifier = Modifier.alignByBaseline())
        }
        Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Text(
                day.title,
                style = if (day.isRest) MType.Body else MType.Body.copy(color = MColors.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (day.edited) Text("Edited", style = MType.Small.copy(fontSize = 13.sp))
        }
        if (!day.isRest) {
            val (n, unit) = amount(plan.config.targetType, day.distanceM, day.minutes)
            Row {
                Text(n, style = if (unit.isEmpty()) MType.Number.copy(fontSize = 16.sp) else MType.Figure, modifier = Modifier.alignByBaseline())
                if (unit.isNotEmpty()) Text(" $unit", style = MType.Small.copy(color = MColors.Text), modifier = Modifier.alignByBaseline())
            }
        }
        Box(Modifier.widthIn(min = 64.dp).padding(start = 10.dp), contentAlignment = Alignment.CenterEnd) {
            val word = MType.Small.copy(fontWeight = FontWeight.Bold)
            when {
                status == DayStatus.DONE -> Icon(MIcons.Check, contentDescription = "Done", tint = MColors.Chart, modifier = Modifier.size(20.dp))
                status == DayStatus.PARTIAL -> Text("Part done", style = word)
                status == DayStatus.MISSED -> Text("Missed", style = word.copy(color = MColors.Danger))
                isToday -> Text("Today", style = word.copy(color = MColors.Text))
                race -> Icon(MIcons.Flag, contentDescription = "Event day", tint = MColors.Accent, modifier = Modifier.size(20.dp))
                onClick != null -> Icon(MIcons.ChevronRight, contentDescription = null, tint = MColors.Faint, modifier = Modifier.size(18.dp))
            }
        }
    }
}

// =================================================================================================
// Pieces
// =================================================================================================

internal const val HEALTH_NOTE = "A general plan, not medical advice. If you're new to exercise or have health concerns, check with a doctor first. " +
    "Skip a day whenever your body asks for it."

@Composable
private fun SetupFact(value: String, unit: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row {
            Text(value, style = MType.Figure.copy(fontSize = 24.sp, lineHeight = 30.sp), modifier = Modifier.alignByBaseline())
            if (unit.isNotEmpty()) Text(" $unit", style = MType.Unit.copy(color = MColors.Text), modifier = Modifier.alignByBaseline())
        }
        Text(label, style = MType.Small)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlanDateDialog(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } ?: onDismiss()
            }) { Text("OK", style = MType.Button.copy(color = MColors.Accent)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", style = MType.Button.copy(color = MColors.Text)) } },
    ) {
        DatePicker(state = state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlanTimeDialog(initialMinutes: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initialHour = initialMinutes / 60, initialMinute = initialMinutes % 60, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MColors.Surface2,
        title = { Text("Reminder time", style = MType.Heading) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) { Text("OK", style = MType.Button.copy(color = MColors.Accent)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", style = MType.Button.copy(color = MColors.Text)) } },
    )
}

private val dateFmt = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
private val eventFmt = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())
private val shortFmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
private val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
internal fun planDateLabel(d: LocalDate) = d.format(dateFmt)
internal fun planDateShort(d: LocalDate) = d.format(shortFmt)
internal fun planTimeLabel(minutes: Int) = LocalTime.of(minutes / 60, minutes % 60).format(timeFmt)
