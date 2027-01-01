package com.meridian.tracker.ui.screens

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meridian.tracker.data.ActivityStore
import com.meridian.tracker.data.Coach
import com.meridian.tracker.data.GoalMetric
import com.meridian.tracker.data.GoalProgress
import com.meridian.tracker.data.Goals
import com.meridian.tracker.data.Period
import com.meridian.tracker.data.Prefs
import com.meridian.tracker.data.Stats
import com.meridian.tracker.data.TodaySession
import com.meridian.tracker.data.ExtrasStore
import com.meridian.tracker.data.PlannedRoute
import com.meridian.tracker.tracking.Guide
import com.meridian.tracker.tracking.GuideLive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import com.meridian.tracker.tracking.GpsQuality
import com.meridian.tracker.tracking.HeartRateMonitor
import com.meridian.tracker.tracking.Sport
import com.meridian.tracker.tracking.StepPermission
import com.meridian.tracker.data.HeartRate
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.vector.ImageVector
import com.meridian.tracker.tracking.RecordStatus
import com.meridian.tracker.tracking.TrackingManager
import com.meridian.tracker.tracking.TrackingState
import com.meridian.tracker.tracking.Voice
import com.meridian.tracker.tracking.WorkoutProgress
import com.meridian.tracker.ui.Format
import com.meridian.tracker.ui.components.CircleIconButton
import com.meridian.tracker.ui.components.GpsPill
import com.meridian.tracker.ui.components.HoldButton
import com.meridian.tracker.ui.components.HillShape
import com.meridian.tracker.ui.components.HorizontalHairline
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.MapMode
import com.meridian.tracker.ui.components.PillButton
import com.meridian.tracker.ui.components.Ring
import com.meridian.tracker.ui.components.RouteMap
import com.meridian.tracker.ui.components.SportSelector
import com.meridian.tracker.ui.components.StatCell
import com.meridian.tracker.ui.components.VerticalHairline
import com.meridian.tracker.ui.components.pineHill
import com.meridian.tracker.ui.components.tightDot
import com.meridian.tracker.ui.theme.LightStatusBarIcons
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

@Composable
fun RecordScreen(onOpenSettings: () -> Unit, onOpenRouteBuilder: () -> Unit, onOpenSensors: () -> Unit = onOpenSettings) {
    val state by TrackingManager.state.collectAsStateWithLifecycle()
    val guide by TrackingManager.guide.collectAsStateWithLifecycle()
    val live by TrackingManager.live.collectAsStateWithLifecycle()
    val workout by TrackingManager.workout.collectAsStateWithLifecycle()
    val savedRoutes by ExtrasStore.routes.collectAsStateWithLifecycle()
    var pickingRoute by remember { mutableStateOf(false) }
    val activities by ActivityStore.activities.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val density = LocalDensity.current
    val hr by HeartRateMonitor.state.collectAsStateWithLifecycle()
    val countSteps by Prefs.countSteps.collectAsStateWithLifecycle()
    val plan by ExtrasStore.plan.collectAsStateWithLifecycle()
    val monthly by ExtrasStore.monthly.collectAsStateWithLifecycle()
    val goals by ExtrasStore.goals.collectAsStateWithLifecycle()
    val restDays by ExtrasStore.restDays.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val session = remember(plan, monthly, activities, today) { TodaySession.of(plan, monthly, activities, today) }
    val askedSteps by Prefs.askedSteps.collectAsStateWithLifecycle()

    // Live heart rate on this screen too, so you can check the strap before you start.
    DisposableEffect(Unit) {
        HeartRateMonitor.acquire(context, "record-screen")
        onDispose { HeartRateMonitor.release("record-screen") }
    }

    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(500)
        }
    }

    var follow by rememberSaveable { mutableStateOf(true) }
    var locked by rememberSaveable { mutableStateOf(false) }
    // Drag the handle down (or tap it) for a smaller panel and more map; up to bring details back.
    var collapsed by rememberSaveable { mutableStateOf(false) }
    var countdown by rememberSaveable { mutableStateOf<Int?>(null) }
    val countdownEnabled by Prefs.countdown.collectAsStateWithLifecycle()
    val keepScreenOn by Prefs.keepScreenOn.collectAsStateWithLifecycle()
    val view = LocalView.current
    val keepAwake = keepScreenOn && state.status != RecordStatus.IDLE
    DisposableEffect(keepAwake) {
        view.keepScreenOn = keepAwake
        onDispose { view.keepScreenOn = false }
    }
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(countdown) {
        val n = countdown ?: return@LaunchedEffect
        if (n <= 0) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(350) // let "GO" land
            TrackingManager.startRecording(context)
            countdown = null
        } else {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(900)
            countdown = n - 1
        }
    }
    // Starting a sport that counts toward today's session makes that session your target.
    val target = guide.target ?: session?.target?.takeIf { !session.done && state.sport in session.sports }
    var guided by rememberSaveable(today) { mutableStateOf(true) }
    fun beginStart() {
        follow = true
        TrackingManager.setTarget(if (guided) target else target?.copy(workout = null))
        if (countdownEnabled) countdown = 3 else TrackingManager.startRecording(context)
    }
    // Ask for "Physical activity" once, the first time you start a run or walk, so steps can be counted.
    val stepAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { beginStart() }
    fun onStartPressed() {
        val perm = StepPermission.permission
        val wantSteps = state.sport != Sport.RIDE && (countSteps || !state.sport.usesGps) && !askedSteps && perm != null &&
            !StepPermission.granted(context) && StepPermission.hasSensor(context)
        if (wantSteps) {
            Prefs.setAskedSteps()
            stepAsk.launch(perm)
        } else {
            beginStart()
        }
    }

    var panelHeightPx by remember { mutableIntStateOf(0) }
    val panelHeight = with(density) { panelHeightPx.toDp() }
    var heroHeightPx by remember { mutableIntStateOf(0) }
    val idle = state.status == RecordStatus.IDLE
    val topHeight = if (idle) with(density) { heroHeightPx.toDp() } else 96.dp
    LightStatusBarIcons(idle)

    LaunchedEffect(state.status) {
        if (state.status != RecordStatus.RECORDING) locked = false
    }

    GpsWarmup(enabled = state.status == RecordStatus.IDLE && state.sport.usesGps)

    val quality = state.gpsQuality(now)

    Box(
        Modifier
            .fillMaxSize()
            .background(MColors.Bg)
    ) {
        if (!state.sport.usesGps) {
            IndoorBackdrop(Modifier.fillMaxSize())
        } else RouteMap(
            points = state.points,
            fix = state.lastFix,
            mode = MapMode.FOLLOW,
            follow = follow,
            onUserPan = { follow = false },
            controlsBottomPadding = panelHeight + 8.dp,
            controlsTopPadding = topHeight,
            plannedRoute = guide.route?.points,
            ghost = live.ghostPos,
            modifier = Modifier.fillMaxSize(),
        )

        if (idle) {
            TodayHero(
                session = session,
                sport = state.sport,
                weekM = activities.filter { it.startTimeMs >= startOfWeekMs() }.sumOf { it.distanceM },
                weekGoal = goals.firstOrNull { it.period == Period.WEEK && it.metric == GoalMetric.DISTANCE }?.let { Goals.progress(it, activities, today) },
                streak = Coach.currentDayStreak(activities, today, rest = restDays),
                activeToday = activities.any { Stats.localDate(it.startTimeMs, ZoneId.systemDefault()) == today },
                onOpenSettings = onOpenSettings,
                modifier = Modifier.onSizeChanged { heroHeightPx = it.height },
            )
            if (state.sport.usesGps) GpsPill(quality, null, Modifier.padding(start = 16.dp, top = topHeight))
        } else {
            // Top scrim + bar
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(Brush.verticalGradient(listOf(MColors.Bg, MColors.Bg.copy(alpha = 0f))))
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 24.dp, end = 16.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Meridian", style = MType.Heading, modifier = Modifier.weight(1f))
                if (state.sport.usesGps) GpsPill(quality, state.lastFix?.accuracy)
            }
        }

        // Recenter
        AnimatedVisibility(
            visible = !follow && state.sport.usesGps,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = panelHeight + 16.dp),
        ) {
            CircleIconButton(MIcons.Locate, "Center on my location", onClick = { follow = true })
        }

        // Bottom panel
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { panelHeightPx = it.height }
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(MColors.Surface)
                .navigationBarsPadding()
                .animateContentSize(tween(220))
                .padding(bottom = 16.dp),
        ) {
            if (idle) Spacer(Modifier.height(20.dp)) else PanelHandle(collapsed = collapsed, onToggle = { collapsed = it })

            AnimatedContent(
                targetState = idle,
                transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(200)) },
                label = "panel",
            ) { showIdle ->
                if (showIdle) {
                    IdlePanel(
                        state = state,
                        quality = quality,
                        guide = guide,
                        guided = guided.takeIf { target?.workout != null },
                        onGuided = { guided = it },
                        hr = hr,
                        onOpenSensors = onOpenSensors,
                        onPickRoute = { pickingRoute = true },
                        onStart = { onStartPressed() },
                    )
                } else {
                    LivePanel(
                        state = state,
                        collapsed = collapsed,
                        guide = guide,
                        live = live,
                        workout = workout,
                        now = now,
                        locked = locked,
                        sensorPaired = hr.device != null,
                        onLock = { locked = true },
                    )
                }
            }
        }

        if (locked) LockOverlay(onUnlock = { locked = false })

        if (pickingRoute) {
            RoutePicker(
                routes = savedRoutes,
                onPick = { TrackingManager.setRoute(it); pickingRoute = false },
                onNew = { pickingRoute = false; onOpenRouteBuilder() },
                onDismiss = { pickingRoute = false },
            )
        }

        countdown?.let { n ->
            CountdownOverlay(
                value = n,
                onSkip = { countdown = 0 },
                onCancel = { countdown = null },
            )
        }
    }
}

/** Stand-in for the map on indoor sports, which have no route. */
@Composable
private fun IndoorBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier.background(Brush.verticalGradient(listOf(MColors.Bg, MColors.Surface))),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 160.dp)) {
            Text("Indoor", style = MType.Title.copy(color = MColors.Muted))
            Spacer(Modifier.height(4.dp))
            Text("No route, no GPS", style = MType.Small)
        }
    }
}

// ---- Panel handle ------------------------------------------------------------------------------

/** The grabber: tap it, or drag it down / up, to make the panel smaller or bigger. */
@Composable
private fun PanelHandle(collapsed: Boolean, onToggle: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(collapsed)
    var drag by remember { mutableFloatStateOf(0f) }
    Box(
        Modifier
            .fillMaxWidth()
            .height(26.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClickLabel = if (collapsed) "Show more" else "Show less",
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle(!collapsed)
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        val threshold = 24.dp.toPx()
                        if (drag > threshold && !current) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggle(true)
                        } else if (drag < -threshold && current) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggle(false)
                        }
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        drag += amount
                    },
                )
            }
            .semantics { stateDescription = if (collapsed) "Compact" else "Expanded" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 40.dp, height = 4.dp)
                .clip(CircleShape)
                .background(if (collapsed) MColors.Accent.copy(alpha = 0.7f) else MColors.Stroke)
        )
    }
}

// ---- Idle --------------------------------------------------------------------------------------

/** The pine hill at the top: what today asks for, how the week is going, and your streak. */
@Composable
private fun TodayHero(
    session: TodaySession?,
    sport: Sport,
    weekM: Double,
    weekGoal: GoalProgress?,
    streak: Int,
    activeToday: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .pineHill(HillShape)
            .statusBarsPadding()
            .padding(start = 24.dp, end = 8.dp, bottom = 72.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Meridian", style = MType.Heading.copy(color = MColors.OnPine, fontSize = 19.sp), modifier = Modifier.weight(1f))
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onOpenSettings)
                    .semantics { contentDescription = "Settings" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(MIcons.Settings, contentDescription = null, tint = MColors.OnPine, modifier = Modifier.size(22.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, end = 12.dp)) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                val soft = MType.Small.copy(color = MColors.OnPineMuted)
                Text(if (session == null || session.isRest) "Today" else if (session.done) "Today's session is done" else "Today's session", style = soft)
                Text(
                    session?.title ?: "No plan today",
                    style = MType.Title.copy(color = MColors.OnPine, fontSize = 28.sp, lineHeight = 32.sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                session?.target?.let { t ->
                    Row {
                        Text(
                            tightDot(t.shownDistanceM?.let { Format.dist1(it) } ?: "${t.shownMinutes}"),
                            style = MType.Figure.copy(color = MColors.Sun, fontSize = 42.sp, lineHeight = 50.sp, letterSpacing = (-0.06).em),
                            modifier = Modifier.alignByBaseline(),
                        )
                        Text(
                            if (t.distanceM != null) " ${Format.distUnit}" else " min",
                            style = MType.Unit.copy(color = MColors.OnPine, fontSize = 17.sp),
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                }
                Text(
                    when {
                        session == null -> "Any distance counts."
                        session.done -> "Nice work. Anything more is a bonus."
                        else -> session.detail
                    },
                    style = soft,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            WeekRing(weekM, weekGoal, comingM = if (session != null && !session.done && !session.isRest) session.distanceM else 0.0)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(MIcons.Flame, contentDescription = null, tint = MColors.Sun, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            val days = "$streak-day streak."
            Text(
                when {
                    activeToday -> if (streak > 1) "$days Nice work." else "Day 1 of a new streak."
                    streak == 0 -> "${sport.verb} today to start a streak."
                    session?.isRest == true -> "$days Resting today won't break it."
                    else -> "$days ${sport.verb} today to make it ${streak + 1}."
                },
                style = MType.Body.copy(color = MColors.OnPine, fontWeight = FontWeight.Bold),
            )
        }
    }
}

private val Sport.verb: String get() = if (isRunning) "Run" else label

/** This week's distance against your weekly goal. The quieter arc shows where today's session would take you. */
@Composable
private fun WeekRing(weekM: Double, goal: GoalProgress?, comingM: Double) {
    val done = goal?.value ?: weekM
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(118.dp), contentAlignment = Alignment.Center) {
            Ring(
                fraction = goal?.fraction?.toFloat() ?: 0f,
                color = MColors.Sun,
                track = Color.Black.copy(alpha = 0.25f),
                ghost = goal?.let { ((done + comingM) / it.goal.target).toFloat() } ?: 0f,
                ghostColor = MColors.Contour,
                modifier = Modifier.fillMaxSize(),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tightDot(Format.dist1(done)), style = MType.Figure.copy(color = MColors.OnPine, fontSize = 24.sp, lineHeight = 28.sp), maxLines = 1)
                Text(
                    goal?.let { "of ${Format.dist1(it.goal.target).removeSuffix(".0")} ${Format.distUnit}" } ?: Format.distUnit,
                    style = MType.Small.copy(color = MColors.OnPineMuted, fontSize = 13.sp),
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text("This week", style = MType.Small.copy(color = MColors.OnPineMuted))
    }
}

@Composable
private fun IdlePanel(
    state: TrackingState,
    quality: GpsQuality,
    guide: Guide,
    /** Whether today's steps will be called out. Null when there are none. */
    guided: Boolean?,
    onGuided: (Boolean) -> Unit,
    hr: HeartRateMonitor.HrState,
    onOpenSensors: () -> Unit,
    onPickRoute: () -> Unit,
    onStart: () -> Unit,
) {
    val indoor = !state.sport.usesGps
    val context = LocalContext.current
    val stepsReady = StepPermission.granted(context) || !StepPermission.hasSensor(context)
    Column(Modifier.fillMaxWidth()) {
        SportSelector(state.sport, onSelect = TrackingManager::setSport, modifier = Modifier.fillMaxWidth(), edge = 16.dp)
        Column(Modifier.padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                GuideItem(
                    MIcons.Route,
                    guide.route?.let { if (guide.ghost != null) "Ghost: ${it.name}" else it.name } ?: "Follow a route",
                    onClick = onPickRoute,
                    onClear = if (guide.route != null) ({ TrackingManager.setRoute(null) }) else null,
                    modifier = Modifier.weight(1f),
                )
                if (hr.device != null) HeartItem(hr, onClick = onOpenSensors, modifier = Modifier.weight(1f))
            }
            guide.target?.let { t ->
                val amount = t.shownDistanceM?.let { "${Format.dist1(it)} ${Format.distUnit}" } ?: "${t.shownMinutes} min"
                GuideItem(MIcons.Flag, "Target: $amount", onClick = null, onClear = { TrackingManager.setTarget(null) })
            }
            if (guided != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .toggleable(guided, role = Role.Switch, onValueChange = onGuided)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(MIcons.Pulse, contentDescription = null, tint = if (guided) MColors.Accent else MColors.Muted, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Guide me through each step",
                        style = MType.Body.copy(color = if (guided) MColors.Text else MColors.Muted, fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f),
                    )
                    MSwitch(guided)
                }
            }
            val hint = when {
                indoor && stepsReady -> "Distance comes from your steps. You can set it to the treadmill's number afterwards."
                indoor -> "Allow Physical activity when asked so steps can measure distance, or enter it afterwards."
                quality == GpsQuality.SEARCHING -> "Still finding GPS. Step outside for a faster lock."
                quality == GpsQuality.WEAK -> "GPS is weak. Recording tidies up once it improves."
                else -> null
            }
            if (hint != null) Text(hint, style = MType.Small, modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 2.dp))
            Spacer(Modifier.height(10.dp))
            StartButton("Start ${state.sport.label.lowercase()}", onStart)
        }
    }
}

@Composable
private fun StartButton(label: String, onStart: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .shadow(8.dp, CircleShape)
            .background(MColors.Sun)
            .clickable(role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onStart()
            },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(MIcons.Play, contentDescription = null, tint = MColors.OnSun, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, style = MType.Button.copy(color = MColors.OnSun, fontSize = 20.sp, lineHeight = 26.sp))
    }
}

// ---- Recording / paused -------------------------------------------------------------------------

@Composable
private fun LivePanel(
    state: TrackingState,
    collapsed: Boolean,
    guide: Guide,
    live: GuideLive,
    workout: WorkoutProgress?,
    now: Long,
    locked: Boolean,
    sensorPaired: Boolean,
    onLock: () -> Unit,
) {
    val paused = state.status == RecordStatus.PAUSED
    val avgPace = if (state.distanceM >= 50 && state.movingMs > 0) {
        (state.movingMs / 1000.0) / (state.distanceM / 1000.0)
    } else {
        null
    }
    val avgSpeed = if (state.movingMs > 0) state.distanceM / (state.movingMs / 1000.0) else 0.0
    // In a guided workout the step is the big number, and the total steps back.
    val heroSize = if (workout == null) 64.sp else 46.sp
    val hero = MType.Figure.copy(fontSize = heroSize, lineHeight = heroSize * 1.1f, letterSpacing = (-0.07).em)

    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            StatusChip(paused = paused, sportLabel = state.sport.label)
            Spacer(Modifier.weight(1f))
            if (!paused && !locked) {
                val context = LocalContext.current
                val voiceMode by Prefs.voice.collectAsStateWithLifecycle()
                val muted by TrackingManager.voiceMuted.collectAsStateWithLifecycle()
                // Only there when Meridian could speak: headphones come and go mid-run.
                if (remember(voiceMode, now / 3_000) { Voice.allowed(context) }) {
                    CircleIconButton(
                        if (muted) MIcons.Muted else MIcons.Sound,
                        if (muted) "Turn voice on" else "Mute voice",
                        onClick = TrackingManager::toggleVoice,
                        size = 48.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                CircleIconButton(MIcons.Lock, "Lock screen", onClick = onLock, size = 48.dp)
            } else {
                Spacer(Modifier.size(48.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        if (workout != null) {
            Spacer(Modifier.height(4.dp))
            StepCard(workout, guide.target, state, now, paused, locked)
            Spacer(Modifier.height(12.dp))
            if (!collapsed) {
                WorkoutStrip(workout, guide.target?.secPerM ?: 0.36, state, now)
                Spacer(Modifier.height(4.dp))
            }
        }

        // Distance with the pause button beside it, so the big control sits right under your thumb.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                Text(
                    tightDot(Format.km(state.distanceM)),
                    style = hero.copy(color = if (paused) MColors.Muted else MColors.Text),
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(Modifier.width(6.dp))
                Text(Format.distUnit, style = MType.Unit.copy(fontSize = MType.Unit.fontSize * 1.2f), modifier = Modifier.padding(bottom = if (workout == null) 10.dp else 6.dp))
            }
            if (!paused && !locked) {
                Spacer(Modifier.width(8.dp))
                PauseButton(onPause = TrackingManager::pause)
            }
        }
        Spacer(Modifier.height(8.dp))
        HorizontalHairline()
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(vertical = 12.dp),
        ) {
            StatCell("Time", Format.duration(state.elapsedMs(now)), null, Modifier.weight(1f))
            VerticalHairline(Modifier.padding(horizontal = 10.dp))
            if (state.sport.showsSpeed) {
                StatCell("Speed", Format.speedKmh(state.currentSpeed), Format.speedUnit, Modifier.weight(1f))
            } else {
                StatCell("Pace", Format.paceFromSpeed(state.currentSpeed), Format.paceUnit, Modifier.weight(1f))
            }
            VerticalHairline(Modifier.padding(horizontal = 10.dp))
            StatCell("Climb", Format.meters(state.elevationGainM), "m", Modifier.weight(1f))
        }
        if (!collapsed && workout != null) {
            // Steps would crowd the panel here; your heart rate is worth the room.
            BodyRow(state.copy(steps = null), sensorPaired)
        } else if (!collapsed) {
            HorizontalHairline()
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(
                    if (state.sport.showsSpeed) "Average ${Format.speedKmh(avgSpeed)} ${Format.speedUnit}" else "Average ${Format.pace(avgPace)} ${Format.paceUnit}",
                    style = MType.Small,
                    modifier = Modifier.weight(1f),
                )
                Text("Moving ${Format.duration(state.movingMs)}", style = MType.Small)
            }
            BodyRow(state, sensorPaired)
        }
        // The route / ghost / target guide stays visible even when compact: it's what you follow.
        LiveGuide(state, if (workout == null) guide else guide.copy(target = null), live)

        if (paused && !locked) {
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PillButton(
                    "Resume",
                    onClick = TrackingManager::resume,
                    icon = MIcons.Play,
                    modifier = Modifier.weight(1f),
                    height = 58.dp,
                )
                HoldButton(
                    "Hold to finish",
                    onConfirm = TrackingManager::finish,
                    icon = MIcons.Flag,
                    modifier = Modifier.weight(1f),
                    height = 58.dp,
                )
            }
        }
        // Room for the lock screen's "Hold to unlock" button, so it never covers your stats.
        if (locked) Spacer(Modifier.height(88.dp))
    }
}

// ---- Heart rate and steps ----------------------------------------------------------------------

@Composable
private fun BodyRow(state: TrackingState, sensorPaired: Boolean) {
    val bpm = state.heartRate
    val steps = state.steps
    if (bpm == null && steps == null && !sensorPaired) return
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (bpm != null) {
            MetricPill(MIcons.HeartFilled, "$bpm", "bpm, zone ${HeartRate.zoneOf(bpm)}", highlight = true)
        } else if (sensorPaired) {
            MetricPill(MIcons.Heart, "–", "bpm", highlight = false)
        }
        if (steps != null) {
            val cadence = state.cadence?.takeIf { it > 0 }
            MetricPill(MIcons.Steps, Format.count(steps), if (cadence != null) "steps, $cadence a minute" else "steps", highlight = false)
        }
    }
}

@Composable
private fun MetricPill(icon: ImageVector, value: String, unit: String, highlight: Boolean) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(if (highlight) MColors.EmberSoft else MColors.Surface2)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (highlight) MColors.Ember else MColors.Accent, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(7.dp))
        Text(value, style = MType.Figure)
        Spacer(Modifier.width(5.dp))
        Text(unit, style = MType.Small.copy(color = if (highlight) MColors.Ember else MColors.Muted), maxLines = 1)
    }
}

@Composable
private fun HeartItem(hr: HeartRateMonitor.HrState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bpm = hr.bpm
    val live = hr.status == HeartRateMonitor.Status.CONNECTED && bpm != null
    val label = when {
        live -> "Strap $bpm"
        hr.status == HeartRateMonitor.Status.BLUETOOTH_OFF -> "Bluetooth is off"
        hr.status == HeartRateMonitor.Status.NO_PERMISSION -> "Allow nearby devices"
        hr.status == HeartRateMonitor.Status.NO_SIGNAL -> "No heart rate"
        else -> "Connecting"
    }
    GuideItem(if (live) MIcons.HeartFilled else MIcons.Heart, label, onClick = onClick, onClear = null, modifier = modifier, tint = if (live) MColors.Ember else MColors.Muted)
}

@Composable
private fun PauseButton(onPause: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Box(
        Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(MColors.Sun)
            .clickable(role = Role.Button, onClickLabel = "Pause") {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onPause()
            }
            .semantics { contentDescription = "Pause" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(MIcons.Pause, contentDescription = null, tint = MColors.OnSun, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun StatusChip(paused: Boolean, sportLabel: String) {
    val blink = rememberInfiniteTransition(label = "rec")
    val alpha by blink.animateFloat(
        initialValue = 1f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "recAlpha",
    )
    Row(
        Modifier
            .clip(CircleShape)
            .background(if (paused) MColors.Surface2 else MColors.Accent.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (paused) MColors.Muted else MColors.Accent.copy(alpha = alpha))
        )
        Spacer(Modifier.width(8.dp))
        Text(
            if (paused) "Paused" else "Recording ${sportLabel.lowercase()}",
            style = MType.Small.copy(color = if (paused) MColors.Muted else MColors.Accent),
        )
    }
}

// ---- Guides: route, ghost and today's target --------------------------------------------------

/** A quiet icon-and-text action under the sport row. */
@Composable
private fun GuideItem(icon: ImageVector, label: String, onClick: (() -> Unit)?, onClear: (() -> Unit)?, modifier: Modifier = Modifier, tint: Color = MColors.Muted) {
    val color = if (onClear != null) MColors.Text else MColors.Muted
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (onClear != null) MColors.Accent else tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            style = MType.Body.copy(color = color, fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (onClear != null) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onClear),
                contentAlignment = Alignment.Center,
            ) {
                Icon(MIcons.Close, contentDescription = "Remove $label", tint = MColors.Muted, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun LiveGuide(state: TrackingState, guide: Guide, live: GuideLive) {
    val target = guide.target
    val fraction = target?.let { t ->
        when {
            t.distanceM != null && t.distanceM > 0 -> state.distanceM / t.distanceM
            t.minutes != null && t.minutes > 0 -> state.movingMs / 60_000.0 / t.minutes
            else -> null
        }
    }
    val reached = fraction != null && fraction >= 1.0

    if (target == null && guide.route == null && guide.ghost == null) return
    Spacer(Modifier.height(14.dp))
    if (fraction != null) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                if (reached) "Target reached: ${target.title}" else "Target: ${target.title}",
                style = MType.Small.copy(color = MColors.Accent),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text("${(fraction.coerceAtMost(1.0) * 100).toInt()}%", style = MType.Small.copy(color = MColors.Text))
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(MColors.Surface2)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction.toFloat().coerceIn(0.02f, 1f))
                    .height(6.dp)
                    .background(MColors.Accent)
            )
        }
        Spacer(Modifier.height(10.dp))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        live.route?.let { r ->
            StatusPill(
                if (live.offRoute) "Off route by ${r.offRouteM.toInt()} m" else "${Format.km(r.remainingM)} ${Format.distUnit} to go",
                warn = live.offRoute,
            )
        }
        live.aheadSec?.let { s ->
            StatusPill(
                if (s >= 0) "${Format.duration(s * 1000)} ahead of your ghost" else "${Format.duration(-s * 1000)} behind your ghost",
                warn = false,
                good = s >= 0,
            )
        }
    }
}

@Composable
private fun StatusPill(text: String, warn: Boolean, good: Boolean = false) {
    Text(
        text,
        style = MType.Small.copy(color = if (warn) MColors.Bg else if (good) MColors.OnAccent else MColors.Text),
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(
                when {
                    warn -> MColors.Danger
                    good -> MColors.Accent
                    else -> MColors.Surface2
                }
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

@Composable
private fun RoutePicker(
    routes: List<PlannedRoute>,
    onPick: (PlannedRoute) -> Unit,
    onNew: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MColors.Surface2,
        title = { Text("Follow a route", style = MType.Heading) },
        text = {
            Column {
                if (routes.isEmpty()) {
                    Text("No saved routes yet. Draw one on the map and it will show up here.", style = MType.Body)
                }
                routes.take(8).forEach { r ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button) { onPick(r) }
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(MIcons.Map, contentDescription = null, tint = MColors.Accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(r.name, style = MType.Body.copy(color = MColors.Text), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${Format.km(r.distanceM)} ${Format.distUnit}", style = MType.Number)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onNew) { Text("Draw a new route", style = MType.Button.copy(color = MColors.Accent)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", style = MType.Button.copy(color = MColors.Text)) }
        },
    )
}

// ---- Countdown ---------------------------------------------------------------------------------

@Composable
private fun CountdownOverlay(value: Int, onSkip: () -> Unit, onCancel: () -> Unit) {
    BackHandler(onBack = onCancel)
    Box(
        Modifier
            .fillMaxSize()
            .background(MColors.Bg.copy(alpha = 0.94f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = "Start now",
                onClick = onSkip,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Get ready", style = MType.Small.copy(color = MColors.Accent))
            Spacer(Modifier.height(12.dp))
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    (fadeIn(tween(220)) + scaleIn(tween(320), initialScale = 1.5f)) togetherWith
                        (fadeOut(tween(160)) + scaleOut(tween(200), targetScale = 0.7f))
                },
                label = "countdown",
            ) { n ->
                Text(
                    if (n > 0) "$n" else "Go",
                    style = MType.Hero.copy(fontSize = MType.Hero.fontSize * 2.2f, lineHeight = MType.Hero.lineHeight * 2.2f),
                )
            }
        }
        Text(
            "Tap to start now",
            style = MType.Small,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 40.dp),
        )
    }
}

// ---- Lock --------------------------------------------------------------------------------------

@Composable
private fun LockOverlay(onUnlock: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MColors.Bg.copy(alpha = 0.18f))
            // Swallow every touch so pocket taps can't pause or pan.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            },
    ) {
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp)
                .clip(CircleShape)
                .background(MColors.Bg.copy(alpha = 0.85f))
                .border(1.dp, MColors.Stroke, CircleShape)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(MIcons.Lock, contentDescription = null, tint = MColors.Accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Screen locked", style = MType.Small.copy(color = MColors.Text))
        }
        HoldButton(
            "Hold to unlock",
            onConfirm = onUnlock,
            icon = MIcons.Unlock,
            height = 64.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 30.dp)
                .fillMaxWidth(),
        )
    }
}

private fun startOfWeekMs(): Long =
    LocalDate.now()
        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
