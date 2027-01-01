package com.meridian.tracker.ui.screens

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meridian.tracker.data.ActivityStore
import com.meridian.tracker.data.HealthSync
import com.meridian.tracker.data.HeartRate
import com.meridian.tracker.data.Prefs
import com.meridian.tracker.tracking.HeartRateMonitor
import com.meridian.tracker.tracking.StepPermission
import com.meridian.tracker.ui.components.HorizontalHairline
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.SectionCard
import com.meridian.tracker.ui.components.pineHill
import com.meridian.tracker.ui.components.zoneBarColor
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val HOLD_TAG = "sensors-screen"

/** Settings › Watches & sensors: Bluetooth heart rate, Health Connect and step counting. */
@Composable
fun SensorsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onBack)

    val hr by HeartRateMonitor.state.collectAsStateWithLifecycle()
    val found by HeartRateMonitor.found.collectAsStateWithLifecycle()
    val scanning by HeartRateMonitor.scanning.collectAsStateWithLifecycle()
    val maxHr by Prefs.maxHr.collectAsStateWithLifecycle()
    val countSteps by Prefs.countSteps.collectAsStateWithLifecycle()
    val autoSync by Prefs.healthAutoSync.collectAsStateWithLifecycle()
    val lastSync by Prefs.healthLastSyncMs.collectAsStateWithLifecycle()
    val sync by HealthSync.state.collectAsStateWithLifecycle()
    val activities by ActivityStore.activities.collectAsStateWithLifecycle()

    var note by remember { mutableStateOf<String?>(null) }
    var typingMax by rememberSaveable { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var stepsAllowed by remember { mutableStateOf(StepPermission.granted(context)) }
    var healthConnected by remember { mutableStateOf(false) }
    val healthAvailability = remember(refresh) { HealthSync.availability(context) }
    val hasStepSensor = remember { StepPermission.hasSensor(context) }
    val suggestedMax = remember(activities) { HeartRate.suggestedMax(activities) }

    LaunchedEffect(refresh) { healthConnected = HealthSync.isConnected(context) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        stepsAllowed = StepPermission.granted(context)
        HeartRateMonitor.retry()
        refresh++
    }

    // Keep the sensor connected while this screen is open, so you can see it working.
    DisposableEffect(Unit) {
        HeartRateMonitor.acquire(context, HOLD_TAG)
        onDispose {
            HeartRateMonitor.stopScan()
            HeartRateMonitor.release(HOLD_TAG)
        }
    }

    // ---- Bluetooth: permission → Bluetooth on → search ----------------------------------------
    fun findSensor() {
        note = when {
            !HeartRateMonitor.isSupported(context) -> "This phone doesn't support Bluetooth heart-rate sensors"
            !HeartRateMonitor.bluetoothOn(context) -> "Turn on Bluetooth, then search again"
            !HeartRateMonitor.startScan(context) -> "Couldn't search. Try again in a moment"
            else -> null
        }
    }
    val enableBluetooth = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (HeartRateMonitor.bluetoothOn(context)) {
            HeartRateMonitor.retry()
            findSensor()
        }
    }
    fun startSearch() {
        if (!HeartRateMonitor.bluetoothOn(context) && HeartRateMonitor.isSupported(context)) {
            val launched = runCatching { enableBluetooth.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }.isSuccess
            if (!launched) note = "Turn on Bluetooth, then search again"
        } else {
            findSensor()
        }
    }
    val bluetoothPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) {
            HeartRateMonitor.retry()
            startSearch()
        } else {
            note = "Meridian needs Nearby devices permission to find heart-rate sensors"
        }
    }
    fun search() {
        if (!HeartRateMonitor.hasPermissions(context)) bluetoothPermission.launch(HeartRateMonitor.requiredPermissions())
        else startSearch()
    }

    // ---- Health Connect and steps permissions -------------------------------------------------
    val healthPermission = rememberLauncherForActivityResult(HealthSync.permissionContract()) { granted ->
        refresh++
        if (granted.isNotEmpty()) scope.launch {
            healthConnected = HealthSync.isConnected(context)
            if (healthConnected) HealthSync.sync(context)
        }
    }
    val stepPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        stepsAllowed = ok
        if (!ok) note = "Allow Physical activity in Android settings to count steps"
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MColors.Bg)
            .statusBarsPadding()
    ) {
        TopBar("Watches and sensors", onBack = onBack)

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            note?.let {
                Text(
                    it,
                    style = MType.Body.copy(color = MColors.OnPine, fontWeight = FontWeight.Bold),
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MColors.Pine)
                        .clickable { note = null }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }

            // ---- Live heart rate
            HeartCard(hr, scanning, onSearch = { if (!scanning) search() }, onForget = { HeartRateMonitor.forget() })
            if (scanning || found.isNotEmpty()) {
                PlanLabel(if (scanning) "Searching nearby" else "Found nearby")
                SectionCard(Modifier.fillMaxWidth()) {
                    Column {
                        if (found.isEmpty()) Text("Looking for heart rate straps, and watches that are broadcasting.", style = MType.Body, modifier = Modifier.padding(16.dp))
                        found.forEachIndexed { i, device ->
                            if (i > 0) HorizontalHairline()
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable(role = Role.Button, onClickLabel = "Connect") {
                                        HeartRateMonitor.choose(device)
                                        note = "Connecting to ${device.name}"
                                    }
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(device.name, style = MType.Heading.copy(fontSize = 16.5.sp), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                SignalBars(device.rssi)
                            }
                        }
                    }
                }
            }
            Explain(
                "Which sensors work?",
                "Chest straps from Polar, Garmin, Wahoo, Coospo and others, and watches that broadcast heart rate: " +
                    "Garmin (Broadcast Heart Rate), Coros, Polar, Suunto, Amazfit and some Huawei models. Turn " +
                    "broadcasting on in the watch first, then search. After that, Meridian connects by itself every time you record.",
            )

            // ---- Zones
            PlanLabel("Heart rate zones")
            SectionCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
                        Text("Max heart rate", style = MType.Heading.copy(fontSize = 16.5.sp), modifier = Modifier.weight(1f).alignByBaseline())
                        if (suggestedMax != null) Text("Highest recorded: $suggestedMax", style = MType.Small, modifier = Modifier.alignByBaseline())
                    }
                    Spacer(Modifier.height(8.dp))
                    Stepper(
                        "$maxHr", "", size = 40.sp,
                        onLess = { Prefs.setMaxHr(maxHr - 1) }, onMore = { Prefs.setMaxHr(maxHr + 1) },
                        less = "Lower", more = "Higher",
                        onType = { typingMax = true },
                    )
                    if (suggestedMax != null && suggestedMax > maxHr) {
                        TextLink("Use $suggestedMax, your highest recorded", modifier = Modifier.fillMaxWidth()) { Prefs.setMaxHr(suggestedMax) }
                    }
                    Spacer(Modifier.height(8.dp))
                    HeartRate.ZONES.forEach { zone ->
                        HorizontalHairline()
                        Row(Modifier.fillMaxWidth().heightIn(min = 46.dp).padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            ZoneNumber(zone.number)
                            Spacer(Modifier.width(12.dp))
                            Text(zone.name, style = MType.Heading.copy(fontSize = 16.5.sp), modifier = Modifier.weight(1f))
                            Text(HeartRate.zoneWords(zone, maxHr), style = MType.Body)
                        }
                    }
                }
            }
            Help("Don't know your max? The highest number you see during an all-out effort is a good guide.")

            // ---- Health Connect
            PlanLabel("From your watch")
            SectionCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(CircleShape).background(MColors.Surface2), contentAlignment = Alignment.Center) {
                            Icon(MIcons.Sync, contentDescription = null, tint = MColors.Text, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("Health Connect", style = MType.Heading.copy(fontSize = 16.5.sp))
                            Text(
                                when {
                                    healthAvailability == HealthSync.Availability.UNAVAILABLE -> "Not available on this phone"
                                    healthAvailability == HealthSync.Availability.NEEDS_INSTALL -> "Not installed yet"
                                    !healthConnected -> "Not connected"
                                    sync.running -> "Syncing"
                                    lastSync > 0 -> "Synced ${syncTime(lastSync)}"
                                    else -> "Connected"
                                },
                                style = MType.Small,
                            )
                        }
                        when {
                            healthAvailability == HealthSync.Availability.UNAVAILABLE -> Unit
                            healthAvailability == HealthSync.Availability.NEEDS_INSTALL -> Outlined("Install") { openPlayStore(context) }
                            !healthConnected -> Outlined("Connect") {
                                runCatching { healthPermission.launch(HealthSync.permissions) }.onFailure { note = "Couldn't open Health Connect" }
                            }
                            else -> Outlined(if (sync.running) "Syncing" else "Sync now") { if (!sync.running) scope.launch { HealthSync.sync(context) } }
                        }
                    }
                    sync.message?.let { Text(it, style = MType.Body.copy(color = MColors.Text), modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) }
                    if (healthConnected) {
                        HorizontalHairline()
                        ToggleRow("Sync when Meridian opens", "New watch workouts show up by themselves.", autoSync) {
                            Prefs.setHealthAutoSync(it)
                        }
                        HorizontalHairline()
                        LinkRow("Choose what's shared", "Opens Health Connect's own settings.") {
                            runCatching { context.startActivity(HealthSync.settingsIntent()) }
                                .onFailure { note = "Couldn't open Health Connect" }
                        }
                    }
                }
            }
            if (!healthConnected) Help(
                "Your watch app saves workouts to Health Connect on this phone. Meridian reads them, with the map when " +
                    "the app shares it, and adds your watch's heart rate to runs you record here."
            )
            WatchSetupHelp()

            // ---- Steps
            PlanLabel("Steps")
            SectionCard(Modifier.fillMaxWidth()) {
                Column {
                    ToggleRow(
                        "Count steps",
                        when {
                            !hasStepSensor -> "This phone has no step sensor. Steps from a watch still come through Health Connect."
                            else -> "Steps and cadence for runs and walks. Uses almost no battery."
                        },
                        countSteps && hasStepSensor,
                    ) { on ->
                        Prefs.setCountSteps(on)
                        if (on && !stepsAllowed) StepPermission.permission?.let { stepPermission.launch(it) }
                    }
                    if (countSteps && hasStepSensor && !stepsAllowed) {
                        HorizontalHairline()
                        LinkRow(
                            "Allow Physical activity",
                            "Android asks once before apps can count steps.",
                            badge = "Allow",
                            badgeWarn = true,
                        ) { StepPermission.permission?.let { stepPermission.launch(it) } }
                    }
                }
            }
            Help("Keep your phone in a pocket or armband for the most accurate count. Steps aren't counted on rides or while paused.")

            Spacer(Modifier.height(24.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }

    if (typingMax) NumberDialog(
        "Max heart rate", "Beats a minute", "$maxHr", "bpm",
        check = { v -> if (v in 140.0..230.0) null else "Enter a number from 140 to 230." },
        onSet = { Prefs.setMaxHr(it.roundToInt()); typingMax = false },
        onDismiss = { typingMax = false },
    )
}

/** The heart rate coming in right now, or what's needed to get one. */
@Composable
private fun HeartCard(hr: HeartRateMonitor.HrState, scanning: Boolean, onSearch: () -> Unit, onForget: () -> Unit) {
    val live = hr.status == HeartRateMonitor.Status.CONNECTED && hr.bpm != null
    Column(Modifier.fillMaxWidth().pineHill(RoundedCornerShape(28.dp), seed = 4).padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    hr.device?.name?.let { if (live) "$it, connected" else it } ?: "Live heart rate",
                    style = MType.Body.copy(color = MColors.OnPineMuted), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (live) Row {
                    Text("${hr.bpm}", style = MType.Figure.copy(color = MColors.Sun, fontSize = 60.sp, lineHeight = 66.sp, letterSpacing = (-0.06).em), modifier = Modifier.alignByBaseline())
                    Text(" bpm", style = MType.Unit.copy(color = MColors.OnPine, fontSize = 18.sp), modifier = Modifier.alignByBaseline())
                }
                val say = when (hr.status) {
                    HeartRateMonitor.Status.NONE -> "Pair a strap or watch to see your heart rate while you record."
                    HeartRateMonitor.Status.IDLE -> "Not connected."
                    HeartRateMonitor.Status.NO_PERMISSION -> "Meridian needs the Nearby devices permission."
                    HeartRateMonitor.Status.BLUETOOTH_OFF -> "Bluetooth is off."
                    HeartRateMonitor.Status.CONNECTING -> "Connecting. Make sure it's on and nearby."
                    HeartRateMonitor.Status.CONNECTED -> if (!live) "Connected. Waiting for your heart rate." else if (!hr.contact) "The strap isn't touching your skin. Wet the contacts." else null
                    HeartRateMonitor.Status.NO_SIGNAL -> "Connected, but no heart rate. Is broadcasting on?"
                }
                if (say != null) Text(say, style = MType.Heading.copy(color = MColors.OnPine))
            }
            Icon(
                if (live) MIcons.HeartFilled else MIcons.Heart, contentDescription = null,
                tint = if (live) MColors.Dark.ember else MColors.OnPineMuted, modifier = Modifier.size(40.dp),
            )
        }
        if (hr.device == null) {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) { HeroStart(if (scanning) "Searching" else "Find a sensor", MIcons.Bluetooth, onSearch) }
        } else Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val permission = hr.status == HeartRateMonitor.Status.NO_PERMISSION
            CardLink(if (permission) "Allow" else if (scanning) "Searching" else "Change sensor", onSearch)
            CardLink("Forget", onForget)
        }
    }
}

@Composable
private fun CardLink(label: String, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).padding(end = 4.dp), contentAlignment = Alignment.Center) {
        Text(label, style = MType.Button.copy(color = MColors.OnPine))
    }
}

@Composable
private fun Outlined(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .border(1.5.dp, MColors.Muted, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = MType.Button.copy(color = MColors.Text)) }
}

/** The same colours as the zone chart after a run, from calm green to hard ember. */
@Composable
private fun ZoneNumber(zone: Int) {
    val dot = zoneBarColor(zone).compositeOver(MColors.Surface)
    Box(Modifier.size(30.dp).clip(CircleShape).background(dot), contentAlignment = Alignment.Center) {
        // Dark or light ink, whichever reads better on this dot.
        Text("$zone", style = MType.Figure.copy(color = if (dot.luminance() > 0.21f) Color(0xFF12231C) else Color.White, fontSize = 14.sp))
    }
}

@Composable
private fun SignalBars(rssi: Int) {
    val level = when {
        rssi >= -60 -> 3
        rssi >= -75 -> 2
        else -> 1
    }
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        (1..3).forEach { i ->
            Box(
                Modifier
                    .width(4.dp)
                    .height((4 + i * 4).dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(if (i <= level) MColors.Accent else MColors.Stroke)
            )
        }
    }
}

@Composable
private fun Help(text: String) {
    Text(text, style = MType.Small, modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp))
}

/** A question that opens its answer. */
@Composable
private fun Explain(question: String, answer: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextLink(question) { open = !open }
    if (open) Text(answer, style = MType.Small, modifier = Modifier.padding(horizontal = 8.dp).padding(bottom = 8.dp))
}

@Composable
private fun WatchSetupHelp() {
    var open by rememberSaveable { mutableStateOf(false) }
    TextLink(if (open) "Hide watch setup" else "How to set up your watch app") { open = !open }
    if (open) {
        SectionCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                WatchLine("Fitbit and Pixel Watch", "In the Fitbit app, find Health Connect in its settings and allow exercise, heart rate and steps.")
                WatchLine("Garmin", "In Garmin Connect, open settings, Connected Apps, Health Connect and allow sharing. For live heart rate, also turn on Broadcast Heart Rate on the watch.")
                WatchLine("Samsung Galaxy Watch", "In Samsung Health, open settings, Health Connect and allow exercise, heart rate and steps.")
                WatchLine("Huawei and others", "If the watch app doesn't support Health Connect, use Bluetooth heart rate (if the watch can broadcast), or sync it to Strava and import your Strava archive.")
                Text("Menus differ between app versions. Look for \"Health Connect\" in your watch app's settings.", style = MType.Small)
            }
        }
    }
}

@Composable
private fun WatchLine(title: String, text: String) {
    Column(Modifier.padding(bottom = 14.dp)) {
        Text(title, style = MType.Heading.copy(fontSize = 16.5.sp))
        Text(text, style = MType.Small)
    }
}

private fun openPlayStore(context: Context) {
    runCatching { context.startActivity(HealthSync.installIntent()) }
        .onFailure { runCatching { context.startActivity(HealthSync.installWebIntent()) } }
}

private val syncFmt = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault())
private fun syncTime(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(syncFmt)
