package com.meridian.tracker.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meridian.tracker.data.ActivityStore
import com.meridian.tracker.data.BadgeDef
import com.meridian.tracker.data.Badges
import com.meridian.tracker.data.EarnedBadge
import com.meridian.tracker.data.ExtrasStore
import com.meridian.tracker.data.PlannedRoute
import com.meridian.tracker.data.RouteIdea
import com.meridian.tracker.data.thinned
import com.meridian.tracker.tracking.Geo
import com.meridian.tracker.tracking.Sport
import com.meridian.tracker.tracking.TrackingManager
import com.meridian.tracker.ui.Format
import com.meridian.tracker.ui.components.CircleIconButton
import com.meridian.tracker.ui.components.HorizontalHairline
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.Medal
import com.meridian.tracker.ui.components.PillButton
import com.meridian.tracker.ui.components.SportChip
import com.meridian.tracker.ui.components.addEndpointLayers
import com.meridian.tracker.ui.components.rememberMapView
import com.meridian.tracker.ui.components.rememberThemedStyle
import com.meridian.tracker.ui.components.setEndpoints
import com.meridian.tracker.ui.components.tightDot
import com.meridian.tracker.ui.shortDateLabel
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import com.meridian.tracker.ui.theme.Palette
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** The map behind a [MapPage], following light and dark. [bottom] is how much of it the sheet covers. */
@Composable
internal fun rememberStyledMap(bottom: Dp, onMap: (MapLibreMap) -> Unit = {}, onStyle: (Style, Palette) -> Unit): Pair<MapLibreMap?, Style?> {
    val mapView = rememberMapView(MColors.palette.bg)
    val density = LocalDensity.current
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    LaunchedEffect(mapView) {
        mapView.getMapAsync { m ->
            m.uiSettings.isRotateGesturesEnabled = false
            m.uiSettings.isTiltGesturesEnabled = false
            m.uiSettings.isCompassEnabled = false
            onMap(m)
            map = m
        }
    }
    LaunchedEffect(map, bottom) {
        val ui = map?.uiSettings ?: return@LaunchedEffect
        with(density) {
            val side = 12.dp.roundToPx()
            val up = (bottom + 8.dp).roundToPx()
            ui.setLogoMargins(side, 0, 0, up)
            ui.setAttributionMargins(side + 92.dp.roundToPx(), 0, 0, up)
        }
    }
    val style = rememberThemedStyle(mapView, map, onStyle = onStyle)
    AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
    return map to style
}

/**
 * A full-screen map with a title on top and a sheet below. [map] gets the sheet's height, [tools]
 * sit just above the sheet on the right, and [footer] stays put while the sheet's [content] scrolls.
 */
@Composable
internal fun MapPage(
    title: String,
    text: String,
    onBack: () -> Unit,
    map: @Composable BoxScope.(sheet: Dp) -> Unit,
    tools: @Composable ColumnScope.() -> Unit = {},
    footer: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(onBack = onBack)
    val density = LocalDensity.current
    var sheet by remember { mutableStateOf(0.dp) }
    BoxWithConstraints(Modifier.fillMaxSize().background(MColors.Bg)) {
        val most = maxHeight * 0.62f
        map(sheet)
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(MIcons.Back, "Back", onClick = onBack)
            Spacer(Modifier.width(10.dp))
            Column(
                Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(MColors.Surface)
                    .border(1.dp, MColors.Hairline, RoundedCornerShape(24.dp))
                    .padding(horizontal = 18.dp, vertical = 5.dp),
            ) {
                Text(title, style = MType.Heading.copy(fontSize = 16.sp, lineHeight = 20.sp), modifier = Modifier.semantics { heading() })
                Text(text, style = MType.Small.copy(fontSize = 13.sp, lineHeight = 17.sp))
            }
        }
        Column(
            Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = sheet + 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = tools,
        )
        val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { sheet = with(density) { it.height.toDp() } }
                .heightIn(max = most)
                .clip(shape)
                .background(MColors.Surface)
                .border(1.dp, MColors.Hairline, shape)
                // Taps between the buttons shouldn't reach the map underneath.
                .pointerInput(Unit) { detectTapGestures {} }
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
        ) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), content = content)
            footer()
        }
    }
}

/** What a map sheet is about, with one big number on the right. */
@Composable
internal fun SheetTitle(title: String, text: String, value: String, unit: String) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MType.Title.copy(fontSize = 23.sp, lineHeight = 29.sp))
            Text(text, style = MType.Small)
        }
        Text(tightDot(value), style = MType.Figure.copy(fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-0.05).em), maxLines = 1, modifier = Modifier.alignByBaseline())
        if (unit.isNotEmpty()) Text(" $unit", style = MType.Unit.copy(color = MColors.Text), modifier = Modifier.alignByBaseline())
    }
}

/** Shows everything in [bounds] in the part of the map the title and the sheet leave free. */
internal fun MapLibreMap.show(bounds: LatLngBounds, density: Density, sheet: Dp, slow: Boolean = false) = with(density) {
    val side = 44.dp.roundToPx()
    val update = CameraUpdateFactory.newLatLngBounds(bounds, side, 130.dp.roundToPx(), side, (sheet + 40.dp).roundToPx())
    // A very short window can leave no room at all for the map.
    runCatching { if (slow) easeCamera(update, 600) else moveCamera(update) }
}

// =================================================================================================
// Personal heatmap
// =================================================================================================

@Composable
fun HeatmapScreen(onBack: () -> Unit) {
    val all by ActivityStore.activities.collectAsStateWithLifecycle()
    var sportName by rememberSaveable { mutableStateOf<String?>(null) }
    var year by rememberSaveable { mutableStateOf<Int?>(null) }
    val sport = sportName?.let { runCatching { Sport.valueOf(it) }.getOrNull() }
    val zone = ZoneId.systemDefault()
    val outside = remember(all) { all.filter { it.points.size >= 2 } }
    val years = remember(outside) { outside.map { Instant.ofEpochMilli(it.startTimeMs).atZone(zone).year }.distinct().sortedDescending() }
    val sports = remember(outside) { Sport.entries.filter { s -> outside.any { it.sport == s } } }
    val shown = remember(outside, sport, year) {
        outside.filter { r ->
            (sport == null || r.sport == sport) && (year == null || Instant.ofEpochMilli(r.startTimeMs).atZone(zone).year == year)
        }
    }
    // Every route is read from disk here, so both the lines and where to look are worked out off the main thread.
    val heat by produceState<Pair<FeatureCollection, LatLngBounds?>?>(initialValue = null, shown) {
        value = withContext(Dispatchers.IO) {
            val routes = shown.map { it.points.thinned(300) }
            val features = FeatureCollection.fromFeatures(
                routes.flatMap { pts ->
                    pts.groupBy { it.segment }.values
                        .filter { it.size >= 2 }
                        .map { seg -> Feature.fromGeometry(LineString.fromLngLats(seg.map { Point.fromLngLat(it.lon, it.lat) })) }
                }
            )
            val all = routes.flatten()
            features to if (all.size < 2) null
            else LatLngBounds.from(all.maxOf { it.lat }, all.maxOf { it.lon }, all.minOf { it.lat }, all.minOf { it.lon })
        }
    }
    val density = LocalDensity.current

    MapPage(
        title = "Heatmap",
        text = "Stronger where you go most",
        onBack = onBack,
        map = { sheet ->
            val (map, style) = rememberStyledMap(sheet) { s, look ->
                s.addSource(GeoJsonSource("heat"))
                fun line(id: String, width: Float, opacity: Float, blur: Float) = s.addLayer(
                    LineLayer(id, "heat").withProperties(
                        PropertyFactory.lineColor(look.route.toArgb()),
                        PropertyFactory.lineWidth(width),
                        PropertyFactory.lineOpacity(opacity),
                        PropertyFactory.lineBlur(blur),
                        PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                    )
                )
                line("heat-glow", 10f, 0.08f, 4f)
                line("heat-line", 3f, 0.34f, 0f)
            }
            LaunchedEffect(style, heat) {
                heat?.let { style?.getSourceAs<GeoJsonSource>("heat")?.setGeoJson(it.first) }
            }
            LaunchedEffect(map, heat, sheet > 0.dp) {
                val bounds = heat?.second
                if (sheet > 0.dp && bounds != null) map?.show(bounds, density, sheet)
            }
        },
    ) {
        if (outside.isEmpty()) {
            SheetTitle("Nothing here yet", "Your routes show up once you've recorded or imported a few.", "", "")
        } else {
            val count = "${shown.size} ${if (shown.size == 1) "activity" else "activities"}"
            SheetTitle("Everywhere you've been", count, Format.whole(shown.sumOf { it.distanceM }), Format.distUnit)
            if (sports.size > 1) ChipRow {
                SportChip(null, sport == null) { sportName = null }
                sports.forEach { s -> SportChip(s, sport == s) { sportName = s.name } }
            }
            if (years.size > 1) {
                Spacer(Modifier.height(8.dp))
                ChipRow {
                    PlanChip("All years", year == null, edge = 18.dp) { year = null }
                    years.forEach { y -> PlanChip("$y", year == y, edge = 18.dp) { year = y } }
                }
            }
        }
    }
}

@Composable
private fun ChipRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

// =================================================================================================
// Route builder
// =================================================================================================

/**
 * Plan a route from a distance, or tap the map to draw your own. The distance is the start: the
 * sheet changes to the drawn route as soon as there is one that the planner didn't make.
 */
@Composable
fun RouteBuilderScreen(onBack: () -> Unit, onFollow: () -> Unit, idea: RouteIdea? = null, onIdeaUsed: () -> Unit = {}) {
    val routes by ExtrasStore.routes.collectAsStateWithLifecycle()
    val fix = TrackingManager.state.collectAsStateWithLifecycle().value.lastFix
    val density = LocalDensity.current
    val points = remember { mutableStateListOf<Pair<Double, Double>>() }
    // Coming from a plan session fills in that session's distance.
    val planner = rememberRoutePlanner(idea)
    LaunchedEffect(Unit) { onIdeaUsed() }
    var naming by rememberSaveable { mutableStateOf(false) }
    var showSaved by rememberSaveable { mutableStateOf(false) }
    var savedNote by remember { mutableStateOf(false) }
    var fitRequest by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableIntStateOf(0) }
    val drawnM = points.zipWithNext().sumOf { (a, b) -> Geo.distanceM(a.first, a.second, b.first, b.second) }

    fun use(i: Int) {
        chosen = i
        points.clear()
        points.addAll(planner.choices[i].points)
        fitRequest++
    }

    // Choices stay on offer only while the drawn route is still the one picked; editing it turns them off.
    val picked = planner.choices.getOrNull(chosen)?.takeIf { it.points == points.toList() }
    LaunchedEffect(picked) { if (picked == null && points.isNotEmpty()) planner.forget() }
    val drawing = points.isNotEmpty() && picked == null

    fun clear() {
        points.clear()
        planner.forget()
    }

    MapPage(
        title = "Plan a route",
        text = if (drawing) "Tap the map to add the next point" else "Or tap the map to draw your own",
        onBack = onBack,
        map = { sheet ->
            val sheetNow by rememberUpdatedState(sheet)
            val (map, style) = rememberStyledMap(
                sheet,
                onMap = { m ->
                    m.addOnMapClickListener { ll ->
                        if (!planner.busy) {
                            points.add(ll.latitude to ll.longitude)
                            savedNote = false
                        }
                        true
                    }
                },
            ) { s, look ->
                s.addSource(GeoJsonSource("draft-line"))
                s.addSource(GeoJsonSource("draft-pts"))
                s.addSource(GeoJsonSource("alt-lines"))
                fun line(id: String, source: String, color: Int, width: Float, opacity: Float = 1f) = s.addLayer(
                    LineLayer(id, source).withProperties(
                        PropertyFactory.lineColor(color),
                        PropertyFactory.lineOpacity(opacity),
                        PropertyFactory.lineWidth(width),
                        PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                    )
                )
                val casing = (if (look.dark) look.bg else look.surface).toArgb()
                line("alt-lines", "alt-lines", look.muted.toArgb(), 4.5f, 0.55f)
                line("draft-casing", "draft-line", casing, 9f)
                line("draft-line", "draft-line", look.route.toArgb(), 5f)
                s.addLayer(
                    CircleLayer("draft-pts", "draft-pts").withProperties(
                        PropertyFactory.circleRadius(4.5f),
                        PropertyFactory.circleColor(casing),
                        PropertyFactory.circleStrokeColor(look.route.toArgb()),
                        PropertyFactory.circleStrokeWidth(2.5f),
                    )
                )
                s.addEndpointLayers(look)
            }
            // Start where you are, once.
            var placed by remember { mutableStateOf(false) }
            LaunchedEffect(map, fix != null, sheet > 0.dp) {
                if (placed || fix == null || map == null || sheet <= 0.dp) return@LaunchedEffect
                placed = true
                if (points.isEmpty()) map.show(
                    LatLngBounds.from(fix.lat + 0.006, fix.lon + 0.006, fix.lat - 0.006, fix.lon - 0.006), density, sheet,
                )
            }
            // After a route is planned or picked, show all of it.
            LaunchedEffect(map, fitRequest) {
                if (map == null || fitRequest == 0 || points.size < 2) return@LaunchedEffect
                delay(120) // the sheet grows by a row when routes arrive
                map.show(LatLngBounds.Builder().includes(points.map { LatLng(it.first, it.second) }).build(), density, sheetNow, slow = true)
            }
            LaunchedEffect(style, points.toList(), drawing) {
                val s = style ?: return@LaunchedEffect
                val line = if (points.size >= 2) {
                    listOf(Feature.fromGeometry(LineString.fromLngLats(points.map { Point.fromLngLat(it.second, it.first) })))
                } else {
                    emptyList()
                }
                s.getSourceAs<GeoJsonSource>("draft-line")?.setGeoJson(FeatureCollection.fromFeatures(line))
                // Your own taps show as dots. A planned route, even one you add to, has hundreds of points, so it's just a line.
                s.getSourceAs<GeoJsonSource>("draft-pts")?.setGeoJson(
                    FeatureCollection.fromFeatures(if (drawing && points.size <= 60) points.map { Feature.fromGeometry(Point.fromLngLat(it.second, it.first)) } else emptyList())
                )
                s.setEndpoints(points.toList())
            }
            // The other choices, faded behind the picked route.
            LaunchedEffect(style, planner.choices, chosen, picked) {
                val src = style?.getSourceAs<GeoJsonSource>("alt-lines") ?: return@LaunchedEffect
                val others = if (picked != null) planner.choices.filterIndexed { i, _ -> i != chosen } else emptyList()
                src.setGeoJson(FeatureCollection.fromFeatures(others.map { c ->
                    Feature.fromGeometry(LineString.fromLngLats(c.points.map { Point.fromLngLat(it.second, it.first) }))
                }))
            }
        },
        tools = {
            if (points.isNotEmpty() && !planner.busy) {
                if (drawing) CircleIconButton(MIcons.Undo, "Undo the last point", onClick = { points.removeAt(points.lastIndex) })
                CircleIconButton(MIcons.Trash, "Clear the route", onClick = ::clear)
            }
        },
        footer = {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                val wide = Modifier.weight(1f)
                when {
                    planner.busy -> PillButton("Cancel", onClick = planner::cancel, filled = false, modifier = wide)
                    drawing && points.size < 2 -> PillButton("Save route", icon = MIcons.Check, onClick = {}, filled = false, modifier = wide.alpha(0.5f).semantics { disabled() })
                    drawing || picked != null && planner.upToDate -> PillButton("Save route", icon = MIcons.Check, onClick = { naming = true }, modifier = wide)
                    else -> PillButton("Find routes", icon = MIcons.Route, onClick = { savedNote = false; planner.plan { use(0) } }, modifier = wide)
                }
                if (routes.isNotEmpty()) CircleIconButton(MIcons.List, "Saved routes", onClick = { showSaved = true }, size = 60.dp)
            }
        },
    ) {
        if (drawing) {
            SheetTitle("Your route", "Straight lines between your taps. Add more on curves.", Format.km(drawnM), Format.distUnit)
            if (points.size >= 2) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlanChip("Close the loop", false, Modifier.weight(1f)) { points.add(points.first()) }
                PlanChip("Return the same way", false, Modifier.weight(1f)) { points.addAll(points.dropLast(1).reversed()) }
            }
        } else {
            if (savedNote) PlanNote("Saved. Pick it under Follow a route on the Record screen.", warn = false)
            RoutePlannerControls(planner)
            if (picked != null && planner.choices.size > 1) {
                PlanLabel("Pick a route")
                ChipRow {
                    planner.choices.forEachIndexed { i, c -> RouteChoice('A' + i, Format.km(c.distanceM), selected = i == chosen) { use(i) } }
                }
            }
            planner.summary()?.let {
                Spacer(Modifier.height(10.dp))
                PlanNote(it.first, warn = it.second)
            }
            LocationNotice()
        }
    }

    if (naming) NameDialog(
        initial = picked?.name ?: "Route ${routes.size + 1}",
        onSave = { name ->
            ExtrasStore.saveRoute(PlannedRoute(UUID.randomUUID().toString(), name, points.toList(), System.currentTimeMillis()))
            naming = false
            savedNote = true
            clear()
        },
        onDismiss = { naming = false },
    )
    if (showSaved) SavedRoutes(routes, onFollow = { TrackingManager.setRoute(it); onFollow() }, onDismiss = { showSaved = false })
}

@Composable
private fun RouteChoice(letter: Char, distance: String, selected: Boolean, onClick: () -> Unit) {
    val ink = if (selected) MColors.OnPine else MColors.Text
    Row(
        Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 88.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) MColors.Pine else MColors.Surface2)
            .semantics(mergeDescendants = true) { this.selected = selected }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row {
            Text("$letter", style = MType.Button.copy(color = ink), modifier = Modifier.alignByBaseline())
            Spacer(Modifier.width(7.dp))
            Text(distance, style = MType.Figure.copy(color = ink), maxLines = 1, modifier = Modifier.alignByBaseline())
        }
    }
}

@Composable
private fun NameDialog(initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MColors.Surface2,
        title = { Text("Name this route", style = MType.Heading) },
        text = { LabeledField("Name", name, { if (it.length <= 40) name = it }) },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim().ifEmpty { initial }) }) { Text("Save", style = MType.Button.copy(color = MColors.Accent)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", style = MType.Button.copy(color = MColors.Text)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavedRoutes(routes: List<PlannedRoute>, onFollow: (PlannedRoute) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MColors.Surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            Text("Saved routes", style = MType.Title.copy(fontSize = 26.sp, lineHeight = 32.sp), modifier = Modifier.padding(start = 8.dp, bottom = 8.dp).semantics { heading() })
            if (routes.isEmpty()) Text("No saved routes left.", style = MType.Body, modifier = Modifier.padding(8.dp))
            routes.forEachIndexed { i, r ->
                if (i > 0) HorizontalHairline()
                Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.name, style = MType.Heading.copy(fontSize = 16.5.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${Format.km(r.distanceM)} ${Format.distUnit}, ${shortDateLabel(r.createdMs)}", style = MType.Small)
                    }
                    TextLink("Follow") { onFollow(r) }
                    IconLink(MIcons.Trash, "Delete ${r.name}") { ExtrasStore.deleteRoute(r.id) }
                }
            }
        }
    }
}

// =================================================================================================
// Badges
// =================================================================================================

@Composable
fun BadgesScreen(onBack: () -> Unit, onOpenActivity: (String) -> Unit) {
    BackHandler(onBack = onBack)
    val all by ActivityStore.activities.collectAsStateWithLifecycle()
    val planDone by ExtrasStore.planCompletedMs.collectAsStateWithLifecycle()
    val restDays by ExtrasStore.restDays.collectAsStateWithLifecycle()
    val earned by produceState(initialValue = emptyMap<String, com.meridian.tracker.data.EarnedBadge>(), all, planDone, restDays) {
        value = withContext(Dispatchers.Default) { Badges.earned(all, planCompletedMs = planDone, rest = restDays).associateBy { it.def.id } }
    }
    LaunchedEffect(earned) { if (earned.isNotEmpty()) ExtrasStore.markBadgesSeen(earned.keys) }

    val newest = earned.values.sortedByDescending { it.dateMs }
    val waiting = Badges.ALL.filter { it.id !in earned }
    // Two in a row when the phone's text is large, so names keep their words whole.
    val perRow = if (LocalDensity.current.fontScale > 1.25f) 2 else 3

    Column(Modifier.fillMaxSize().background(MColors.Bg).statusBarsPadding()) {
        TopBar("Badges", onBack = onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 24.dp)) {
            Text(
                if (newest.isEmpty()) "Your first activity earns your first badge." else "${newest.size} of ${Badges.ALL.size} earned",
                style = MType.Body, modifier = Modifier.padding(horizontal = 8.dp),
            )
            if (newest.isNotEmpty()) PlanLabel("Newest")
            newest.take(NEWEST).chunked(perRow).forEach { row -> BadgeRow(perRow, row) { BadgeCell(it.def, it, Modifier.weight(1f), onOpenActivity) } }
            if (newest.size > NEWEST) PlanLabel("Earned before")
            newest.drop(NEWEST).chunked(perRow).forEach { row -> BadgeRow(perRow, row) { BadgeCell(it.def, it, Modifier.weight(1f), onOpenActivity) } }
            if (waiting.isNotEmpty()) PlanLabel("Still to earn")
            waiting.chunked(perRow).forEach { row -> BadgeRow(perRow, row) { BadgeCell(it, null, Modifier.weight(1f), onOpenActivity) } }
        }
    }
}

private const val NEWEST = 6

@Composable
private fun <T> BadgeRow(perRow: Int, items: List<T>, cell: @Composable RowScope.(T) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { cell(it) }
        repeat(perRow - items.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun BadgeCell(def: BadgeDef, earned: EarnedBadge?, modifier: Modifier, onOpenActivity: (String) -> Unit) {
    val recordId = earned?.recordId
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .then(if (recordId != null) Modifier.clickable(role = Role.Button, onClickLabel = "Open the activity") { onOpenActivity(recordId) } else Modifier.semantics(mergeDescendants = true) {})
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Medal(medalText(def.id), medalIcon(def.id), earned != null)
        Spacer(Modifier.height(6.dp))
        Text(def.title, style = MType.Body.copy(color = if (earned != null) MColors.Text else MColors.Muted, fontWeight = FontWeight.Bold, lineHeight = 19.sp), textAlign = TextAlign.Center)
        Text(earned?.let { shortDateLabel(it.dateMs) } ?: def.description, style = MType.Small.copy(fontSize = 13.sp, lineHeight = 17.sp), textAlign = TextAlign.Center)
    }
}

/** The number on a badge that's about a number: "100", "10K", "1,000". */
internal fun medalText(id: String): String? = when (id) {
    "d-5k" -> "5K"
    "d-10k" -> "10K"
    "d-half" -> "21K"
    "d-full" -> "42K"
    else -> id.takeIf { it.startsWith("count-") || it.startsWith("total-") }?.substringAfter('-')?.toIntOrNull()?.let { String.format(Locale.US, "%,d", it) }
}

private fun medalIcon(id: String): ImageVector = when {
    id.startsWith("streak") -> MIcons.Flame
    id.startsWith("climb") -> MIcons.Mountain
    id == "d-century" -> MIcons.Bike
    id == "early" -> MIcons.Sunrise
    id == "night" -> MIcons.Moon
    id == "all3" -> MIcons.Route
    id == "month100" -> MIcons.Calendar
    id == "plan" -> MIcons.Flag
    id == "first" -> MIcons.Runner
    else -> MIcons.Trophy
}
