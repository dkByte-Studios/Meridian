package com.meridian.tracker.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meridian.tracker.data.ActivityStore
import com.meridian.tracker.data.DataTransfer
import com.meridian.tracker.data.ActivityMedia
import com.meridian.tracker.data.Prefs
import com.meridian.tracker.data.ExtrasStore
import com.meridian.tracker.ui.Format
import com.meridian.tracker.ui.components.CircleIconButton
import com.meridian.tracker.ui.components.HorizontalHairline
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.SectionCard
import com.meridian.tracker.tracking.VoiceMode
import com.meridian.tracker.ui.components.Segmented
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import com.meridian.tracker.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The pages behind Settings. */
enum class SettingsPage(val title: String, val icon: ImageVector) {
    RECORDING("Recording and voice", MIcons.Sound),
    LOOK("Look and units", MIcons.Contrast),
    YOU("You and privacy", MIcons.Lock),
    GEAR("Gear, sensors and maps", MIcons.Shoe),
    DATA("Backup and data", MIcons.Download),
}

/** What each page is set to, for the row that opens it. */
internal object SettingsSummary {
    fun recording(highAccuracy: Boolean, voice: VoiceMode): String =
        (if (highAccuracy) "Best GPS, " else "Battery-saving GPS, ") + when (voice) {
            VoiceMode.OFF -> "voice off"
            VoiceMode.HEADPHONES -> "voice in headphones"
            VoiceMode.ALWAYS -> "voice always on"
        }

    fun look(theme: ThemeMode, imperial: Boolean): String =
        (if (theme == ThemeMode.SYSTEM) "Follows your phone" else theme.label) + if (imperial) ", miles" else ", kilometres"

    fun you(weightKnown: Boolean, zones: Int): String =
        (if (weightKnown) "Weight set, " else "Weight not set, ") + when (zones) {
            0 -> "no privacy zones"
            1 -> "1 privacy zone"
            else -> "$zones privacy zones"
        }

    fun gear(inUse: Int, strapPaired: Boolean): String =
        (if (inUse == 0) "No gear yet" else "$inUse in use") + if (strapPaired) ", heart rate strap paired" else ""

    fun data(autoBackup: Boolean, failed: Boolean, lastBackupMs: Long, today: LocalDate, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String {
        if (!autoBackup) return "Automatic backup is off"
        if (failed) return "The last backup didn't work"
        if (lastBackupMs <= 0) return "Automatic backup is on"
        val at = Instant.ofEpochMilli(lastBackupMs).atZone(zone)
        val time = at.format(DateTimeFormatter.ofPattern("h:mm a", locale))
        return if (at.toLocalDate() == today) "Backed up today at $time" else "Backed up ${at.format(DateTimeFormatter.ofPattern("MMM d", locale))} at $time"
    }
}

/** [page] is the page that's open, or null for the list. The caller keeps it, so coming back from gear or maps lands where you left. */
@Composable
fun SettingsScreen(
    page: SettingsPage?,
    onPage: (SettingsPage?) -> Unit,
    onBack: () -> Unit,
    onOpenOfflineMaps: () -> Unit,
    onOpenSensors: () -> Unit,
    onOpenGear: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val leave = { if (page != null) onPage(null) else onBack() }
    BackHandler(onBack = leave)

    val imperial by Prefs.imperial.collectAsStateWithLifecycle()
    val highAccuracy by Prefs.highAccuracy.collectAsStateWithLifecycle()
    val voice by Prefs.voice.collectAsStateWithLifecycle()
    val keepScreenOn by Prefs.keepScreenOn.collectAsStateWithLifecycle()
    val countdown by Prefs.countdown.collectAsStateWithLifecycle()
    val autoBackup by Prefs.autoBackupUri.collectAsStateWithLifecycle()
    val lastBackup by Prefs.lastBackupMs.collectAsStateWithLifecycle()
    val backupError by DataTransfer.backupError.collectAsStateWithLifecycle()
    val backupVideos by Prefs.backupVideos.collectAsStateWithLifecycle()
    // Reading the media folders is disk work, so it happens off the main thread.
    val mediaSizes by produceState(0L to 0L) {
        value = withContext(Dispatchers.IO) { ActivityMedia.sizes() }
    }
    val weatherTag by Prefs.weatherTag.collectAsStateWithLifecycle()
    val themeMode by Prefs.themeMode.collectAsStateWithLifecycle()
    val body by Prefs.body.collectAsStateWithLifecycle()
    val zones by Prefs.zones.collectAsStateWithLifecycle()
    val hrDevice by Prefs.hrDevice.collectAsStateWithLifecycle()
    val gear by ExtrasStore.gear.collectAsStateWithLifecycle()
    val importStatus by DataTransfer.importStatus.collectAsStateWithLifecycle()
    val activities by ActivityStore.activities.collectAsStateWithLifecycle()

    var unrestricted by remember { mutableStateOf(isUnrestricted(context)) }
    var note by remember { mutableStateOf<String?>(null) }
    var showStravaHelp by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { unrestricted = isUnrestricted(context) }

    // ---- File pickers (Android's own picker: phone storage, Downloads, Google Drive…) --------
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) DataTransfer.startImport(context, uris)
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            note = runCatching { DataTransfer.exportAllGpx(context, uri) }
                .fold({ "Exported $it activities as GPX" }, { "Export failed" })
        }
    }
    val backupPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            note = runCatching { DataTransfer.writeBackup(context, uri) }
                .fold({ "Backed up $it activities" }, { "Backup failed" })
        }
    }
    val autoBackupPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            note = if (DataTransfer.enableAutoBackup(context, uri)) "Automatic backup is on" else "Couldn't write to that file"
        }
    }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            note = runCatching { DataTransfer.restore(context, uri) }
                .fold(
                    { r ->
                        (if (r.added == 0) "Nothing new to restore" else "Restored ${r.added} activities") +
                            if (r.unreadable > 0) ". ${r.unreadable} couldn't be read" else ""
                    },
                    { it.message ?: "Restore failed" },
                )
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MColors.Bg)
            .statusBarsPadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(MIcons.Back, "Back", onClick = leave)
            Spacer(Modifier.width(14.dp))
            Text(page?.title ?: "Settings", style = MType.Title.copy(fontSize = 26.sp, lineHeight = 32.sp), modifier = Modifier.semantics { heading() })
        }

        // Each page starts at its own top.
        key(page) {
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
                            .padding(top = 8.dp, bottom = 8.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MColors.Pine)
                            .clickable(onClickLabel = "Dismiss") { note = null }
                            .padding(horizontal = 18.dp, vertical = 13.dp),
                    )
                }
                when (page) {
                    null -> {
                        if (!unrestricted) {
                            FixCard(
                                "Recording may stop mid-run",
                                "Your phone's battery saving can close Meridian when the screen is off. Set Battery to Unrestricted.",
                                "Fix this",
                            ) { openAppSettings(context) }
                        }
                        val failed = backupError.takeIf { autoBackup != null }
                        failed?.let { FixCard("Your backup needs a look", it, "Open backup") { onPage(SettingsPage.DATA) } }
                        SectionCard(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            Column {
                                SettingsPage.entries.forEachIndexed { i, p ->
                                    if (i > 0) HorizontalHairline()
                                    LinkRow(
                                        p.title,
                                        when (p) {
                                            SettingsPage.RECORDING -> SettingsSummary.recording(highAccuracy, voice)
                                            SettingsPage.LOOK -> SettingsSummary.look(themeMode, imperial)
                                            SettingsPage.YOU -> SettingsSummary.you(body.weightKnown, zones.size)
                                            SettingsPage.GEAR -> SettingsSummary.gear(gear.count { !it.retired }, hrDevice != null)
                                            SettingsPage.DATA -> SettingsSummary.data(autoBackup != null, failed != null, lastBackup, LocalDate.now())
                                        },
                                        icon = p.icon,
                                    ) { onPage(p) }
                                }
                            }
                        }
                        About(activities.size, ActivityStore.storageBytes() + mediaSizes.first + mediaSizes.second)
                    }

                    SettingsPage.RECORDING -> {
                        Section("Voice while you record")
                        Segmented(
                            options = VoiceMode.entries.map { it.label },
                            selected = voice.ordinal,
                            onSelect = { Prefs.setVoice(VoiceMode.entries[it]) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val unit = if (imperial) "mile" else "kilometre"
                        Note(
                            when (voice) {
                                VoiceMode.OFF -> "Meridian stays quiet. Workout steps still buzz."
                                VoiceMode.HEADPHONES -> "Speaks your pace each $unit, workout steps and alerts, only when headphones are connected."
                                VoiceMode.ALWAYS -> "Speaks your pace each $unit, workout steps and alerts, out loud without headphones too."
                            } + if (voice == VoiceMode.OFF) "" else " It's your phone's own voice and works offline."
                        )
                        Section("Recording")
                        SectionCard(Modifier.fillMaxWidth()) {
                            Column {
                                ToggleRow(
                                    "Best GPS",
                                    if (highAccuracy) "Checks your location every second. Uses more battery."
                                    else "Now every 3 seconds. Easier on the battery for long rides.",
                                    highAccuracy,
                                ) { Prefs.setHighAccuracy(it) }
                                HorizontalHairline()
                                ToggleRow("Keep screen on", "The screen stays awake while you record.", keepScreenOn) { Prefs.setKeepScreenOn(it) }
                                HorizontalHairline()
                                ToggleRow("3-2-1 countdown", "A short count before recording starts.", countdown) { Prefs.setCountdown(it) }
                                HorizontalHairline()
                                ToggleRow(
                                    "Weather on activities",
                                    "From Open-Meteo. Sends only the start hour and your area, rounded to about 10 km.",
                                    weatherTag,
                                ) { Prefs.setWeatherTag(it) }
                                HorizontalHairline()
                                LinkRow(
                                    title = "Recording with the screen off",
                                    subtitle = if (unrestricted) "Battery is set to Unrestricted, so your phone won't stop it."
                                    else "Battery saving may stop it. Tap, then set Battery to Unrestricted.",
                                    badge = if (unrestricted) "OK" else "Fix",
                                    badgeWarn = !unrestricted,
                                    onClick = { openAppSettings(context) },
                                )
                            }
                        }
                    }

                    SettingsPage.LOOK -> {
                        Section("Light or dark")
                        Segmented(
                            options = ThemeMode.entries.map { it.label },
                            selected = themeMode.ordinal,
                            onSelect = { Prefs.setThemeMode(ThemeMode.entries[it]) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Note("System follows your phone. The map on Record and on your activities changes too. Other maps stay dark.")
                        Section("Units")
                        Segmented(
                            options = listOf("Kilometres", "Miles"),
                            selected = if (imperial) 1 else 0,
                            onSelect = { Prefs.setImperial(it == 1) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    SettingsPage.YOU -> {
                        Section("For calorie estimates")
                        BodyCard()
                        Note("Used only to estimate calories. It never leaves your phone.")
                        Section("Privacy zones")
                        PrivacyZonesCard()
                        Note("Zones only change what you share or export as GPX. Your saved activities and backups keep the full route.")
                    }

                    SettingsPage.GEAR -> SectionCard(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        Column {
                            LinkRow(
                                "Shoes, bikes and gear",
                                "See how far your gear has gone and when it's time to replace it.",
                                icon = MIcons.Shoe,
                                onClick = onOpenGear,
                            )
                            HorizontalHairline()
                            LinkRow(
                                "Heart rate, watches and steps",
                                "Bluetooth heart rate, Garmin, Fitbit and more via Health Connect, and step counting.",
                                icon = MIcons.Watch,
                                onClick = onOpenSensors,
                            )
                            HorizontalHairline()
                            LinkRow("Offline maps", "Save areas so streets show with no signal.", icon = MIcons.Map, onClick = onOpenOfflineMaps)
                        }
                    }

                    SettingsPage.DATA -> {
                        Section("Backup")
                        SectionCard(Modifier.fillMaxWidth()) {
                            Column {
                                ToggleRow(
                                    "Automatic backup",
                                    when {
                                        backupError != null -> backupError!!
                                        autoBackup == null -> "Pick a file once (Google Drive works) and Meridian keeps it up to date after every activity."
                                        lastBackup > 0 -> "On. Last backup ${backupTime(lastBackup)}."
                                        else -> "On"
                                    },
                                    autoBackup != null,
                                ) { on ->
                                    if (on) autoBackupPicker.launch("Meridian backup.zip") else DataTransfer.disableAutoBackup(context)
                                }
                                HorizontalHairline()
                                ToggleRow(
                                    "Include videos in automatic backup",
                                    if (mediaSizes.second > 0) {
                                        "Your videos use ${formatBytes(mediaSizes.second)}, copied again after every activity. " +
                                            "Photos are always included."
                                    } else {
                                        "Photos are always included. Turn this on to copy videos too."
                                    },
                                    backupVideos,
                                ) { on ->
                                    Prefs.setBackupVideos(on)
                                    if (autoBackup != null) DataTransfer.scheduleAutoBackup(context)
                                }
                                HorizontalHairline()
                                LinkRow("Back up now", "Save a full backup file anywhere you like.", icon = MIcons.Download) {
                                    backupPicker.launch("Meridian backup ${java.time.LocalDate.now()}.zip")
                                }
                                HorizontalHairline()
                                LinkRow("Restore from backup", "Adds activities from a Meridian backup. Nothing is overwritten.", icon = MIcons.Record) {
                                    restorePicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                                }
                            }
                        }
                        Note("Android's Google backup also keeps a copy of your activities and settings, and restores them on a new phone.")
                        Section("Move your activities")
                        SectionCard(Modifier.fillMaxWidth()) {
                            Column {
                                LinkRow(
                                    "Import activities",
                                    "Your Strava export ZIP, or GPX, TCX and FIT files.",
                                    icon = MIcons.Download,
                                    enabled = !importStatus.running,
                                    onClick = { DataTransfer.clearImportResult(); importPicker.launch(arrayOf("*/*")) },
                                )
                                if (importStatus.running || importStatus.result != null) {
                                    ImportProgress(importStatus.running, importStatus.processed, importStatus.total, importStatus.result)
                                }
                                Text(
                                    if (showStravaHelp) "Hide the Strava steps" else "How to get your Strava data",
                                    style = MType.Small.copy(color = MColors.Accent, fontWeight = FontWeight.Bold),
                                    modifier = Modifier
                                        .clickable(role = Role.Button) { showStravaHelp = !showStravaHelp }
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 15.dp),
                                )
                                if (showStravaHelp) {
                                    Text(
                                        "1. On strava.com, open Settings › My Account.\n" +
                                            "2. Under Download or Delete Your Account, choose Get Started, then Request Your Archive.\n" +
                                            "3. Strava emails you a ZIP. Download it to your phone (or Google Drive).\n" +
                                            "4. Tap Import activities and pick the ZIP. Names and sports come across too.",
                                        style = MType.Body.copy(fontSize = MType.Body.fontSize * 0.92f),
                                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                                    )
                                }
                                HorizontalHairline()
                                LinkRow("Export all as GPX", "A ZIP of every activity, for any other app.", icon = MIcons.Share) {
                                    exportPicker.launch("Meridian GPX export.zip")
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
                Spacer(Modifier.navigationBarsPadding())
            }
        }
    }
}

/** Something to sort out, with the button that does it. */
@Composable
private fun FixCard(title: String, text: String, action: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 12.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MColors.EmberSoft)
            .padding(16.dp),
    ) {
        Icon(MIcons.Warning, contentDescription = null, tint = MColors.Ember, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MType.Heading.copy(fontSize = 17.sp, lineHeight = 22.sp))
            Text(text, style = MType.Body.copy(color = MColors.Text), modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(MColors.Push)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text(action, style = MType.Button.copy(color = Color.White)) }
        }
    }
}

@Composable
private fun About(activities: Int, bytes: Long) {
    var credits by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp)) {
        Text("Meridian ${versionName(context)}", style = MType.Body.copy(color = MColors.Text, fontWeight = FontWeight.Bold))
        Spacer(Modifier.height(4.dp))
        Text(
            "${Format.count(activities)} ${if (activities == 1) "activity" else "activities"}, ${formatBytes(bytes)} on this phone. No account, no feed, no tracking.",
            style = MType.Body,
        )
        Text(
            "Map and font credits",
            style = MType.Body.copy(color = MColors.Text, textDecoration = TextDecoration.Underline),
            modifier = Modifier
                .clickable(role = Role.Button, onClickLabel = if (credits) "Hide" else "Show") { credits = !credits }
                .padding(vertical = 13.dp),
        )
        if (credits) {
            Text(
                "Map data © OpenStreetMap contributors. Basemap © CARTO. Maps by MapLibre.\n" +
                    "Fonts: Instrument Sans and Geist Mono, SIL Open Font License.",
                style = MType.Small,
            )
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MType.Small, modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp))
}

// ---- Rows ----------------------------------------------------------------------------------------

@Composable
internal fun Section(title: String) {
    Text(title, style = MType.Heading.copy(fontSize = 17.sp), modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 10.dp).semantics { heading() })
}

@Composable
internal fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Switch) { onChange(!checked) }
            .semantics { stateDescription = if (checked) "On" else "Off" }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MType.Heading.copy(fontSize = MType.Heading.fontSize * 0.92f))
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MType.Small)
        }
        Spacer(Modifier.width(16.dp))
        MSwitch(checked)
    }
}

@Composable
internal fun MSwitch(checked: Boolean) {
    val track by animateColorAsState(if (checked) MColors.Accent else MColors.Surface2, label = "track")
    val thumb by animateColorAsState(if (checked) MColors.OnAccent else MColors.Muted, label = "thumb")
    val offset by animateDpAsState(if (checked) 22.dp else 2.dp, label = "thumbX")
    Box(
        Modifier
            .size(width = 50.dp, height = 30.dp)
            .clip(CircleShape)
            .background(track)
            .border(1.dp, if (checked) MColors.Accent else MColors.Stroke, CircleShape),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = offset)
                .size(26.dp)
                .clip(CircleShape)
                .background(thumb)
        )
    }
}

@Composable
internal fun LinkRow(
    title: String,
    subtitle: String,
    icon: ImageVector? = null,
    badge: String? = null,
    badgeWarn: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MColors.Surface2),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = MColors.Text, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MType.Heading.copy(fontSize = MType.Heading.fontSize * 0.92f))
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MType.Small)
        }
        if (badge != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                badge,
                style = MType.Small.copy(color = if (badgeWarn) Color.White else MColors.Text, fontWeight = FontWeight.Bold),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (badgeWarn) MColors.Push else MColors.Surface2)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        } else {
            Icon(MIcons.ChevronRight, contentDescription = null, tint = MColors.Muted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun ImportProgress(running: Boolean, processed: Int, total: Int?, result: String?) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp)) {
        if (running) {
            Text(
                if (total != null) "Importing $processed of $total" else "Importing. $processed files read.",
                style = MType.Small.copy(color = MColors.Accent, fontWeight = FontWeight.Bold),
            )
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MColors.Surface2)
            ) {
                val fraction = if (total != null && total > 0) (processed.toFloat() / total).coerceIn(0.03f, 1f) else 0.3f
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .background(MColors.Accent)
                )
            }
        } else if (result != null) {
            Text(result, style = MType.Small.copy(color = MColors.Text, fontWeight = FontWeight.Bold))
        }
    }
}

// ---- Helpers -------------------------------------------------------------------------------------

private fun isUnrestricted(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

private fun versionName(context: Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""

private val backupFmt = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault())
private fun backupTime(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(backupFmt)

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000 -> String.format(Locale.US, "%.1f MB", bytes / 1e6)
    else -> String.format(Locale.US, "%.0f KB", bytes / 1e3)
}
