package com.comfortdials.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import com.comfortdials.model.MeterConstants
import com.comfortdials.model.MeterGeometry
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

data class SensorSnapshot(
    val tempF: Float? = null,
    val humidity: Float? = null,
    val pressureHpa: Float? = null,
    val hasHumiditySensor: Boolean = false,
    val hasTemperatureSensor: Boolean = false,
    val hasBarometer: Boolean = false,
    val tempFromBattery: Boolean = false,
    /** True when humidity dial value is derived from barometer pressure. */
    val humidityFromBarometer: Boolean = false,
)

class DeviceSensorRepository(context: Context) {
    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    val humiditySensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_RELATIVE_HUMIDITY)
    val temperatureSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_AMBIENT_TEMPERATURE)
        ?: legacyTemperatureSensor(sensorManager)
    val barometerSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)

    val capabilities: SensorSnapshot
        get() = SensorSnapshot(
            hasHumiditySensor = humiditySensor != null,
            hasTemperatureSensor = temperatureSensor != null,
            hasBarometer = barometerSensor != null,
        )

    fun readings(): Flow<SensorSnapshot> = callbackFlow {
        var tempC: Float? = null
        var humidityRh: Float? = null
        var pressure: Float? = null

        fun emitSnapshot() {
            val hasRh = humidityRh != null
            val dialHumidity = humidityRh ?: pressure?.let(::pressureToHumidityDial)
            val batteryTempC = if (tempC == null && temperatureSensor == null) readBatteryTempC() else null
            val resolvedTempC = tempC ?: batteryTempC
            trySend(
                SensorSnapshot(
                    tempF = resolvedTempC?.let(MeterGeometry::cToF),
                    humidity = dialHumidity,
                    pressureHpa = pressure,
                    hasHumiditySensor = humiditySensor != null,
                    hasTemperatureSensor = temperatureSensor != null,
                    hasBarometer = barometerSensor != null,
                    tempFromBattery = tempC == null && batteryTempC != null,
                    humidityFromBarometer = !hasRh && dialHumidity != null,
                ),
            )
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when {
                    event.sensor.type == Sensor.TYPE_RELATIVE_HUMIDITY -> humidityRh = event.values[0]
                    event.sensor == temperatureSensor -> tempC = event.values[0]
                    event.sensor.type == Sensor.TYPE_PRESSURE -> pressure = event.values[0]
                }
                emitSnapshot()
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val sensors = listOfNotNull(humiditySensor, temperatureSensor, barometerSensor)
        if (sensors.isEmpty()) {
            emitSnapshot()
            close()
            return@callbackFlow
        }

        sensors.forEach { sensor ->
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
        emitSnapshot()

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }.distinctUntilChanged { old, new ->
        old.tempF == new.tempF &&
            old.humidity == new.humidity &&
            old.pressureHpa == new.pressureHpa &&
            old.humidityFromBarometer == new.humidityFromBarometer &&
            old.tempFromBattery == new.tempFromBattery
    }

    private fun readBatteryTempC(): Float? {
        val intent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val tenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        if (tenths == Int.MIN_VALUE) return null
        return tenths / 10f
    }

    companion object {
        /** Typical indoor/barometric range mapped onto the 20–100 %RH dial scale. */
        private const val PRESSURE_MIN_HPA = 980f
        private const val PRESSURE_MAX_HPA = 1040f

        fun pressureToHumidityDial(pressureHpa: Float): Float {
            val t = (pressureHpa - PRESSURE_MIN_HPA) / (PRESSURE_MAX_HPA - PRESSURE_MIN_HPA)
            val value = MeterConstants.HUMID_MIN + t * (MeterConstants.HUMID_MAX - MeterConstants.HUMID_MIN)
            return max(MeterConstants.HUMID_MIN, min(MeterConstants.HUMID_MAX, value))
        }
    }
}

@Suppress("DEPRECATION")
private fun legacyTemperatureSensor(sensorManager: SensorManager): Sensor? =
    sensorManager.getDefaultSensor(Sensor.TYPE_TEMPERATURE)
