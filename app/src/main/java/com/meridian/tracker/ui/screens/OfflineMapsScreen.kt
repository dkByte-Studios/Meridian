package com.meridian.tracker.ui.screens

import android.graphics.PointF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meridian.tracker.data.OfflineArea
import com.meridian.tracker.data.OfflineMaps
import com.meridian.tracker.data.TileMath
import com.meridian.tracker.tracking.TrackingManager
import com.meridian.tracker.ui.components.HorizontalHairline
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.PillButton
import com.meridian.tracker.ui.shortDateLabel
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import java.util.Locale
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap

/** The frame's distance from the screen's edges, and from the sheet below it. */
private val FRAME_SIDE = 40.dp
private val FRAME_TOP = 130.dp
private val FRAME_BOTTOM = 34.dp

/**
 * Pick an area on the map and save it for use without signal. Recording never needs this:
 * it only makes the map show streets when you're offline.
 */
@Composable
fun OfflineMapsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val areas by OfflineMaps.areas.collectAsStateWithLifecycle()
    val fix = TrackingManager.state.collectAsStateWithLifecycle().value.lastFix
    LaunchedEffect(Unit) { OfflineMaps.ensureLoaded(context) }

    // What's inside the frame, which is exactly what gets saved.
    var bounds by remember { mutableStateOf<LatLngBounds?>(null) }
    val tiles = bounds?.let {
        TileMath.tileCount(it.latitudeNorth, it.latitudeSouth, it.longitudeEast, it.longitudeWest, OfflineMaps.MIN_ZOOM, OfflineMaps.MAX_ZOOM)
    }
    val tooBig = tiles != null && tiles > OfflineMaps.MAX_TILES
    val ready = tiles != null && !tooBig

    MapPage(
        title = "Offline maps",
        text = "Move the map to frame an area",
        onBack = onBack,
        map = { sheet ->
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val (map, _) = rememberStyledMap(sheet) { _, _ -> }
                val frame = with(density) {
                    val top = FRAME_TOP.toPx()
                    Rect(FRAME_SIDE.toPx(), top, (maxWidth - FRAME_SIDE).toPx(), (maxHeight - sheet - FRAME_BOTTOM).toPx().coerceAtLeast(top + 60.dp.toPx()))
                }
                val frameNow by rememberUpdatedState(frame)
                fun measure(m: MapLibreMap) {
                    val a = m.projection.fromScreenLocation(PointF(frameNow.left, frameNow.top))
                    val z = m.projection.fromScreenLocation(PointF(frameNow.right, frameNow.bottom))
                    bounds = runCatching { LatLngBounds.from(a.latitude, z.longitude, z.latitude, a.longitude) }.getOrNull()
                }
                var placed by remember { mutableStateOf(false) }
                LaunchedEffect(map, sheet > 0.dp) {
                    if (map == null || sheet <= 0.dp || placed) return@LaunchedEffect
                    placed = true
                    map.addOnCameraIdleListener { measure(map) }
                    if (fix != null) map.show(LatLngBounds.from(fix.lat + 0.035, fix.lon + 0.045, fix.lat - 0.035, fix.lon - 0.045), density, sheet)
                }
                LaunchedEffect(map, frame) { if (sheet > 0.dp) map?.let(::measure) }
                Frame(frame)
            }
        },
        footer = {
            PillButton(
                if (tooBig) "Zoom in to download" else "Download this area",
                icon = MIcons.Download,
                filled = ready,
                onClick = {
                    val b = bounds
                    if (b != null && ready) {
                        // One more than the highest in use, so deleting an area never gives two the same name.
                        val last = areas.maxOfOrNull { it.name.removePrefix("Area ").toIntOrNull() ?: 0 } ?: 0
                        OfflineMaps.download(context, b, "Area ${last + 1}")
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).then(if (ready) Modifier else Modifier.alpha(0.5f).semantics { disabled() }),
            )
        },
    ) {
        val size = tiles?.takeIf { !tooBig }?.let { formatBytes(TileMath.estimatedBytes(it)).split(' ') }
        SheetTitle(
            "This area",
            if (tooBig) "Too large to save. Zoom in a little." else "Streets will show here with no signal.",
            size?.get(0).orEmpty(), size?.get(1).orEmpty(),
        )
        if (areas.isNotEmpty()) {
            Text("Saved areas", style = MType.Heading.copy(fontSize = 17.sp), modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 2.dp).semantics { heading() })
            areas.forEachIndexed { i, area ->
                if (i > 0) HorizontalHairline()
                AreaRow(area) { OfflineMaps.delete(area.id) }
            }
        }
    }
}

@Composable
private fun AreaRow(area: OfflineArea, onDelete: () -> Unit) {
    val loading = !area.complete && area.error == null
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(area.name, style = MType.Heading.copy(fontSize = 16.5.sp))
            Text(
                when {
                    area.error != null -> area.error
                    area.complete -> formatBytes(area.sizeBytes) + if (area.createdMs > 0) ", saved ${shortDateLabel(area.createdMs)}" else ""
                    else -> "Downloading, ${(area.progress * 100).toInt()}%"
                },
                style = MType.Small.copy(color = if (area.error != null) MColors.Danger else MColors.Muted),
            )
            if (loading) Meter(area.progress, MColors.Chart, Modifier.padding(top = 6.dp))
        }
        IconLink(if (loading) MIcons.Close else MIcons.Trash, if (loading) "Stop and delete ${area.name}" else "Delete ${area.name}", onDelete)
    }
}

/** Dims the map around [frame] and marks its four corners. */
@Composable
private fun Frame(frame: Rect) {
    Canvas(Modifier.fillMaxSize()) {
        val round = CornerRadius(14.dp.toPx())
        val around = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(Offset.Zero, size))
            addRoundRect(RoundRect(frame, round))
        }
        drawPath(around, MColors.Bg.copy(alpha = 0.45f))
        val arm = 36.dp.toPx()
        // Only the corners of the outline: clip away the middle of every side.
        clipRect(frame.left + arm, 0f, frame.right - arm, size.height, ClipOp.Difference) {
            clipRect(0f, frame.top + arm, size.width, frame.bottom - arm, ClipOp.Difference) {
                drawRoundRect(MColors.palette.route, frame.topLeft, frame.size, round, style = Stroke(5.dp.toPx()))
            }
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> String.format(Locale.US, "%.1f GB", bytes / 1e9)
    bytes >= 1_000_000 -> String.format(Locale.US, "%.0f MB", bytes / 1e6)
    else -> String.format(Locale.US, "%.0f KB", bytes / 1e3)
}
