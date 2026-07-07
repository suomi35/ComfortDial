package com.comfortdials.ui

import android.graphics.Paint
import android.graphics.PathMeasure
import android.graphics.Typeface
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.withSave
import com.comfortdials.R
import com.comfortdials.model.DialTheme
import com.comfortdials.model.MeterConstants
import com.comfortdials.model.MeterGeometry
import com.comfortdials.model.Pivot
import com.comfortdials.model.ScaleSide
import com.comfortdials.ui.theme.MeterColors
import com.comfortdials.ui.theme.meterColors

/** Target sizes in sp; converted to viewBox units inside the scaled native canvas. */
private object DialText {
    const val SCALE_MAJOR_SP = 13f
    const val SCALE_CESIUS_SP = 11f
    const val LEGEND_SP = 13f
    const val TITLE_SP = 13f
    const val COMFORT_SP = 8f
    const val TITLE_RADIUS_OFFSET = 38f
}

private fun textSizeInViewBox(sp: Float, density: Float, unit: Float) = sp * density / unit

/** Maps 500×500 SVG viewBox units to canvas pixels. */
private class DialScaler(val unit: Float) {
    fun o(x: Float, y: Float) = Offset(x * unit, y * unit)
    fun o(point: Offset) = Offset(point.x * unit, point.y * unit)
    fun len(value: Float) = value * unit

    fun path(source: Path): Path {
        val matrix = Matrix().apply { scale(unit, unit) }
        return Path().apply {
            addPath(source)
            transform(matrix)
        }
    }
}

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
    val unitFahrenheit = stringResource(R.string.dial_unit_fahrenheit)
    val unitCelsius = stringResource(R.string.dial_unit_celsius)
    val unitRh = stringResource(R.string.dial_unit_rh)
    val titleTemperature = stringResource(R.string.dial_title_temperature)
    val titleHumidity = stringResource(R.string.dial_title_humidity)
    val comfortLabel = stringResource(R.string.dial_comfort_label)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f),
    ) {
        val sc = DialScaler(size.width / 500f)
        val dialCenter = sc.o(250f, 250f)

        drawCircle(
            color = colors.dialShadow.copy(alpha = 0.35f),
            radius = sc.len(238f) * 1.02f,
            center = dialCenter + Offset(0f, sc.len(8f)),
        )

        val pT = MeterConstants.pivotTemp
        val pH = MeterConstants.pivotHumid
        val tB = MeterConstants.tempBearing
        val hB = MeterConstants.humidBearing
        val l = MeterConstants.NEEDLE_LEN
        val li = MeterConstants.INNER_LEN
        val (tLo, tHi) = MeterConstants.comfortTemp
        val (hLo, hHi) = MeterConstants.comfortHumid

        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(colors.brass1, colors.brass2, colors.brass3),
                start = sc.o(12f, 12f),
                end = sc.o(488f, 488f),
            ),
            radius = sc.len(238f),
            center = dialCenter,
            style = Stroke(width = sc.len(14f)),
        )
        drawCircle(color = colors.face, radius = sc.len(225f), center = dialCenter)
        drawCircle(
            color = colors.faceRing.copy(alpha = 0.45f),
            radius = sc.len(224f),
            center = dialCenter,
            style = Stroke(width = sc.len(1.2f)),
        )

        drawPath(sc.path(MeterGeometry.wedgePath(pT, MeterGeometry.tempBearing(tLo), MeterGeometry.tempBearing(tHi), l)), colors.comfortTemp)
        drawPath(sc.path(MeterGeometry.wedgePath(pH, MeterGeometry.humidBearing(hLo), MeterGeometry.humidBearing(hHi), l)), colors.comfortHumid)
        drawPath(sc.path(comfortPolygon), colors.comfortGreen)

        drawPath(sc.path(MeterGeometry.arcPath(pT, tB.min, tB.max, l)), colors.tickFaint, style = Stroke(sc.len(1f)))
        drawPath(sc.path(MeterGeometry.arcPath(pH, hB.min, hB.max, l)), colors.tickFaint, style = Stroke(sc.len(1f)))
        drawPath(sc.path(MeterGeometry.arcPath(pT, tB.min, tB.max, li)), colors.tickFaint, style = Stroke(sc.len(1f)))

        var tick = MeterConstants.TEMP_MIN.toInt()
        while (tick <= MeterConstants.TEMP_MAX.toInt()) {
            drawRadialTick(sc, pT, MeterGeometry.tempBearing(tick.toFloat()), l, MeterConstants.majorTicks.contains(tick), colors)
            tick += 10
        }
        tick = MeterConstants.HUMID_MIN.toInt()
        while (tick <= MeterConstants.HUMID_MAX.toInt()) {
            drawRadialTick(sc, pH, MeterGeometry.humidBearing(tick.toFloat()), l, MeterConstants.majorTicks.contains(tick), colors)
            tick += 10
        }

        MeterConstants.celsiusTicks.forEach { c ->
            drawInnerTick(sc, pT, MeterGeometry.celsiusBearing(c.toFloat()), li, colors)
        }

        val humidTip = MeterGeometry.pointOnArc(pH, humidBearing, l)
        drawLine(colors.ink, sc.o(pH.x, pH.y), sc.o(humidTip), strokeWidth = sc.len(1.15f), cap = StrokeCap.Round)
        val tempTip = MeterGeometry.pointOnArc(pT, tempBearing, l)
        drawLine(colors.ink, sc.o(pT.x, pT.y), sc.o(tempTip), strokeWidth = sc.len(1.15f), cap = StrokeCap.Round)

        drawPivot(sc, pH, colors)
        drawPivot(sc, pT, colors)

        val screenDensity = density

        drawContext.canvas.nativeCanvas.withSave {
            scale(sc.unit, sc.unit)
            val majorSize = textSizeInViewBox(DialText.SCALE_MAJOR_SP, screenDensity, sc.unit)
            val celsiusSize = textSizeInViewBox(DialText.SCALE_CESIUS_SP, screenDensity, sc.unit)
            val legendSize = textSizeInViewBox(DialText.LEGEND_SP, screenDensity, sc.unit)
            val titleSize = textSizeInViewBox(DialText.TITLE_SP, screenDensity, sc.unit)
            val comfortSize = textSizeInViewBox(DialText.COMFORT_SP, screenDensity, sc.unit)

            MeterConstants.majorTicks.forEach { value ->
                val outer = value >= 40
                drawArcLabelNative(pT, MeterGeometry.tempBearing(value.toFloat()), l + if (outer) 15f else 11f, value.toString(), majorSize, colors.ink, ScaleSide.Left, true)
                drawArcLabelNative(pH, MeterGeometry.humidBearing(value.toFloat()), l + 15f, value.toString(), majorSize, colors.ink, ScaleSide.Right, true)
            }
            MeterConstants.celsiusTicks.forEach { c ->
                drawArcLabelNative(pT, MeterGeometry.celsiusBearing(c.toFloat()), li - MeterConstants.LEGEND_OFFSET_HORIZONTAL, c.toString(), celsiusSize, colors.muted, ScaleSide.Left, true)
            }
            drawArcLabelNative(pT, tB.min - MeterConstants.LEGEND_OFFSET_VERTICAL, l + MeterConstants.LEGEND_OFFSET_HORIZONTAL_FAHRENHEIT, unitFahrenheit, legendSize, colors.ink, ScaleSide.Left, false)
            drawArcLabelNative(pT, tB.min - MeterConstants.LEGEND_OFFSET_VERTICAL_CELSIUS, li - MeterConstants.LEGEND_OFFSET_HORIZONTAL, unitCelsius, legendSize, colors.ink, ScaleSide.Left, false)
            drawArcLabelNative(pH, hB.min + MeterConstants.LEGEND_OFFSET_VERTICAL, l - MeterConstants.LEGEND_OFFSET_HORIZONTAL, unitRh, legendSize, colors.ink, ScaleSide.Right, false)
            drawArcTitleNative(MeterGeometry.arcPath(pT, tB.min, tB.max, l + DialText.TITLE_RADIUS_OFFSET), titleTemperature, colors.ink, titleSize)
            drawArcTitleNative(MeterGeometry.arcPath(pH, hB.max, hB.min, l + DialText.TITLE_RADIUS_OFFSET), titleHumidity, colors.ink, titleSize)
            drawComfortLabelNative(comfortPolygon, colors.ink, comfortSize, comfortLabel)
        }
    }
}

private fun DrawScope.drawRadialTick(
    sc: DialScaler,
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
        start = sc.o(out),
        end = sc.o(inn),
        strokeWidth = sc.len(if (major) 1.3f else 0.65f),
    )
}

private fun DrawScope.drawInnerTick(
    sc: DialScaler,
    pivot: Pivot,
    bearing: Float,
    radius: Float,
    colors: MeterColors,
) {
    val out = MeterGeometry.pointOnArc(pivot, bearing, radius + 2f)
    val inn = MeterGeometry.pointOnArc(pivot, bearing, radius - 4f)
    drawLine(color = colors.muted.copy(alpha = 0.85f), start = sc.o(out), end = sc.o(inn), strokeWidth = sc.len(0.8f))
}

private fun DrawScope.drawPivot(sc: DialScaler, pivot: Pivot, colors: MeterColors) {
    val center = sc.o(pivot.x, pivot.y)
    drawCircle(color = colors.face, radius = sc.len(6.5f), center = center, style = Stroke(sc.len(1.2f)))
    drawCircle(color = colors.ink, radius = sc.len(3.5f), center = center)
}

private fun android.graphics.Canvas.drawArcLabelNative(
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
        textSize = size
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    }
    withSave {
        if (rotate) {
            rotate(MeterGeometry.labelRotation(bearing, side), point.x, point.y)
        }
        drawText(text, point.x, point.y + paint.textSize * 0.35f, paint)
    }
}

private fun android.graphics.Canvas.drawArcTitleNative(path: Path, label: String, color: Color, textSize: Float) {
    val androidPath = path.asAndroidPath()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        this.textSize = textSize
        // LEFT + manual offset: drawTextOnPath CENTER only lays out forward from hOffset.
        textAlign = Paint.Align.LEFT
        typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        letterSpacing = 0.04f
    }
    val measure = PathMeasure(androidPath, false)
    val hOffset = ((measure.length - paint.measureText(label)) / 2f).coerceAtLeast(0f)
    drawTextOnPath(label, androidPath, hOffset, 0f, paint)
}

private fun android.graphics.Canvas.drawComfortLabelNative(
    polygon: Path,
    color: Color,
    textSize: Float,
    label: String,
) {
    val bounds = polygon.getBounds()
    val cx = bounds.center.x
    val cy = bounds.center.y + 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        this.textSize = textSize
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        letterSpacing = 0.12f
    }
    withSave {
        rotate(64f, cx, cy)
        drawText(label, cx, cy + paint.textSize * 0.35f, paint)
    }
}

@Preview(name = "Dark · outside comfort", widthDp = 360, heightDp = 360, showBackground = true, backgroundColor = 0xFF12100E)
@Composable
private fun ComfortDialDarkOutsidePreview() {
    Box(Modifier.size(360.dp)) {
        ComfortDial(tempF = 91.6f, humidity = 49f, theme = DialTheme.Dark, modifier = Modifier.fillMaxSize())
    }
}

@Preview(name = "Dark · in comfort", widthDp = 360, heightDp = 360, showBackground = true, backgroundColor = 0xFF12100E)
@Composable
private fun ComfortDialDarkComfortPreview() {
    Box(Modifier.size(360.dp)) {
        ComfortDial(tempF = 72f, humidity = 62f, theme = DialTheme.Dark, modifier = Modifier.fillMaxSize())
    }
}

@Preview(name = "Light · in comfort", widthDp = 360, heightDp = 360, showBackground = true, backgroundColor = 0xFFF5F0E8)
@Composable
private fun ComfortDialLightComfortPreview() {
    Box(Modifier.size(360.dp)) {
        ComfortDial(tempF = 72f, humidity = 62f, theme = DialTheme.Light, modifier = Modifier.fillMaxSize())
    }
}
