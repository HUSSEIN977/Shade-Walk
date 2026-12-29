package com.um.coolspot.data

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/**
 * Predicts how much hotter or cooler a spot feels than the campus-wide weather reading, from how
 * shaded it is and the time of day. Used to bias cool routes towards cover and to tint the map.
 *
 * Coefficients are a LINEAR REGRESSION fitted offline by tools/build_microclimate.py on synthetic
 * calibration data (R^2 = 0.95 there). They are calibration priors, not field measurements;
 * re-run that script on real thermometer or sensor data to replace them without touching this file's
 * shape. Everything here runs on the phone with no network.
 */
object Microclimate {

    // delta_C = INTERCEPT + W_OPENNESS*openness + W_SOLAR*solar + W_OPEN_SOLAR*openness*solar + W_UV*uvNorm
    private const val INTERCEPT = 0.01230
    private const val W_OPENNESS = -0.81271
    private const val W_SOLAR = -2.83673
    private const val W_OPEN_SOLAR = 10.98620
    private const val W_UV = 0.25350

    /** How shaded each walkway surface is, 0 = open to the sky, 1 = fully under cover. */
    fun shadeFactor(kind: WalkKind): Double = when (kind) {
        WalkKind.COVERED -> 0.90
        WalkKind.PATH -> 0.25
        WalkKind.STEPS -> 0.20
        WalkKind.ROAD -> 0.08
    }

    /** Daytime solar-load factor in [0, 1]: 0 before dawn and after dusk, peak near 13:00. */
    fun solarLoad(hour: Int): Double = max(0.0, sin(PI * (hour - 6.0) / 12.0))

    /** Predicted local temperature offset in degrees C above (or below) the campus-wide reading. */
    fun deltaC(shade: Double, hour: Int, uvIndex: Double): Double {
        val openness = 1.0 - shade
        val solar = solarLoad(hour)
        return INTERCEPT + W_OPENNESS * openness + W_SOLAR * solar +
            W_OPEN_SOLAR * openness * solar + W_UV * (uvIndex / 11.0)
    }

    /** How many degrees hotter this surface is than being under cover right now (never negative). */
    fun extraHeatC(kind: WalkKind, hour: Int, uvIndex: Double): Double =
        max(0.0, deltaC(shadeFactor(kind), hour, uvIndex) - deltaC(shadeFactor(WalkKind.COVERED), hour, uvIndex))
}
