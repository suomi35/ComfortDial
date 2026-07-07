package com.comfortdials.viewmodel

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.comfortdials.R
import com.comfortdials.data.DataSourcePreferences
import com.comfortdials.data.DeviceSensorRepository
import com.comfortdials.data.GeoLocation
import com.comfortdials.data.LocationRepository
import com.comfortdials.data.PlaceNameRepository
import com.comfortdials.data.SunThemeLogic
import com.comfortdials.data.WeatherRepository
import com.comfortdials.model.DataSource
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
    val dataSource: DataSource = DataSource.Device,
    val settingsOpen: Boolean = false,
    val requestLocationPermission: Boolean = false,
)

class ComfortMeterViewModel(application: Application) : AndroidViewModel(application) {
    private val app: Application = getApplication()
    private val sensorRepository = DeviceSensorRepository(application)
    private val weatherRepository = WeatherRepository()
    private val locationRepository = LocationRepository(application)
    private val placeNameRepository = PlaceNameRepository(application)
    private val dataSourcePreferences = DataSourcePreferences(application)

    private val _uiState = MutableStateFlow(
        ComfortMeterUiState(statusMessage = app.getString(R.string.status_waiting_sensors)),
    )
    val uiState: StateFlow<ComfortMeterUiState> = _uiState.asStateFlow()

    private var dataSource = dataSourcePreferences.get()
    private var sunSchedule: SunSchedule? = null
    private var latestSensorTempF: Float? = null
    private var latestSensorHumidity: Float? = null
    private var latestWeatherTempF: Float? = null
    private var latestWeatherHumidity: Float? = null
    private var sensorCapabilities = sensorRepository.capabilities
    private var location: GeoLocation? = null
    private var themeJob: Job? = null
    private var weatherJob: Job? = null
    private var lastReadingUpdateMillis: Long = 0L

    init {
        applySunSchedule(SunThemeLogic.fallbackSchedule())
        observeSensors()
        _uiState.update { it.copy(dataSource = dataSource) }
        when (dataSource) {
            DataSource.Device -> {
                startThemeRefresh()
                publishReading()
            }
            DataSource.Location -> startWeatherRefresh()
        }
    }

    fun openSettings() {
        _uiState.update { it.copy(settingsOpen = true) }
    }

    fun dismissSettings() {
        _uiState.update { it.copy(settingsOpen = false) }
    }

    fun setDataSource(source: DataSource) {
        if (source == dataSource) {
            dismissSettings()
            return
        }
        dataSource = source
        dataSourcePreferences.set(source)
        weatherJob?.cancel()
        _uiState.update {
            it.copy(
                dataSource = source,
                settingsOpen = false,
                requestLocationPermission = false,
            )
        }
        when (source) {
            DataSource.Device -> {
                _uiState.update { it.copy(sensorSummary = app.getString(R.string.using_device_sensors)) }
                startThemeRefresh()
                publishReading()
            }
            DataSource.Location -> {
                themeJob?.cancel()
                startWeatherRefresh()
            }
        }
    }

    fun onLocationPermissionGranted() {
        _uiState.update { it.copy(requestLocationPermission = false) }
        if (dataSource == DataSource.Location) {
            viewModelScope.launch { refreshWeatherReading(initial = true) }
        } else {
            viewModelScope.launch { refreshSunSchedule(initial = true) }
        }
    }

    fun onLocationPermissionDenied() {
        _uiState.update {
            it.copy(
                requestLocationPermission = false,
                statusMessage = app.getString(R.string.status_location_permission_needed),
                isError = true,
            )
        }
        restNeedles()
    }

    fun consumeLocationPermissionRequest() {
        _uiState.update { it.copy(requestLocationPermission = false) }
    }

    private fun observeSensors() {
        viewModelScope.launch {
            sensorRepository.readings().collect { snapshot ->
                sensorCapabilities = snapshot
                latestSensorTempF = snapshot.tempF
                latestSensorHumidity = snapshot.humidity
                if (dataSource == DataSource.Device) {
                    if (snapshot.tempF != null || snapshot.humidity != null) {
                        lastReadingUpdateMillis = System.currentTimeMillis()
                    }
                    _uiState.update { it.copy(sensorSummary = app.getString(R.string.using_device_sensors)) }
                    publishReading()
                }
            }
        }
    }

    private fun startThemeRefresh() {
        if (dataSource != DataSource.Device) return
        themeJob?.cancel()
        viewModelScope.launch {
            refreshSunSchedule(initial = true)
            while (isActive && dataSource == DataSource.Device) {
                delay(THEME_REFRESH_INTERVAL_MS.milliseconds)
                refreshSunSchedule(initial = false)
            }
        }
    }

    private fun startWeatherRefresh() {
        weatherJob?.cancel()
        weatherJob = viewModelScope.launch {
            refreshWeatherReading(initial = true)
            while (isActive && dataSource == DataSource.Location) {
                delay(WEATHER_REFRESH_INTERVAL_MS.milliseconds)
                refreshWeatherReading(initial = false)
            }
        }
    }

    private suspend fun refreshSunSchedule(initial: Boolean) {
        if (!hasLocationPermission()) {
            if (initial || sunSchedule == null) {
                applySunSchedule(SunThemeLogic.fallbackSchedule())
            }
            return
        }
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

    private suspend fun refreshWeatherReading(initial: Boolean) {
        if (!hasLocationPermission()) {
            restNeedles()
            _uiState.update {
                it.copy(
                    statusMessage = app.getString(R.string.status_location_permission_needed),
                    isError = true,
                    requestLocationPermission = true,
                    sensorSummary = "",
                )
            }
            return
        }

        runCatching {
            location = locationRepository.currentLocation() ?: location
            val coords = location ?: run {
                restNeedles()
                _uiState.update {
                    it.copy(
                        statusMessage = app.getString(R.string.status_waiting_location),
                        isError = false,
                        sensorSummary = "",
                    )
                }
                return
            }

            val bundle = weatherRepository.fetchWeatherBundle(coords.latitude, coords.longitude)
            latestWeatherTempF = bundle.reading.tempF
            latestWeatherHumidity = bundle.reading.humidity
            lastReadingUpdateMillis = bundle.reading.fetchedAtMillis
            applySunSchedule(bundle.sunSchedule)
            val placeName = placeNameRepository.placeName(coords.latitude, coords.longitude)
            _uiState.update {
                it.copy(
                    sensorSummary = placeName ?: app.getString(R.string.weather_location_unknown),
                )
            }
            publishReading()
        }.onFailure { error ->
            if (initial) {
                restNeedles()
            }
            _uiState.update {
                it.copy(
                    statusMessage = app.getString(R.string.status_weather_fetch_failed, error.message ?: ""),
                    isError = true,
                    sensorSummary = "",
                )
            }
        }
    }

    private fun publishReading() {
        val tempF: Float?
        val humidity: Float?

        when (dataSource) {
            DataSource.Device -> {
                tempF = latestSensorTempF
                humidity = latestSensorHumidity
            }
            DataSource.Location -> {
                tempF = latestWeatherTempF
                humidity = latestWeatherHumidity
            }
        }

        if (tempF == null || humidity == null) {
            restNeedles()
            _uiState.update {
                it.copy(
                    statusMessage = when (dataSource) {
                        DataSource.Device -> missingSensorMessage(tempF, humidity)
                        DataSource.Location -> app.getString(R.string.status_waiting_weather)
                    },
                    isError = dataSource == DataSource.Device &&
                        sensorCapabilities.hasTemperatureSensor == false &&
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
                updatedAtMillis = lastReadingUpdateMillis.takeIf { ts -> ts > 0L },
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

        if (dataSource != DataSource.Device) return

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

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        private const val THEME_REFRESH_INTERVAL_MS = 60 * 60 * 1000L
        private const val WEATHER_REFRESH_INTERVAL_MS = 60_000L
    }
}
