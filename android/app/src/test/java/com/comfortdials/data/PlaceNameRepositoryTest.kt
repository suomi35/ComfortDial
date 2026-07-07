package com.comfortdials.data

import android.location.Address
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class PlaceNameRepositoryTest {

    @Test
    fun formatPlaceName_usesLocalityAndAdminArea() {
        val address = Address(Locale.US).apply {
            setLocality("Pasadena")
            setAdminArea("California")
        }

        assertEquals("Pasadena, California", formatPlaceName(address))
    }

    @Test
    fun formatPlaceName_fallsBackToCountry() {
        val address = Address(Locale.US).apply {
            setCountryName("United States")
        }

        assertEquals("United States", formatPlaceName(address))
    }

    @Test
    fun formatPlaceName_returnsNullWhenEmpty() {
        assertNull(formatPlaceName(Address(Locale.US)))
    }
}
