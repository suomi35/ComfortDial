package com.comfortdials.data

import com.comfortdials.model.SunSchedule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Fetches sunrise/sunset for dial theming only — not used for meter readings. */
class WeatherRepository(
    private val client: OkHttpClient = OkHttpClient(),
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    suspend fun fetchSunSchedule(lat: Double, lon: Double): SunSchedule = withContext(Dispatchers.IO) {
        val url = "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", lat.toString())
            .addQueryParameter("longitude", lon.toString())
            .addQueryParameter("daily", "sunrise,sunset")
            .addQueryParameter("forecast_days", "2")
            .addQueryParameter("timezone", "auto")
            .build()

        val request = Request.Builder().url(url).get().build()
        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            error("Sun schedule API returned ${response.code}")
        }

        val body = response.body?.string() ?: error("Empty sun schedule response")
        val data = json.decodeFromString<OpenMeteoResponse>(body)
        val daily = data.daily ?: error("No daily data in response")
        if (daily.sunrise.size < 2 || daily.sunset.size < 2) {
            error("No sunrise/sunset in response")
        }
        val offset = data.utcOffsetSeconds ?: error("No timezone offset in response")
        val currentTime = data.current?.time ?: run {
            val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
            java.time.ZonedDateTime.now(ZoneOffset.ofTotalSeconds(offset)).format(formatter)
        }

        SunSchedule(
            currentTimeIso = currentTime,
            todaySunriseIso = daily.sunrise[0],
            todaySunsetIso = daily.sunset[0],
            todaySunriseMillis = locationIsoToMillis(daily.sunrise[0], offset),
            todaySunsetMillis = locationIsoToMillis(daily.sunset[0], offset),
            tomorrowSunriseMillis = locationIsoToMillis(daily.sunrise[1], offset),
        )
    }

    private fun locationIsoToMillis(iso: String, utcOffsetSeconds: Int): Long {
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
        val local = LocalDateTime.parse(iso, formatter)
        return local.toInstant(ZoneOffset.ofTotalSeconds(utcOffsetSeconds)).toEpochMilli()
    }
}

object SunThemeLogic {
    private fun localTimeMinutes(iso: String): Int {
        val time = iso.substringAfter('T')
        val parts = time.split(':')
        return parts[0].toInt() * 60 + parts[1].toInt()
    }

    fun isDaytime(schedule: SunSchedule): Boolean {
        val now = localTimeMinutes(schedule.currentTimeIso)
        val rise = localTimeMinutes(schedule.todaySunriseIso)
        val set = localTimeMinutes(schedule.todaySunsetIso)
        return now in rise until set
    }

    fun fallbackSchedule(nowMillis: Long = System.currentTimeMillis()): SunSchedule {
        val now = java.time.Instant.ofEpochMilli(nowMillis)
            .atZone(java.time.ZoneId.systemDefault())
        val date = now.toLocalDate()
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
        val sunrise = date.atTime(6, 0)
        val sunset = date.atTime(20, 0)
        val tomorrowSunrise = date.plusDays(1).atTime(6, 0)
        return SunSchedule(
            currentTimeIso = now.format(formatter),
            todaySunriseIso = sunrise.format(formatter),
            todaySunsetIso = sunset.format(formatter),
            todaySunriseMillis = sunrise.atZone(now.zone).toInstant().toEpochMilli(),
            todaySunsetMillis = sunset.atZone(now.zone).toInstant().toEpochMilli(),
            tomorrowSunriseMillis = tomorrowSunrise.atZone(now.zone).toInstant().toEpochMilli(),
        )
    }
}
