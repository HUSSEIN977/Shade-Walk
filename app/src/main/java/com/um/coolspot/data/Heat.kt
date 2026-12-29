package com.um.coolspot.data

import kotlin.math.roundToInt

/** Bands follow the US National Weather Service heat index chart. */
enum class HeatLevel(val label: String, val advice: String, val maxStretchMinutes: Int) {
    NORMAL("Comfortable", "Normal outdoor activity is fine. Keep water with you.", 15),
    CAUTION("Caution", "Long walks can be tiring. Drink water and take shaded paths.", 10),
    EXTREME_CAUTION("Extreme caution", "Heat cramps and exhaustion are possible. Break up long walks.", 6),
    DANGER("Danger", "Avoid long walks outdoors. Rest somewhere cool and drink often.", 4),
    EXTREME_DANGER("Extreme danger", "Stay indoors if you can. Heat stroke is a serious risk.", 3);

    companion object {
        fun from(heatIndexC: Double): HeatLevel = when {
            heatIndexC < 27 -> NORMAL
            heatIndexC < 32 -> CAUTION
            heatIndexC < 41 -> EXTREME_CAUTION
            heatIndexC < 54 -> DANGER
            else -> EXTREME_DANGER
        }
    }
}

/** Rothfusz regression, the formula behind the National Weather Service heat index. */
fun heatIndexC(tempC: Double, humidity: Double): Double {
    if (tempC < 26.7) return tempC
    val t = tempC * 9 / 5 + 32
    val r = humidity
    val f = -42.379 + 2.04901523 * t + 10.14333127 * r - 0.22475541 * t * r -
        0.00683783 * t * t - 0.05481717 * r * r + 0.00122874 * t * t * r +
        0.00085282 * t * r * r - 0.00000199 * t * t * r * r
    return (f - 32) * 5 / 9
}

enum class Activity(val label: String, val riskPoints: Int) {
    WALKING("Walking", 0),
    CARRYING("Carrying a heavy bag", 5),
    SPORTS("Sports or running", 15)
}

enum class RiskBand(val label: String) { LOW("Low"), MODERATE("Moderate"), HIGH("High"), VERY_HIGH("Very high") }

data class HeatRisk(val score: Int, val band: RiskBand)

/**
 * Personal heat-risk score from 0 to 100.
 *
 * DRAFT: the weights are hand-picked rules. A future model could learn them
 * from real survey or report data.
 */
fun heatRisk(heatIndex: Double, uvIndex: Double, minutesOutdoors: Int, activity: Activity): HeatRisk {
    val heat = ((heatIndex - 25) / 20 * 60).coerceIn(0.0, 60.0)
    val exposure = (minutesOutdoors / 30.0 * 20).coerceIn(0.0, 20.0)
    val sun = (uvIndex / 11 * 5).coerceIn(0.0, 5.0)
    val score = (heat + exposure + sun + activity.riskPoints).roundToInt().coerceIn(0, 100)
    val band = when {
        score < 30 -> RiskBand.LOW
        score < 55 -> RiskBand.MODERATE
        score < 75 -> RiskBand.HIGH
        else -> RiskBand.VERY_HIGH
    }
    return HeatRisk(score, band)
}
