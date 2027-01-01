package com.meridian.tracker.ui.components

import android.net.ConnectivityManager
import android.view.Gravity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.meridian.tracker.tracking.Fix
import com.meridian.tracker.tracking.TrackPoint
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import com.meridian.tracker.ui.theme.Palette
import kotlinx.coroutines.delay
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.MultiLineString
import org.maplibre.geojson.Point

/** Dark basemap built on OpenStreetMap data (CARTO Dark Matter). Free, no API key. */
internal const val DARK_STYLE_URL = "https://basemaps.cartocdn.com/gl/dark-matter-gl-style/style.json"

/** The same map in daylight colours (CARTO Voyager). It uses the same tiles, so downloaded areas work for both. */
private const val LIGHT_STYLE_URL = "https://basemaps.cartocdn.com/gl/voyager-gl-style/style.json"

private const val SRC_ROUTE = "route"
private const val SRC_START = "start"
private const val SRC_ME = "me"
private const val SRC_PLANNED = "planned"
private const val SRC_GHOST = "ghost"

enum class MapMode {
    /** Live recording: camera follows the athlete. */
    FOLLOW,
    /** Finished activity: camera frames the whole route. */
    FIT,
}

/**
 * The route on a real map. Viewed areas are cached by MapLibre, so familiar routes still
 * show offline. If the map can't load at all, it falls back to drawing the route on its own.
 */
@Composable
fun RouteMap(
    points: List<TrackPoint>,
    fix: Fix?,
    mode: MapMode,
    modifier: Modifier = Modifier,
    follow: Boolean = true,
    onUserPan: () -> Unit = {},
    controlsBottomPadding: Dp = 12.dp,
    controlsTopPadding: Dp = 12.dp,
    plannedRoute: List<Pair<Double, Double>>? = null,
    ghost: Pair<Double, Double>? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val panCallback by rememberUpdatedState(onUserPan)

    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var failed by remember { mutableStateOf(false) }
    var hasCentered by remember { mutableStateOf(false) }

    val mapView = rememberMapView(MColors.palette.bg)

    LaunchedEffect(mapView) {
        mapView.getMapAsync { m ->
            m.uiSettings.apply {
                isRotateGesturesEnabled = false
                isTiltGesturesEnabled = false
                isCompassEnabled = false
                attributionGravity = Gravity.BOTTOM or Gravity.START
                logoGravity = Gravity.BOTTOM or Gravity.START
            }
            m.addOnCameraMoveStartedListener { reason ->
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) panCallback()
            }
            map = m
        }
    }

    val style = rememberThemedStyle(mapView, map, onFailed = { failed = true }) { s, look ->
        addRouteLayers(s, look)
        failed = false
    }

    // Keep the map's logo and attribution visible above whatever panel covers the bottom.
    LaunchedEffect(map, controlsBottomPadding) {
        val m = map ?: return@LaunchedEffect
        val bottom = with(density) { controlsBottomPadding.roundToPx() }
        val side = with(density) { 12.dp.roundToPx() }
        m.uiSettings.setLogoMargins(side, 0, 0, bottom)
        m.uiSettings.setAttributionMargins(side + with(density) { 92.dp.roundToPx() }, 0, 0, bottom)
    }

    // Route line + start marker
    LaunchedEffect(style, points) {
        val s = style ?: return@LaunchedEffect
        s.getSourceAs<GeoJsonSource>(SRC_ROUTE)?.setGeoJson(routeFeatures(points))
        val first = points.firstOrNull()
        s.getSourceAs<GeoJsonSource>(SRC_START)?.setGeoJson(
            FeatureCollection.fromFeatures(
                if (first != null) listOf(Feature.fromGeometry(Point.fromLngLat(first.lon, first.lat))) else emptyList()
            )
        )
    }

    // Planned route (dashed) and the ghost runner
    LaunchedEffect(style, plannedRoute) {
        val s = style ?: return@LaunchedEffect
        val line = plannedRoute?.takeIf { it.size >= 2 }?.let { pts ->
            listOf(Feature.fromGeometry(LineString.fromLngLats(pts.map { Point.fromLngLat(it.second, it.first) })))
        } ?: emptyList()
        s.getSourceAs<GeoJsonSource>(SRC_PLANNED)?.setGeoJson(FeatureCollection.fromFeatures(line))
        s.setEndpoints(plannedRoute)
    }
    LaunchedEffect(style, ghost) {
        val s = style ?: return@LaunchedEffect
        val features = ghost?.let { listOf(Feature.fromGeometry(Point.fromLngLat(it.second, it.first))) } ?: emptyList()
        s.getSourceAs<GeoJsonSource>(SRC_GHOST)?.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    // "You are here" dot (live only)
    LaunchedEffect(style, fix, mode) {
        val s = style ?: return@LaunchedEffect
        val features = if (mode == MapMode.FOLLOW && fix != null) {
            listOf(Feature.fromGeometry(Point.fromLngLat(fix.lon, fix.lat)))
        } else {
            emptyList()
        }
        s.getSourceAs<GeoJsonSource>(SRC_ME)?.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    // Camera
    LaunchedEffect(map, fix, follow, mode, controlsTopPadding, controlsBottomPadding) {
        val m = map ?: return@LaunchedEffect
        if (mode != MapMode.FOLLOW || !follow || fix == null) return@LaunchedEffect
        // Centre you in the part of the map that isn't covered by panels.
        val camera = CameraPosition.Builder()
            .target(LatLng(fix.lat, fix.lon))
            .zoom(if (hasCentered) m.cameraPosition.zoom else 16.0)
            .padding(0.0, with(density) { controlsTopPadding.toPx() }.toDouble(), 0.0, with(density) { controlsBottomPadding.toPx() }.toDouble())
            .build()
        if (!hasCentered) {
            m.moveCamera(CameraUpdateFactory.newCameraPosition(camera))
            hasCentered = true
        } else {
            m.animateCamera(CameraUpdateFactory.newCameraPosition(camera), 700)
        }
    }

    LaunchedEffect(map, points, mode) {
        val m = map ?: return@LaunchedEffect
        if (mode != MapMode.FIT || points.isEmpty()) return@LaunchedEffect
        val distinct = points.map { LatLng(it.lat, it.lon) }.distinct()
        if (distinct.size < 2) {
            m.moveCamera(CameraUpdateFactory.newLatLngZoom(distinct.first(), 15.0))
        } else {
            val bounds = LatLngBounds.Builder().includes(distinct).build()
            val pad = with(density) { 56.dp.roundToPx() }
            m.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, pad, pad, pad, pad + with(density) { controlsBottomPadding.roundToPx() }))
        }
    }

    Box(modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        if (failed) {
            Box(Modifier.fillMaxSize().background(MColors.Bg)) {
                RouteCanvas(
                    points = points,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = controlsTopPadding, bottom = controlsBottomPadding),
                )
                Text(
                    "Offline, map unavailable",
                    style = MType.Small,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 16.dp, bottom = controlsBottomPadding + 8.dp)
                        .clip(CircleShape)
                        .background(MColors.Bg.copy(alpha = 0.8f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/**
 * Loads the basemap for the current theme into [map], with [onStyle] adding our own layers each
 * time. Null while it loads. Without a connection the light map may not be on the phone while the
 * dark one (the one downloaded areas are saved with) is, so that is tried before [onFailed].
 */
@Composable
internal fun rememberThemedStyle(mapView: MapView, map: MapLibreMap?, onFailed: () -> Unit = {}, onStyle: (Style, Palette) -> Unit): Style? {
    val context = LocalContext.current
    var style by remember { mutableStateOf<Style?>(null) }
    var darkInstead by remember { mutableStateOf(false) }
    val look = if (darkInstead) MColors.Dark else MColors.palette
    val currentLook by rememberUpdatedState(look)
    val giveUp = { if (currentLook.dark) onFailed() else darkInstead = true }

    LaunchedEffect(mapView) { mapView.addOnDidFailLoadingMapListener { giveUp() } }
    LaunchedEffect(map, look) {
        val m = map ?: return@LaunchedEffect
        style = null // the old style's sources are gone as soon as a new one loads
        m.uiSettings.setAttributionTintColor(look.muted.toArgb())
        m.setStyle(Style.Builder().fromUri(if (look.dark) DARK_STYLE_URL else LIGHT_STYLE_URL)) { s ->
            onStyle(s, look)
            style = s
        }
        // With no connection MapLibre waits quietly instead of failing, so move on without it.
        val network = context.getSystemService(ConnectivityManager::class.java)
        do delay(1500) while (style == null && network?.activeNetwork != null)
        if (style == null) giveUp()
    }
    return style
}

/** A MapView wired to the screen's lifecycle. Shared by every map in the app. */
@Composable
fun rememberMapView(loadColor: Color = MColors.Dark.bg): MapView {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView = remember {
        val options = MapLibreMapOptions.createFromAttributes(context, null)
            .textureMode(true) // fades smoothly with the rest of the UI
            .foregroundLoadColor(loadColor.toArgb()) // no flash while tiles load
        MapView(context, options).apply { onCreate(null) }
    }
    DisposableEffect(lifecycle, mapView) {
        var started = false
        var resumed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> { mapView.onStart(); started = true }
                Lifecycle.Event.ON_RESUME -> { mapView.onResume(); resumed = true }
                Lifecycle.Event.ON_PAUSE -> { mapView.onPause(); resumed = false }
                Lifecycle.Event.ON_STOP -> { mapView.onStop(); started = false }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (resumed) mapView.onPause()
            if (started) mapView.onStop()
            mapView.onDestroy()
        }
    }
    return mapView
}

private fun addRouteLayers(style: Style, look: Palette) {
    val accent = look.route.toArgb()
    val bg = (if (look.dark) look.bg else look.surface).toArgb()
    val ink = look.text.toArgb()

    style.addSource(GeoJsonSource(SRC_ROUTE))
    style.addSource(GeoJsonSource(SRC_START))
    style.addSource(GeoJsonSource(SRC_ME))
    style.addSource(GeoJsonSource(SRC_PLANNED))
    style.addSource(GeoJsonSource(SRC_GHOST))
    style.addEndpointLayers(look)

    style.addLayer(
        LineLayer("planned-line", SRC_PLANNED).withProperties(
            PropertyFactory.lineColor(ink),
            PropertyFactory.lineOpacity(0.55f),
            PropertyFactory.lineWidth(4f),
            PropertyFactory.lineDasharray(arrayOf(1.2f, 1.4f)),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        )
    )

    style.addLayer(
        LineLayer("route-casing", SRC_ROUTE).withProperties(
            PropertyFactory.lineColor(bg),
            PropertyFactory.lineWidth(9f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        )
    )
    style.addLayer(
        LineLayer("route-line", SRC_ROUTE).withProperties(
            PropertyFactory.lineColor(accent),
            PropertyFactory.lineWidth(5f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        )
    )
    style.addLayer(
        CircleLayer("start-dot", SRC_START).withProperties(
            PropertyFactory.circleRadius(6f),
            PropertyFactory.circleColor(look.sun.toArgb()),
            PropertyFactory.circleStrokeColor(ink),
            PropertyFactory.circleStrokeWidth(3f),
        )
    )
    style.addLayer(
        CircleLayer("ghost-dot", SRC_GHOST).withProperties(
            PropertyFactory.circleRadius(8f),
            PropertyFactory.circleColor(ink),
            PropertyFactory.circleOpacity(0.75f),
            PropertyFactory.circleStrokeColor(bg),
            PropertyFactory.circleStrokeWidth(3f),
        )
    )
    style.addLayer(
        CircleLayer("me-halo", SRC_ME).withProperties(
            PropertyFactory.circleRadius(18f),
            PropertyFactory.circleColor(accent),
            PropertyFactory.circleOpacity(0.22f),
        )
    )
    style.addLayer(
        CircleLayer("me-dot", SRC_ME).withProperties(
            PropertyFactory.circleRadius(7f),
            PropertyFactory.circleColor(accent),
            PropertyFactory.circleStrokeColor(bg),
            PropertyFactory.circleStrokeWidth(3f),
        )
    )
}

private fun routeFeatures(points: List<TrackPoint>): FeatureCollection {
    val lines = points
        .groupBy { it.segment }
        .values
        .filter { it.size >= 2 }
        .map { seg -> seg.map { Point.fromLngLat(it.lon, it.lat) } }
    if (lines.isEmpty()) return FeatureCollection.fromFeatures(emptyList<Feature>())
    return FeatureCollection.fromFeatures(listOf(Feature.fromGeometry(MultiLineString.fromLngLats(lines))))
}

private const val SRC_ENDPOINTS = "route-endpoints"
private const val KIND = "kind"

/** Where a planned route starts (sun) and finishes (ember). A loop ends where it starts, so it gets one marker. */
internal fun Style.addEndpointLayers(look: Palette) {
    addSource(GeoJsonSource(SRC_ENDPOINTS))
    addLayer(
        CircleLayer("endpoint-dot", SRC_ENDPOINTS).withProperties(
            PropertyFactory.circleRadius(7.5f),
            PropertyFactory.circleColor(
                Expression.match(
                    Expression.get(KIND),
                    Expression.color(look.sun.toArgb()),
                    Expression.stop("finish", Expression.color(look.route.toArgb())),
                )
            ),
            PropertyFactory.circleStrokeColor(look.text.toArgb()),
            PropertyFactory.circleStrokeWidth(3f),
        )
    )
}

/** Marks the first and last point of [route]; clears the markers when there is no route. */
internal fun Style.setEndpoints(route: List<Pair<Double, Double>>?) {
    val src = getSourceAs<GeoJsonSource>(SRC_ENDPOINTS) ?: return
    if (route == null || route.size < 2) {
        src.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        return
    }
    val a = route.first()
    val b = route.last()
    // Within ~30 m the two ends are the same place.
    val same = kotlin.math.abs(a.first - b.first) < 0.0003 && kotlin.math.abs(a.second - b.second) < 0.0003
    fun pt(p: Pair<Double, Double>, kind: String) =
        Feature.fromGeometry(Point.fromLngLat(p.second, p.first)).also { it.addStringProperty(KIND, kind) }
    src.setGeoJson(
        FeatureCollection.fromFeatures(
            if (same) listOf(pt(a, "start")) else listOf(pt(b, "finish"), pt(a, "start"))
        )
    )
}
