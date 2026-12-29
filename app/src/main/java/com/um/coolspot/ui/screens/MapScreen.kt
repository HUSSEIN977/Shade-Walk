package com.um.coolspot.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Rect
import android.graphics.drawable.Drawable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.um.coolspot.R
import com.um.coolspot.data.Amenity
import com.um.coolspot.data.CoolRoute
import com.um.coolspot.data.Place
import com.um.coolspot.data.PlaceType
import com.um.coolspot.data.WalkKind
import com.um.coolspot.data.WalkNetwork
import com.um.coolspot.data.WalkStep
import com.um.coolspot.data.campusPlaces
import com.um.coolspot.data.keyPlaces
import com.um.coolspot.ui.AppViewModel
import kotlinx.coroutines.delay
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import java.io.File

/** Plain colour inversion turns the map purple, so grey it first, then invert and darken it. */
private val NightMapFilter = ColorMatrixColorFilter(
    ColorMatrix(
        floatArrayOf(
            -0.2f, -0.45f, -0.05f, 0f, 205f,
            -0.2f, -0.45f, -0.05f, 0f, 210f,
            -0.2f, -0.45f, -0.05f, 0f, 215f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

private fun pinColor(type: PlaceType): Int = when (type) {
    PlaceType.LIBRARY -> 0xFF0B6470.toInt()
    PlaceType.CAFE -> 0xFFB0620C.toInt()
    PlaceType.HALL -> 0xFF5B4B9E.toInt()
    PlaceType.SHADE -> 0xFF2E8B3D.toInt()
    PlaceType.FACULTY -> 0xFF5A6B70.toInt()
    PlaceType.CLINIC -> 0xFFB01C1C.toInt()
    PlaceType.RESIDENCE -> 0xFF8A3B7A.toInt()
    PlaceType.SPORTS -> 0xFF1F7FBF.toInt()
    PlaceType.PRAYER -> 0xFF3F8F7F.toInt()
    PlaceType.SHOP -> 0xFFC2410C.toInt()
    PlaceType.OFFICE -> 0xFF44505A.toInt()
    PlaceType.OUTDOORS -> 0xFF6A9A1F.toInt()
    PlaceType.BUS -> 0xFF2B4FB0.toInt()
    PlaceType.PARKING -> 0xFF7A7A7A.toInt()
}

/** Zoom level where every place gets a pin. Further out, only landmarks are shown to keep the map readable. */
private const val ALL_PINS_ZOOM = 17.5

private fun onCampus(point: GeoPoint): Boolean =
    point.latitude in 3.108..3.136 && point.longitude in 101.640..101.668

@Composable
fun MapScreen(vm: AppViewModel, onRouteTo: (Place) -> Unit) {
    var filter by remember { mutableStateOf<PlaceType?>(null) }
    var selected by remember { mutableStateOf<Place?>(null) }
    var focus by remember { mutableStateOf<Place?>(null) }
    var query by remember { mutableStateOf("") }
    var showWalkways by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(message) {
        if (message != null) {
            delay(5_000)
            message = null
        }
    }

    var zoomedIn by remember { mutableStateOf(false) }
    val places = when {
        filter != null -> campusPlaces.filter { it.type == filter }
        zoomedIn -> campusPlaces
        else -> campusPlaces.filter { it in keyPlaces || it.type == PlaceType.RESIDENCE }
    }
    val matches = if (query.isBlank()) emptyList() else {
        campusPlaces.filter { it.name.contains(query.trim(), ignoreCase = true) }.take(6)
    }
    val chipColors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surface)
    val openPathColor = vm.openPathColor()

    Box(Modifier.fillMaxSize()) {
        CampusMap(
            places = places,
            network = vm.network.takeIf { showWalkways },
            openColor = openPathColor,
            route = vm.activeRoute,
            focus = focus,
            onSelect = { selected = it; focusManager.clearFocus() },
            onLocated = { point ->
                if (onCampus(point)) {
                    vm.updateCurrentLocation(point.latitude, point.longitude)
                    message = "You're near ${vm.currentPlace.name}"
                } else {
                    message = "You're outside the UM campus"
                }
            },
            onMessage = { message = it },
            onZoomedInChange = { zoomedIn = it },
            modifier = Modifier.fillMaxSize()
        )

        Column(Modifier.align(Alignment.TopStart).padding(12.dp)) {
            Surface(shape = MaterialTheme.shapes.medium, shadowElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search UM places") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = ""; focusManager.clearFocus() }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (matches.isNotEmpty()) {
                AppCard(Modifier.padding(top = 6.dp)) {
                    matches.forEach { place ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = place
                                    focus = place
                                    query = ""
                                    focusManager.clearFocus()
                                }
                                .padding(vertical = 8.dp)
                        ) {
                            Text(place.name, style = MaterialTheme.typography.bodyLarge)
                            MutedText(place.type.label)
                        }
                    }
                }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = showWalkways, onClick = { showWalkways = !showWalkways },
                    label = { Text("Walkways") }, colors = chipColors
                )
                FilterChip(
                    selected = filter == null, onClick = { filter = null },
                    label = { Text("All") }, colors = chipColors
                )
                PlaceType.entries.forEach { type ->
                    FilterChip(
                        selected = filter == type, onClick = { filter = type },
                        label = { Text(type.label) }, colors = chipColors
                    )
                }
            }
        }

        Column(Modifier.align(Alignment.BottomCenter).padding(12.dp)) {
            if (showWalkways) {
                Surface(shape = MaterialTheme.shapes.small, shadowElevation = 2.dp) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LegendLine(Color(COVERED_WALKWAY_COLOR))
                        MutedText("Covered")
                        LegendLine(Color(openPathColor))
                        MutedText("Open path")
                        if (filter == null && !zoomedIn) MutedText("· Zoom in for all places")
                    }
                }
            }
            message?.let { text ->
                AppCard(Modifier.padding(top = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = { message = null }) { Text("OK") }
                    }
                }
            }
            vm.activeRoute?.let { route ->
                AppCard(Modifier.padding(top = 6.dp)) {
                    Text(
                        "To ${route.to.name}: ${route.totalMinutes} min, ${route.coveredPercent}% covered",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    TextButton(onClick = vm::clearRoute) { Text("Clear route") }
                }
            }
            selected?.let { place ->
                val amenities = vm.amenitiesAt(place)
                AppCard(Modifier.padding(top = 6.dp)) {
                    Text(place.name, style = MaterialTheme.typography.titleMedium)
                    MutedText(
                        "${place.type.label} · " +
                            (vm.walkMinutes(vm.currentPlace, place)?.let { "$it min walk from ${vm.currentPlace.name} · " }
                                ?: "") +
                            if (amenities.isEmpty()) "Tap to mark what's here" else "Confirmed by students"
                    )
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Amenity.entries.forEach { amenity ->
                            FilterChip(
                                selected = amenity in amenities,
                                onClick = { vm.toggleAmenity(place, amenity) },
                                label = { Text(amenity.label) }
                            )
                        }
                    }
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { onRouteTo(place) }) { Text("Route here") }
                        TextButton(onClick = { selected = null }) { Text("Close") }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendLine(color: Color) {
    Canvas(Modifier.size(width = 22.dp, height = 8.dp)) {
        drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 8f)
    }
}

/** Adds one line per covered or uncovered run, so the route shows where the shelter is. */
private fun routeLines(view: MapView, steps: List<WalkStep>): List<Polyline> {
    val lines = mutableListOf<Polyline>()
    var index = 0
    while (index < steps.size) {
        val covered = steps[index].kind == WalkKind.COVERED
        val points = mutableListOf(GeoPoint(steps[index].fromLat, steps[index].fromLon))
        while (index < steps.size && (steps[index].kind == WalkKind.COVERED) == covered) {
            points += GeoPoint(steps[index].toLat, steps[index].toLon)
            index++
        }
        lines += Polyline(view).apply {
            setPoints(points)
            outlinePaint.color = if (covered) COVERED_WALKWAY_COLOR else OPEN_PATH_COLOR
            outlinePaint.strokeWidth = 16f
        }
    }
    return lines
}

@Composable
private fun CampusMap(
    places: List<Place>,
    network: WalkNetwork?,
    openColor: Int,
    route: CoolRoute?,
    focus: Place?,
    onSelect: (Place) -> Unit,
    onLocated: (GeoPoint) -> Unit,
    onMessage: (String) -> Unit,
    onZoomedInChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val map = remember {
        Configuration.getInstance().apply {
            userAgentValue = "Shadewalk-UM-student-project"
            osmdroidBasePath = context.cacheDir
            osmdroidTileCache = File(context.cacheDir, "tiles")
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            setTilesScaledToDpi(true)
            // The map draws past its own edges unless it is clipped.
            addOnLayoutChangeListener { view, left, top, right, bottom, _, _, _, _ ->
                view.clipBounds = Rect(0, 0, right - left, bottom - top)
            }
            // We draw our own zoom buttons next to the location button, so hide the built-in ones.
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(16.5)
            controller.setCenter(GeoPoint(3.1205, 101.6545))
            minZoomLevel = 14.0
            maxZoomLevel = 19.0
        }
    }
    val locationOverlay = remember { MyLocationNewOverlay(GpsMyLocationProvider(context), map) }
    val currentOnSelect by rememberUpdatedState(onSelect)
    val markers = remember { HashMap<Place, Marker>() }
    val pinIcons = remember { HashMap<PlaceType, Drawable?>() }

    fun markerFor(place: Place): Marker = markers.getOrPut(place) {
        Marker(map).apply {
            position = GeoPoint(place.lat, place.lon)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            icon = pinIcons.getOrPut(place.type) {
                ContextCompat.getDrawable(context, R.drawable.ic_pin)?.mutate()?.apply {
                    setTint(pinColor(place.type))
                }
            }
            setOnMarkerClickListener { _, _ -> currentOnSelect(place); true }
        }
    }

    DisposableEffect(map) {
        val listener = object : MapListener {
            override fun onScroll(event: ScrollEvent?) = false
            override fun onZoom(event: ZoomEvent?): Boolean {
                onZoomedInChange(map.zoomLevelDouble >= ALL_PINS_ZOOM)
                return false
            }
        }
        map.addMapListener(listener)
        onDispose { map.removeMapListener(listener) }
    }
    val walkwayOverlay = remember(network, openColor) { network?.let { WalkwayOverlay(it, openColor) } }

    fun locate() {
        locationOverlay.enableMyLocation()
        onMessage("Finding your location…")
        locationOverlay.runOnFirstFix {
            val point = locationOverlay.myLocation ?: return@runOnFirstFix
            map.post {
                if (onCampus(point)) map.controller.animateTo(point, 18.0, 800L)
                onLocated(point)
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) locate() else onMessage("Allow location access to see where you are")
    }

    LaunchedEffect(focus) {
        focus?.let { map.controller.animateTo(GeoPoint(it.lat, it.lon), 18.0, 800L) }
    }

    LaunchedEffect(route) {
        val steps = route?.steps ?: return@LaunchedEffect
        val box = BoundingBox.fromGeoPoints(steps.map { GeoPoint(it.toLat, it.toLon) })
        // Waits for layout, then leaves room for the cards along the bottom.
        map.post { map.zoomToBoundingBox(box.increaseByScale(1.8f), true, 80) }
    }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> map.onResume()
                Lifecycle.Event.ON_PAUSE -> {
                    locationOverlay.disableMyLocation()
                    map.onPause()
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            locationOverlay.disableMyLocation()
            map.onDetach()
        }
    }

    Box(modifier) {
        AndroidView(
            factory = { map },
            modifier = Modifier.fillMaxSize(),
            update = { view ->
                view.overlayManager.tilesOverlay.setColorFilter(if (dark) NightMapFilter else null)
                view.overlays.clear()
                view.overlays.add(
                    CopyrightOverlay(context).apply {
                        setTextColor(if (dark) AndroidColor.WHITE else AndroidColor.BLACK)
                    }
                )
                // While a route is up, hide the whole walkway network so only the route stands out.
                if (route == null) walkwayOverlay?.let(view.overlays::add)
                route?.let { view.overlays.addAll(routeLines(view, it.steps)) }
                places.forEach { view.overlays.add(markerFor(it)) }
                view.overlays.add(locationOverlay)
                view.invalidate()
            }
        )
        Column(
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SmallFloatingActionButton(onClick = { map.controller.zoomIn() }) {
                Icon(Icons.Default.Add, contentDescription = "Zoom in")
            }
            SmallFloatingActionButton(onClick = { map.controller.zoomOut() }) {
                Icon(Icons.Default.Remove, contentDescription = "Zoom out")
            }
            FloatingActionButton(
                onClick = {
                    val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                    if (allowed == PackageManager.PERMISSION_GRANTED) {
                        locate()
                    } else {
                        permission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                }
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "Show my location")
            }
        }
    }
}
