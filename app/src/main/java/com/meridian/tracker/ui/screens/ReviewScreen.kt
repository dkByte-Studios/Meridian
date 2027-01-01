package com.meridian.tracker.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meridian.tracker.data.ActivityStore
import com.meridian.tracker.data.ExtrasStore
import com.meridian.tracker.data.Period
import com.meridian.tracker.data.Review
import com.meridian.tracker.data.Stats
import com.meridian.tracker.share.InstagramResult
import com.meridian.tracker.share.ShareActions
import com.meridian.tracker.share.ShareRenderer
import com.meridian.tracker.tracking.Sport
import com.meridian.tracker.ui.Format
import com.meridian.tracker.ui.components.HorizontalHairline
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.PeriodBars
import com.meridian.tracker.ui.components.PillButton
import com.meridian.tracker.ui.components.RouteCanvas
import com.meridian.tracker.ui.components.StatCell
import com.meridian.tracker.ui.components.VerticalHairline
import com.meridian.tracker.ui.components.storyHills
import com.meridian.tracker.ui.components.tightDot
import com.meridian.tracker.ui.display
import com.meridian.tracker.ui.shortDateLabel
import com.meridian.tracker.ui.theme.LightStatusBarIcons
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import java.time.LocalDate
import java.time.format.TextStyle as JTextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Month / Year in Review: a story you tap or swipe through.
 * Numbers count up as each card lands.
 */
@Composable
fun ReviewScreen(period: Period, start: LocalDate, onClose: () -> Unit, onOpenActivity: (String) -> Unit) {
    val all by ActivityStore.activities.collectAsStateWithLifecycle()
    val review by produceState<Review?>(initialValue = null, all, period, start) {
        value = withContext(Dispatchers.Default) { Stats.review(all, period, start, rest = ExtrasStore.restDays.value) }
    }
    BackHandler(onBack = onClose)

    LightStatusBarIcons(true)

    Box(Modifier.fillMaxSize().background(MColors.Pine)) {
        val r = review
        if (r != null) Story(r, onClose, onOpenActivity)
    }
}

/** One page. [trail] draws the trail up the hill behind it, for pages with room at the bottom. */
private class StoryPage(val trail: Boolean, val content: @Composable ColumnScope.(active: Boolean) -> Unit)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Story(review: Review, onClose: () -> Unit, onOpenActivity: (String) -> Unit) {
    val pages = remember(review) { buildPages(review, onClose, onOpenActivity) }
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    fun goTo(page: Int) {
        if (page in pages.indices) scope.launch { pager.animateScrollToPage(page) }
    }

    // The hills stay put while the pages slide over them.
    Box(Modifier.fillMaxSize().storyHills(trail = pages[pager.currentPage.coerceIn(pages.indices)].trail)) {
        HorizontalPager(
            state = pager,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(pages.size) {
                    detectTapGestures(onTap = { pos -> goTo(if (pos.x < size.width * 0.3f) pager.currentPage - 1 else pager.currentPage + 1) })
                },
        ) { index ->
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(top = 84.dp, bottom = if (pages.size > 1) 56.dp else 0.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 28.dp),
            ) { pages[index].content(this, pager.settledPage == index) }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().semantics { contentDescription = "Page ${pager.currentPage + 1} of ${pages.size}" },
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                pages.indices.forEach { i ->
                    val fill by animateFloatAsState(if (i <= pager.currentPage) 1f else 0f, tween(300), label = "seg")
                    Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(MColors.OnPine.copy(alpha = 0.35f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(MColors.OnPine))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(reviewTitle(review), style = MType.Heading.copy(color = MColors.OnPine), modifier = Modifier.weight(1f).padding(start = 8.dp))
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(role = Role.Button, onClick = onClose)
                        .semantics { contentDescription = "Close review" },
                    contentAlignment = Alignment.Center,
                ) { Icon(MIcons.Close, contentDescription = null, tint = MColors.OnPine, modifier = Modifier.size(20.dp)) }
            }
        }

        if (pager.currentPage < pages.lastIndex) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 6.dp)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { goTo(pager.currentPage + 1) }
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Tap for the next page", style = MType.Body.copy(color = MColors.OnPineMuted)) }
        }
    }
}

// =================================================================================================
// Pages
// =================================================================================================

private fun buildPages(r: Review, onClose: () -> Unit, onOpenActivity: (String) -> Unit): List<StoryPage> {
    val s = r.summary
    val isYear = r.period == Period.YEAR
    val periodWord = if (isYear) "year" else "month"
    val name = reviewName(r)

    if (r.isEmpty) {
        return listOf(
            StoryPage(trail = true) {
                Big(name)
                Say("No activities this $periodWord yet.")
                More("Your story starts with the next one.")
                Spacer(Modifier.height(28.dp))
                Row { OnPineButton("Done", main = true, onClick = onClose) }
            },
        )
    }

    val pages = mutableListOf<StoryPage>()

    pages += StoryPage(trail = true) { active ->
        Rise(active) { Big(name) }
        Say("Your $periodWord in motion.")
        More("${count(s.count, "activity", "activities")} on ${count(s.activeDays, "day", "days")}.")
    }

    pages += StoryPage(trail = true) { active ->
        Lead("You covered")
        CountUp(s.distanceM / Format.unitMeters, active, Format.distUnit) { String.format(Locale.US, if (it >= 1000) "%,.0f" else "%.1f", it) }
        val days = "on ${count(s.activeDays, "active day", "active days")}"
        Say(
            if (r.marathons >= 0.1) "That's ${oneDecimal(r.marathons)} marathon${if (r.marathons >= 1.05 || r.marathons < 0.95) "s" else ""}, $days."
            else "${days.replaceFirstChar { it.uppercase() }}."
        )
        s.change?.let { c ->
            val pct = (abs(c) * 100).roundToInt()
            val prev = if (isYear) "${r.start.year - 1}" else r.start.minusMonths(1).month.getDisplayName(JTextStyle.FULL, Locale.getDefault())
            More(if (c >= 0) "$pct% further than $prev." else "$pct% less than $prev. Rest counts too.")
        }
    }

    pages += StoryPage(trail = true) { active ->
        Lead("You kept moving for")
        CountUp(s.movingMs / 60_000.0, active, null, MType.Hero) { min ->
            val m = min.roundToInt()
            if (m < 60) "$m min" else "${m / 60} h ${m % 60} min"
        }
        Say("Across ${count(s.count, "activity", "activities")} on ${count(s.activeDays, "day", "days")}.")
        if (r.longestDayStreak >= 2) More("Your longest streak was ${r.longestDayStreak} days.")
    }

    r.peakBucket?.let { peak ->
        pages += StoryPage(trail = false) {
            Lead(if (isYear) "Your biggest month" else "Your biggest day")
            Big(peak.fullLabel, 44f)
            More("${Format.km(peak.distanceM)} ${Format.distUnit} across ${count(peak.count, "activity", "activities")}.")
            Spacer(Modifier.height(24.dp))
            Panel {
                PeriodBars(
                    values = s.buckets.map { it.distanceM },
                    labels = s.buckets.map { it.label },
                    selected = null,
                    onSelect = {},
                    highlight = s.buckets.indexOf(peak),
                    labelEvery = if (isYear) 1 else 5,
                    height = 180.dp,
                )
            }
        }
    }

    if (s.elevationM >= 10) {
        pages += StoryPage(trail = true) { active ->
            Lead("You climbed")
            CountUp(s.elevationM, active, "m") { String.format(Locale.US, "%,d", it.roundToInt()) }
            Say(
                if (r.everests >= 1) "That's ${oneDecimal(r.everests)} times the height of Mount Everest."
                else "That's ${(r.everests * 100).roundToInt().coerceAtLeast(1)}% of the way up Mount Everest.",
            )
        }
    }

    r.longest?.let { longest ->
        pages += StoryPage(trail = false) {
            Lead("Your longest activity")
            Say(longest.title)
            More("${Format.km(longest.distanceM)} ${Format.distUnit} in ${Format.duration(longest.movingMs)}, ${shortDateLabel(longest.startTimeMs)}.")
            Spacer(Modifier.height(20.dp))
            if (longest.points.size >= 2) {
                Box(Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(28.dp)).background(MColors.Surface)) {
                    RouteCanvas(longest.points, Modifier.fillMaxSize(), strokeWidth = 5.dp, showGrid = false, color = MColors.palette.route)
                }
                Spacer(Modifier.height(18.dp))
            }
            Row { OnPineButton("View activity") { onOpenActivity(longest.id) } }
        }
    }

    pages += StoryPage(trail = true) {
        r.partOfDay?.let { part ->
            Lead("Your rhythm")
            Big(
                when (part) {
                    "morning" -> "Early riser"
                    "afternoon" -> "Afternoon mover"
                    "evening" -> "Evening regular"
                    else -> "Night owl"
                },
                48f,
            )
            Say("${(r.partOfDayShare * 100).roundToInt()}% of your activities started ${if (part == "night") "at night" else "in the $part"}.")
        }
        val sport = r.favoriteSport?.let { "${it.label} was your favourite, ${(r.favoriteSportShare * 100).roundToInt()}% of the time." }
        val day = r.favoriteWeekday?.let { "You went out most on ${it.getDisplayName(JTextStyle.FULL, Locale.getDefault())}s." }
        listOfNotNull(sport, day).forEach { More(it) }
    }

    pages += StoryPage(trail = r.bestsSet.isEmpty()) { active ->
        Lead("Personal bests set")
        CountUp(r.bestsSet.size.toDouble(), active, null) { "${it.roundToInt()}" }
        if (r.bestsSet.isEmpty()) {
            Say("No new bests this $periodWord.")
            More("The next one is closer than you think.")
        } else Panel {
            Column {
                r.bestsSet.take(5).forEachIndexed { i, best ->
                    val (value, unit) = best.display()
                    if (i > 0) HorizontalHairline()
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${best.spec.title}${if (best.sport == Sport.RUN || best.spec.title.contains(best.sport.label, ignoreCase = true)) "" else ", ${best.sport.label.lowercase()}"}", style = MType.Heading.copy(fontSize = 16.5.sp), modifier = Modifier.weight(1f))
                        Text(value, style = MType.Figure)
                        if (unit != null) Text(" $unit", style = MType.Unit)
                    }
                }
                if (r.bestsSet.size > 5) Text("And ${r.bestsSet.size - 5} more", style = MType.Small, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
    }

    pages += StoryPage(trail = false) {
        Lead("That was")
        Big(name, if (isYear) 84f else 56f)
        Spacer(Modifier.height(18.dp))
        Panel {
            Column {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    StatCell("Distance", Format.km(s.distanceM), Format.distUnit, Modifier.weight(1f), big = true)
                    VerticalHairline(Modifier.padding(horizontal = 12.dp))
                    StatCell("Time", Format.duration(s.movingMs), null, Modifier.weight(1f), big = true)
                }
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    StatCell("Activities", "${s.count}", null, Modifier.weight(1f), big = true)
                    VerticalHairline(Modifier.padding(horizontal = 12.dp))
                    StatCell("Climb", Format.meters(s.elevationM), "m", Modifier.weight(1f), big = true)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Say("See you out there.")
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ShareReviewButton(r, Modifier.weight(1f))
            OnPineButton("Done", onClick = onClose)
        }
    }

    return pages
}

private fun count(n: Int, one: String, many: String) = "$n ${if (n == 1) one else many}"

// =================================================================================================
// Building blocks
// =================================================================================================

@Composable
private fun Lead(text: String) {
    Text(text, style = MType.Body.copy(color = MColors.OnPineMuted, fontSize = 18.sp, lineHeight = 24.sp))
}

/** A name or a word in the big display size, smaller when it's long. */
@Composable
private fun Big(text: String, size: Float = 84f) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        val style = MType.Hero.copy(color = MColors.Sun)
        val wide = rememberTextMeasurer().measure(text, fixed(style, size), softWrap = false).size.width
        val fit = size * minOf(1f, constraints.maxWidth / wide.coerceAtLeast(1).toFloat() * 0.98f)
        Text(text, style = fixed(style, fit.coerceAtLeast(34f)))
    }
}

/** Display type is set in dp: it already fills the width, so the phone's text size can't push it off the page. */
@Composable
private fun fixed(style: TextStyle, size: Float): TextStyle = with(LocalDensity.current) {
    style.copy(fontSize = size.dp.toSp(), lineHeight = (size * 1.06f).dp.toSp(), letterSpacing = (-0.045).em)
}

@Composable
private fun Say(text: String) {
    Text(
        text,
        style = MType.Title.copy(color = MColors.OnPine, lineBreak = LineBreak.Heading),
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun More(text: String) {
    Text(text, style = MType.Body.copy(color = MColors.OnPineMuted, fontSize = 18.sp, lineHeight = 25.sp), modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(28.dp)).background(MColors.Surface).padding(horizontal = 18.dp, vertical = 16.dp)) { content() }
}

@Composable
private fun OnPineButton(label: String, main: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 56.dp)
            .clip(CircleShape)
            .then(if (main) Modifier.background(MColors.Sun) else Modifier.border(1.5.dp, MColors.OnPineMuted, CircleShape))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = MType.Button.copy(color = if (main) MColors.OnSun else MColors.OnPine)) }
}

/** Renders the review as a story-sized image and hands it to Instagram (or any app). */
@Composable
private fun ShareReviewButton(review: Review, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    PillButton(
        "Share to Story",
        icon = MIcons.Share,
        height = 56.dp,
        modifier = modifier,
        onClick = {
            if (!busy) {
                busy = true
                scope.launch {
                    val bmp = withContext(Dispatchers.Default) { ShareRenderer.renderReview(context, review) }
                    val name = "meridian-review-${review.period.name.lowercase()}-${review.start}"
                    val activity = context as? Activity
                    val result = if (activity != null) ShareActions.toInstagram(activity, bmp, name) else InstagramResult.NO_INSTAGRAM
                    if (result != InstagramResult.OPENED) ShareActions.share(context, bmp, name)
                    busy = false
                }
            }
        },
    )
}

/** Fades and lifts its content in when the page becomes active. */
@Composable
private fun Rise(active: Boolean, content: @Composable () -> Unit) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) t.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) else t.snapTo(0f)
    }
    Box(
        Modifier
            .alpha(t.value)
            .graphicsLayer { translationY = (1f - t.value) * 40.dp.toPx() }
    ) { content() }
}

/** A number that counts up from zero when its page lands, as large as the page allows. */
@Composable
private fun CountUp(target: Double, active: Boolean, unit: String?, face: TextStyle = MType.Figure, format: (Double) -> String) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(active, target) {
        if (active) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(1400, easing = FastOutSlowInEasing))
        }
    }
    val final = format(target)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 10.dp).clearAndSetSemantics { contentDescription = "$final ${unit.orEmpty()}" }) {
        // Sized for the finished number, so it doesn't change size while counting.
        val room = maxWidth.value - if (unit != null) 30f * unit.length else 0f
        val size = minOf(112f, room / (final.length * 0.54f))
        Row {
            Text(tightDot(format(target * progress.value)), style = fixed(face.copy(color = MColors.Sun), size), maxLines = 1, softWrap = false, modifier = Modifier.alignByBaseline())
            if (unit != null) Text(" $unit", style = fixed(MType.Unit.copy(color = MColors.OnPine), 30f), modifier = Modifier.alignByBaseline())
        }
    }
}

private fun oneDecimal(v: Double) = String.format(Locale.US, "%.1f", v)

private fun reviewName(r: Review): String =
    if (r.period == Period.YEAR) "${r.start.year}"
    else r.start.month.getDisplayName(JTextStyle.FULL, Locale.getDefault())

private fun reviewTitle(r: Review): String =
    if (r.period == Period.YEAR) "${r.start.year} in review"
    else "${r.start.month.getDisplayName(JTextStyle.FULL, Locale.getDefault())} ${r.start.year}"
