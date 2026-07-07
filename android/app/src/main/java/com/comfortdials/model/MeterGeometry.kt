package com.comfortdials.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class Pivot(val x: Float, val y: Float)

data class BearingRange(val min: Float, val max: Float)

object MeterConstants {
    val pivotTemp = Pivot(370f, 308f)
    val pivotHumid = Pivot(130f, 308f)
    const val NEEDLE_LEN = 285f
    const val INNER_LEN = 268f
    const val TEMP_MIN = 20f
    const val TEMP_MAX = 100f
    const val HUMID_MIN = 20f
    const val HUMID_MAX = 100f
    val comfortTemp = 64f to 76f
    val comfortHumid = 50f to 74f
    val tempBearing = BearingRange(-86f, -36f)
    val humidBearing = BearingRange(86f, 36f)

    val majorTicks = listOf(20, 40, 60, 80, 100)
    val celsiusTicks = listOf(0, 10, 20, 30, 40)

    const val LEGEND_OFFSET_HORIZONTAL = 6f
    const val LEGEND_OFFSET_HORIZONTAL_FAHRENHEIT = 10f
    const val LEGEND_OFFSET_VERTICAL = 6f
    const val LEGEND_OFFSET_VERTICAL_CELSIUS = 6.15f
}

object MeterGeometry {
    private fun clamp(v: Float, lo: Float, hi: Float) = v.coerceIn(lo, hi)

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    private fun rad(d: Float) = d * PI.toFloat() / 180f

    fun cToF(c: Float) = c * 9f / 5f + 32f

    fun bearingFor(value: Float, min: Float, max: Float, range: BearingRange): Float {
        val t = (clamp(value, min, max) - min) / (max - min)
        return lerp(range.min, range.max, t)
    }

    fun tempBearing(tempF: Float) = bearingFor(
        tempF,
        MeterConstants.TEMP_MIN,
        MeterConstants.TEMP_MAX,
        MeterConstants.tempBearing,
    )

    fun humidBearing(humid: Float) = bearingFor(
        humid,
        MeterConstants.HUMID_MIN,
        MeterConstants.HUMID_MAX,
        MeterConstants.humidBearing,
    )

    fun celsiusBearing(c: Float) = tempBearing(cToF(c))

    fun pointOnArc(pivot: Pivot, bearing: Float, radius: Float): Offset {
        val r = rad(bearing)
        return Offset(
            x = pivot.x + radius * sin(r),
            y = pivot.y - radius * cos(r),
        )
    }

    fun arcPoints(pivot: Pivot, b0: Float, b1: Float, radius: Float, steps: Int = 32): List<Offset> {
        return (0..steps).map { i ->
            pointOnArc(pivot, lerp(b0, b1, i / steps.toFloat()), radius)
        }
    }

    fun arcPath(pivot: Pivot, b0: Float, b1: Float, radius: Float): Path {
        val points = arcPoints(pivot, b0, b1, radius)
        return Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
    }

    fun wedgePath(pivot: Pivot, b0: Float, b1: Float, radius: Float): Path {
        val points = arcPoints(pivot, b0, b1, radius, steps = 28)
        return Path().apply {
            moveTo(pivot.x, pivot.y)
            lineTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
            close()
        }
    }

    fun labelRotation(bearing: Float, side: ScaleSide): Float {
        val r = rad(bearing)
        var angle = atan2(sin(r), cos(r)) * 180f / PI.toFloat()
        if (side == ScaleSide.Left && angle > -10f) angle -= 180f
        if (side == ScaleSide.Right && angle < 10f) angle += 180f
        return angle
    }

    private data class Segment(val x1: Float, val y1: Float, val x2: Float, val y2: Float)

    private fun needleSeg(pivot: Pivot, bearing: Float): Segment {
        val tip = pointOnArc(pivot, bearing, MeterConstants.NEEDLE_LEN)
        return Segment(pivot.x, pivot.y, tip.x, tip.y)
    }

    private fun intersect(a: Segment, b: Segment): Offset? {
        val d = (a.x1 - a.x2) * (b.y1 - b.y2) - (a.y1 - a.y2) * (b.x1 - b.x2)
        if (abs(d) < 1e-9f) return null
        val t = ((a.x1 - b.x1) * (b.y1 - b.y2) - (a.y1 - b.y1) * (b.x1 - b.x2)) / d
        return Offset(a.x1 + t * (a.x2 - a.x1), a.y1 + t * (a.y2 - a.y1))
    }

    fun comfortPolygon(): Path {
        val (tLo, tHi) = MeterConstants.comfortTemp
        val (hLo, hHi) = MeterConstants.comfortHumid
        val pT = MeterConstants.pivotTemp
        val pH = MeterConstants.pivotHumid
        val corners = listOfNotNull(
            intersect(needleSeg(pT, tempBearing(tLo)), needleSeg(pH, humidBearing(hHi))),
            intersect(needleSeg(pT, tempBearing(tHi)), needleSeg(pH, humidBearing(hHi))),
            intersect(needleSeg(pT, tempBearing(tHi)), needleSeg(pH, humidBearing(hLo))),
            intersect(needleSeg(pT, tempBearing(tLo)), needleSeg(pH, humidBearing(hLo))),
        )

        return if (corners.size < 3) {
            Path().apply {
                moveTo(250f, 235f)
                lineTo(262f, 252f)
                lineTo(250f, 269f)
                lineTo(238f, 252f)
                close()
            }
        } else {
            Path().apply {
                moveTo(corners[0].x, corners[0].y)
                corners.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }
        }
    }

    fun needleCross(temp: Float, humid: Float): Offset? {
        return intersect(
            needleSeg(MeterConstants.pivotTemp, tempBearing(temp)),
            needleSeg(MeterConstants.pivotHumid, humidBearing(humid)),
        )
    }

    fun inComfortZone(temp: Float, humid: Float, polygon: Path): Boolean {
        val cross = needleCross(temp, humid) ?: return isInComfortRange(temp, humid)
        return polygon.containsPoint(cross)
    }

    fun isInComfortRange(temp: Float, humid: Float): Boolean {
        val (tLo, tHi) = MeterConstants.comfortTemp
        val (hLo, hHi) = MeterConstants.comfortHumid
        return temp in tLo..tHi && humid >= hLo && humid <= hHi
    }

    private fun Path.containsPoint(point: Offset): Boolean {
        val bounds = getBounds()
        if (!bounds.contains(point)) return false
        val rect = Rect(bounds.left, bounds.top, bounds.right, bounds.bottom)
        val region = android.graphics.Region()
        region.setPath(
            asAndroidPath(),
            android.graphics.Region(
                rect.left.toInt(),
                rect.top.toInt(),
                rect.right.toInt(),
                rect.bottom.toInt(),
            ),
        )
        return region.contains(point.x.toInt(), point.y.toInt())
    }
}

enum class ScaleSide { Left, Right }

enum class DialTheme { Light, Dark }

data class SunSchedule(
    val currentTimeIso: String,
    val todaySunriseIso: String,
    val todaySunsetIso: String,
    val todaySunriseMillis: Long,
    val todaySunsetMillis: Long,
    val tomorrowSunriseMillis: Long,
)
