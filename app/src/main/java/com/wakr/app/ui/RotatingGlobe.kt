package com.wakr.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.*

// Start over Australia. Normalize before trigonometry so 360° and 0° project identically.
internal fun globeRotationDegrees(phase: Float): Float = ((phase % 360f + 360f) % 360f) - 135f

/** Orthographic globe: land rotates in 3D and is clipped at the horizon, never mirrored. */
@Composable
internal fun RotatingGlobe(phase: () -> Float, tint: Color, modifier: Modifier = Modifier) {
    val land = remember { Path() }
    Canvas(modifier) {
        // Same 2-unit contour as the adjacent Material icons, scaled from their 24-unit viewport.
        val outlineWidth = size.minDimension * (2f / 24f)
        val radius = size.minDimension / 2f - maxOf(1.dp.toPx(), outlineWidth / 2f)
        val angle = globeRotationDegrees(phase()) * PI.toFloat() / 180f
        val cosAngle = cos(angle)
        val sinAngle = sin(angle)
        land.rewind()
        // Rotate the cached sphere vertices; clip each edge at the horizon.
        // The contours share a winding so a single non-zero fill covers overlaps.
        for (continent in sphere) {
            var first = true
            fun point(x: Float, y: Float, z: Float) {
                val k = radius * 3f / (3f - z * .12f)
                if (first) land.moveTo(center.x + x * k, center.y + y * k)
                else land.lineTo(center.x + x * k, center.y + y * k)
                first = false
            }
            val start = continent.last()
            var x = start.x * cosAngle + start.z * sinAngle
            var y = start.y
            var z = start.z * cosAngle - start.x * sinAngle
            for (b in continent) {
                val bx = b.x * cosAngle + b.z * sinAngle
                val bz = b.z * cosAngle - b.x * sinAngle
                if ((z >= 0) != (bz >= 0)) {
                    val t = z / (z - bz)
                    point(x + (bx - x) * t, y + (b.y - y) * t, 0f)
                }
                if (bz >= 0) point(bx, b.y, bz)
                x = bx
                y = b.y
                z = bz
            }
            if (!first) land.close()
        }
        drawPath(land, tint)
        drawCircle(tint, radius, style = Stroke(outlineWidth))
    }
}

private data class GlobePoint(val x: Float, val y: Float, val z: Float)
private val continents = listOf(
    listOf(-168f to 65f, -130f to 70f, -55f to 50f, -65f to 20f, -85f to 10f, -105f to 25f, -125f to 50f),
    listOf(-80f to 10f, -50f to 0f, -35f to -10f, -65f to -55f, -75f to -20f),
    listOf(-15f to 35f, 15f to 37f, 50f to 12f, 35f to -5f, 20f to -35f, 5f to -30f, -18f to 10f),
    listOf(-10f to 36f, -10f to 60f, 25f to 70f, 80f to 75f, 170f to 60f, 145f to 35f,
        120f to 20f, 110f to 0f, 90f to 22f, 75f to 5f, 55f to 25f, 25f to 35f),
    listOf(112f to -12f, 145f to -10f, 155f to -25f, 135f to -40f, 115f to -30f),
    listOf(-65f to 75f, -45f to 84f, -25f to 75f, -55f to 60f),
)

private val sphere = continents.map { polygon ->
    polygon.map { (lon, lat) ->
        val a = lon * PI.toFloat() / 180f
        val b = lat * PI.toFloat() / 180f
        GlobePoint(cos(b) * sin(a), -sin(b), cos(b) * cos(a))
    }
}
