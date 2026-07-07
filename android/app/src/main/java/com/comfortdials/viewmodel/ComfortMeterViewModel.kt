package com.comfortdials.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.comfortdials.data.DeviceSensorRepository
import com.comfortdials.data.GeoLocation
import com.comfortdials.data.LocationRepository
import com.comfortdials.data.SunThemeLogic
import com.comfortdials.data.WeatherRepository
import com.comfortdials.R
import com.comfortdials.model.DialTheme
import com.comfortdials.model.MeterConstants
import com.comfortdials.model.MeterGeometry
import com.comfortdials.model.SunSchedule
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

data class ComfortMeterUiState(
    val displayTempF: Float? = null,
    val displayHumidity: Float? = null,
    val hasReading: Boolean = false,
    val comfortable: Boolean? = null,
    val comfortMessage: String? = null,
    val theme: DialTheme = DialTheme.Dark,
    val updatedAtMillis: Long? = null,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val sensorSummary: String = "",
)

class ComfortMeterViewModel(application: Application) : AndroidViewModel(application) {
    private val app: Application = getApplication()
    private val sensorRepository = DeviceSensorRepository(application)
    private val weatherRepository = WeatherRepository()
    private val locationRepository = LocationRepository(application)

    private val _uiState = MutableStateFlow(
        ComfortMeterUiState(statusMessage = app.getString(R.string.status_waiting_sensors)),
    )
    val uiState: StateFlow<ComfortMeterUiState> = _uiState.asStateFlow()

    private var sunSchedule: SunSchedule? = null
    private var latestSensorTempF: Float? = null
    private var latestSensorHumidity: Float? = null
    private var sensorCapabilities = sensorRepository.capabilities
    private var location: GeoLocation? = null
    private var themeJob: Job? = null
    private var lastSensorUpdateMillis: Long = 0L

    init {
        applySunSchedule(SunThemeLogic.fallbackSchedule())
        observeSensors()
        startThemeRefresh()
    }

    fun onLocationPermissionGranted() {
        viewModelScope.launch {
            refreshSunSchedule(initial = true)
        }
    }

    private fun observeSensors() {
        viewModelScope.launch {
            sensorRepository.readings().collect { snapshot ->
                sensorCapabilities = snapshot
                latestSensorTempF = snapshot.tempF
                latestSensorHumidity = snapshot.humidity
                if (snapshot.tempF != null || snapshot.humidity != null) {
                    lastSensorUpdateMillis = System.currentTimeMillis()
                }
                _uiState.update { it.copy(sensorSummary = buildSensorSummary(snapshot)) }
                publishReading()
            }
        }
    }

    private fun startThemeRefresh() {
        viewModelScope.launch {
            refreshSunSchedule(initial = true)
            while (isActive) {
                delay(THEME_REFRESH_INTERVAL_MS.milliseconds)
                refreshSunSchedule(initial = false)
            }
        }
    }

    private suspend fun refreshSunSchedule(initial: Boolean) {
        runCatching {
            location = locationRepository.currentLocation() ?: location
            val coords = location
            if (coords != null) {
                applySunSchedule(weatherRepository.fetchSunSchedule(coords.latitude, coords.longitude))
            } else if (initial) {
                applySunSchedule(SunThemeLogic.fallbackSchedule())
            }
        }.onFailure {
            if (initial || sunSchedule == null) {
                applySunSchedule(SunThemeLogic.fallbackSchedule())
            }
        }
    }

    private fun publishReading() {
        val tempF = latestSensorTempF
        val humidity = latestSensorHumidity

        if (tempF == null || humidity == null) {
            restNeedles()
            _uiState.update {
                it.copy(
                    statusMessage = missingSensorMessage(tempF, humidity),
                    isError = sensorCapabilities.hasTemperatureSensor == false &&
                        sensorCapabilities.hasBarometer == false &&
                        sensorCapabilities.hasHumiditySensor == false,
                )
            }
            return
        }

        val polygon = MeterGeometry.comfortPolygon()
        val comfortable = MeterGeometry.inComfortZone(tempF, humidity, polygon)

        _uiState.update {
            it.copy(
                displayTempF = tempF,
                displayHumidity = humidity,
                hasReading = true,
                comfortable = comfortable,
                comfortMessage = if (comfortable) {
                    app.getString(R.string.comfort_in_zone)
                } else {
                    app.getString(R.string.comfort_outside_zone)
                },
                updatedAtMillis = lastSensorUpdateMillis.takeIf { ts -> ts > 0L },
                statusMessage = null,
                isError = false,
            )
        }
    }

    private fun missingSensorMessage(tempF: Float?, humidity: Float?): String {
        val missing = buildList {
            if (tempF == null && !sensorCapabilities.hasTemperatureSensor) {
                add(app.getString(R.string.sensor_temperature_sensor))
            } else if (tempF == null) {
                add(app.getString(R.string.sensor_temperature_reading))
            }
            if (humidity == null && !sensorCapabilities.hasHumiditySensor && !sensorCapabilities.hasBarometer) {
                add(app.getString(R.string.sensor_humidity_or_barometer))
            } else if (humidity == null) {
                add(app.getString(R.string.sensor_humidity_reading))
            }
        }
        return if (missing.isEmpty()) {
            app.getString(R.string.status_waiting_readings)
        } else {
            app.getString(
                R.string.status_waiting_for,
                missing.joinToString(app.getString(R.string.conjunction_and)),
            )
        }
    }

    private fun restNeedles() {
        _uiState.update {
            it.copy(
                displayTempF = MeterConstants.TEMP_MIN,
                displayHumidity = MeterConstants.HUMID_MIN,
                hasReading = false,
                comfortable = null,
                comfortMessage = null,
            )
        }
    }

    private fun applySunSchedule(schedule: SunSchedule) {
        sunSchedule = schedule
        scheduleTheme(schedule)
    }

    private fun scheduleTheme(schedule: SunSchedule) {
        themeJob?.cancel()
        val isDay = SunThemeLogic.isDaytime(schedule)
        _uiState.update {
            it.copy(theme = if (isDay) DialTheme.Light else DialTheme.Dark)
        }

        val now = System.currentTimeMillis()
        val nextAt = when {
            isDay -> schedule.todaySunsetMillis
            now < schedule.todaySunriseMillis -> schedule.todaySunriseMillis
            else -> schedule.tomorrowSunriseMillis
        }
        val delayMs = (nextAt - now + 500L).coerceAtLeast(0L)

        themeJob = viewModelScope.launch {
            delay(delayMs.milliseconds)
            refreshSunSchedule(initial = false)
        }
    }

    private fun buildSensorSummary(snapshot: com.comfortdials.data.SensorSnapshot): String {
        val parts = buildList {
            when {
                snapshot.hasTemperatureSensor -> add(app.getString(R.string.sensor_temperature_sensor))
                snapshot.tempFromBattery -> add(app.getString(R.string.sensor_battery_temperature))
            }
            if (snapshot.hasHumiditySensor) add(app.getString(R.string.sensor_humidity_sensor))
            if (snapshot.humidityFromBarometer) add(app.getString(R.string.sensor_barometer_humidity_scale))
            else if (snapshot.hasBarometer) add(app.getString(R.string.sensor_barometer))
        }
        if (parts.isEmpty()) return app.getString(R.string.sensor_none_detected)
        val deviceList = parts.joinToString(app.getString(R.string.list_separator))
        val pressure = snapshot.pressureHpa?.let {
            app.getString(R.string.sensor_pressure_suffix, it)
        } ?: ""
        return app.getString(R.string.sensor_device_summary, deviceList, pressure)
    }

    companion object {
        private const val THEME_REFRESH_INTERVAL_MS = 60 * 60 * 1000L
    }
}
