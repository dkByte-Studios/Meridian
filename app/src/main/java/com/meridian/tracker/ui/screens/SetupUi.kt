package com.meridian.tracker.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.meridian.tracker.ui.components.CircleIconButton
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.PillButton
import com.meridian.tracker.ui.components.SectionCard
import com.meridian.tracker.ui.components.tightDot
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

// The parts shared by the two plan setups, the day editor and the other small forms.

internal const val SETUP_STEPS = 3

/** One step of a setup: where you are on the trail, one question, and the way on. */
@Composable
internal fun SetupPage(
    title: String,
    step: Int,
    question: String,
    button: String,
    enabled: Boolean,
    onStep: (Int) -> Unit,
    onCancel: () -> Unit,
    onCreate: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val back = { if (step > 0) onStep(step - 1) else onCancel() }
    BackHandler(onBack = back)
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
        TopBar(title, if (step > 0) MIcons.Back else MIcons.Close, if (step > 0) "Back" else "Cancel", back)
        StepTrail(step)
        // Each step starts at its own top.
        key(step) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                Text(
                    question,
                    style = MType.Title.copy(fontSize = 28.sp, lineHeight = 33.sp, lineBreak = LineBreak.Heading),
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 12.dp).semantics { heading() },
                )
                content()
                Spacer(Modifier.height(20.dp))
            }
        }
        val last = step == SETUP_STEPS - 1
        PillButton(
            button,
            icon = if (last) MIcons.Check else null,
            filled = enabled,
            onClick = { if (enabled) { if (last) onCreate() else onStep(step + 1) } },
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp)
                .then(if (enabled) Modifier else Modifier.alpha(0.5f).semantics { disabled() }),
        )
    }
}

@Composable
internal fun TopBar(title: String, icon: ImageVector = MIcons.Back, label: String = "Back", onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        CircleIconButton(icon, label, onClick = onBack)
        Spacer(Modifier.width(14.dp))
        Text(title, style = MType.Title.copy(fontSize = 26.sp, lineHeight = 32.sp), modifier = Modifier.semantics { heading() })
    }
}

/** Three markers on a short climb: the walked part is solid, the rest waits. */
@Composable
private fun StepTrail(step: Int) {
    Canvas(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .height(34.dp)
            .semantics { contentDescription = "Step ${step + 1} of $SETUP_STEPS" },
    ) {
        val edge = 11.dp.toPx()
        val at = listOf(0.72f, 0.42f, 0.32f).mapIndexed { k, y -> Offset(edge + (size.width - 2 * edge) * k / (SETUP_STEPS - 1), size.height * y) }
        fun trail(to: Int) = Path().apply {
            moveTo(at[0].x, at[0].y)
            for (k in 1..to) {
                val mid = (at[k - 1].x + at[k].x) / 2
                cubicTo(mid, at[k - 1].y, mid, at[k].y, at[k].x, at[k].y)
            }
        }
        val line = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
        drawPath(trail(SETUP_STEPS - 1), MColors.Stroke, style = line)
        drawPath(trail(step), MColors.Chart, style = line)
        at.forEachIndexed { k, p ->
            when {
                k < step -> drawCircle(MColors.Chart, 7.dp.toPx(), p)
                k == step -> {
                    drawCircle(MColors.Chart, 11.dp.toPx(), p)
                    drawCircle(MColors.Pine, 8.dp.toPx(), p)
                }
                else -> {
                    drawCircle(MColors.Muted, 8.dp.toPx(), p)
                    drawCircle(MColors.Bg, 6.dp.toPx(), p)
                }
            }
        }
    }
}

/** A big number with less and more on either side. Words like "2 h 30 min" use the text font. */
@Composable
internal fun Stepper(
    value: String,
    unit: String,
    onLess: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    less: String = "Less",
    more: String = "More",
    size: TextUnit = 46.sp,
    onType: (() -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        StepButton(MIcons.Minus, less, onLess)
        Row(
            Modifier
                .weight(1f)
                .padding(horizontal = 6.dp)
                .clip(RoundedCornerShape(16.dp))
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                .then(if (onType != null) Modifier.clickable(role = Role.Button, onClickLabel = "Type a number", onClick = onType) else Modifier),
            horizontalArrangement = Arrangement.Center,
        ) {
            val words = value.any { it.isLetter() }
            val look = if (words) MType.Title.copy(fontSize = size * 0.7f, lineHeight = size * 0.85f, textAlign = TextAlign.Center)
            else MType.Figure.copy(fontSize = size, lineHeight = size * 1.1f, letterSpacing = (-0.06).em)
            Text(tightDot(value), style = look, maxLines = if (words) 2 else 1, modifier = Modifier.alignByBaseline())
            if (unit.isNotEmpty()) Text(" $unit", style = MType.Unit.copy(fontSize = 18.sp, lineHeight = 24.sp), maxLines = 1, modifier = Modifier.alignByBaseline())
        }
        StepButton(MIcons.Plus, more, onMore)
    }
}

@Composable
private fun StepButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(56.dp)
            .clip(CircleShape)
            .border(1.5.dp, MColors.Muted, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = MColors.Text, modifier = Modifier.size(22.dp)) }
}

@Composable
internal fun PlanLabel(text: String) {
    Text(text, style = MType.Heading.copy(fontSize = 17.sp), modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 10.dp).semantics { heading() })
}

/** One pill to pick. [multi] when several can be on at once. */
@Composable
internal fun PlanChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    spoken: String = label,
    icon: ImageVector? = null,
    multi: Boolean = false,
    edge: Dp = if (icon != null) 15.dp else 4.dp,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(if (selected) MColors.Pine else MColors.Surface2)
            .semantics(mergeDescendants = true) { this.selected = selected; if (spoken != label) contentDescription = spoken }
            .clickable(role = if (multi) Role.Checkbox else Role.RadioButton, onClick = onClick)
            .padding(horizontal = edge),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (selected) MColors.OnPine else MColors.Text
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
        }
        // The number font is for "10K" and "4", not for words.
        val look = if (label.first().isDigit()) MType.Figure.copy(color = ink) else MType.Button.copy(color = ink)
        Text(label, style = look, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The days of the week to pick from: single letters when there are too many for short names. */
@Composable
internal fun DayChips(days: List<DayOfWeek>, isOn: (DayOfWeek) -> Boolean, multi: Boolean = false, onPick: (DayOfWeek) -> Unit) {
    val style = if (days.size > 5) TextStyle.NARROW else TextStyle.SHORT
    val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek.value
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        days.sortedBy { Math.floorMod(it.value - first, 7) }.forEach { d ->
            PlanChip(
                d.getDisplayName(style, Locale.getDefault()),
                selected = isOn(d),
                modifier = Modifier.weight(1f),
                spoken = d.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                multi = multi,
            ) { onPick(d) }
        }
    }
}

/** A text box with its name above what you typed. [unit] follows a number. */
@Composable
internal fun LabeledField(label: String, value: String, onChange: (String) -> Unit, number: Boolean = false, unit: String = "") {
    SectionCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 11.dp)) {
            Text(label, style = MType.Small)
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    textStyle = MType.Heading,
                    singleLine = true,
                    keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
                    cursorBrush = SolidColor(MColors.Accent),
                    modifier = Modifier.weight(1f).semantics { contentDescription = label },
                )
                if (unit.isNotEmpty()) Text(unit, style = MType.Unit)
            }
        }
    }
}

/** A row that opens a picker, with what's set now on the right. */
@Composable
internal fun PlanSettingRow(title: String, value: String, subtitle: String = "", onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MType.Heading.copy(fontSize = 16.5.sp))
            if (subtitle.isNotEmpty()) Text(subtitle, style = MType.Small)
        }
        Text(value, style = MType.Number.copy(fontSize = 16.sp))
        Spacer(Modifier.width(6.dp))
        Icon(MIcons.ChevronRight, contentDescription = null, tint = MColors.Muted, modifier = Modifier.size(18.dp))
    }
}

/** A short remark, with a warning sign when it needs care. */
@Composable
internal fun PlanNote(text: String, warn: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        if (warn) {
            Icon(MIcons.Warning, contentDescription = null, tint = MColors.Ember, modifier = Modifier.padding(end = 10.dp).size(20.dp))
        }
        Text(text, style = MType.Small.copy(color = if (warn) MColors.Text else MColors.Muted))
    }
}

/** A quiet text button. */
@Composable
internal fun TextLink(label: String, icon: ImageVector? = null, modifier: Modifier = Modifier, danger: Boolean = false, accent: Boolean = true, onClick: () -> Unit) {
    val ink = if (danger) MColors.Danger else if (accent) MColors.Accent else MColors.Text
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, style = MType.Button.copy(color = ink), textAlign = TextAlign.Center)
    }
}

/** A plain icon to tap, for rows. */
@Composable
internal fun IconLink(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = MColors.Muted, modifier = Modifier.size(22.dp)) }
}

/** How much of something is used or done. */
@Composable
internal fun Meter(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MColors.Surface2)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).height(8.dp).clip(CircleShape).background(color))
    }
}
