package com.comfortdials.data

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class WeatherRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: WeatherRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        repository = WeatherRepository(
            client = okhttp3.OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .url(
                            chain.request().url.newBuilder()
                                .scheme("http")
                                .host(server.hostName)
                                .port(server.port)
                                .build(),
                        )
                        .build()
                    chain.proceed(request)
                }
                .build(),
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun fetchSunSchedule_parsesSunriseAndSunset() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "utc_offset_seconds": 7200,
                  "current": {
                    "time": "2026-05-29T15:00",
                    "temperature_2m": 70.0,
                    "relative_humidity_2m": 50.0
                  },
                  "daily": {
                    "sunrise": ["2026-05-29T05:43", "2026-05-30T05:43"],
                    "sunset": ["2026-05-29T19:56", "2026-05-30T19:57"]
                  }
                }
                """.trimIndent(),
            ),
        )

        val schedule = repository.fetchSunSchedule(33.77, -118.20)

        assertEquals("2026-05-29T15:00", schedule.currentTimeIso)
        assertEquals("2026-05-29T05:43", schedule.todaySunriseIso)
        assertEquals("2026-05-29T19:56", schedule.todaySunsetIso)
        assertTrue(schedule.todaySunriseMillis < schedule.todaySunsetMillis)
        assertTrue(schedule.todaySunsetMillis < schedule.tomorrowSunriseMillis)
    }

    @Test
    fun fetchWeatherBundle_parsesCurrentConditionsAndSunTimes() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "utc_offset_seconds": -25200,
                  "current": {
                    "time": "2026-05-29T14:30",
                    "temperature_2m": 72.4,
                    "relative_humidity_2m": 58.0
                  },
                  "daily": {
                    "sunrise": ["2026-05-29T05:43", "2026-05-30T05:43"],
                    "sunset": ["2026-05-29T19:56", "2026-05-30T19:57"]
                  }
                }
                """.trimIndent(),
            ),
        )

        val bundle = repository.fetchWeatherBundle(34.05, -118.24)

        assertEquals(72.4f, bundle.reading.tempF, 0.01f)
        assertEquals(58f, bundle.reading.humidity, 0.01f)
        assertEquals("2026-05-29T14:30", bundle.sunSchedule.currentTimeIso)
    }
}
