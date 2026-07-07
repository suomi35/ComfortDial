package com.comfortdials.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.comfortdials.R
import com.comfortdials.model.DialTheme
import com.comfortdials.viewmodel.ComfortMeterUiState

object PreviewSamples {
    private const val now = 1_740_000_000_000L

    @Composable
    fun waiting() = ComfortMeterUiState(
        theme = DialTheme.Dark,
        statusMessage = stringResource(R.string.status_waiting_sensors),
    )

    @Composable
    fun inComfortDark(): ComfortMeterUiState {
        val sensorParts = listOf(
            stringResource(R.string.sensor_temperature_sensor),
            stringResource(R.string.sensor_humidity_sensor),
        ).joinToString(stringResource(R.string.list_separator))
        return ComfortMeterUiState(
            displayTempF = 72f,
            displayHumidity = 62f,
            hasReading = true,
            comfortable = true,
            comfortMessage = stringResource(R.string.comfort_in_zone),
            theme = DialTheme.Dark,
            updatedAtMillis = now,
            sensorSummary = stringResource(R.string.sensor_device_summary, sensorParts, ""),
        )
    }

    @Composable
    fun outsideComfortDark(): ComfortMeterUiState {
        val sensorParts = listOf(
            stringResource(R.string.sensor_battery_temperature),
            stringResource(R.string.sensor_barometer_humidity_scale),
        ).joinToString(stringResource(R.string.list_separator))
        val pressure = stringResource(R.string.sensor_pressure_suffix, 1001.6f)
        return ComfortMeterUiState(
            displayTempF = 91.6f,
            displayHumidity = 49f,
            hasReading = true,
            comfortable = false,
            comfortMessage = stringResource(R.string.comfort_outside_zone),
            theme = DialTheme.Dark,
            updatedAtMillis = now,
            statusMessage = null,
            sensorSummary = stringResource(R.string.sensor_device_summary, sensorParts, pressure),
        )
    }

    @Composable
    fun inComfortLight() = inComfortDark().copy(theme = DialTheme.Light)

    @Composable
    fun outsideComfortLight() = outsideComfortDark().copy(theme = DialTheme.Light)

    @Composable
    fun sensorError() = ComfortMeterUiState(
        displayTempF = 68f,
        displayHumidity = null,
        hasReading = true,
        comfortable = null,
        comfortMessage = null,
        theme = DialTheme.Dark,
        updatedAtMillis = now,
        statusMessage = stringResource(R.string.status_humidity_unavailable),
        isError = true,
        sensorSummary = stringResource(
            R.string.sensor_device_summary,
            stringResource(R.string.sensor_battery_temperature),
            "",
        ),
    )
}
