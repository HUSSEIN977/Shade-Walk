package com.um.coolspot.data

import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Sun and heat depend on the time on campus, whatever time zone the phone is set to. */
private val CAMPUS_ZONE: ZoneId = ZoneId.of("Asia/Kuala_Lumpur")

fun campusHour(): Int = LocalTime.now(CAMPUS_ZONE).hour

enum class PlaceType(val label: String, val isRestStop: Boolean) {
    LIBRARY("Library", true),
    CAFE("Food", true),
    HALL("Hall", true),
    SHADE("Shade", true),
    FACULTY("Academic", false),
    RESIDENCE("College", false),
    SPORTS("Sports", false),
    PRAYER("Prayer", false),
    CLINIC("Health", false),
    SHOP("Shops & banks", false),
    OFFICE("Offices", false),
    OUTDOORS("Parks & museums", false),
    BUS("Bus stops", false),
    PARKING("Parking", false)
}

data class Place(val name: String, val type: PlaceType, val lat: Double, val lon: Double)

/** The main campus landmarks, shown on the map before zooming in. */
val keyPlaces = listOf(
    Place("Perpustakaan Utama", PlaceType.LIBRARY, 3.12036, 101.65406),
    Place("Perpustakaan Za'ba", PlaceType.LIBRARY, 3.11865, 101.65357),
    Place("Perpustakaan Undang-undang", PlaceType.LIBRARY, 3.11771, 101.66174),
    Place("Perpustakaan Alam Bina", PlaceType.LIBRARY, 3.11617, 101.65544),
    Place("Perpustakaan Fakulti Pendidikan", PlaceType.LIBRARY, 3.12034, 101.65236),
    Place("ZUS Coffee", PlaceType.CAFE, 3.12046, 101.65443),
    Place("Kafe Sains", PlaceType.CAFE, 3.12471, 101.65442),
    Place("Clove Cafe", PlaceType.CAFE, 3.11794, 101.65571),
    Place("Alumni Cafe", PlaceType.CAFE, 3.12328, 101.65967),
    Place("Koppiku", PlaceType.CAFE, 3.12054, 101.65623),
    Place("Dewan Tunku Canselor", PlaceType.HALL, 3.12146, 101.65656),
    Place("Dewan Kuliah 1 (DK1)", PlaceType.HALL, 3.11883, 101.65506),
    Place("Kompleks Perdanasiswa", PlaceType.HALL, 3.12042, 101.65573),
    Place("Student Mall", PlaceType.SHADE, 3.12045, 101.65637),
    Place("Anjung Sains", PlaceType.SHADE, 3.12267, 101.6539),
    Place("Gazebo Perdanasiswa", PlaceType.SHADE, 3.12081, 101.65586),
    Place("Fakulti Sains", PlaceType.FACULTY, 3.12411, 101.65381),
    Place("Fakulti Kejuruteraan", PlaceType.FACULTY, 3.11747, 101.6551),
    Place("Fakulti Alam Bina", PlaceType.FACULTY, 3.11633, 101.6552),
    Place("Fakulti Perniagaan & Ekonomi", PlaceType.FACULTY, 3.1186, 101.65275),
    Place("Fakulti Pendidikan", PlaceType.FACULTY, 3.12014, 101.65239),
    Place("Fakulti Undang-Undang", PlaceType.FACULTY, 3.11799, 101.66122),
    Place("Fakulti Bahasa & Linguistik", PlaceType.FACULTY, 3.12243, 101.65092),
    Place("Fakulti Seni Kreatif", PlaceType.FACULTY, 3.12106, 101.65695),
    Place("Fakulti Sains Komputer & Teknologi Maklumat", PlaceType.FACULTY, 3.12841, 101.65049),
    Place("Klinik Kesihatan Pelajar", PlaceType.CLINIC, 3.12182, 101.65259),
    // Added by hand from student-supplied coordinates; not yet confirmed against OpenStreetMap.
    Place("Fakulti Pergigian", PlaceType.FACULTY, 3.1230, 101.6548),
    Place("Fakulti Sains Sukan & Senaman", PlaceType.FACULTY, 3.1288, 101.6552),
    Place("Asia-Europe Institute (AEI)", PlaceType.FACULTY, 3.1238, 101.6532),
    Place("INPUMA", PlaceType.FACULTY, 3.1235, 101.6538),
    Place("Pusat Citra", PlaceType.FACULTY, 3.1225, 101.6555),
    Place("UMCCed (Wisma R&D UM)", PlaceType.FACULTY, 3.1172, 101.6708)
)

/**
 * Locations come from OpenStreetMap (© OpenStreetMap contributors).
 * OSM does not record air conditioning or shade quality, so every spot still needs a campus survey.
 */
val campusPlaces: List<Place> = keyPlaces + mappedPlaces.filter { place ->
    keyPlaces.none { it.name.equals(place.name, ignoreCase = true) || sameSpot(it, place) }
}

private fun sameSpot(a: Place, b: Place): Boolean = a.type == b.type && distanceMetres(a, b) < 30

fun placeNamed(name: String?): Place? = campusPlaces.firstOrNull { it.name == name }

fun distanceMetres(a: Place, b: Place): Double {
    val lat1 = Math.toRadians(a.lat)
    val lat2 = Math.toRadians(b.lat)
    val dLat = lat2 - lat1
    val dLon = Math.toRadians(b.lon - a.lon)
    val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
    return 2 * 6_371_000 * asin(sqrt(h))
}

fun nearestRestStops(from: Place, count: Int): List<Place> =
    campusPlaces.filter { it.type.isRestStop && it != from }
        .sortedBy { distanceMetres(from, it) }
        .take(count)
