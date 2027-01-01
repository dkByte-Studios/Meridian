package com.meridian.tracker.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meridian.tracker.tracking.GpsQuality
import com.meridian.tracker.tracking.Sport
import com.meridian.tracker.tracking.TrackPoint
import com.meridian.tracker.ui.theme.Instrument
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.launch

// ---- Stats -----------------------------------------------------------------------------------

@Composable
fun StatCell(label: String, value: String, unit: String?, modifier: Modifier = Modifier, big: Boolean = false) {
    Column(modifier) {
        Text(label, style = MType.Small)
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            // Numbers wear the mono figures; words ("Saturday") stay in the text face.
            val face = if (value.any { it.isDigit() }) MType.Figure else MType.BigNumber
            val base = face.copy(fontSize = if (big) 28.sp else 22.sp, lineHeight = if (big) 34.sp else 28.sp)
            // Long values such as 3:27:52 step down a size instead of wrapping into the next column.
            val style = if (value.length >= 7) base.copy(fontSize = base.fontSize * 0.82f) else base
            Text(value, style = style, maxLines = 1, softWrap = false)
            if (unit != null) {
                Spacer(Modifier.width(4.dp))
                Text(unit, style = MType.Unit, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
    }
}

@Composable
fun VerticalHairline(modifier: Modifier = Modifier) {
    Box(
        modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(MColors.Hairline)
    )
}

@Composable
fun HorizontalHairline(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MColors.Hairline)
    )
}

// ---- GPS status --------------------------------------------------------------------------------

@Composable
fun GpsPill(quality: GpsQuality, accuracyM: Float?, modifier: Modifier = Modifier) {
    val (dotColor, label) = when (quality) {
        GpsQuality.SEARCHING -> MColors.Danger to "Finding GPS"
        GpsQuality.WEAK -> MColors.Danger to "Weak GPS"
        GpsQuality.GOOD, GpsQuality.STRONG -> MColors.Chart to (accuracyM?.let { "GPS ±${it.toInt()} m" } ?: "GPS ready")
    }
    val pulse = rememberInfiniteTransition(label = "gps")
    val alpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "gpsAlpha",
    )
    val searching = quality == GpsQuality.SEARCHING || quality == GpsQuality.WEAK
    Row(
        modifier
            .shadow(6.dp, CircleShape)
            .background(MColors.Surface)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor.copy(alpha = if (searching) alpha else 1f))
        )
        Spacer(Modifier.width(8.dp))
        Text(label, style = MType.Small.copy(color = MColors.Text, fontWeight = FontWeight.Bold))
    }
}

// ---- Sport selector ----------------------------------------------------------------------------

/** Mono figures give the dot a whole digit's width. At display sizes that reads as a gap, so borrow the text font's narrow dot. */
fun tightDot(text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    val dot = text.indexOf('.')
    if (dot > 0) addStyle(SpanStyle(fontFamily = Instrument), dot, dot + 1)
}

@Composable
fun SportSelector(selected: Sport, onSelect: (Sport) -> Unit, modifier: Modifier = Modifier, edge: Dp = 0.dp) {
    // Six sports are wider than the screen, so the row scrolls instead of squeezing the names.
    Row(modifier.horizontalScroll(rememberScrollState()).padding(horizontal = edge), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Sport.entries.forEach { sport -> SportChip(sport, sport == selected) { onSelect(sport) } }
    }
}

/** A sport to pick, or "All" when [sport] is null. */
@Composable
fun SportChip(sport: Sport?, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) MColors.Pine else MColors.Surface2, label = "sportBg")
    val fg by animateColorAsState(if (selected) MColors.OnPine else MColors.Text, label = "sportFg")
    Row(
        Modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(bg)
            .semantics { this.selected = selected }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (sport != null) {
            Icon(sport.icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(sport?.short ?: "All", style = MType.Button.copy(color = fg), maxLines = 1)
    }
}

val Sport.icon: ImageVector
    get() = when (this) {
        Sport.RUN, Sport.TREADMILL -> MIcons.Runner
        Sport.TRAIL_RUN, Sport.HIKE -> MIcons.Mountain
        Sport.WALK -> MIcons.Walker
        Sport.RIDE -> MIcons.Bike
    }

// ---- Buttons -----------------------------------------------------------------------------------

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    icon: ImageVector? = null,
    height: Dp = 60.dp,
) {
    val shape = CircleShape
    Row(
        modifier
            .height(height)
            .clip(shape)
            .then(
                if (filled) Modifier.background(MColors.Sun)
                else Modifier.border(1.dp, MColors.Stroke, shape).background(MColors.Surface2)
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val color = if (filled) MColors.OnSun else MColors.Text
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, style = MType.Button.copy(color = color))
    }
}

@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    filled: Boolean = false,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .then(
                if (filled) Modifier.background(MColors.Accent)
                else Modifier.background(MColors.Surface).border(1.dp, MColors.Hairline, CircleShape)
            )
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (filled) MColors.OnAccent else MColors.Text,
            modifier = Modifier.size(size * 0.42f),
        )
    }
}

/**
 * Press and hold to confirm (finish, unlock). A fill sweeps across while held;
 * letting go early cancels. TalkBack users can activate it with a normal double-tap.
 */
@Composable
fun HoldButton(
    text: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    holdMillis: Int = 900,
    height: Dp = 60.dp,
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val confirm by rememberUpdatedState(onConfirm)

    Box(
        modifier
            .height(height)
            .clip(CircleShape)
            .background(MColors.Surface2)
            .border(1.dp, MColors.Stroke, CircleShape)
            .drawBehind {
                val w = size.width * progress.value
                if (w > 0f) {
                    drawRoundRect(
                        color = MColors.Sun,
                        size = Size(w, size.height),
                        cornerRadius = CornerRadius(size.height / 2, size.height / 2),
                    )
                }
            }
            .semantics {
                role = Role.Button
                onClick(label = text) { confirm(); true }
            }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val job = scope.launch {
                        progress.animateTo(1f, tween(holdMillis, easing = LinearEasing))
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        confirm()
                        progress.snapTo(0f)
                    }
                    tryAwaitRelease()
                    if (job.isActive) {
                        job.cancel()
                        scope.launch { progress.animateTo(0f, tween(220)) }
                    }
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        val fg = if (progress.value > 0.5f) MColors.OnSun else MColors.Text
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
            }
            Text(text, style = MType.Button.copy(color = fg), textAlign = TextAlign.Center)
        }
    }
}

// ---- Route drawing without a map (offline fallback + list thumbnails) -------------------------

@Composable
fun RouteCanvas(
    points: List<TrackPoint>,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 4.dp,
    showGrid: Boolean = true,
    paddingFraction: Float = 0.12f,
    color: Color = MColors.Accent,
    /** False draws only the line, for small thumbnails. */
    endpoints: Boolean = true,
) {
    Canvas(modifier) {
        if (showGrid) {
            val step = 28.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(MColors.Hairline, Offset(x, 0f), Offset(x, size.height), 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(MColors.Hairline, Offset(0f, y), Offset(size.width, y), 1f)
                y += step
            }
        }
        if (points.isEmpty()) return@Canvas

        val midLat = points.map { it.lat }.average()
        val kx = cos(midLat * PI / 180.0)
        val xs = points.map { it.lon * kx }
        val ys = points.map { it.lat }
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val spanX = max(maxX - minX, 1e-6)
        val spanY = max(maxY - minY, 1e-6)
        val pad = min(size.width, size.height) * paddingFraction
        val scale = min((size.width - 2 * pad) / spanX, (size.height - 2 * pad) / spanY)
        val offX = (size.width - spanX * scale) / 2
        val offY = (size.height - spanY * scale) / 2
        fun project(i: Int) = Offset(
            (offX + (xs[i] - minX) * scale).toFloat(),
            (offY + (maxY - ys[i]) * scale).toFloat(),
        )

        val path = Path()
        var lastSegment = -1
        points.forEachIndexed { i, p ->
            val o = project(i)
            if (p.segment != lastSegment) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
            lastSegment = p.segment
        }
        val sw = strokeWidth.toPx()
        if (endpoints) drawPath(path, color.copy(alpha = 0.18f), style = Stroke(sw * 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (!endpoints) return@Canvas

        val start = project(0)
        val end = project(points.lastIndex)
        drawCircle(MColors.Bg, sw * 1.6f, start)
        drawCircle(MColors.Text, sw * 1.6f, start, style = Stroke(sw * 0.8f))
        drawCircle(color, sw * 1.5f, end)
    }
}

@Composable
fun FullscreenBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxSize().background(MColors.Bg)) { content() }
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(MColors.Surface)
            .border(1.dp, MColors.Hairline, RoundedCornerShape(22.dp))
    ) { content() }
}

// ---- Generic segmented control and sport filter --------------------------------------------

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(CircleShape)
            .background(MColors.Surface2)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val isSelected = i == selected
            val bg by animateColorAsState(if (!isSelected) Color.Transparent else if (MColors.palette.dark) MColors.Pine else MColors.Surface, label = "segBg")
            val fg by animateColorAsState(if (isSelected) MColors.Text else MColors.Muted, label = "segFg")
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .semantics { this.selected = isSelected }
                    .clickable(role = Role.Tab) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MType.Button.copy(color = fg), maxLines = if (' ' in label) 2 else 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun SportFilterRow(selected: Sport?, onSelect: (Sport?) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterPill("All", selected == null) { onSelect(null) }
        Sport.entries.forEach { sport -> FilterPill(sport.label, selected == sport) { onSelect(sport) } }
    }
}

@Composable
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) MColors.Pine else Color.Transparent, label = "pillBg")
    val fg by animateColorAsState(if (selected) MColors.OnPine else MColors.Text, label = "pillFg")
    Box(
        Modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, if (selected) MColors.Pine else MColors.Stroke, CircleShape)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MType.Button.copy(color = fg, fontSize = MType.Button.fontSize * 0.85f))
    }
}
