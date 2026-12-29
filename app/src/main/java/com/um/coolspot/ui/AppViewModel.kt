package com.um.coolspot.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.um.coolspot.data.Activity
import com.um.coolspot.data.Amenity
import com.um.coolspot.data.AppStore
import com.um.coolspot.data.HeatAlerts
import com.um.coolspot.data.CampusReport
import com.um.coolspot.data.CoolRoute
import com.um.coolspot.data.HeatLevel
import com.um.coolspot.data.HeatReport
import com.um.coolspot.data.HeatRisk
import com.um.coolspot.data.IssueClassifier
import com.um.coolspot.data.Microclimate
import com.um.coolspot.data.PhotoSuggestion
import com.um.coolspot.data.ReportTextClassifier
import com.um.coolspot.data.TextSuggestion
import com.um.coolspot.data.Place
import com.um.coolspot.data.ReportCategory
import com.um.coolspot.data.ReportPhotos
import com.um.coolspot.data.RoutePlanner
import com.um.coolspot.data.Severity
import com.um.coolspot.data.WalkKind
import com.um.coolspot.data.WalkNetwork
import com.um.coolspot.data.WeatherRepository
import com.um.coolspot.data.campusHour
import com.um.coolspot.data.campusPlaces
import com.um.coolspot.data.heatRisk
import com.um.coolspot.data.isRainy
import com.um.coolspot.data.metresBetween
import com.um.coolspot.data.placeNamed
import com.um.coolspot.ui.theme.AppPalette
import com.um.coolspot.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.ceil

sealed interface WeatherState {
    data object Loading : WeatherState
    data class Ready(val report: HeatReport) : WeatherState
    data class Error(val message: String) : WeatherState
}

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val store = AppStore(application)
    private val weatherRepository = WeatherRepository()
    private val classifier = IssueClassifier(application)
    private val textClassifier by lazy {
        ReportTextClassifier(application.assets.open("report_model.json").bufferedReader().use { it.readText() })
    }

    var weather by mutableStateOf<WeatherState>(WeatherState.Loading)
        private set
    var currentPlace by mutableStateOf(placeNamed(store.currentPlace) ?: campusPlaces.first())
        private set
    var palette by mutableStateOf(
        AppPalette.entries.firstOrNull { it.name == store.palette } ?: AppPalette.TROPIKA
    )
        private set
    var themeMode by mutableStateOf(
        ThemeMode.entries.firstOrNull { it.name == store.themeMode } ?: ThemeMode.SYSTEM
    )
        private set
    var activeRoute by mutableStateOf<CoolRoute?>(null)
        private set
    var network by mutableStateOf<WalkNetwork?>(null)
        private set
    var draftPhoto by mutableStateOf<String?>(null)
        private set
    var suggestion by mutableStateOf<PhotoSuggestion?>(null)
        private set
    var analysingPhoto by mutableStateOf(false)
        private set
    var photoError by mutableStateOf<String?>(null)
        private set
    var minutesOutdoors by mutableStateOf(15)
    var activity by mutableStateOf(Activity.WALKING)
    var alertsEnabled by mutableStateOf(store.alertsEnabled)
        private set

    val reports = mutableStateListOf<CampusReport>().apply { addAll(store.loadReports()) }
    val surveys = mutableStateMapOf<String, Set<Amenity>>().apply { putAll(store.loadSurveys()) }
    private val walkTimes = HashMap<Pair<Place, Place>, Int>()

    init {
        refresh()
        viewModelScope.launch {
            network = withContext(Dispatchers.Default) { WalkNetwork.load(application) }
        }
    }

    fun refresh() {
        weather = WeatherState.Loading
        viewModelScope.launch {
            weather = try {
                WeatherState.Ready(weatherRepository.fetch())
            } catch (e: IOException) {
                WeatherState.Error("Check your internet connection and try again.")
            } catch (e: Exception) {
                WeatherState.Error("The weather service isn't responding right now.")
            }
        }
    }

    val heatLevel: HeatLevel?
        get() = (weather as? WeatherState.Ready)?.let { HeatLevel.from(it.report.current.heatIndex) }

    fun risk(): HeatRisk? {
        val current = (weather as? WeatherState.Ready)?.report?.current ?: return null
        return heatRisk(current.heatIndex, current.uvIndex, minutesOutdoors, activity)
    }

    fun updateCurrentPlace(place: Place) {
        currentPlace = place
        store.currentPlace = place.name
    }

    /** Walking time along real paths, kept so repeated screens don't redo the search. */
    fun walkMinutes(from: Place, to: Place): Int? {
        val walks = network ?: return null
        return walkTimes.getOrPut(from to to) {
            val metres = walks.route(from, to, 1.0).sumOf { it.metres }
            ceil(metres / 80).toInt().coerceAtLeast(1)
        }
    }

    /** Open reports of broken or missing shade, so the route can steer around them. */
    private fun shadeOutages(): List<Place> = reports
        .filter {
            !it.resolved &&
                (it.category == ReportCategory.WALKWAY_SHADE_DAMAGED || it.category == ReportCategory.NO_SHADE)
        }
        .mapNotNull { placeNamed(it.placeName) }
        .distinct()

    private val currentUv: Double
        get() = (weather as? WeatherState.Ready)?.report?.current?.uvIndex ?: 0.0

    private val isRaining: Boolean
        get() = (weather as? WeatherState.Ready)?.report?.current?.let { isRainy(it.weatherCode) } ?: false

    fun planRoute(from: Place, to: Place) {
        val walks = network ?: return
        activeRoute = RoutePlanner.plan(
            walks, from, to,
            heatLevel ?: HeatLevel.CAUTION,
            hour = campusHour(),
            uvIndex = currentUv,
            shadeOutages = shadeOutages(),
            raining = isRaining
        )
    }

    /** Colour for open walkways on the map, warming up with the heat the microclimate model predicts now. */
    fun openPathColor(): Int {
        val delta = Microclimate.deltaC(Microclimate.shadeFactor(WalkKind.PATH), campusHour(), currentUv)
        val heat = (delta / 7.0).toFloat().coerceIn(0f, 1f)
        return ColorUtils.blendARGB(0xFFE8A33A.toInt(), 0xFFD5342A.toInt(), heat)
    }

    /** Uses GPS to pick the mapped place closest to the user. */
    fun updateCurrentLocation(lat: Double, lon: Double) {
        campusPlaces.minByOrNull { metresBetween(lat, lon, it.lat, it.lon) }?.let(::updateCurrentPlace)
    }

    fun clearRoute() {
        activeRoute = null
    }

    /** Amenities students have confirmed at a place (air-con, shade, water). */
    fun amenitiesAt(place: Place): Set<Amenity> = surveys[place.name].orEmpty()

    fun toggleAmenity(place: Place, amenity: Amenity) {
        val next = amenitiesAt(place).let { if (amenity in it) it - amenity else it + amenity }
        if (next.isEmpty()) surveys.remove(place.name) else surveys[place.name] = next
        store.saveSurveys(surveys)
    }

    /** Water-refill places students have marked that sit close to the planned route. */
    fun waterStopsAlong(route: CoolRoute): List<Place> {
        val watered = campusPlaces.filter { Amenity.WATER in amenitiesAt(it) && it != route.from && it != route.to }
        return watered.filter { place ->
            route.steps.any {
                metresBetween((it.fromLat + it.toLat) / 2, (it.fromLon + it.toLon) / 2, place.lat, place.lon) <= 70.0
            }
        }
    }

    /** Saves the photo, then asks the on-device model what it shows. */
    fun attachPhoto(source: Uri) {
        discardDraftPhoto()
        analysingPhoto = true
        photoError = null
        viewModelScope.launch {
            try {
                val (file, bitmap) = withContext(Dispatchers.IO) { ReportPhotos.save(getApplication(), source) }
                draftPhoto = file.path
                suggestion = withContext(Dispatchers.Default) { classifier.analyse(bitmap) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                photoError = "Couldn't read that photo. You can still choose a problem yourself."
            } finally {
                analysingPhoto = false
            }
        }
    }

    fun discardDraftPhoto() {
        draftPhoto?.let { File(it).delete() }
        draftPhoto = null
        suggestion = null
        photoError = null
    }

    /** Suggests a problem type from what the student typed. Null when there is too little text. */
    suspend fun suggestFromText(text: String): TextSuggestion? =
        withContext(Dispatchers.Default) { textClassifier.analyse(text) }

    fun addReport(category: ReportCategory, place: Place, note: String, severity: Severity) {
        val now = System.currentTimeMillis()
        reports.add(0, CampusReport(now, category, place.name, note.trim(), now, false, severity, draftPhoto))
        store.saveReports(reports)
        draftPhoto = null
        suggestion = null
    }

    fun toggleResolved(report: CampusReport) {
        val index = reports.indexOf(report)
        if (index >= 0) {
            reports[index] = report.copy(resolved = !report.resolved)
            store.saveReports(reports)
        }
    }

    fun deleteReport(report: CampusReport) {
        reports.remove(report)
        report.photoPath?.let { File(it).delete() }
        store.saveReports(reports)
    }

    fun clearReports() {
        reports.forEach { report -> report.photoPath?.let { File(it).delete() } }
        reports.clear()
        store.saveReports(reports)
    }

    fun updatePalette(value: AppPalette) {
        palette = value
        store.palette = value.name
    }

    fun updateThemeMode(mode: ThemeMode) {
        themeMode = mode
        store.themeMode = mode.name
    }

    /** Turns the background heat-warning checks on or off. */
    fun updateAlerts(enabled: Boolean) {
        alertsEnabled = enabled
        store.alertsEnabled = enabled
        HeatAlerts.setEnabled(getApplication(), enabled)
    }
}
