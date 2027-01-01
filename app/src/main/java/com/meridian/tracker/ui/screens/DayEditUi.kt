package com.meridian.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meridian.tracker.data.MonthSport
import com.meridian.tracker.ui.Format
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.PillButton
import com.meridian.tracker.ui.components.icon
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** A choice in the editor: a stable key and what the user reads. */
data class EditChoice(val key: String, val label: String)

/**
 * Everything the editor needs to show one day, so the event plan and the monthly plan share it.
 * Distances are metres and times are minutes; [byTime] says which the plan uses.
 */
class DayEditModel(
    val date: LocalDate,
    /** What the day is now, e.g. "Easy run". */
    val title: String,
    val isRest: Boolean,
    val edited: Boolean,
    val byTime: Boolean,
    /** What the plan had before you changed the day, in metres or minutes. Null when it was a rest day. */
    val planned: Double?,
    /** Sports to choose from, by [MonthSport] name; hidden when there's only one. */
    val sports: List<EditChoice>,
    val sportKey: String?,
    val kinds: (sportKey: String?) -> List<EditChoice>,
    val kindKey: String,
    val amount: Double,
    val range: (sportKey: String?, kindKey: String) -> ClosedFloatingPointRange<Double>,
    val moveTargets: List<LocalDate>,
    val warnings: (sportKey: String?, kindKey: String, amount: Double) -> List<String>,
)

/** A bottom sheet to change one day: type, sport, distance or time, rest, move or reset. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DayEditSheet(
    model: DayEditModel,
    onSave: (sportKey: String?, kindKey: String, amount: Double) -> Unit,
    onRest: () -> Unit,
    onMove: (LocalDate) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var sport by remember(model.date) { mutableStateOf(model.sportKey) }
    var kind by remember(model.date) { mutableStateOf(model.kindKey) }
    var amount by remember(model.date) { mutableDoubleStateOf(model.amount) }

    val kinds = model.kinds(sport)
    // Switching sport can make the current type or amount invalid: land on something valid.
    val safeKind = if (kinds.any { it.key == kind }) kind else kinds.first().key
    val range = model.range(sport, safeKind)
    val safeAmount = amount.coerceIn(range)
    val step = if (model.byTime) 5.0 else 0.5 * Format.unitMeters
    val warnings = model.warnings(sport, safeKind, safeAmount)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MColors.Surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
        ) {
            Text(
                model.date.format(DAY_FORMAT) + if (model.edited) ", edited" else "",
                style = MType.Body,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Text(
                if (model.isRest) "Add a session" else model.title,
                style = MType.Title.copy(fontSize = 28.sp, lineHeight = 34.sp),
                modifier = Modifier.padding(horizontal = 8.dp).semantics { heading() },
            )

            if (model.sports.size > 1) {
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    model.sports.forEach { s ->
                        PlanChip(s.label, selected = s.key == sport, icon = MonthSport.valueOf(s.key).sport.icon) { sport = s.key }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                kinds.forEach { k ->
                    PlanChip(k.label, selected = k.key == safeKind, modifier = Modifier.widthIn(min = 72.dp), edge = 15.dp) { kind = k.key }
                }
            }

            Spacer(Modifier.height(14.dp))
            fun words(value: Double) = if (model.byTime) "${value.roundToInt()} min" else "${Format.dist1(value)} ${Format.distUnit}"
            Stepper(
                if (model.byTime) "${safeAmount.roundToInt()}" else Format.dist1(safeAmount),
                if (model.byTime) "min" else Format.distUnit,
                onLess = { amount = (safeAmount - step).coerceIn(range) },
                onMore = { amount = (safeAmount + step).coerceIn(range) },
                less = if (model.byTime) "Shorter" else "Less",
                more = if (model.byTime) "Longer" else "More",
            )
            // What Meridian planned, once it's no longer what you see.
            val planned = when {
                model.edited -> model.planned?.let(::words) ?: "rest"
                !model.isRest && safeAmount != model.amount -> words(model.amount)
                else -> null
            }
            if (planned != null) Text(
                "The plan said $planned",
                style = MType.Small.copy(textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth(),
            )

            warnings.forEach {
                Spacer(Modifier.height(8.dp))
                PlanNote(it, warn = true)
            }

            if (model.moveTargets.isNotEmpty()) {
                PlanLabel("Swap with another day")
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    model.moveTargets.forEach { d -> SwapDay(d) { onMove(d) } }
                }
            }

            Spacer(Modifier.height(18.dp))
            PillButton(
                if (model.isRest) "Add session" else "Save changes",
                icon = MIcons.Check,
                onClick = {
                    // Saving a day you didn't touch must not mark it as edited.
                    val same = !model.isRest && sport == model.sportKey && safeKind == model.kindKey && safeAmount == model.amount
                    if (same) onDismiss() else onSave(sport, safeKind, safeAmount)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                if (!model.isRest) TextLink("Make it rest", modifier = Modifier.weight(1f), accent = false, onClick = onRest)
                if (model.edited) TextLink("Reset to the plan", modifier = Modifier.weight(1f), accent = false, onClick = onReset)
            }
        }
    }
}

@Composable
private fun SwapDay(date: LocalDate, onClick: () -> Unit) {
    val name = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
    Column(
        Modifier
            .widthIn(min = 62.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MColors.Surface2)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = "Swap with ${date.format(DAY_FORMAT)}" }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(name, style = MType.Small)
        Text("${date.dayOfMonth}", style = MType.Figure)
    }
}

private val DAY_FORMAT = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())
