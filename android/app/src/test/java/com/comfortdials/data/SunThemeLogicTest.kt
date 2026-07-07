package com.comfortdials.data

import com.comfortdials.model.SunSchedule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SunThemeLogicTest {

    @Test
    fun isDaytime_trueBetweenSunriseAndSunset() {
        val schedule = SunSchedule(
            currentTimeIso = "2026-05-29T12:00",
            todaySunriseIso = "2026-05-29T06:00",
            todaySunsetIso = "2026-05-29T20:00",
            todaySunriseMillis = 0L,
            todaySunsetMillis = 0L,
            tomorrowSunriseMillis = 0L,
        )
        assertTrue(SunThemeLogic.isDaytime(schedule))
    }

    @Test
    fun isDaytime_falseAfterSunset() {
        val schedule = SunSchedule(
            currentTimeIso = "2026-05-29T21:00",
            todaySunriseIso = "2026-05-29T06:00",
            todaySunsetIso = "2026-05-29T20:00",
            todaySunriseMillis = 0L,
            todaySunsetMillis = 0L,
            tomorrowSunriseMillis = 0L,
        )
        assertFalse(SunThemeLogic.isDaytime(schedule))
    }

    @Test
    fun isDaytime_falseBeforeSunrise() {
        val schedule = SunSchedule(
            currentTimeIso = "2026-05-29T05:00",
            todaySunriseIso = "2026-05-29T06:00",
            todaySunsetIso = "2026-05-29T20:00",
            todaySunriseMillis = 0L,
            todaySunsetMillis = 0L,
            tomorrowSunriseMillis = 0L,
        )
        assertFalse(SunThemeLogic.isDaytime(schedule))
    }

    @Test
    fun isDaytime_falseAtSunsetBoundary() {
        val schedule = SunSchedule(
            currentTimeIso = "2026-05-29T20:00",
            todaySunriseIso = "2026-05-29T06:00",
            todaySunsetIso = "2026-05-29T20:00",
            todaySunriseMillis = 0L,
            todaySunsetMillis = 0L,
            tomorrowSunriseMillis = 0L,
        )
        assertFalse(SunThemeLogic.isDaytime(schedule))
    }

    @Test
    fun fallbackSchedule_hasOrderedSunTimes() {
        val schedule = SunThemeLogic.fallbackSchedule()
        assertTrue(schedule.todaySunriseMillis < schedule.todaySunsetMillis)
        assertTrue(schedule.todaySunsetMillis < schedule.tomorrowSunriseMillis)
    }
}
