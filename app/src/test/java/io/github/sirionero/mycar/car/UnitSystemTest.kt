package io.github.sirionero.mycar.car

import org.junit.Assert.assertEquals
import org.junit.Test

class UnitSystemTest {

    @Test
    fun autoResolvesCountry() {
        assertEquals(ResolvedUnits.UK, UnitSystem.resolve(Units.AUTO, "GB"))
        assertEquals(ResolvedUnits.UK, UnitSystem.resolve(Units.AUTO, "IM"))
        assertEquals(ResolvedUnits.UK, UnitSystem.resolve(Units.AUTO, "JE"))
        assertEquals(ResolvedUnits.UK, UnitSystem.resolve(Units.AUTO, "GG"))
        assertEquals(ResolvedUnits.IMPERIAL, UnitSystem.resolve(Units.AUTO, "US"))
        assertEquals(ResolvedUnits.METRIC, UnitSystem.resolve(Units.AUTO, "IT"))
    }

    @Test
    fun ukFormatsYardsUnderTenthOfMileAndMilesAbove() {
        assertEquals("50" to "yd", UnitSystem.formatDistance(45.72, ResolvedUnits.UK))
        assertEquals("150" to "yd", UnitSystem.formatDistance(137.16, ResolvedUnits.UK))
        assertEquals("0.2" to "mi", UnitSystem.formatDistance(321.8688, ResolvedUnits.UK))
        assertEquals("12" to "mi", UnitSystem.formatDistance(19312.128, ResolvedUnits.UK))
    }

    @Test
    fun ukUsesCelsiusAndMph() {
        val uk = UnitSystem.resolve(Units.UK, "GB")
        assertEquals(false, uk.fahrenheit)
        assertEquals(true, uk.imperialDistances)
        assertEquals(true, uk.shortYards)

        val us = UnitSystem.resolve(Units.IMPERIAL, "US")
        assertEquals(true, us.fahrenheit)
        assertEquals(true, us.imperialDistances)
        assertEquals(false, us.shortYards)

        val metric = UnitSystem.resolve(Units.METRIC, "DE")
        assertEquals(false, metric.fahrenheit)
        assertEquals(false, metric.imperialDistances)
        assertEquals(false, metric.shortYards)
    }

}
