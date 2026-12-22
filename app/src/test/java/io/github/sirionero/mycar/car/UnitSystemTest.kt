package io.github.sirionero.mycar.car

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The units myCar shows: Automatic by the phone's region, and distances converted to them. */
class UnitSystemTest {

    @Test
    fun `automatic goes by the phone's region`() {
        assertEquals(ResolvedUnits.UK, UnitSystem.resolve(Units.AUTO, "GB"))
        assertEquals(ResolvedUnits.UK, UnitSystem.resolve(Units.AUTO, "IM"))
        assertEquals(ResolvedUnits.UK, UnitSystem.resolve(Units.AUTO, "JE"))
        assertEquals(ResolvedUnits.UK, UnitSystem.resolve(Units.AUTO, "GG"))
        assertEquals(ResolvedUnits.UK, UnitSystem.resolve(Units.AUTO, "gb"))
        assertEquals(ResolvedUnits.IMPERIAL, UnitSystem.resolve(Units.AUTO, "US"))
        assertEquals(ResolvedUnits.IMPERIAL, UnitSystem.resolve(Units.AUTO, "LR"))
        assertEquals(ResolvedUnits.IMPERIAL, UnitSystem.resolve(Units.AUTO, "MM"))
        assertEquals(ResolvedUnits.METRIC, UnitSystem.resolve(Units.AUTO, "IT"))
        assertEquals(ResolvedUnits.METRIC, UnitSystem.resolve(Units.AUTO, "IE"))
        assertEquals(ResolvedUnits.METRIC, UnitSystem.resolve(Units.AUTO, ""))
    }

    @Test
    fun `a choice made by hand wins over the region`() {
        assertEquals(ResolvedUnits.UK, UnitSystem.resolve(Units.UK, "IT"))
        assertEquals(ResolvedUnits.IMPERIAL, UnitSystem.resolve(Units.IMPERIAL, "GB"))
        assertEquals(ResolvedUnits.METRIC, UnitSystem.resolve(Units.METRIC, "US"))
    }

    @Test
    fun `the UK has miles, yards and mph with degrees Celsius`() {
        assertTrue(ResolvedUnits.UK.miles)
        assertTrue(ResolvedUnits.UK.yards)
        assertFalse(ResolvedUnits.UK.fahrenheit)
        assertTrue(ResolvedUnits.IMPERIAL.miles)
        assertFalse(ResolvedUnits.IMPERIAL.yards)
        assertTrue(ResolvedUnits.IMPERIAL.fahrenheit)
        assertFalse(ResolvedUnits.METRIC.miles)
        assertFalse(ResolvedUnits.METRIC.yards)
        assertFalse(ResolvedUnits.METRIC.fahrenheit)
    }

    @Test
    fun `the UK reads yards under a tenth of a mile and miles above`() {
        assertEquals("50" to DistanceUnit.YARDS, UnitSystem.distance(45.72, ResolvedUnits.UK, Locale.UK))
        assertEquals("90" to DistanceUnit.YARDS, UnitSystem.distance(80.0, ResolvedUnits.UK, Locale.UK))
        assertEquals("150" to DistanceUnit.YARDS, UnitSystem.distance(137.16, ResolvedUnits.UK, Locale.UK))
        assertEquals("0.2" to DistanceUnit.MILES, UnitSystem.distance(321.8688, ResolvedUnits.UK, Locale.UK))
        assertEquals("12" to DistanceUnit.MILES, UnitSystem.distance(19312.128, ResolvedUnits.UK, Locale.UK))
    }

    @Test
    fun `imperial and metric distances are rounded as before`() {
        assertEquals("150" to DistanceUnit.FEET, UnitSystem.distance(45.72, ResolvedUnits.IMPERIAL, Locale.US))
        assertEquals("0.2" to DistanceUnit.MILES, UnitSystem.distance(321.8688, ResolvedUnits.IMPERIAL, Locale.US))
        assertEquals("12" to DistanceUnit.MILES, UnitSystem.distance(19312.128, ResolvedUnits.IMPERIAL, Locale.US))
        assertEquals("120" to DistanceUnit.METERS, UnitSystem.distance(123.0, ResolvedUnits.METRIC, Locale.US))
        assertEquals("450" to DistanceUnit.METERS, UnitSystem.distance(440.0, ResolvedUnits.METRIC, Locale.US))
        assertEquals("1.5" to DistanceUnit.KILOMETERS, UnitSystem.distance(1500.0, ResolvedUnits.METRIC, Locale.US))
        assertEquals("25" to DistanceUnit.KILOMETERS, UnitSystem.distance(25_300.0, ResolvedUnits.METRIC, Locale.US))
    }

    @Test
    fun `the number is written the language's way`() {
        assertEquals("1,5" to DistanceUnit.KILOMETERS, UnitSystem.distance(1500.0, ResolvedUnits.METRIC, Locale.ITALY))
        assertEquals("0,2" to DistanceUnit.MILES, UnitSystem.distance(321.8688, ResolvedUnits.UK, Locale.GERMANY))
        assertEquals("0.2" to DistanceUnit.MILES, UnitSystem.distance(321.8688, ResolvedUnits.UK, Locale.UK))
    }
}
