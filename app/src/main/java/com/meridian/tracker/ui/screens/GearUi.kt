package com.meridian.tracker.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meridian.tracker.data.ActivityEdits
import com.meridian.tracker.data.ActivityRecord
import com.meridian.tracker.data.ActivityStore
import com.meridian.tracker.data.ExtrasStore
import com.meridian.tracker.data.Gear
import com.meridian.tracker.data.GearMath
import com.meridian.tracker.data.GearStatus
import com.meridian.tracker.data.GearType
import com.meridian.tracker.data.GearUsage
import com.meridian.tracker.data.Prefs
import com.meridian.tracker.tracking.Sport
import com.meridian.tracker.ui.Format
import com.meridian.tracker.ui.components.HorizontalHairline
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.PillButton
import com.meridian.tracker.ui.components.SectionCard
import com.meridian.tracker.ui.components.Segmented
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.launch

// ---- Formatting ----------------------------------------------------------------------------------

/** "412" for big numbers, "38.6" for small ones, in km or miles. */
private fun gearDist(m: Double): String {
    val v = m / Format.unitMeters
    return if (v >= 100) String.format(Locale.US, "%,.0f", v) else String.format(Locale.US, "%.1f", v).removeSuffix(".0")
}

private fun GearType.icon(): ImageVector = when (this) {
    GearType.SHOES -> MIcons.Shoe
    GearType.BIKE -> MIcons.Bike
    GearType.OTHER -> MIcons.Check
}

// ---- On the activity screen ----------------------------------------------------------------------

/**
 * The gear card on Activity Complete (and on saved activities): what you used, how far it has
 * gone, how much is left, and a warning when it's time to retire it.
 */
@Composable
fun GearSection(record: ActivityRecord, isNew: Boolean, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val allGear by ExtrasStore.gear.collectAsStateWithLifecycle()
    val saved by ActivityStore.activities.collectAsStateWithLifecycle()
    var picking by rememberSaveable { mutableStateOf(false) }
    var suggested by rememberSaveable(record.id) { mutableStateOf(!isNew) }

    // New activity: tick what you used last time for this sport.
    LaunchedEffect(record.id, allGear.size, saved.size) {
        if (suggested) return@LaunchedEffect
        if (record.gearIds.isNotEmpty()) { suggested = true; return@LaunchedEffect }
        val pick = GearMath.suggest(record.sport, saved, allGear, excludeId = record.id)
        if (pick.isNotEmpty()) ActivityEdits.setGear(record.id, pick)
        suggested = true
    }

    val used = record.gearIds.mapNotNull { id -> allGear.firstOrNull { it.id == id } }
    val usages = remember(used, saved, record) {
        used.map { GearMath.usage(it, saved, extra = if (isNew) record else null) }
    }

    Column(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Gear", style = MType.Heading.copy(fontSize = MType.Heading.fontSize * 0.95f), modifier = Modifier.weight(1f))
            if (used.isNotEmpty()) {
                Text(
                    "Change",
                    style = MType.Small.copy(color = MColors.Accent),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { picking = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (used.isEmpty()) {
            val shape = RoundedCornerShape(22.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(MColors.Surface)
                    .border(1.dp, MColors.Hairline, shape)
                    .clickable(role = Role.Button, onClickLabel = "Add gear") { picking = true }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBadge(GearMath.typeFor(record.sport).icon())
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (record.sport == Sport.RIDE) "Which bike?" else "Which shoes?",
                        style = MType.Heading,
                    )
                    Text(
                        if (allGear.isEmpty()) "Add your gear to track its distance" else "Tap to pick your gear",
                        style = MType.Body.copy(fontSize = MType.Body.fontSize * 0.9f),
                    )
                }
                Icon(MIcons.Plus, contentDescription = null, tint = MColors.Accent, modifier = Modifier.size(20.dp))
            }
        } else {
            SectionCard(Modifier.fillMaxWidth()) {
                Column {
                    usages.forEachIndexed { i, u ->
                        if (i > 0) HorizontalHairline()
                        GearUsageRow(
                            u,
                            note = if (isNew) "with this ${record.sport.label.lowercase()}" else null,
                            onRetire = if (u.status == GearStatus.WORN_OUT && !u.gear.retired) ({
                                ExtrasStore.saveGear(u.gear.copy(retired = true))
                            }) else null,
                        )
                    }
                }
            }
        }
    }

    if (picking) {
        GearPickerDialog(
            sport = record.sport,
            selected = record.gearIds.filter { id -> allGear.any { it.id == id } },
            onDone = { ids ->
                picking = false
                scope.launch { ActivityEdits.setGear(record.id, ids) }
            },
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun IconBadge(icon: ImageVector) {
    Box(Modifier.size(44.dp).clip(CircleShape).background(MColors.Surface2), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = MColors.Text, modifier = Modifier.size(22.dp))
    }
}

/** What's left on [u], in big type: "120" and "km left", or the distance so far when there's no limit. */
internal fun gearLeft(u: GearUsage): Pair<String, String> {
    val left = u.remainingM
    return when {
        left == null || u.gear.retired -> gearDist(u.usedM) to Format.distUnit
        u.status == GearStatus.WORN_OUT -> "Time to replace" to ""
        else -> gearDist(left) to "${Format.distUnit} left"
    }
}

/** "580 of 700 km, 84 activities". */
internal fun gearSoFar(u: GearUsage): String {
    val times = "${u.activities} ${if (u.activities == 1) "activity" else "activities"}"
    val limit = u.gear.limitM
    return when {
        u.gear.retired -> "${gearDist(u.usedM)} ${Format.distUnit}, $times"
        limit == null -> "No limit set, $times"
        else -> "${gearDist(u.usedM)} of ${gearDist(limit)} ${Format.distUnit}, $times"
    }
}

/** What's left, a bar towards the limit, and a way to retire it when it's due. */
@Composable
fun GearUsageRow(
    u: GearUsage,
    modifier: Modifier = Modifier,
    note: String? = null,
    onRetire: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
) {
    val worn = u.status == GearStatus.WORN_OUT && !u.gear.retired
    val warn = u.status != GearStatus.OK && !u.gear.retired
    Column(
        modifier
            .fillMaxWidth()
            .background(if (worn) MColors.EmberSoft else Color.Transparent)
            .then(if (onEdit != null) Modifier.clickable(role = Role.Button, onClickLabel = "Edit ${u.gear.name}", onClick = onEdit) else Modifier)
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(u.gear.type.icon())
            Spacer(Modifier.width(12.dp))
            Text(u.gear.name, style = MType.Heading.copy(fontSize = 17.sp), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 10.dp))
            val (value, unit) = gearLeft(u)
            val ink = if (warn) MColors.Ember else MColors.Text
            if (unit.isEmpty()) Text(value, style = MType.Button.copy(color = ink))
            else Row {
                Text(value, style = MType.Figure.copy(color = ink, fontSize = 24.sp, lineHeight = 30.sp), modifier = Modifier.alignByBaseline())
                Text(" $unit", style = MType.Unit.copy(color = ink), modifier = Modifier.alignByBaseline())
            }
        }
        u.fraction?.let { Meter(it.toFloat(), if (warn) MColors.Ember else MColors.Chart, Modifier.padding(top = 12.dp)) }
        Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(top = if (worn) 10.dp else 4.dp, bottom = if (worn) 8.dp else 4.dp)) {
                Text(gearSoFar(u) + if (note != null) ", $note" else "", style = MType.Small)
                if (worn) Text(
                    if (u.gear.type == GearType.SHOES) "Worn cushioning can lead to aches and injuries." else "Time to replace or service it.",
                    style = MType.Small.copy(color = MColors.Text),
                )
            }
            if (worn && onRetire != null) {
                Box(
                    Modifier
                        .padding(start = 10.dp, bottom = 6.dp)
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(MColors.Push)
                        .clickable(role = Role.Button, onClick = onRetire)
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Retire", style = MType.Button.copy(color = Color.White)) }
            } else if (onEdit != null) {
                // The whole card opens the editor; this says so.
                Icon(MIcons.Edit, contentDescription = null, tint = MColors.Text, modifier = Modifier.padding(start = 10.dp, end = 6.dp).size(20.dp))
                Text("Edit", style = MType.Button.copy(color = MColors.Text))
            }
        }
    }
}

// ---- Picking gear for an activity --------------------------------------------------------------

@Composable
private fun GearPickerDialog(
    sport: Sport,
    selected: List<String>,
    onDone: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val allGear by ExtrasStore.gear.collectAsStateWithLifecycle()
    val saved by ActivityStore.activities.collectAsStateWithLifecycle()
    var picked by rememberSaveable { mutableStateOf(selected) }
    var creating by rememberSaveable { mutableStateOf(allGear.isEmpty()) }
    var limitNote by remember { mutableStateOf(false) }

    // Retired gear only shows if it's already on this activity.
    val choices = allGear.filter { !it.retired || it.id in picked }
        .sortedWith(compareBy<Gear> { if (it.type == GearMath.typeFor(sport)) 0 else 1 }.thenByDescending { it.createdMs })

    if (creating) {
        GearEditor(
            initial = null,
            defaultType = GearMath.typeFor(sport),
            onSave = { g ->
                ExtrasStore.saveGear(g)
                if (picked.size < GearMath.MAX_PER_ACTIVITY) picked = picked + g.id
                creating = false
            },
            onDismiss = {
                creating = false
                if (allGear.isEmpty()) onDismiss()
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MColors.Surface2,
        title = { Text("Gear for this ${sport.label.lowercase()}", style = MType.Heading) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (choices.isEmpty()) {
                    Text("No gear yet. Add your shoes or bike to see how far they've gone.", style = MType.Body)
                }
                choices.forEach { g ->
                    val on = g.id in picked
                    val u = GearMath.usage(g, saved)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(role = Role.Checkbox) {
                                picked = when {
                                    on -> picked - g.id
                                    picked.size >= GearMath.MAX_PER_ACTIVITY -> { limitNote = true; picked }
                                    else -> picked + g.id
                                }
                            }
                            .heightIn(min = 48.dp)
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(g.type.icon(), contentDescription = null, tint = if (on) MColors.Accent else MColors.Muted, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g.name, style = MType.Body.copy(color = MColors.Text), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${gearDist(u.usedM)} ${Format.distUnit}" + (u.remainingM?.let { ", ${gearDist(it)} left" } ?: ""),
                                style = MType.Small.copy(color = if (u.status == GearStatus.WORN_OUT) MColors.Ember else MColors.Muted),
                            )
                        }
                        CheckDot(on)
                    }
                }
                if (limitNote) {
                    PlanNote("Up to ${GearMath.MAX_PER_ACTIVITY} per activity.", warn = true)
                }
                Spacer(Modifier.height(8.dp))
                TextLink("New gear", MIcons.Plus) { creating = true }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDone(picked.filter { id -> allGear.any { it.id == id } }) }) {
                Text("Done", style = MType.Button.copy(color = MColors.Accent))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", style = MType.Button.copy(color = MColors.Text)) }
        },
    )
}

@Composable
private fun CheckDot(on: Boolean) {
    Box(
        Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (on) MColors.Accent else Color.Transparent)
            .border(1.5.dp, if (on) MColors.Accent else MColors.Stroke, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (on) Icon(MIcons.Check, contentDescription = null, tint = MColors.OnAccent, modifier = Modifier.size(14.dp))
    }
}

// ---- Adding and editing gear ---------------------------------------------------------------------

/** A sheet to add or change one piece of gear. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GearEditor(
    initial: Gear?,
    defaultType: GearType,
    onSave: (Gear) -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val imperial by Prefs.imperial.collectAsStateWithLifecycle()
    val firstLimit = if (initial != null) initial.limitM else GearMath.defaultLimitM(defaultType, imperial)
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var typeName by rememberSaveable { mutableStateOf((initial?.type ?: defaultType).name) }
    val type = GearType.valueOf(typeName)
    var limited by rememberSaveable { mutableStateOf(firstLimit != null) }
    // Kept while the limit is off, so switching it back on brings the same number.
    var limitM by rememberSaveable { mutableDoubleStateOf(firstLimit ?: GearMath.defaultLimitM(GearType.SHOES, imperial)!!) }
    var startM by rememberSaveable { mutableDoubleStateOf(initial?.startM ?: 0.0) }
    var typing by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val clean = GearMath.cleanName(name)

    fun step(up: Boolean) {
        val v = limitM / Format.unitMeters
        val by = if (v < 2_000 || (!up && v <= 2_000)) 50.0 else 500.0
        limitM = nextStep(v, by, up).coerceIn(50.0, 100_000.0) * Format.unitMeters
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MColors.Bg,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
        ) {
            Text(
                if (initial == null) "Add gear" else "Edit gear",
                style = MType.Title.copy(fontSize = 28.sp, lineHeight = 34.sp),
                modifier = Modifier.padding(start = 8.dp, bottom = 12.dp).semantics { heading() },
            )
            LabeledField("Name", name, { if (it.length <= GearMath.MAX_NAME) name = it })
            Spacer(Modifier.height(12.dp))
            Segmented(
                options = GearType.entries.map { it.label },
                selected = type.ordinal,
                onSelect = { i ->
                    val next = GearType.entries[i]
                    // Switching type swaps in that type's usual limit, unless you set your own.
                    if ((if (limited) limitM else null) == GearMath.defaultLimitM(type, imperial)) {
                        val usual = GearMath.defaultLimitM(next, imperial)
                        limited = usual != null
                        if (usual != null) limitM = usual
                    }
                    typeName = next.name
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (limited) {
                PlanLabel("Replace after")
                Stepper(
                    gearDist(limitM), Format.distUnit,
                    onLess = { step(false) }, onMore = { step(true) },
                    less = "Sooner", more = "Later",
                    onType = { typing = "limit" },
                )
                if (type == GearType.SHOES) Text(
                    if (imperial) "Most running shoes last 300 to 500 mi." else "Most running shoes last 500 to 800 km.",
                    style = MType.Small.copy(textAlign = TextAlign.Center),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            SectionCard(Modifier.fillMaxWidth()) {
                Column {
                    ToggleRow("Remind me to replace it", "Off means no limit", limited) { limited = it }
                    HorizontalHairline()
                    PlanSettingRow("Already used", "${gearDist(startM)} ${Format.distUnit}", "Before Meridian") { typing = "start" }
                }
            }
            Spacer(Modifier.height(20.dp))
            PillButton(
                "Save",
                icon = MIcons.Check,
                filled = clean.isNotEmpty(),
                onClick = {
                    if (clean.isNotEmpty()) onSave(
                        Gear(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            name = clean,
                            type = type,
                            limitM = limitM.takeIf { limited },
                            startM = startM,
                            retired = initial?.retired ?: false,
                            createdMs = initial?.createdMs ?: System.currentTimeMillis(),
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().then(if (clean.isNotEmpty()) Modifier else Modifier.alpha(0.5f).semantics { disabled() }),
            )
            if (clean.isEmpty()) {
                Spacer(Modifier.height(6.dp))
                PlanNote("Give it a name first.", warn = false)
            }
            if (initial != null) Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                TextLink(if (initial.retired) "Use it again" else "Retire", modifier = Modifier.weight(1f), accent = false) { onSave(initial.copy(retired = !initial.retired)) }
                if (onDelete != null) TextLink("Delete", modifier = Modifier.weight(1f), danger = true) { confirmDelete = true }
            }
        }
    }

    typing?.let { what ->
        val limit = what == "limit"
        NumberDialog(
            if (limit) "Replace after" else "Already used", "Distance",
            String.format(Locale.US, "%.0f", (if (limit) limitM else startM) / Format.unitMeters), Format.distUnit,
            check = { v -> if (v <= 100_000 && (v > 0 || !limit)) null else "Enter a distance ${if (limit) "above 0" else ""} up to 100,000 ${Format.distUnit}.".replace("  ", " ") },
            onSet = { v ->
                if (limit) limitM = v * Format.unitMeters else startM = v * Format.unitMeters
                typing = null
            },
            onDismiss = { typing = null },
        )
    }

    if (confirmDelete && initial != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = MColors.Surface2,
            title = { Text("Delete ${initial.name}?", style = MType.Heading) },
            text = { Text("It's removed from every activity. Your activities themselves are kept. To keep its history, retire it instead.", style = MType.Body) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("Delete", style = MType.Button.copy(color = MColors.Danger))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", style = MType.Button.copy(color = MColors.Text)) }
            },
        )
    }
}

// ---- Gear screen (Settings, Gear) ----------------------------------------------------------------

@Composable
fun GearScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val allGear by ExtrasStore.gear.collectAsStateWithLifecycle()
    val saved by ActivityStore.activities.collectAsStateWithLifecycle()
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    val usages = remember(allGear, saved) { allGear.map { GearMath.usage(it, saved) } }
    val active = usages.filterNot { it.gear.retired }
    val retired = usages.filter { it.gear.retired }

    Column(Modifier.fillMaxSize().background(MColors.Bg).statusBarsPadding().navigationBarsPadding()) {
        TopBar("Gear", onBack = onBack)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp)) {
            if (active.isEmpty()) Text(
                "Add your shoes or bike and pick them after a run. Meridian counts their distance and tells you when it's time for a new pair.",
                style = MType.Body,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            )
            active.forEach { u ->
                SectionCard(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    GearUsageRow(
                        u,
                        onRetire = { ExtrasStore.saveGear(u.gear.copy(retired = true)) },
                        onEdit = { editingId = u.gear.id },
                    )
                }
            }
            if (retired.isNotEmpty()) {
                PlanLabel("Retired")
                SectionCard(Modifier.fillMaxWidth()) {
                    Column {
                        retired.forEachIndexed { i, u ->
                            if (i > 0) HorizontalHairline()
                            LinkRow(u.gear.name, gearSoFar(u)) { editingId = u.gear.id }
                        }
                    }
                }
            }
        }
        PillButton(
            "Add gear", icon = MIcons.Plus, onClick = { creating = true },
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        )
    }

    if (creating) {
        GearEditor(
            initial = null,
            defaultType = GearType.SHOES,
            onSave = { ExtrasStore.saveGear(it); creating = false },
            onDismiss = { creating = false },
        )
    }
    allGear.firstOrNull { it.id == editingId }?.let { g ->
        GearEditor(
            initial = g,
            defaultType = g.type,
            onSave = { ExtrasStore.saveGear(it); editingId = null },
            onDismiss = { editingId = null },
            onDelete = { ExtrasStore.deleteGear(g.id); editingId = null },
        )
    }
}
