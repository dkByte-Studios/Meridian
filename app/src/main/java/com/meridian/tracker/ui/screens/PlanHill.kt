package com.meridian.tracker.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.meridian.tracker.data.TargetType
import com.meridian.tracker.ui.Format
import com.meridian.tracker.ui.components.HillShape
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.pineHill
import com.meridian.tracker.ui.components.tightDot
import com.meridian.tracker.ui.theme.LightStatusBarIcons
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

// The parts both plans share: today's session on the pine hill, and the page below it.

/** A planned amount and its unit: "5.0" and "km", "45" and "min", or "3 h 20 min" and nothing. */
internal fun amount(type: TargetType, distanceM: Double, minutes: Int): Pair<String, String> = when {
    type == TargetType.DISTANCE -> Format.dist1(distanceM) to Format.distUnit
    minutes < 60 -> "$minutes" to "min"
    else -> hoursMinutes(minutes) to ""
}

/** "9.0 of 22 km". [done] and [planned] are metres or minutes. */
internal fun doneOf(type: TargetType, done: Double, planned: Double): String =
    if (type == TargetType.TIME) "${hoursMinutes(done.roundToInt())} of ${hoursMinutes(planned.roundToInt())}"
    else "${Format.dist1(done)} of ${Format.dist1(planned).removeSuffix(".0")} ${Format.distUnit}"

internal fun todayLabel(today: LocalDate): String = "Today, ${today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())}"

internal class PlanOption(val label: String, val icon: ImageVector, val danger: Boolean = false, val onClick: () -> Unit)

private val PAGE_MARGIN = 16.dp

/** A scrolling page with [hero] across the top, behind the status bar. */
@Composable
internal fun PlanPage(hero: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    LightStatusBarIcons(true)
    val scroll = rememberScrollState()
    val scrolled by remember { derivedStateOf { scroll.value > 0 } }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            hero()
            Column(Modifier.fillMaxWidth().padding(horizontal = PAGE_MARGIN), content = content)
        }
        // Keeps the clock readable once the page moves up behind it.
        if (scrolled) Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(MColors.Pine))
    }
}

@Composable
internal fun PlanHero(
    tab: Int,
    onTab: (Int) -> Unit,
    options: List<PlanOption>,
    eyebrow: String,
    title: String,
    amount: Pair<String, String>?,
    text: String,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .pineHill(HillShape, seed = 2 + tab)
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 74.dp),
    ) {
        Row(Modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Plan", style = MType.Title.copy(color = MColors.OnPine, lineHeight = 34.sp), modifier = Modifier.weight(1f).semantics { heading() })
            OptionsMenu(options)
        }
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.28f))
                .padding(4.dp),
        ) {
            listOf("Event", "Monthly").forEachIndexed { i, label ->
                val on = i == tab
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(CircleShape)
                        .background(if (on) MColors.OnPine else Color.Transparent)
                        .semantics { selected = on }
                        .clickable(role = Role.Tab) { onTab(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = MType.Button.copy(color = if (on) MColors.OnSun else MColors.OnPineMuted), maxLines = 1)
                }
            }
        }
        Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 18.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(eyebrow, style = MType.Small.copy(color = MColors.OnPineMuted))
                Text(title, style = MType.Title.copy(color = MColors.OnPine, fontSize = 28.sp, lineHeight = 34.sp))
            }
            if (amount != null) Row {
                // "3 h 20 min" is a lot longer than "5.0".
                val look = if (amount.second.isEmpty()) MType.Title.copy(fontSize = 24.sp) else MType.Figure.copy(fontSize = 42.sp, letterSpacing = (-0.06).em)
                Text(
                    tightDot(amount.first),
                    style = look.copy(color = MColors.Sun, lineHeight = 44.sp),
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline(),
                )
                if (amount.second.isNotEmpty()) Text(" ${amount.second}", style = MType.Unit.copy(color = MColors.OnPine, fontSize = 17.sp), modifier = Modifier.alignByBaseline())
            }
        }
        if (text.isNotEmpty()) Text(text, style = MType.Body.copy(color = MColors.OnPineMuted), modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp))
        if (actions != null) Row(
            Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
        )
    }
}

@Composable
private fun OptionsMenu(options: List<PlanOption>) {
    var open by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button) { open = true }
                .semantics { contentDescription = "Plan options" },
            contentAlignment = Alignment.Center,
        ) { Icon(MIcons.More, contentDescription = null, tint = MColors.OnPine, modifier = Modifier.size(22.dp)) }
        DropdownMenu(open, onDismissRequest = { open = false }, shape = RoundedCornerShape(20.dp), containerColor = MColors.Surface) {
            options.forEach { o ->
                val color = if (o.danger) MColors.Danger else MColors.Text
                DropdownMenuItem(
                    text = { Text(o.label, style = MType.Button.copy(color = color)) },
                    leadingIcon = { Icon(o.icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp)) },
                    onClick = { open = false; o.onClick() },
                )
            }
        }
    }
}

@Composable
internal fun RowScope.HeroStart(label: String, icon: ImageVector, onClick: () -> Unit) = HeroPill(
    label, icon, MColors.OnSun, Modifier.background(MColors.Sun), onClick,
)

@Composable
internal fun RowScope.HeroOutline(label: String, icon: ImageVector, onClick: () -> Unit) = HeroPill(
    label, icon, MColors.OnPine, Modifier.background(MColors.Pine).border(1.5.dp, MColors.OnPineMuted.copy(alpha = 0.6f), CircleShape), onClick,
)

@Composable
private fun RowScope.HeroPill(label: String, icon: ImageVector, color: Color, look: Modifier, onClick: () -> Unit) {
    Row(
        Modifier
            .weight(1f)
            .heightIn(min = 60.dp)
            .clip(CircleShape)
            .then(look)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, style = MType.Button.copy(color = color, fontSize = 18.sp, lineHeight = 24.sp), textAlign = TextAlign.Center)
    }
}

@Composable
internal fun HeroRound(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(60.dp)
            .clip(CircleShape)
            .background(MColors.Pine)
            .border(1.5.dp, MColors.OnPineMuted.copy(alpha = 0.6f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = MColors.OnPine, modifier = Modifier.size(22.dp)) }
}

/** What the whole plan is for, and how far along it is. */
@Composable
internal fun PlanGoal(title: String, text: String, value: String?, unit: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MType.Title.copy(fontSize = 26.sp, lineHeight = 32.sp), modifier = Modifier.semantics { heading() })
            Text(text, style = MType.Body)
        }
        if (value != null) Column(horizontalAlignment = Alignment.End) {
            // The number font is for plain numbers: "29", not "Today" or "2 h 12 min".
            val look = if (value.any { it.isLetter() }) MType.Title.copy(fontSize = 22.sp) else MType.Figure.copy(fontSize = 34.sp, letterSpacing = (-0.05).em)
            Text(tightDot(value), style = look.copy(lineHeight = 38.sp), maxLines = 1)
            if (unit.isNotEmpty()) Text(unit, style = MType.Body)
        }
    }
}

@Composable
internal fun PlanSection(title: String, side: String) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 18.dp, bottom = 8.dp)) {
        Text(title, style = MType.Heading.copy(fontSize = 17.sp), modifier = Modifier.weight(1f).alignByBaseline().semantics { heading() })
        Spacer(Modifier.width(12.dp))
        Text(side, style = MType.Small, modifier = Modifier.alignByBaseline())
    }
}

/** How high each week's marker sits, 0 at the bottom and 1 at the top: a climb with dips that always ends highest. */
internal fun trailHeights(weeks: Int): List<Float> = List(weeks) { k ->
    val climb = if (weeks > 1) k / (weeks - 1f) else 1f
    if (k == 0 || k == weeks - 1) climb else (climb + if (k % 2 == 1) 0.09f else -0.06f).coerceIn(0f, 0.92f)
}

/**
 * The way to event day, one marker a week with the flag on the last. [weeks] are the spoken
 * descriptions, [current] the week you're in: -1 before the start, past the end when it's over.
 * Without [onSelect] it's only a picture.
 */
@Composable
internal fun EventTrail(weeks: List<String>, current: Int, selected: Int, onSelect: ((Int) -> Unit)?, caption: String) {
    val n = weeks.size
    val heights = remember(n) { trailHeights(n) }
    val density = LocalDensity.current
    Box(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Out to the screen edges, past the page's own margins, so the land doesn't end in a line.
            val view = maxWidth + PAGE_MARGIN * 2
            // Markers you can tap need room for a finger.
            val step = if (n > 1) ((view - 92.dp) / (n - 1)).coerceAtLeast(if (onSelect != null) 46.dp else 32.dp) else 0.dp
            val width = maxOf(view, step * (n - 1) + 92.dp)
            val scroll = rememberScrollState()
            // A long plan doesn't fit, so start at the week you're in.
            LaunchedEffect(n, current) {
                scroll.scrollTo(with(density) { (step * selected - view / 2 + 46.dp).roundToPx() }.coerceAtLeast(0))
            }
            fun x(k: Int) = 46.dp + step * k
            fun y(k: Int) = 112.dp - 84.dp * heights[k]
            Box(Modifier.requiredWidth(view).horizontalScroll(scroll)) {
                Box(Modifier.width(width).height(150.dp)) {
                    Canvas(Modifier.fillMaxSize()) {
                        fun at(k: Int) = Offset(x(k).toPx(), y(k).toPx())
                        fun Path.climb(from: Int, to: Int) {
                            for (k in from until to) {
                                val a = at(k)
                                val b = at(k + 1)
                                val mid = (a.x + b.x) / 2
                                cubicTo(mid, a.y, mid, b.y, b.x, b.y)
                            }
                        }
                        val ground = Path().apply {
                            moveTo(0f, 122.dp.toPx())
                            lineTo(at(0).x, at(0).y)
                            climb(0, n - 1)
                            lineTo(size.width, at(n - 1).y)
                            lineTo(size.width, size.height)
                            lineTo(0f, size.height)
                            close()
                        }
                        drawPath(ground, Brush.verticalGradient(listOf(MColors.Bar.copy(alpha = 0.5f), MColors.Bar.copy(alpha = 0f)), startY = 30.dp.toPx()))
                        val here = current.coerceIn(0, n - 1)
                        drawPath(
                            Path().apply { moveTo(at(here).x, at(here).y); climb(here, n - 1) }, MColors.Muted,
                            style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 8.dp.toPx()))),
                        )
                        drawPath(Path().apply { moveTo(at(0).x, at(0).y); climb(0, here) }, MColors.Chart, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
                    }
                    weeks.forEachIndexed { k, label ->
                        val now = k == current
                        val last = k == n - 1
                        val big = now || last
                        Box(
                            Modifier
                                .offset(x(k) - 23.dp, y(k) - 24.dp)
                                .size(46.dp, 48.dp)
                                .clip(CircleShape)
                                .semantics {
                                    contentDescription = label + if (now) ", this week" else if (last) ", event week" else ""
                                    this.selected = k == selected
                                }
                                .then(if (onSelect != null) Modifier.clickable(role = Role.Tab, onClickLabel = "Show this week") { onSelect(k) } else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            val (fill, ink) = when {
                                big -> MColors.Pine to MColors.OnPine
                                k < current -> MColors.Chart to MColors.Surface
                                else -> MColors.Surface to MColors.Text
                            }
                            val edge = when {
                                k == selected && !now -> Modifier.border(2.5.dp, MColors.Text, CircleShape)
                                big -> Modifier.border(2.dp, MColors.Chart, CircleShape)
                                k > current -> Modifier.border(1.5.dp, MColors.Muted, CircleShape)
                                else -> Modifier
                            }
                            Box(Modifier.size(if (big) 36.dp else 27.dp).clip(CircleShape).background(fill).then(edge), contentAlignment = Alignment.Center) {
                                // Marker numbers stay the size of their marker. The heading below repeats the week in full size.
                                if (last) Icon(MIcons.Flag, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                                else Text("${k + 1}", style = MType.Figure.copy(color = ink, fontSize = with(density) { (if (now) 18.dp else 14.dp).toSp() }, lineHeight = with(density) { 20.dp.toSp() }))
                            }
                        }
                    }
                }
            }
        }
        if (caption.isNotEmpty()) Text(
            caption,
            style = MType.Small.copy(color = MColors.Text, fontWeight = FontWeight.Bold),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 2.dp),
        )
    }
}
