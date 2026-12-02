package com.example

import com.example.util.FitzpatrickSkinType
import com.example.util.UnitFormatters
import com.example.util.UnitSystem
import com.example.util.UvCategory
import com.example.util.VancouverTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun unitFormatters_convertMetricAndImperial() {
        assertEquals("3.4 m", UnitFormatters.formatHeight(3.4, UnitSystem.METRIC))
        assertEquals("11.2 ft", UnitFormatters.formatHeight(3.4, UnitSystem.IMPERIAL))
        assertEquals("15.0°C", UnitFormatters.formatTemperature(15.0, UnitSystem.METRIC))
        assertEquals("59.0°F", UnitFormatters.formatTemperature(15.0, UnitSystem.IMPERIAL))
        assertEquals("NW", UnitFormatters.formatCompassDirection(315))
    }

    @Test
    fun uvClassificationAndFitzpatrickBurnTimes() {
        assertEquals(UvCategory.LOW, UnitFormatters.classifyUv(2.0))
        assertEquals(UvCategory.MODERATE, UnitFormatters.classifyUv(4.5))
        assertEquals(UvCategory.HIGH, UnitFormatters.classifyUv(6.8))
        assertEquals(UvCategory.VERY_HIGH, UnitFormatters.classifyUv(9.2))
        assertEquals(UvCategory.EXTREME, UnitFormatters.classifyUv(11.5))

        assertNull(UnitFormatters.safeSunMinutes(0.2, FitzpatrickSkinType.TYPE_2))
        assertEquals(33, UnitFormatters.safeSunMinutes(5.0, FitzpatrickSkinType.TYPE_2))
    }

    @Test
    fun vancouverTime_parsesUtcToLocalPdt() {
        val utcEpoch = VancouverTime.parseUtcIsoToEpoch("2026-06-15T19:00:00Z")
        assertNotNull(utcEpoch)
        assertEquals("12:00 PM", VancouverTime.formatTime12h(utcEpoch!!))
        assertEquals("2h 45m", VancouverTime.formatCountdown((2 * 60 + 45) * 60_000L))
    }
}
