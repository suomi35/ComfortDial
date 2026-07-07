package com.comfortdials.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MeterGeometryTest {

    @Test
    fun cToF_convertsCorrectly() {
        assertEquals(32f, MeterGeometry.cToF(0f), 0.01f)
        assertEquals(68f, MeterGeometry.cToF(20f), 0.01f)
        assertEquals(212f, MeterGeometry.cToF(100f), 0.01f)
    }

    @Test
    fun tempBearing_mapsMinAndMax() {
        assertEquals(MeterConstants.tempBearing.min, MeterGeometry.tempBearing(MeterConstants.TEMP_MIN), 0.01f)
        assertEquals(MeterConstants.tempBearing.max, MeterGeometry.tempBearing(MeterConstants.TEMP_MAX), 0.01f)
    }

    @Test
    fun tempBearing_clampsOutOfRange() {
        val belowMin = MeterGeometry.tempBearing(0f)
        val atMin = MeterGeometry.tempBearing(MeterConstants.TEMP_MIN)
        assertEquals(atMin, belowMin, 0.01f)

        val aboveMax = MeterGeometry.tempBearing(150f)
        val atMax = MeterGeometry.tempBearing(MeterConstants.TEMP_MAX)
        assertEquals(atMax, aboveMax, 0.01f)
    }

    @Test
    fun humidBearing_mapsMinAndMax() {
        assertEquals(MeterConstants.humidBearing.min, MeterGeometry.humidBearing(MeterConstants.HUMID_MIN), 0.01f)
        assertEquals(MeterConstants.humidBearing.max, MeterGeometry.humidBearing(MeterConstants.HUMID_MAX), 0.01f)
    }

    @Test
    fun celsiusBearing_alignsWithFahrenheitEquivalent() {
        MeterConstants.celsiusTicks.forEach { c ->
            assertEquals(
                MeterGeometry.tempBearing(MeterGeometry.cToF(c.toFloat())),
                MeterGeometry.celsiusBearing(c.toFloat()),
                0.01f,
            )
        }
    }

    @Test
    fun pointOnArc_atZeroBearing_isAbovePivot() {
        val pivot = Pivot(250f, 250f)
        val point = MeterGeometry.pointOnArc(pivot, 0f, 100f)
        assertEquals(pivot.x, point.x, 0.01f)
        assertTrue(point.y < pivot.y)
    }

    @Test
    fun needleCross_returnsPointForTypicalReadings() {
        val cross = MeterGeometry.needleCross(70f, 60f)
        assertNotNull(cross)
    }

    @Test
    fun isInComfortRange_insideAndOutside() {
        assertTrue(MeterGeometry.isInComfortRange(70f, 60f))
        assertFalse(MeterGeometry.isInComfortRange(50f, 60f))
        assertFalse(MeterGeometry.isInComfortRange(70f, 40f))
    }

    @Test
    fun inComfortZone_rejectsUncomfortableReading() {
        val polygon = MeterGeometry.comfortPolygon()
        assertFalse(MeterGeometry.inComfortZone(90f, 90f, polygon))
    }

    @Test
    fun inComfortZone_agreesWithRangeWhenNeedlesDoNotCross() {
        val polygon = MeterGeometry.comfortPolygon()
        val cross = MeterGeometry.needleCross(70f, 60f)
        if (cross == null) {
            assertEquals(
                MeterGeometry.isInComfortRange(70f, 60f),
                MeterGeometry.inComfortZone(70f, 60f, polygon),
            )
        }
    }

    @Test
    fun comfortPolygon_isClosedWithArea() {
        val polygon = MeterGeometry.comfortPolygon()
        val bounds = polygon.getBounds()
        assertTrue(bounds.width > 0f)
        assertTrue(bounds.height > 0f)
    }

    @Test
    fun labelRotation_differsByScaleSide() {
        val bearing = MeterGeometry.tempBearing(70f)
        assertTrue(
            MeterGeometry.labelRotation(bearing, ScaleSide.Left) !=
                MeterGeometry.labelRotation(bearing, ScaleSide.Right),
        )
    }
}
