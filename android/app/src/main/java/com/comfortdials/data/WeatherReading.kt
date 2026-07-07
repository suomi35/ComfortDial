package com.comfortdials.data

import com.comfortdials.model.SunSchedule

data class WeatherReading(
    val tempF: Float,
    val humidity: Float,
    val fetchedAtMillis: Long = System.currentTimeMillis(),
)

data class WeatherBundle(
    val reading: WeatherReading,
    val sunSchedule: SunSchedule,
)
