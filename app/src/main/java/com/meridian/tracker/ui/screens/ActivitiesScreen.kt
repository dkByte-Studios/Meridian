package com.meridian.tracker.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meridian.tracker.data.ActivityRecord
import com.meridian.tracker.data.ActivityStore
import com.meridian.tracker.data.Feeling
import com.meridian.tracker.data.thinned
import com.meridian.tracker.tracking.Sport
import com.meridian.tracker.tracking.TrackPoint
import com.meridian.tracker.ui.Format
import com.meridian.tracker.ui.components.HorizontalHairline
import com.meridian.tracker.ui.components.RouteCanvas
import com.meridian.tracker.ui.components.SportChip
import com.meridian.tracker.ui.components.icon
import com.meridian.tracker.ui.components.tightDot
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Every activity, newest first, grouped by month. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ActivitiesScreen(onOpen: (String) -> Unit) {
    val all by ActivityStore.activities.collectAsStateWithLifecycle()
    var filterName by rememberSaveable { mutableStateOf<String?>(null) }
    val recorded = remember(all) { Sport.entries.filter { s -> all.any { it.sport == s } } }
    // Falls back to everything once the last activity of a sport is gone.
    val filter = recorded.firstOrNull { it.name == filterName }
    val months = remember(all, filter) { groupByMonth(if (filter == null) all else all.filter { it.sport == filter }) }
    val today = LocalDate.now()

    Column(
        Modifier
            .fillMaxSize()
            .background(MColors.Bg)
            .statusBarsPadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 12.dp),
        ) {
            Text("Activities", style = MType.Title.copy(fontSize = 30.sp, lineHeight = 34.sp), modifier = Modifier.weight(1f).alignByBaseline())
            if (all.isNotEmpty()) {
                Text(Format.count(all.size), style = MType.Figure.copy(color = MColors.Muted), modifier = Modifier.alignByBaseline())
                Text(" saved", style = MType.Small, modifier = Modifier.alignByBaseline())
            }
        }
        // With one sport there is nothing to filter.
        if (recorded.size > 1) {
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SportChip(null, filter == null) { filterName = null }
                recorded.forEach { s -> SportChip(s, filter == s) { filterName = s.name } }
            }
        }
        if (all.isEmpty()) EmptyState()

        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), modifier = Modifier.fillMaxSize()) {
            months.forEach { group ->
                stickyHeader(key = "h-${group.month}") { MonthHeader(group, today) }
                itemsIndexed(group.records, key = { _, r -> r.id }) { i, record ->
                    if (i > 0) HorizontalHairline()
                    ActivityRow(record, today, onClick = { onOpen(record.id) })
                }
            }
        }
    }
}

// ---- Month groups ------------------------------------------------------------------------------

private data class MonthGroup(val month: YearMonth, val records: List<ActivityRecord>)

private fun groupByMonth(records: List<ActivityRecord>): List<MonthGroup> {
    val zone = ZoneId.systemDefault()
    return records
        .groupBy { YearMonth.from(Instant.ofEpochMilli(it.startTimeMs).atZone(zone)) }
        .map { (month, list) -> MonthGroup(month, list.sortedByDescending { it.startTimeMs }) }
        .sortedByDescending { it.month }
}

/** "October" this year, "October 2025" before that. */
internal fun monthTitle(month: YearMonth, today: LocalDate, locale: Locale = Locale.getDefault()): String =
    month.format(DateTimeFormatter.ofPattern(if (month.year == today.year) "LLLL" else "LLLL yyyy", locale)).replaceFirstChar { it.titlecase(locale) }

/** "58.7 km in 13 activities". */
internal fun monthTotal(distanceM: Double, count: Int): String =
    "${Format.dist1(distanceM)} ${Format.distUnit} in $count ${if (count == 1) "activity" else "activities"}"

@Composable
private fun MonthHeader(group: MonthGroup, today: LocalDate) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MColors.Bg)
            .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 6.dp),
    ) {
        Text(
            monthTitle(group.month, today),
            style = MType.Heading.copy(fontSize = 20.sp),
            modifier = Modifier.weight(1f).alignByBaseline().semantics { heading() },
        )
        Spacer(Modifier.width(12.dp))
        Text(monthTotal(group.records.sumOf { it.distanceM }, group.records.size), style = MType.Small, modifier = Modifier.alignByBaseline())
    }
}

// ---- Rows --------------------------------------------------------------------------------------

/** "Today, 6:31 AM. Felt good." */
internal fun whenLine(startMs: Long, feeling: Feeling?, today: LocalDate, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String {
    val at = Instant.ofEpochMilli(startMs).atZone(zone)
    val day = when (at.toLocalDate()) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> at.format(DateTimeFormatter.ofPattern("EEE, MMM d", locale))
    }
    val felt = when (feeling) {
        null -> ""
        Feeling.HURTING -> ". Hurting."
        else -> ". Felt ${feeling.label.lowercase(locale)}."
    }
    return "$day, ${at.format(DateTimeFormatter.ofPattern("h:mm a", locale))}$felt"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActivityRow(record: ActivityRecord, today: LocalDate, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Open ${record.title}", onClick = onClick)
            .padding(start = 16.dp, end = 24.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RouteTile(record)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(record.title, style = MType.Heading.copy(fontSize = 17.sp, lineHeight = 22.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The title can be anything, so the sport is always shown too.
                Icon(record.sport.icon, contentDescription = record.sport.label, tint = MColors.Muted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(whenLine(record.startTimeMs, record.feeling, today), style = MType.Small, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(4.dp))
            // Long times and large text move the details under the distance instead of squeezing it.
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.padding(end = 10.dp)) {
                    Text(
                        tightDot(Format.km(record.distanceM)),
                        style = MType.Figure.copy(fontSize = 31.sp, lineHeight = 38.sp, letterSpacing = (-0.06).em),
                        maxLines = 1,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Text(" ${Format.distUnit}", style = MType.Unit.copy(color = MColors.Text), modifier = Modifier.alignByBaseline())
                }
                Column(Modifier.width(112.dp * LocalDensity.current.fontScale.coerceAtLeast(1f))) {
                    Detail("Time", Format.duration(record.movingMs))
                    if (record.sport.showsSpeed) Detail("Speed", Format.speedKmh(record.avgSpeed)) else Detail("Pace", Format.pace(record.avgPaceSecPerKm))
                }
            }
        }
    }
}

@Composable
private fun Detail(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MType.Small, modifier = Modifier.alignByBaseline())
        Text(value, style = MType.Figure.copy(fontSize = 14.sp, lineHeight = 19.sp), maxLines = 1, modifier = Modifier.alignByBaseline())
    }
}

/** The route's shape in ember, or the sport for activities without one. */
@Composable
private fun RouteTile(record: ActivityRecord) {
    val tile = Modifier.size(92.dp).clip(RoundedCornerShape(20.dp))
    if (record.points.size < 2) {
        Box(tile.background(MColors.Surface2), contentAlignment = Alignment.Center) {
            Icon(record.sport.icon, contentDescription = null, tint = MColors.Muted, modifier = Modifier.size(32.dp))
        }
        return
    }
    // Read from disk in the background, and thinned: the drawing is small.
    val route by produceState(initialValue = emptyList<TrackPoint>(), record.points) {
        value = withContext(Dispatchers.IO) { record.points.thinned(200) }
    }
    RouteCanvas(
        points = route,
        strokeWidth = 4.dp,
        showGrid = false,
        paddingFraction = 0.17f,
        color = MColors.palette.route,
        endpoints = false,
        modifier = tile.background(MColors.palette.accentContainer),
    )
}

@Composable
private fun EmptyState() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 64.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("No activities yet", style = MType.Heading)
        Spacer(Modifier.height(8.dp))
        Text("Record one and it will appear here.", style = MType.Body)
    }
}
