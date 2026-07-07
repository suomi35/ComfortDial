package com.comfortdials.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.comfortdials.R
import com.comfortdials.model.DialTheme
import com.comfortdials.viewmodel.ComfortMeterUiState

object PreviewSamples {
    private const val NOW = 1_740_000_000_000L

    @Composable
    fun waiting() = ComfortMeterUiState(
        theme = DialTheme.Dark,
        statusMessage = stringResource(R.string.status_waiting_sensors),
    )

    @Composable
    fun inComfortDark() = ComfortMeterUiState(
        displayTempF = 72f,
        displayHumidity = 62f,
        hasReading = true,
        comfortable = true,
        comfortMessage = stringResource(R.string.comfort_in_zone),
        theme = DialTheme.Dark,
        updatedAtMillis = NOW,
        sensorSummary = stringResource(R.string.using_device_sensors),
    )

    @Composable
    fun outsideComfortDark() = ComfortMeterUiState(
        displayTempF = 91.6f,
        displayHumidity = 49f,
        hasReading = true,
        comfortable = false,
        comfortMessage = stringResource(R.string.comfort_outside_zone),
        theme = DialTheme.Dark,
        updatedAtMillis = NOW,
        statusMessage = null,
        sensorSummary = stringResource(R.string.using_device_sensors),
    )

    @Composable
    fun inComfortLight() = inComfortDark().copy(theme = DialTheme.Light)

    @Composable
    fun sensorError() = ComfortMeterUiState(
        displayTempF = 68f,
        displayHumidity = null,
        hasReading = true,
        comfortable = null,
        comfortMessage = null,
        theme = DialTheme.Dark,
        updatedAtMillis = NOW,
        statusMessage = stringResource(R.string.status_humidity_unavailable),
        isError = true,
        sensorSummary = stringResource(R.string.using_device_sensors),
    )
}
