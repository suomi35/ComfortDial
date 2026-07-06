package com.comfortdials.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OpenMeteoResponse(
    val current: CurrentWeather? = null,
    val daily: DailySun? = null,
    @SerialName("utc_offset_seconds") val utcOffsetSeconds: Int? = null,
)

@Serializable
data class CurrentWeather(
    val time: String,
    @SerialName("temperature_2m") val temperature2m: Float,
    @SerialName("relative_humidity_2m") val relativeHumidity2m: Float,
)

@Serializable
data class DailySun(
    val sunrise: List<String> = emptyList(),
    val sunset: List<String> = emptyList(),
)
