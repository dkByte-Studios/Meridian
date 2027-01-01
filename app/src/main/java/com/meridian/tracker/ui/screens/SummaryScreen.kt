package com.meridian.tracker.ui.screens

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.meridian.tracker.data.ActivityAnalysis
import com.meridian.tracker.data.ActivityRecord
import com.meridian.tracker.data.ActivityStore
import com.meridian.tracker.data.Indoor
import com.meridian.tracker.data.Badges
import com.meridian.tracker.data.Calories
import com.meridian.tracker.data.Prefs
import com.meridian.tracker.data.ActivityEdits
import com.meridian.tracker.data.WeatherLookup
import com.meridian.tracker.data.WeatherTag
import com.meridian.tracker.data.EarnedBadge
import com.meridian.tracker.data.Effort
import com.meridian.tracker.data.ActivityEditing
import com.meridian.tracker.data.ExtrasStore
import com.meridian.tracker.data.RouteMatch
import com.meridian.tracker.tracking.TrackingManager
import kotlin.math.roundToInt
import com.meridian.tracker.data.DataTransfer
import com.meridian.tracker.data.io.TrackFormats
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import com.meridian.tracker.data.BestResult
import com.meridian.tracker.data.Stats
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.meridian.tracker.ui.components.ProfileCharts
import com.meridian.tracker.ui.components.HeartRateSection
import com.meridian.tracker.ui.components.CadenceSection
import com.meridian.tracker.ui.Format
import com.meridian.tracker.ui.components.CircleIconButton
import com.meridian.tracker.ui.components.HorizontalHairline
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.MapMode
import com.meridian.tracker.ui.components.PillButton
import com.meridian.tracker.ui.components.RouteMap
import com.meridian.tracker.ui.components.SectionCard
import com.meridian.tracker.ui.components.StatCell
import com.meridian.tracker.ui.components.VerticalHairline
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.meridian.tracker.data.ActivityDetails
import com.meridian.tracker.data.BestKind
import com.meridian.tracker.data.GoalMetric
import com.meridian.tracker.data.Goals
import com.meridian.tracker.data.Period
import com.meridian.tracker.data.TodaySession
import com.meridian.tracker.ui.components.pineHill
import com.meridian.tracker.ui.components.tightDot
import com.meridian.tracker.ui.headline
import com.meridian.tracker.ui.improvement
import com.meridian.tracker.ui.theme.LightStatusBarIcons
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SummaryScreen(
    record: ActivityRecord,
    isNew: Boolean,
    onSave: (title: String) -> Unit,
    onRename: (title: String) -> Unit = {},
    onShare: () -> Unit = {},
    onRaceGhost: () -> Unit = {},
    recovered: Boolean = false,
    onDiscard: () -> Unit,
    onClose: () -> Unit,
    onDelete: () -> Unit,
) {
    var title by rememberSaveable(record.id) { mutableStateOf(record.title) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var settingDistance by rememberSaveable { mutableStateOf(false) }
    var gpxNote by remember { mutableStateOf<String?>(null) }
    var mediaBusy by remember { mutableStateOf(false) }
    val detailsFlush = remember(record.id) { DetailsFlush() }
    var saveNote by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gpxPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/gpx+xml")) { uri ->
        if (uri != null) scope.launch {
            gpxNote = if (DataTransfer.exportGpx(context, record, uri)) "GPX file saved" + (if (Prefs.zones.value.isNotEmpty()) ", privacy zones applied." else ".") else "Couldn't save the GPX file."
        }
    }
    val profile = remember(record.id, record.points.size) { ActivityAnalysis.profile(record.points) }
    val saved by ActivityStore.activities.collectAsStateWithLifecycle()
    val body by Prefs.body.collectAsStateWithLifecycle()
    val calories = remember(record, body) { Calories.estimate(record, body) }
    val weatherOn by Prefs.weatherTag.collectAsStateWithLifecycle()
    val imperial by Prefs.imperial.collectAsStateWithLifecycle()
    // Tag the weather at the start of the activity, once, when online. A failure just means no tag.
    LaunchedEffect(record.id, weatherOn) {
        if (weatherOn && WeatherTag.eligible(record, System.currentTimeMillis())) {
            WeatherLookup.lookup(record)?.let { ActivityEdits.setWeather(record.id, it) }
        }
    }
    val newBests by produceState(initialValue = emptyList<BestResult>(), record.id, saved.size) {
        value = withContext(Dispatchers.Default) { Stats.newBestsFor(record, saved) }
    }
    val splits = remember(record, Format.imperial) { ActivityEditing.splits(record, Format.unitMeters) }
    val extras by produceState<SummaryExtras?>(initialValue = null, record.id, saved.size) {
        value = withContext(Dispatchers.Default) {
            val withThis = if (saved.any { it.id == record.id }) saved else saved + record
            val planDone = ExtrasStore.planCompletedMs.value
            SummaryExtras(
                effort = Effort.load(record, Effort.thresholds(withThis)),
                effortFromHeart = Effort.fromHeartRate(record) != null,
                matches = RouteMatch.matches(record, saved),
                badges = Badges.earned(withThis, planCompletedMs = planDone, rest = ExtrasStore.restDays.value).filter { it.recordId == record.id },
                today = if (isNew) todayLine(withThis, record) else null,
            )
        }
    }

    val hasMap = record.points.isNotEmpty()
    val scroll = rememberScrollState()
    val headerPx = with(LocalDensity.current) { ((if (hasMap) 330 else 180) - 110).dp.toPx() }
    // Once the header has scrolled away, the status bar and buttons get a solid strip so text never runs under them.
    val pastHeader by remember(headerPx) { derivedStateOf { scroll.value > headerPx } }
    LightStatusBarIcons(!hasMap && !pastHeader)
    val leave = { if (isNew) confirmDiscard = true else onClose() }
    BackHandler(onBack = leave)

    Box(
        Modifier
            .fillMaxSize()
            .background(MColors.Surface)
    ) {
        Column(Modifier.fillMaxSize().imePadding()) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(scroll)
            ) {
                // Map header, with the sheet's rounded top edge lying over it
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(if (hasMap) 330.dp else 180.dp)
                ) {
                    if (hasMap) {
                        RouteMap(
                            points = record.points,
                            fix = null,
                            mode = MapMode.FIT,
                            controlsBottomPadding = 36.dp,
                            controlsTopPadding = 72.dp,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(Modifier.fillMaxSize().pineHill(RectangleShape))
                        Text(
                            if (record.sport.usesGps) "No GPS route recorded" else "Indoor, no route",
                            style = MType.Body.copy(color = MColors.OnPineMuted),
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 48.dp),
                        )
                    }
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(28.dp)
                            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                            .background(MColors.Surface)
                    )
                }

                Column(Modifier.padding(horizontal = 20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isNew) {
                            val focus = remember { FocusRequester() }
                            BasicTextField(
                                value = title,
                                onValueChange = { if (it.length <= 60) title = it },
                                textStyle = MType.Title.copy(fontSize = 26.sp),
                                singleLine = true,
                                cursorBrush = SolidColor(MColors.Accent),
                                modifier = Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = "Title" },
                            )
                            RenameButton { focus.requestFocus() }
                        } else {
                            Text(record.title, style = MType.Title.copy(fontSize = 26.sp), modifier = Modifier.weight(1f))
                            RenameButton { renaming = true }
                        }
                    }
                    Text(
                        "${dateLabel(record.startTimeMs)}. " + (record.weather?.let { "${WeatherTag.describe(it, imperial).replace(" · ", ", ")}." } ?: "${record.sport.label}."),
                        style = MType.Small,
                    )
                    if (recovered) Text("Recovered after Meridian was interrupted.", style = MType.Small.copy(color = MColors.Accent))
                    record.source?.let { SourceLabel(it) }

                    Spacer(Modifier.height(10.dp))
                    Headline(record)
                    Spacer(Modifier.height(14.dp))

                    if (newBests.isNotEmpty()) {
                        NewBests(newBests)
                        Spacer(Modifier.height(12.dp))
                    }
                    extras?.today?.let { line ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(MIcons.Check, contentDescription = null, tint = MColors.Chart, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(line, style = MType.Body.copy(color = MColors.Text))
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    extras?.badges?.takeIf { it.isNotEmpty() }?.let { badges ->
                        NewBadges(badges)
                        Spacer(Modifier.height(12.dp))
                    }
                    if (Indoor.canSetDistance(record)) {
                        IndoorDistanceCard(onClick = { settingDistance = true })
                        Spacer(Modifier.height(12.dp))
                    }

                    EffortPicker(record)
                    PaceBySplit(record, splits.first)

                    Spacer(Modifier.height(28.dp))
                    DetailsSection(record, isNew = isNew, flush = detailsFlush, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(28.dp))
                    MediaSection(record, onBusyChange = { mediaBusy = it }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(28.dp))
                    GearSection(record, isNew = isNew, modifier = Modifier.fillMaxWidth())

                    Spacer(Modifier.height(28.dp))
                    Text("More numbers", style = MType.Heading)
                    Spacer(Modifier.height(12.dp))
                    record.steps?.let { steps ->
                        StepsBanner(steps, record.avgCadence, record.strideM)
                        Spacer(Modifier.height(12.dp))
                    }
                    SectionCard(Modifier.fillMaxWidth()) {
                        Column {
                            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(20.dp)) {
                                StatCell("Total time", Format.duration(record.elapsedMs), null, Modifier.weight(1f))
                                VerticalHairline(Modifier.padding(horizontal = 14.dp))
                                StatCell("Time stopped", Format.duration((record.elapsedMs - record.movingMs).coerceAtLeast(0L)), null, Modifier.weight(1f))
                            }
                            if (record.hasHeartRate) {
                                HorizontalHairline()
                                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(20.dp)) {
                                    StatCell("Average heart rate", "${record.avgHeartRate ?: "–"}", "bpm", Modifier.weight(1f))
                                    VerticalHairline(Modifier.padding(horizontal = 14.dp))
                                    StatCell("Max heart rate", "${record.maxHeartRate ?: "–"}", "bpm", Modifier.weight(1f))
                                }
                            }
                            calories?.let { c ->
                                HorizontalHairline()
                                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(20.dp)) {
                                    StatCell("Calories", "≈ ${Format.count(c.kcal)}", "kcal", Modifier.weight(1f))
                                    VerticalHairline(Modifier.padding(horizontal = 14.dp))
                                    StatCell("Based on", c.method.label, null, Modifier.weight(1f))
                                }
                            }
                            if (profile.hasSpeed || profile.hasElevation) {
                                HorizontalHairline()
                                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(20.dp)) {
                                    if (record.sport.showsSpeed) {
                                        StatCell("Max speed", Format.speedKmh(profile.maxSpeed), Format.speedUnit, Modifier.weight(1f))
                                    } else {
                                        StatCell(
                                            "Best pace",
                                            if (profile.maxSpeed > 0) Format.paceFromSpeed(profile.maxSpeed) else "–:––",
                                            Format.paceUnit,
                                            Modifier.weight(1f),
                                        )
                                    }
                                    VerticalHairline(Modifier.padding(horizontal = 14.dp))
                                    StatCell(
                                        "Highest",
                                        profile.maxElevation?.let { Format.meters(it) } ?: "—",
                                        if (profile.maxElevation != null) "m" else null,
                                        Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    extras?.let { ex ->
                        Spacer(Modifier.height(12.dp))
                        EffortRow(ex.effort, ex.effortFromHeart)
                    }

                    if (profile.samples.isNotEmpty()) {
                        Spacer(Modifier.height(32.dp))
                        ProfileCharts(profile, record.sport, Modifier.fillMaxWidth())
                    }
                    if (record.hasHeartRate) {
                        Spacer(Modifier.height(32.dp))
                        HeartRateSection(record, Modifier.fillMaxWidth())
                    }
                    if (record.cadence.size >= 3) {
                        Spacer(Modifier.height(32.dp))
                        CadenceSection(record, Modifier.fillMaxWidth())
                    }

                    extras?.matches?.takeIf { it.size >= 2 }?.let { MatchedRuns(record, it) }

                    Splits(record, splits)

                    Spacer(Modifier.height(28.dp))
                    if (!isNew) {
                        if (record.points.size >= 2) {
                            PillButton(
                                "Race your ghost on this route",
                                icon = MIcons.Record,
                                onClick = { TrackingManager.setGhost(record); onRaceGhost() },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        PillButton(
                            "Edit activity",
                            icon = MIcons.Edit,
                            filled = false,
                            onClick = { editing = true },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                        if (record.points.isNotEmpty()) {
                            PillButton(
                                "Export GPX file",
                                icon = MIcons.Download,
                                filled = false,
                                onClick = { gpxPicker.launch(TrackFormats.fileName(record)) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            gpxNote ?: "Saved on this phone only.",
                            style = MType.Small.copy(color = if (gpxNote != null) MColors.Accent else MColors.Faint),
                        )
                        Spacer(Modifier.navigationBarsPadding())
                    }
                }
            }

            // Saving never needs a scroll.
            if (isNew) {
                HorizontalHairline()
                Column(Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)) {
                    saveNote?.takeIf { mediaBusy }?.let {
                        Text(it, style = MType.Small.copy(color = MColors.Accent), modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircleIconButton(MIcons.Trash, "Discard activity", onClick = { confirmDiscard = true }, size = 60.dp)
                        PillButton(
                            if (mediaBusy) "Adding photos…" else "Save ${if (record.sport.isRunning) "run" else record.sport.label.lowercase()}",
                            onClick = {
                                // Wait for photos/videos still being copied, so none are lost.
                                if (mediaBusy) saveNote = "Hang on, still adding your photos."
                                else {
                                    detailsFlush.action?.invoke() // a note typed a moment ago
                                    onSave(title.trim().ifEmpty { record.title })
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Top bar
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (pastHeader) MColors.Surface else Color.Transparent)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            CircleIconButton(if (isNew) MIcons.Close else MIcons.Back, if (isNew) "Close" else "Back", onClick = leave)
            Spacer(Modifier.weight(1f))
            if (record.points.isNotEmpty() || record.distanceM > 0) {
                CircleIconButton(MIcons.Share, "Share activity", onClick = onShare)
            }
            if (!isNew) {
                Spacer(Modifier.width(8.dp))
                CircleIconButton(MIcons.Trash, "Delete activity", onClick = { confirmDelete = true })
            }
        }
    }

    if (confirmDiscard) {
        ConfirmDialog(
            title = "Discard this activity?",
            text = "The route and stats will be deleted. This can't be undone.",
            confirm = "Discard",
            onConfirm = { confirmDiscard = false; onDiscard() },
            onDismiss = { confirmDiscard = false },
        )
    }
    if (renaming) {
        RenameDialog(
            initial = record.title,
            onConfirm = { newTitle -> renaming = false; onRename(newTitle) },
            onDismiss = { renaming = false },
        )
    }
    if (settingDistance) DistanceDialog(record, onDismiss = { settingDistance = false })
    if (editing && !isNew) {
        EditActivityDialog(record = record, onDismiss = { editing = false })
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete this activity?",
            text = "It will be removed from this phone. This can't be undone.",
            confirm = "Delete",
            onConfirm = { confirmDelete = false; onDelete() },
            onDismiss = { confirmDelete = false },
        )
    }
}

/** "Today's session done. 19.4 of 20 km this week." Null when there's neither a finished session nor a weekly goal. */
private fun todayLine(records: List<ActivityRecord>, record: ActivityRecord): String? {
    val today = LocalDate.now()
    if (Stats.localDate(record.startTimeMs, ZoneId.systemDefault()) != today) return null
    val session = TodaySession.of(ExtrasStore.plan.value, ExtrasStore.monthly.value, records, today)
    val goal = ExtrasStore.goals.value.firstOrNull { it.period == Period.WEEK && it.metric == GoalMetric.DISTANCE }
    return listOfNotNull(
        if (session?.done == true && record.sport in session.sports) "Today's session done." else null,
        goal?.let { "${Format.dist1(Goals.progress(it, records, today).value)} of ${Format.dist1(it.target).removeSuffix(".0")} ${Format.distUnit} this week." },
    ).joinToString(" ").ifEmpty { null }
}

@Composable
private fun RenameButton(onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Rename activity" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(MIcons.Edit, contentDescription = null, tint = MColors.Muted, modifier = Modifier.size(20.dp))
    }
}

/** The distance, with time, pace and climb beside it. */
@Composable
private fun Headline(record: ActivityRecord) {
    val km = Format.km(record.distanceM)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f)) {
            Text(
                tightDot(km),
                style = MType.Figure.copy(fontSize = if (km.length > 5) 40.sp else if (km.length > 4) 50.sp else 62.sp, lineHeight = 66.sp, letterSpacing = (-0.07).em),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.alignByBaseline(),
            )
            Text(" ${Format.distUnit}", style = MType.Unit.copy(fontSize = 20.sp), modifier = Modifier.alignByBaseline())
        }
        Column(Modifier.width(IntrinsicSize.Max).widthIn(min = 160.dp)) {
            StatLine("Time", Format.duration(record.movingMs), null)
            if (record.sport.showsSpeed) StatLine("Speed", Format.speedKmh(record.avgSpeed), Format.speedUnit)
            else StatLine("Pace per ${Format.distUnit}", Format.pace(record.avgPaceSecPerKm), null)
            StatLine("Climb", Format.meters(record.elevationGainM), "m")
        }
    }
}

@Composable
private fun StatLine(label: String, value: String, unit: String?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Text(label, style = MType.Body, modifier = Modifier.weight(1f).alignByBaseline())
        Spacer(Modifier.width(12.dp))
        Text(value, style = MType.Figure, modifier = Modifier.alignByBaseline())
        if (unit != null) Text(" $unit", style = MType.Body.copy(color = MColors.Text), modifier = Modifier.alignByBaseline())
    }
}

/** The best you set, and what it beat. Longer race distances come first; the rest are listed below it. */
@Composable
private fun NewBests(bests: List<BestResult>) {
    val main = bests.lastOrNull { it.spec.kind == BestKind.EFFORT } ?: bests.first()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MColors.Pine)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Icon(MIcons.Trophy, contentDescription = null, tint = MColors.Sun, modifier = Modifier.padding(top = 8.dp).size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(main.headline(), style = MType.Body.copy(color = MColors.OnPine, fontWeight = FontWeight.Bold))
            Text(main.improvement(), style = MType.Small.copy(color = MColors.OnPine))
            bests.filter { it !== main }.forEach { Text(it.headline(), style = MType.Small.copy(color = MColors.OnPineMuted)) }
        }
    }
}

/** "How hard was it?" in five steps. Tap the chosen one again to clear it. */
@Composable
private fun EffortPicker(record: ActivityRecord) {
    val scope = rememberCoroutineScope()
    val chosen = record.perceivedEffort?.let { ActivityDetails.effortIndex(it) }
    Text("How hard was it?", style = MType.Heading.copy(fontSize = 17.sp))
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        ActivityDetails.EFFORTS.forEachIndexed { i, (label, rating) ->
            val on = i == chosen
            val left = if (i == 0) 16.dp else 4.dp
            val right = if (i == ActivityDetails.EFFORTS.lastIndex) 16.dp else 4.dp
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = left, bottomStart = left, topEnd = right, bottomEnd = right))
                    .background(if (on) EffortOn else MColors.EmberSoft)
                    .semantics { selected = on }
                    .clickable(role = Role.RadioButton) { scope.launch { ActivityEdits.setEffort(record.id, if (on) null else rating) } },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MType.Small.copy(color = if (on) Color.White else MColors.Ember, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** White text needs the deeper ember in both themes. */
private val EffortOn = Color(0xFFB8410F)

/** A dot per full kilometre or mile; higher is faster. */
@Composable
private fun PaceBySplit(record: ActivityRecord, splitsMs: List<Long>) {
    val splits = splitsMs.filter { it > 0 }
    if (splits.size < 2) return
    val speeds = splits.map { Format.unitMeters * 1000 / it }
    val best = if (speeds.max() - speeds.min() < 0.005) -1 else speeds.indexOf(speeds.max()) // an even run has no fastest split
    val rising = speeds.zipWithNext().all { (x, y) -> y > x }
    val word = if (record.sport.showsSpeed) "Speed" else "Pace"
    val unit = if (Format.imperial) "mile" else "km"
    val unitName = if (Format.imperial) "mile" else "kilometre"
    // At most six labels, always with the first split.
    val every = (splits.size + 5) / 6
    Spacer(Modifier.height(18.dp))
    Text(if (rising) "$word, faster each $unit" else "$word, $unit by $unit", style = MType.Heading.copy(fontSize = 17.sp))
    Spacer(Modifier.height(8.dp))
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .semantics { contentDescription = "$word for each $unitName" + if (best >= 0) ", fastest was $unitName ${best + 1}" else "" }
    ) {
        val slot = size.width / speeds.size
        val lo = speeds.min()
        val span = (speeds.max() - lo).coerceAtLeast(1e-6)
        val edge = 8.dp.toPx()
        fun at(i: Int) = Offset(slot * (i + 0.5f), (size.height - edge * 1.5f - (speeds[i] - lo) / span * (size.height - edge * 2.5f)).toFloat())
        drawLine(MColors.Stroke, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        for (i in 1 until speeds.size) drawLine(MColors.Chart, at(i - 1), at(i), 2.5.dp.toPx(), StrokeCap.Round)
        if (slot > 14.dp.toPx()) speeds.indices.forEach { i ->
            drawCircle(MColors.Surface, 6.dp.toPx(), at(i))
            drawCircle(MColors.Chart, 4.dp.toPx(), at(i))
        }
    }
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth()) {
        speeds.chunked(every).forEachIndexed { k, group ->
            val i = k * every
            Column(Modifier.weight(group.size.toFloat()), horizontalAlignment = if (every == 1) Alignment.CenterHorizontally else Alignment.Start) {
                Text(
                    if (record.sport.showsSpeed) Format.speedKmh(speeds[i]) else Format.pace(1000.0 / speeds[i]),
                    style = MType.Figure.copy(fontSize = 15.sp, color = if (i == best) MColors.Accent else MColors.Text),
                    maxLines = 1,
                    softWrap = false,
                )
                Text("${i + 1} ${Format.distUnit}", style = MType.Small.copy(fontSize = 13.sp), maxLines = 1, softWrap = false)
            }
        }
    }
}

private data class SummaryExtras(
    val effort: Double,
    val effortFromHeart: Boolean,
    val matches: List<ActivityRecord>,
    val badges: List<EarnedBadge>,
    val today: String?,
)

@Composable
private fun EffortRow(effort: Double, fromHeart: Boolean) {
    SectionCard(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (fromHeart) "Training effort, from heart rate" else "Training effort", style = MType.Small)
                    Spacer(Modifier.height(4.dp))
                    Text(Effort.label(effort), style = MType.Heading)
                }
                Text("${effort.roundToInt()}", style = MType.Figure.copy(color = MColors.Ember, fontSize = 28.sp, lineHeight = 34.sp))
            }
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth((effort / 200.0).toFloat().coerceIn(0.03f, 1f))
                    .height(3.dp)
                    .background(MColors.Ember)
            )
        }
    }
}

@Composable
private fun SourceLabel(source: String) {
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(MIcons.Watch, contentDescription = null, tint = MColors.Accent, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text("From $source, through Health Connect", style = MType.Small.copy(color = MColors.Accent))
    }
}

/** Steps for this activity, shown right under the distance. */
/** Indoor sessions have no route, so the distance is a step-based estimate until it's typed in. */
@Composable
private fun IndoorDistanceCard(onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MColors.Surface)
            .border(1.dp, MColors.Hairline, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text("Indoor, no route", style = MType.Small)
        Spacer(Modifier.height(4.dp))
        Text("Set the distance from the treadmill", style = MType.Heading.copy(color = MColors.Accent))
        Spacer(Modifier.height(2.dp))
        Text(
            "The number above is estimated from your steps. Tap to enter the machine's, and pace and calories will follow.",
            style = MType.Body.copy(fontSize = MType.Body.fontSize * 0.9f),
        )
    }
}

@Composable
private fun StepsBanner(steps: Int, cadence: Int?, strideM: Double?) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MColors.Surface)
            .border(1.dp, MColors.Hairline, shape)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MColors.Accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(MIcons.Steps, contentDescription = null, tint = MColors.Accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Steps", style = MType.Small)
            Text(Format.count(steps), style = MType.Figure.copy(fontSize = 28.sp, lineHeight = 34.sp))
        }
        Column(horizontalAlignment = Alignment.End) {
            if (cadence != null) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$cadence", style = MType.Figure)
                    Text(" a minute", style = MType.Small)
                }
            }
            if (strideM != null) {
                Text(String.format(Locale.US, "%.2f m stride", strideM), style = MType.Small)
            }
        }
    }
}

@Composable
private fun NewBadges(badges: List<EarnedBadge>) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MColors.Surface)
            .border(1.dp, MColors.Accent.copy(alpha = 0.55f), shape)
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Text(if (badges.size == 1) "Badge earned" else "${badges.size} badges earned", style = MType.Small.copy(color = MColors.Accent))
        Spacer(Modifier.height(8.dp))
        badges.forEach { b ->
            Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(MColors.Sun), contentAlignment = Alignment.Center) {
                    Icon(MIcons.Trophy, contentDescription = null, tint = MColors.OnSun, modifier = Modifier.size(15.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(b.def.title, style = MType.Body.copy(color = MColors.Text))
                    Text(b.def.description, style = MType.Small)
                }
            }
        }
    }
}

@Composable
private fun MatchedRuns(record: ActivityRecord, matches: List<ActivityRecord>) {
    val byTime = matches.sortedBy { it.movingMs }
    val rank = byTime.indexOfFirst { it.id == record.id } + 1
    val best = byTime.first()
    val maxMs = matches.maxOf { it.movingMs }.toFloat()
    Spacer(Modifier.height(28.dp))
    Row(Modifier.fillMaxWidth()) {
        Text("Same route, ${matches.size} times", style = MType.Small, modifier = Modifier.weight(1f))
        Text("Best ${Format.duration(best.movingMs)}", style = MType.Small.copy(color = MColors.Accent))
    }
    Spacer(Modifier.height(8.dp))
    Text(
        when (rank) {
            1 -> "Your fastest time on this route."
            2 -> "2nd fastest of ${matches.size} on this route."
            3 -> "3rd fastest of ${matches.size} on this route."
            else -> "${rank}th of ${matches.size} on this route."
        },
        style = MType.Heading,
    )
    Spacer(Modifier.height(14.dp))
    Row(
        Modifier.fillMaxWidth().height(90.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        matches.takeLast(12).forEach { m ->
            val isThis = m.id == record.id
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height((70 * (m.movingMs / maxMs)).coerceAtLeast(6f).dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isThis) MColors.Chart else if (m.id == best.id) MColors.AccentDim else MColors.Bar)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    Format.duration(m.movingMs),
                    style = MType.Small.copy(fontSize = MType.Small.fontSize * 0.75f, color = if (isThis) MColors.Accent else MColors.Faint),
                    maxLines = 1,
                )
            }
        }
    }
    Text("Shorter bars are faster. Oldest to newest.", style = MType.Small.copy(color = MColors.Faint, fontSize = MType.Small.fontSize * 0.8f), modifier = Modifier.padding(top = 6.dp))
}

private data class SplitRow(val label: String, val secPerKm: Double)

@Composable
private fun Splits(record: ActivityRecord, splits: Triple<List<Long>, Double, Long>) {
    val (full, partialM, partialMs) = splits
    val rows = full.mapIndexed { i, ms -> SplitRow("${i + 1}", ms / Format.unitMeters) }.toMutableList()
    if (partialM >= 50 && partialMs > 0) rows += SplitRow(Format.km(partialM), partialMs / partialM)
    if (rows.isEmpty()) return

    val fastest = rows.minOf { it.secPerKm }
    Spacer(Modifier.height(28.dp))
    Row(Modifier.fillMaxWidth()) {
        Text("Splits", style = MType.Heading, modifier = Modifier.weight(1f))
        Text(if (record.sport.showsSpeed) Format.speedUnit else "Pace ${Format.paceUnit}", style = MType.Small)
    }
    Spacer(Modifier.height(12.dp))
    rows.forEach { row ->
        val isFastest = row.secPerKm == fastest && rows.size > 1
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(row.label, style = MType.Number.copy(color = MColors.Muted), modifier = Modifier.width(48.dp))
            Box(
                Modifier
                    .weight(1f)
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(MColors.Surface2)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth((fastest / row.secPerKm).toFloat().coerceIn(0.08f, 1f))
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(if (isFastest) MColors.Chart else MColors.Bar)
                )
            }
            Spacer(Modifier.width(14.dp))
            val value = if (record.sport.showsSpeed) Format.speedKmh(1000.0 / row.secPerKm) else Format.pace(row.secPerKm)
            Text(
                value,
                style = MType.Number.copy(color = if (isFastest) MColors.Accent else MColors.Text),
                modifier = Modifier.width(56.dp),
            )
        }
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MColors.Surface2,
        title = { Text(title, style = MType.Heading) },
        text = { Text(text, style = MType.Body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirm, style = MType.Button.copy(color = MColors.Danger))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", style = MType.Button.copy(color = MColors.Text))
            }
        },
    )
}

@Composable
private fun RenameDialog(initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MColors.Surface2,
        title = { Text("Rename activity", style = MType.Heading) },
        text = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MColors.Bg)
                    .border(1.dp, MColors.Stroke, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { if (it.length <= 60) text = it },
                    textStyle = MType.Heading,
                    singleLine = true,
                    cursorBrush = SolidColor(MColors.Accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.trim().ifEmpty { initial }) }) {
                Text("Save", style = MType.Button.copy(color = MColors.Accent))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", style = MType.Button.copy(color = MColors.Text))
            }
        },
    )
}

private val dateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE, MMM d, h:mm a", Locale.getDefault())

private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

private fun dateLabel(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).let {
        if (it.toLocalDate() == LocalDate.now()) "Today, ${it.format(timeFormatter)}" else it.format(dateFormatter)
    }
