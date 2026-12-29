package com.um.coolspot.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class ReportCategory(val label: String) {
    WALKWAY_SHADE_DAMAGED("Walkway shade damaged"),
    NO_SHADE("No shade on path"),
    FAN_BROKEN("Fan broken"),
    AIRCOND_BROKEN("Air-cond not working"),
    AIRCOND_LEAKING("Air-cond leaking"),
    ROOF_LEAK("Roof or shelter leaking"),
    HOT_ROOM("Room too hot"),
    WATER_COOLER("Broken water cooler")
}

enum class Severity(val label: String, val weight: Int) {
    LOW("Low", 1),
    MEDIUM("Medium", 2),
    HIGH("High", 4);

    companion object {
        /** A starting point the reporter can change. Water near walkways and power is treated as most urgent. */
        fun suggestedFor(category: ReportCategory): Severity = when (category) {
            ReportCategory.AIRCOND_LEAKING, ReportCategory.ROOF_LEAK, ReportCategory.WALKWAY_SHADE_DAMAGED -> HIGH
            ReportCategory.NO_SHADE -> LOW
            else -> MEDIUM
        }
    }
}

data class CampusReport(
    val id: Long,
    val category: ReportCategory,
    val placeName: String,
    val note: String,
    val timeMillis: Long,
    val resolved: Boolean,
    val severity: Severity,
    val photoPath: String?
)

/** What students confirm on the ground about a place, since OpenStreetMap doesn't record comfort. */
enum class Amenity(val label: String) {
    AIRCON("Air-conditioned"),
    SHADE("Shaded"),
    WATER("Water refill")
}

/** Saves settings and reports on the phone. A shared backend is needed before reports reach facilities staff. */
class AppStore(context: Context) {

    private val prefs = context.getSharedPreferences("coolspot", Context.MODE_PRIVATE)

    fun loadReports(): List<CampusReport> {
        val array = JSONArray(prefs.getString("reports", "[]"))
        return (0 until array.length()).mapNotNull { i ->
            val o = array.getJSONObject(i)
            val category = ReportCategory.entries.firstOrNull { it.name == o.getString("category") }
                ?: return@mapNotNull null
            CampusReport(
                o.getLong("id"), category, o.getString("place"), o.getString("note"),
                o.getLong("time"), o.getBoolean("resolved"),
                Severity.entries.firstOrNull { it.name == o.optString("severity") } ?: Severity.MEDIUM,
                o.optString("photo").takeIf { it.isNotEmpty() }
            )
        }
    }

    fun saveReports(reports: List<CampusReport>) {
        val array = JSONArray()
        reports.forEach {
            array.put(
                JSONObject().put("id", it.id).put("category", it.category.name).put("place", it.placeName)
                    .put("note", it.note).put("time", it.timeMillis).put("resolved", it.resolved)
                    .put("severity", it.severity.name).put("photo", it.photoPath.orEmpty())
            )
        }
        prefs.edit().putString("reports", array.toString()).apply()
    }

    /** Which amenities students have confirmed at each place, keyed by place name. */
    fun loadSurveys(): Map<String, Set<Amenity>> {
        val root = JSONObject(prefs.getString("surveys", "{}"))
        return root.keys().asSequence().associateWith { name ->
            val list = root.getJSONArray(name)
            (0 until list.length()).mapNotNull { i ->
                Amenity.entries.firstOrNull { it.name == list.getString(i) }
            }.toSet()
        }.filterValues { it.isNotEmpty() }
    }

    fun saveSurveys(surveys: Map<String, Set<Amenity>>) {
        val root = JSONObject()
        surveys.forEach { (name, amenities) ->
            if (amenities.isNotEmpty()) root.put(name, JSONArray(amenities.map { it.name }))
        }
        prefs.edit().putString("surveys", root.toString()).apply()
    }

    var alertsEnabled: Boolean
        get() = prefs.getBoolean("alertsEnabled", false)
        set(value) = prefs.edit().putBoolean("alertsEnabled", value).apply()

    var currentPlace: String?
        get() = prefs.getString("currentPlace", null)
        set(value) = prefs.edit().putString("currentPlace", value).apply()

    var palette: String?
        get() = prefs.getString("palette", null)
        set(value) = prefs.edit().putString("palette", value).apply()

    var themeMode: String?
        get() = prefs.getString("themeMode", null)
        set(value) = prefs.edit().putString("themeMode", value).apply()
}
