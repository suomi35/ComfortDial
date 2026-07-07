package com.comfortdials.data

import com.comfortdials.model.MeterConstants
import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceSensorRepositoryTest {

    @Test
    fun pressureToHumidityDial_mapsMinimumPressureToScaleMin() {
        assertEquals(
            MeterConstants.HUMID_MIN,
            DeviceSensorRepository.pressureToHumidityDial(980f),
            0.01f,
        )
    }

    @Test
    fun pressureToHumidityDial_mapsMaximumPressureToScaleMax() {
        assertEquals(
            MeterConstants.HUMID_MAX,
            DeviceSensorRepository.pressureToHumidityDial(1040f),
            0.01f,
        )
    }

    @Test
    fun pressureToHumidityDial_mapsMidpointToCenterOfScale() {
        val mid = DeviceSensorRepository.pressureToHumidityDial(1010f)
        assertEquals(60f, mid, 0.01f)
    }

    @Test
    fun pressureToHumidityDial_clampsBelowRange() {
        assertEquals(
            MeterConstants.HUMID_MIN,
            DeviceSensorRepository.pressureToHumidityDial(900f),
            0.01f,
        )
    }

    @Test
    fun pressureToHumidityDial_clampsAboveRange() {
        assertEquals(
            MeterConstants.HUMID_MAX,
            DeviceSensorRepository.pressureToHumidityDial(1100f),
            0.01f,
        )
    }
}
