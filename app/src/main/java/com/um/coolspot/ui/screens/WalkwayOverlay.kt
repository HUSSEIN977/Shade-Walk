package com.um.coolspot.ui.screens

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import com.um.coolspot.data.WalkKind
import com.um.coolspot.data.WalkNetwork
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.Projection
import org.osmdroid.views.overlay.Overlay

const val COVERED_WALKWAY_COLOR = 0xFF0FA3B1.toInt()
const val OPEN_PATH_COLOR = 0xFFE07A1F.toInt()

/** Draws every mapped walkway as one layer, which stays smooth where thousands of map lines would not. */
class WalkwayOverlay(
    private val network: WalkNetwork,
    openColor: Int = OPEN_PATH_COLOR
) : Overlay() {

    private val coveredPaint = linePaint(COVERED_WALKWAY_COLOR, 9f)
    private val openPaint = linePaint(openColor, 4f).apply {
        pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
    }
    private val point = Point()
    private val geo = GeoPoint(0.0, 0.0)

    private fun linePaint(paintColor: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = paintColor
        strokeWidth = width
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun draw(canvas: Canvas, projection: Projection) {
        if (projection.zoomLevel < 15.0) return
        val bounds = projection.boundingBox
        val covered = Path()
        val open = Path()
        for (line in network.lines) {
            val path = when (line.kind) {
                WalkKind.COVERED -> covered
                WalkKind.PATH, WalkKind.STEPS -> open
                WalkKind.ROAD -> continue
            }
            val onScreen = line.lats.indices.any {
                line.lats[it] in bounds.latSouth..bounds.latNorth && line.lons[it] in bounds.lonWest..bounds.lonEast
            }
            if (!onScreen) continue
            for (i in line.lats.indices) {
                geo.setCoords(line.lats[i], line.lons[i])
                projection.toPixels(geo, point)
                if (i == 0) {
                    path.moveTo(point.x.toFloat(), point.y.toFloat())
                } else {
                    path.lineTo(point.x.toFloat(), point.y.toFloat())
                }
            }
        }
        canvas.drawPath(open, openPaint)
        canvas.drawPath(covered, coveredPaint)
    }
}
