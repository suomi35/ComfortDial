package com.comfortdials.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.comfortdials.model.MeterGeometry
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

data class SensorSnapshot(
    val tempF: Float? = null,
    val humidity: Float? = null,
    val pressureHpa: Float? = null,
    val hasHumidity: Boolean = false,
    val hasTemperature: Boolean = false,
    val hasBarometer: Boolean = false,
)

class DeviceSensorRepository(context: Context) {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    val humiditySensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_RELATIVE_HUMIDITY)
    val temperatureSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_AMBIENT_TEMPERATURE)
        ?: sensorManager.getDefaultSensor(Sensor.TYPE_TEMPERATURE)
    val barometerSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)

    val capabilities: SensorSnapshot
        get() = SensorSnapshot(
            hasHumidity = humiditySensor != null,
            hasTemperature = temperatureSensor != null,
            hasBarometer = barometerSensor != null,
        )

    fun readings(): Flow<SensorSnapshot> = callbackFlow {
        var tempC: Float? = null
        var humidity: Float? = null
        var pressure: Float? = null

        fun emitSnapshot() {
            trySend(
                SensorSnapshot(
                    tempF = tempC?.let(MeterGeometry::cToF),
                    humidity = humidity,
                    pressureHpa = pressure,
                    hasHumidity = humiditySensor != null,
                    hasTemperature = temperatureSensor != null,
                    hasBarometer = barometerSensor != null,
                ),
            )
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_RELATIVE_HUMIDITY -> humidity = event.values[0]
                    Sensor.TYPE_AMBIENT_TEMPERATURE, Sensor.TYPE_TEMPERATURE -> tempC = event.values[0]
                    Sensor.TYPE_PRESSURE -> pressure = event.values[0]
                }
                emitSnapshot()
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val sensors = listOfNotNull(humiditySensor, temperatureSensor, barometerSensor)
        if (sensors.isEmpty()) {
            trySend(capabilities)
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
        old.tempF == new.tempF && old.humidity == new.humidity && old.pressureHpa == new.pressureHpa
    }
}
