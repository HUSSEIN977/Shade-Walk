package com.um.coolspot.data

import kotlin.math.ceil

private const val WALK_METRES_PER_MINUTE = 80.0

private fun minutes(metres: Double): Int = ceil(metres / WALK_METRES_PER_MINUTE).toInt()

/** A covered stretch this long counts as a break from the sun. */
private const val RELIEF_METRES = 40.0

/** A rest stop must be this close to the route to be worth suggesting. */
private const val MAX_STOP_DETOUR_METRES = 150.0

data class RestStop(val place: Place, val afterMinutes: Int)

/** Extra cost of each uncovered metre while it rains, so covered walkways win even after dark. */
private const val RAIN_COST = 1.5

/** How harsh the sun is right now, shown on the route so the advice reads for the time of day. */
enum class SunIntensity(val label: String) {
    OVERNIGHT("after dark"),
    MILD("gentle sun"),
    STRONG("strong sun"),
    HARSH("harsh midday sun");

    companion object {
        /** Equatorial Kuala Lumpur: the sun bites hardest late morning to mid-afternoon. */
        fun forHour(hour: Int): SunIntensity = when (hour) {
            in 11..15 -> HARSH
            in 9..17 -> STRONG
            in 7..18 -> MILD
            else -> OVERNIGHT
        }
    }
}

data class CoolRoute(
    val from: Place,
    val to: Place,
    val steps: List<WalkStep>,
    val restStops: List<RestStop>,
    val fastestMinutes: Int,
    val fastestExposedMinutes: Int,
    val sun: SunIntensity,
    val avoidedShadeReports: Int,
    val raining: Boolean
) {
    val totalMinutes: Int get() = minutes(steps.sumOf { it.metres })
    val exposedMinutes: Int get() = minutes(steps.exposedMetres())
    val coveredPercent: Int
        get() {
            val total = steps.sumOf { it.metres }
            return if (total > 0) (100 * (total - steps.exposedMetres()) / total).toInt() else 0
        }
}

private fun List<WalkStep>.exposedMetres(): Double =
    filter { it.kind != WalkKind.COVERED }.sumOf { it.metres }

object RoutePlanner {

    /** Baseline effort of a metre on each surface, before any heat is added. Covered is the floor. */
    private fun structuralCost(kind: WalkKind): Double = when (kind) {
        WalkKind.COVERED -> 1.0
        WalkKind.PATH -> 1.0
        WalkKind.STEPS -> 1.4
        WalkKind.ROAD -> 1.15
    }

    /** Cost units added per predicted degree of extra heat. Hotter bands dodge the sun harder. */
    private fun heatWeight(level: HeatLevel): Double = when (level) {
        HeatLevel.NORMAL -> 0.18
        HeatLevel.CAUTION -> 0.30
        HeatLevel.EXTREME_CAUTION -> 0.45
        HeatLevel.DANGER -> 0.65
        HeatLevel.EXTREME_DANGER -> 0.85
    }

    fun plan(
        network: WalkNetwork,
        from: Place,
        to: Place,
        level: HeatLevel,
        hour: Int = 12,
        uvIndex: Double = 0.0,
        shadeOutages: List<Place> = emptyList(),
        raining: Boolean = false
    ): CoolRoute? {
        val sun = SunIntensity.forHour(hour)
        // Each surface costs its effort plus the heat the microclimate model predicts for it now.
        val weight = heatWeight(level)
        val steps = network.route(from, to, shadeOutages) { kind ->
            val rain = if (raining && kind != WalkKind.COVERED) RAIN_COST else 0.0
            structuralCost(kind) + weight * Microclimate.extraHeatC(kind, hour, uvIndex) + rain
        }
        val fastest = network.route(from, to, 1.0, shadeOutages)
        if (steps.isEmpty() || fastest.isEmpty()) return null
        return CoolRoute(
            from, to, steps,
            restStopsAlong(steps, from, to, level.maxStretchMinutes),
            minutes(fastest.sumOf { it.metres }),
            minutes(fastest.exposedMetres()),
            sun,
            avoidedShadeReports(fastest, steps, shadeOutages),
            raining
        )
    }

    /** How many reported shade problems sat on the fastest path but were dodged by the cool route. */
    private fun avoidedShadeReports(
        fastest: List<WalkStep>,
        cool: List<WalkStep>,
        shadeOutages: List<Place>
    ): Int {
        if (shadeOutages.isEmpty()) return 0
        fun near(steps: List<WalkStep>, place: Place) = steps.any {
            metresBetween((it.fromLat + it.toLat) / 2, (it.fromLon + it.toLon) / 2, place.lat, place.lon) <= 40.0
        }
        return shadeOutages.count { near(fastest, it) && !near(cool, it) }
    }

    /** Walks the route and suggests a stop whenever the time in the open passes the limit for today's heat. */
    private fun restStopsAlong(steps: List<WalkStep>, from: Place, to: Place, maxExposedMinutes: Int): List<RestStop> {
        val stops = mutableListOf<RestStop>()
        var exposed = 0.0
        var cover = 0.0
        var walked = 0.0
        for (step in steps) {
            walked += step.metres
            if (step.kind == WalkKind.COVERED) {
                cover += step.metres
                if (cover >= RELIEF_METRES) exposed = 0.0
                continue
            }
            cover = 0.0
            exposed += step.metres
            if (exposed / WALK_METRES_PER_MINUTE >= maxExposedMinutes) {
                val stop = campusPlaces
                    .filter { it.type.isRestStop && it != from && it != to && stops.none { s -> s.place == it } }
                    .minByOrNull { metresBetween(step.toLat, step.toLon, it.lat, it.lon) }
                if (stop != null &&
                    metresBetween(step.toLat, step.toLon, stop.lat, stop.lon) <= MAX_STOP_DETOUR_METRES
                ) {
                    stops += RestStop(stop, minutes(walked))
                    exposed = 0.0
                }
            }
        }
        return stops
    }
}
