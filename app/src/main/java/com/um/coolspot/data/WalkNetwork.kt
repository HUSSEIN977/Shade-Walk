package com.um.coolspot.data

import android.content.Context
import org.json.JSONObject
import java.util.PriorityQueue
import kotlin.math.cos
import kotlin.math.sqrt

enum class WalkKind { COVERED, PATH, STEPS, ROAD }

/** How close a reported shade problem has to be before a covered walkway stops counting as shelter. */
private const val SHADE_OUTAGE_RADIUS = 35.0

/** One line of the walkway network, for drawing on the map. */
class WalkLine(val kind: WalkKind, val lats: DoubleArray, val lons: DoubleArray)

data class WalkStep(
    val fromLat: Double,
    val fromLon: Double,
    val toLat: Double,
    val toLon: Double,
    val metres: Double,
    val kind: WalkKind
)

/** Walkable campus network from OpenStreetMap, bundled with the app so routing works offline. */
class WalkNetwork private constructor(
    private val lats: DoubleArray,
    private val lons: DoubleArray,
    private val edges: Array<MutableList<Edge>>,
    val lines: List<WalkLine>
) {
    private class Edge(val to: Int, val metres: Double, val kind: WalkKind)

    private val snapped = HashMap<Place, Int>()

    private fun nodeNear(place: Place): Int = snapped.getOrPut(place) {
        lats.indices.minByOrNull { metresBetween(place.lat, place.lon, lats[it], lons[it]) } ?: 0
    }

    /**
     * Lowest-cost walk between two places. [exposurePenalty] is how many times worse an uncovered
     * metre is than a covered one, so hotter weather pushes routes under cover.
     *
     * [shadeOutages] are places students reported as having broken or missing shade. A covered
     * walkway next to one is treated as if it were open to the sun, so the route steers around it.
     *
     * Solved with A* (Dijkstra guided by a straight-line estimate to the goal). Covered metres are
     * the cheapest at cost 1.0, so a straight-line distance never over-estimates the true cost and
     * the shortest path it finds is still optimal.
     */
    fun route(
        from: Place,
        to: Place,
        exposurePenalty: Double,
        shadeOutages: List<Place> = emptyList()
    ): List<WalkStep> = route(from, to, shadeOutages) { kind -> costFactor(kind, exposurePenalty) }

    /**
     * Same A* as above, but the caller decides the cost of a metre on each surface through
     * [kindCost]. The microclimate model uses this to price open paths by the heat predicted for
     * right now; [costFactor] gives the simpler fixed weighting. [kindCost] must never return below
     * 1.0, so the straight-line estimate stays admissible and the route is still optimal.
     */
    fun route(
        from: Place,
        to: Place,
        shadeOutages: List<Place>,
        kindCost: (WalkKind) -> Double
    ): List<WalkStep> {
        val start = nodeNear(from)
        val goal = nodeNear(to)
        val goalLat = lats[goal]
        val goalLon = lons[goal]
        val minCost = WalkKind.entries.minOf(kindCost)
        fun heuristic(node: Int) = metresBetween(lats[node], lons[node], goalLat, goalLon) * minCost

        // A covered edge whose midpoint sits next to a reported outage no longer counts as shade.
        fun coverLost(a: Int, b: Int): Boolean = shadeOutages.isNotEmpty() && shadeOutages.any {
            metresBetween((lats[a] + lats[b]) / 2, (lons[a] + lons[b]) / 2, it.lat, it.lon) <= SHADE_OUTAGE_RADIUS
        }

        val cost = DoubleArray(lats.size) { Double.POSITIVE_INFINITY }
        val previous = IntArray(lats.size) { -1 }
        val arrivedBy = arrayOfNulls<Edge>(lats.size)
        // The surface as walked: a covered edge beside a reported outage is recorded as an open path.
        val arrivedKind = arrayOfNulls<WalkKind>(lats.size)
        val settled = BooleanArray(lats.size)
        val queue = PriorityQueue<Pair<Double, Int>>(compareBy { it.first })
        cost[start] = 0.0
        queue += heuristic(start) to start

        while (queue.isNotEmpty()) {
            val (_, node) = queue.poll() ?: break
            if (settled[node]) continue
            settled[node] = true
            if (node == goal) break
            for (edge in edges[node]) {
                val kind = if (edge.kind == WalkKind.COVERED && coverLost(node, edge.to)) WalkKind.PATH else edge.kind
                val next = cost[node] + edge.metres * kindCost(kind)
                if (next < cost[edge.to]) {
                    cost[edge.to] = next
                    previous[edge.to] = node
                    arrivedBy[edge.to] = edge
                    arrivedKind[edge.to] = kind
                    queue += (next + heuristic(edge.to)) to edge.to
                }
            }
        }

        val steps = ArrayDeque<WalkStep>()
        var node = goal
        while (node != start) {
            val before = previous[node]
            val edge = arrivedBy[node]
            val kind = arrivedKind[node]
            if (before < 0 || edge == null || kind == null) return emptyList()
            steps.addFirst(WalkStep(lats[before], lons[before], lats[node], lons[node], edge.metres, kind))
            node = before
        }
        return steps.toList()
    }

    private fun costFactor(kind: WalkKind, exposurePenalty: Double): Double = when (kind) {
        WalkKind.COVERED -> 1.0
        WalkKind.PATH -> exposurePenalty
        WalkKind.STEPS -> exposurePenalty * 1.4
        WalkKind.ROAD -> exposurePenalty * 1.15
    }

    companion object {
        fun load(context: Context): WalkNetwork {
            val json = JSONObject(context.assets.open("walkways.json").bufferedReader().use { it.readText() })
            val latArray = json.getJSONArray("lat")
            val lonArray = json.getJSONArray("lon")
            val lats = DoubleArray(latArray.length()) { latArray.getInt(it) / 1e6 }
            val lons = DoubleArray(lonArray.length()) { lonArray.getInt(it) / 1e6 }
            val edges = Array(lats.size) { mutableListOf<Edge>() }
            val lines = mutableListOf<WalkLine>()

            val ways = json.getJSONArray("ways")
            for (w in 0 until ways.length()) {
                val way = ways.getJSONArray(w)
                val kind = WalkKind.entries[way.getInt(0)]
                val nodes = IntArray(way.length() - 1) { way.getInt(it + 1) }
                lines += WalkLine(
                    kind,
                    DoubleArray(nodes.size) { lats[nodes[it]] },
                    DoubleArray(nodes.size) { lons[nodes[it]] }
                )
                for (i in 0 until nodes.lastIndex) {
                    val a = nodes[i]
                    val b = nodes[i + 1]
                    val metres = metresBetween(lats[a], lons[a], lats[b], lons[b])
                    edges[a] += Edge(b, metres, kind)
                    edges[b] += Edge(a, metres, kind)
                }
            }
            return WalkNetwork(lats, lons, edges, lines)
        }
    }
}

/** Accurate enough across a campus, and fast enough to compare every node. */
fun metresBetween(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val y = (lat2 - lat1) * 111_320
    val x = (lon2 - lon1) * 111_320 * cos(Math.toRadians(lat1))
    return sqrt(x * x + y * y)
}
