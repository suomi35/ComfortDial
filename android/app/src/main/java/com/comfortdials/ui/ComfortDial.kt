package com.comfortdials.ui

import android.graphics.Paint
import android.graphics.PathMeasure
import android.graphics.Typeface
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.comfortdials.model.DialTheme
import com.comfortdials.model.MeterConstants
import com.comfortdials.model.MeterGeometry
import com.comfortdials.model.Pivot
import com.comfortdials.model.ScaleSide
import com.comfortdials.ui.theme.MeterColors
import com.comfortdials.ui.theme.meterColors

@Composable
fun ComfortDial(
    tempF: Float,
    humidity: Float,
    theme: DialTheme,
    modifier: Modifier = Modifier,
) {
    val colors = meterColors(theme)
    val tempBearing by animateFloatAsState(
        targetValue = MeterGeometry.tempBearing(tempF),
        animationSpec = tween(durationMillis = 1100),
        label = "tempNeedle",
    )
    val humidBearing by animateFloatAsState(
        targetValue = MeterGeometry.humidBearing(humidity),
        animationSpec = tween(durationMillis = 1100),
        label = "humidNeedle",
    )
    val comfortPolygon = remember { MeterGeometry.comfortPolygon() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f),
    ) {
        val scale = size.minDimension / 500f
        val center = Offset(size.width / 2f, size.height / 2f)

        drawCircle(
            color = colors.dialShadow.copy(alpha = 0.35f),
            radius = 238f * scale * 1.02f,
            center = center + Offset(0f, 8f * scale),
        )

        translate(center.x, center.y) {
            scale(scale) {
                translate(-250f, -250f) {
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(colors.brass1, colors.brass2, colors.brass3),
                        start = Offset(12f, 12f),
                        end = Offset(488f, 488f),
                    ),
                    radius = 238f,
                    center = Offset(250f, 250f),
                    style = Stroke(width = 14f),
                )
                drawCircle(color = colors.face, radius = 225f, center = Offset(250f, 250f))
                drawCircle(
                    color = colors.faceRing.copy(alpha = 0.45f),
                    radius = 224f,
                    center = Offset(250f, 250f),
                    style = Stroke(width = 1.2f),
                )

                val pT = MeterConstants.pivotTemp
                val pH = MeterConstants.pivotHumid
                val tB = MeterConstants.tempBearing
                val hB = MeterConstants.humidBearing
                val l = MeterConstants.needleLen
                val li = MeterConstants.innerLen
                val (tLo, tHi) = MeterConstants.comfortTemp
                val (hLo, hHi) = MeterConstants.comfortHumid

                drawPath(MeterGeometry.wedgePath(pT, MeterGeometry.tempBearing(tLo), MeterGeometry.tempBearing(tHi), l), colors.comfortTemp)
                drawPath(MeterGeometry.wedgePath(pH, MeterGeometry.humidBearing(hLo), MeterGeometry.humidBearing(hHi), l), colors.comfortHumid)
                drawPath(comfortPolygon, colors.comfortGreen)

                drawPath(MeterGeometry.arcPath(pT, tB.min, tB.max, l), colors.tickFaint, style = Stroke(1f))
                drawPath(MeterGeometry.arcPath(pH, hB.min, hB.max, l), colors.tickFaint, style = Stroke(1f))
                drawPath(MeterGeometry.arcPath(pT, tB.min, tB.max, li), colors.tickFaint, style = Stroke(1f))

                var tick = MeterConstants.tempMin.toInt()
                while (tick <= MeterConstants.tempMax.toInt()) {
                    drawRadialTick(pT, MeterGeometry.tempBearing(tick.toFloat()), l, MeterConstants.majorTicks.contains(tick), colors)
                    tick += 10
                }
                tick = MeterConstants.humidMin.toInt()
                while (tick <= MeterConstants.humidMax.toInt()) {
                    drawRadialTick(pH, MeterGeometry.humidBearing(tick.toFloat()), l, MeterConstants.majorTicks.contains(tick), colors)
                    tick += 10
                }

                MeterConstants.majorTicks.forEach { value ->
                    val outer = value >= 40
                    drawArcLabel(pT, MeterGeometry.tempBearing(value.toFloat()), l + if (outer) 15f else 11f, value.toString(), 11f, colors.ink, ScaleSide.Left, true)
                    drawArcLabel(pH, MeterGeometry.humidBearing(value.toFloat()), l + 15f, value.toString(), 11f, colors.ink, ScaleSide.Right, true)
                }

                MeterConstants.celsiusTicks.forEach { c ->
                    drawInnerTick(pT, MeterGeometry.celsiusBearing(c.toFloat()), li, colors)
                    drawArcLabel(pT, MeterGeometry.celsiusBearing(c.toFloat()), li - MeterConstants.legendOffsetHorizontal, c.toString(), 11f, colors.ink, ScaleSide.Left, true)
                }

                drawArcLabel(pT, tB.min - MeterConstants.legendOffsetVertical, l - MeterConstants.legendOffsetHorizontalFahrenheit, "°F", 14f, colors.ink, ScaleSide.Left, false)
                drawArcLabel(pT, tB.min - MeterConstants.legendOffsetVerticalCelsius, li - MeterConstants.legendOffsetHorizontal, "°C", 14f, colors.ink, ScaleSide.Left, false)
                drawArcLabel(pH, hB.min + MeterConstants.legendOffsetVertical, l - MeterConstants.legendOffsetHorizontal, "%RH", 14f, colors.ink, ScaleSide.Right, false)

                drawArcTitle(MeterGeometry.arcPath(pT, tB.min, tB.max, l + 38f), "Temperature", colors.ink)
                drawArcTitle(MeterGeometry.arcPath(pH, hB.max, hB.min, l + 38f), "Humidity", colors.ink)
                drawComfortLabel(comfortPolygon, colors.ink)

                val humidTip = MeterGeometry.pointOnArc(pH, humidBearing, l)
                drawLine(colors.ink, Offset(pH.x, pH.y), humidTip, strokeWidth = 1.15f, cap = StrokeCap.Round)
                val tempTip = MeterGeometry.pointOnArc(pT, tempBearing, l)
                drawLine(colors.ink, Offset(pT.x, pT.y), tempTip, strokeWidth = 1.15f, cap = StrokeCap.Round)

                drawPivot(pH, colors)
                drawPivot(pT, colors)
                }
            }
        }
    }
}

private fun DrawScope.drawRadialTick(
    pivot: Pivot,
    bearing: Float,
    radius: Float,
    major: Boolean,
    colors: MeterColors,
) {
    val out = MeterGeometry.pointOnArc(pivot, bearing, radius + if (major) 5f else 3f)
    val inn = MeterGeometry.pointOnArc(pivot, bearing, radius - if (major) 7f else 4f)
    drawLine(
        color = colors.ink.copy(alpha = if (major) 1f else 0.55f),
        start = out,
        end = inn,
        strokeWidth = if (major) 1.3f else 0.65f,
    )
}

private fun DrawScope.drawInnerTick(
    pivot: Pivot,
    bearing: Float,
    radius: Float,
    colors: MeterColors,
) {
    val out = MeterGeometry.pointOnArc(pivot, bearing, radius + 2f)
    val inn = MeterGeometry.pointOnArc(pivot, bearing, radius - 4f)
    drawLine(color = colors.muted.copy(alpha = 0.85f), start = out, end = inn, strokeWidth = 0.8f)
}

private fun DrawScope.drawPivot(pivot: Pivot, colors: MeterColors) {
    drawCircle(color = colors.face, radius = 6.5f, center = Offset(pivot.x, pivot.y), style = Stroke(1.2f))
    drawCircle(color = colors.ink, radius = 3.5f, center = Offset(pivot.x, pivot.y))
}

private fun DrawScope.drawArcLabel(
    pivot: Pivot,
    bearing: Float,
    radius: Float,
    text: String,
    size: Float,
    color: Color,
    side: ScaleSide,
    rotate: Boolean,
) {
    val point = MeterGeometry.pointOnArc(pivot, bearing, radius)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        textSize = size * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    }
    drawContext.canvas.nativeCanvas.apply {
        save()
        if (rotate) {
            rotate(MeterGeometry.labelRotation(bearing, side), point.x, point.y)
        }
        drawText(text, point.x, point.y + paint.textSize * 0.35f, paint)
        restore()
    }
}

private fun DrawScope.drawArcTitle(path: Path, label: String, color: Color) {
    val androidPath = path.asAndroidPath()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        textSize = 14f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        letterSpacing = 0.05f
    }
    val measure = PathMeasure(androidPath, false)
    val hOffset = (measure.length - paint.measureText(label)) / 2f
    drawContext.canvas.nativeCanvas.drawTextOnPath(label, androidPath, hOffset, 0f, paint)
}

private fun DrawScope.drawComfortLabel(polygon: Path, color: Color) {
    val bounds = polygon.getBounds()
    val cx = bounds.center.x
    val cy = bounds.center.y + 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        textSize = 6f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        letterSpacing = 0.12f
    }
    drawContext.canvas.nativeCanvas.apply {
        save()
        rotate(64f, cx, cy)
        drawText("COMFORT", cx, cy + paint.textSize * 0.35f, paint)
        restore()
    }
}
