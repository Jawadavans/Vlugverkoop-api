package nl.vlugverkoop.app

import nl.vlugverkoop.app.data.model.LicenseCategory
import nl.vlugverkoop.app.data.model.MotorcycleInput
import nl.vlugverkoop.app.data.model.VehicleType
import nl.vlugverkoop.app.ui.form.Field
import nl.vlugverkoop.app.ui.form.ListingForm
import nl.vlugverkoop.app.ui.form.licenseFor
import nl.vlugverkoop.app.ui.form.toForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListingFormTest {
    private val motorcycle = ListingForm(
        type = VehicleType.MOTORCYCLE,
        brand = " Yamaha ",
        model = "MT-07",
        year = "2021",
        price = "6.500",
        mileage = "12000",
        engineCc = "689",
        powerKw = "54",
        districtCode = "WK1"
    )

    @Test
    fun `an empty form says what is missing`() {
        val errors = ListingForm().errors(currentYear = 2026, locationRequired = true)

        assertEquals(
            setOf(Field.BRAND, Field.MODEL, Field.YEAR, Field.PRICE, Field.MILEAGE, Field.DOORS, Field.LOCATION),
            errors.keys
        )
    }

    @Test
    fun `when changing a listing the place may stay empty`() {
        val errors = motorcycle.copy(districtCode = null).errors(2026, locationRequired = false)

        assertTrue(errors.isEmpty())
    }

    @Test
    fun `the limits are those of the server`() {
        val scooter = motorcycle.copy(type = VehicleType.SCOOTER, price = "25000")
        assertTrue(scooter.errors(2026, true).isEmpty())
        assertEquals(setOf(Field.PRICE), scooter.copy(price = "25000,01").errors(2026, true).keys)
        assertEquals(setOf(Field.YEAR), motorcycle.copy(year = "2027").errors(2026, true).keys)
        assertEquals(setOf(Field.ENGINE_CC), motorcycle.copy(engineCc = "49").errors(2026, true).keys)
        assertEquals(setOf(Field.BRAND), motorcycle.copy(brand = "x".repeat(51)).errors(2026, true).keys)
    }

    @Test
    fun `the licence follows from the engine`() {
        assertEquals(LicenseCategory.A1, licenseFor(125, 11))
        assertEquals(LicenseCategory.A2, licenseFor(126, 11))
        assertEquals(LicenseCategory.A2, licenseFor(125, 12))
        assertEquals(LicenseCategory.A2, licenseFor(650, 35))
        assertEquals(LicenseCategory.A, licenseFor(689, 54))
    }

    @Test
    fun `what is typed becomes the vehicle to send`() {
        val vehicle = motorcycle.toVehicle() as MotorcycleInput

        assertEquals("Yamaha", vehicle.brand)
        assertEquals(6_500.0, vehicle.price, 0.0)
        assertEquals(LicenseCategory.A, vehicle.licenseCategory)
    }

    @Test
    fun `editing shows a price that is read back the same`() {
        listOf(18_750.0, 1_395.5, 999.99).forEach { price ->
            val form = listing(price = price).toForm()

            assertEquals(price, form.toVehicle().let { (it as nl.vlugverkoop.app.data.model.CarInput).price }, 0.0)
        }
    }
}
