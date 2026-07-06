package com.comfortdials.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.comfortdials.data.DeviceSensorRepository
import com.comfortdials.data.GeoLocation
import com.comfortdials.data.LocationRepository
import com.comfortdials.data.SunThemeLogic
import com.comfortdials.data.WeatherRepository
import com.comfortdials.model.ComfortReading
import com.comfortdials.model.DialTheme
import com.comfortdials.model.MeterConstants
import com.comfortdials.model.MeterGeometry
import com.comfortdials.model.ReadingSource
import com.comfortdials.model.SunSchedule
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ComfortMeterUiState(
    val displayTempF: Float? = null,
    val displayHumidity: Float? = null,
    val hasReading: Boolean = false,
    val comfortable: Boolean? = null,
    val comfortMessage: String? = null,
    val theme: DialTheme = DialTheme.Dark,
    val source: ReadingSource? = null,
    val updatedAtMillis: Long? = null,
    val statusMessage: String? = "Loading…",
    val isError: Boolean = false,
    val sensorSummary: String = "",
)

class ComfortMeterViewModel(application: Application) : AndroidViewModel(application) {
    private val sensorRepository = DeviceSensorRepository(application)
    private val weatherRepository = WeatherRepository()
    private val locationRepository = LocationRepository(application)

    private val _uiState = MutableStateFlow(ComfortMeterUiState())
    val uiState: StateFlow<ComfortMeterUiState> = _uiState.asStateFlow()

    private var sunSchedule: SunSchedule? = null
    private var latestSensorTempF: Float? = null
    private var latestSensorHumidity: Float? = null
    private var latestWeather: ComfortReading? = null
    private var location: GeoLocation? = null
    private var refreshJob: Job? = null
    private var themeJob: Job? = null

    init {
        observeSensors()
        startPeriodicRefresh()
    }

    fun onLocationPermissionGranted() {
        viewModelScope.launch {
            refreshAll(initial = true)
        }
    }

    private fun observeSensors() {
        viewModelScope.launch {
            sensorRepository.readings().collect { snapshot ->
                latestSensorTempF = snapshot.tempF
                latestSensorHumidity = snapshot.humidity
                val summary = buildSensorSummary(snapshot)
                _uiState.update { it.copy(sensorSummary = summary) }
                publishReading()
            }
        }
    }

    private fun startPeriodicRefresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            refreshAll(initial = true)
            while (isActive) {
                delay(REFRESH_INTERVAL_MS)
                refreshAll(initial = false)
            }
        }
    }

    private suspend fun refreshAll(initial: Boolean) {
        runCatching {
            location = locationRepository.currentLocation() ?: location
            val coords = location
            if (coords != null) {
                val (weather, sun) = weatherRepository.fetch(coords.latitude, coords.longitude)
                latestWeather = weather
                applySunSchedule(sun)
            } else if (initial) {
                applySunSchedule(SunThemeLogic.fallbackSchedule())
            }
            publishReading()
        }.onFailure { error ->
            if (initial) {
                applySunSchedule(SunThemeLogic.fallbackSchedule())
                restNeedles()
                _uiState.update {
                    it.copy(
                        statusMessage = "Could not load weather: ${error.message}",
                        isError = true,
                        hasReading = false,
                        comfortMessage = null,
                    )
                }
            }
        }
    }

    private fun publishReading() {
        val tempF = latestSensorTempF ?: latestWeather?.tempF
        val humidity = latestSensorHumidity ?: latestWeather?.humidity
        val source = when {
            latestSensorTempF != null && latestSensorHumidity != null -> ReadingSource.DeviceSensors
            latestSensorHumidity != null && latestWeather != null -> ReadingSource.DeviceSensors
            latestSensorTempF != null && latestWeather != null -> ReadingSource.DeviceSensors
            latestWeather != null -> ReadingSource.WeatherApi
            else -> null
        }

        if (tempF == null || humidity == null) {
            restNeedles()
            _uiState.update {
                it.copy(
                    statusMessage = when {
                        location == null -> "Waiting for location for sun times and weather fallback…"
                        latestSensorHumidity == null && latestSensorTempF == null && latestWeather == null ->
                            "Waiting for sensor or weather data…"
                        else -> "Waiting for complete temperature and humidity readings…"
                    },
                    isError = false,
                )
            }
            return
        }

        val polygon = MeterGeometry.comfortPolygon()
        val comfortable = MeterGeometry.inComfortZone(tempF, humidity, polygon)
        val updatedAt = maxOf(
            latestWeather?.updatedAtMillis ?: 0L,
            System.currentTimeMillis(),
        )

        _uiState.update {
            it.copy(
                displayTempF = tempF,
                displayHumidity = humidity,
                hasReading = true,
                comfortable = comfortable,
                comfortMessage = if (comfortable) "In comfort zone" else "Outside comfort zone",
                source = source,
                updatedAtMillis = updatedAt,
                statusMessage = null,
                isError = false,
            )
        }
    }

    private fun restNeedles() {
        _uiState.update {
            it.copy(
                displayTempF = MeterConstants.tempMin,
                displayHumidity = MeterConstants.humidMin,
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
            delay(delayMs)
            refreshAll(initial = false)
        }
    }

    private fun buildSensorSummary(snapshot: com.comfortdials.data.SensorSnapshot): String {
        val parts = buildList {
            if (snapshot.hasHumidity) add("humidity sensor")
            if (snapshot.hasTemperature) add("temperature sensor")
            if (snapshot.hasBarometer) add("barometer")
        }
        if (parts.isEmpty()) return "No environmental sensors detected"
        val pressure = snapshot.pressureHpa?.let { " · %.1f hPa".format(it) } ?: ""
        return "Using ${parts.joinToString(", ")}$pressure"
    }

    companion object {
        private const val REFRESH_INTERVAL_MS = 60_000L
    }
}
