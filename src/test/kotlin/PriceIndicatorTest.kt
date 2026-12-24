package nl.vlugverkoop

import nl.vlugverkoop.model.Car
import nl.vlugverkoop.model.LicenseCategory
import nl.vlugverkoop.model.Motorcycle
import nl.vlugverkoop.model.MotorcycleStyle
import nl.vlugverkoop.model.Scooter
import nl.vlugverkoop.pricing.CarPricingRules
import nl.vlugverkoop.pricing.MotorcyclePricingRules
import nl.vlugverkoop.pricing.PriceIndicator
import nl.vlugverkoop.pricing.PriceLabel
import nl.vlugverkoop.pricing.ScooterPricingRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Unit tests for [PriceIndicator], with test data of their own instead of the seed data,
 * so every number in a test can be checked by hand.
 *
 * Scooter rules: 8% per year and 3% per 1,000 km. Car rules: 7% per year and 0.5% per 1,000 km.
 */
class PriceIndicatorTest {

    private val scooterIndicator = PriceIndicator(ScooterPricingRules())
    private val carIndicator = PriceIndicator(CarPricingRules())
    private val motorcycleIndicator = PriceIndicator(MotorcyclePricingRules())

    /** Creates a scooter. By default all scooters are the same, so no correction is needed. */
    private fun scooter(
        id: Int,
        price: Double = 1000.0,
        year: Int = 2020,
        mileage: Int = 5000,
        maxSpeedKmh: Int = 25
    ) = Scooter(id, "Brand", "Model", year, price, mileage, maxSpeedKmh)

    private fun car(id: Int, price: Double = 10000.0, mileage: Int = 50000) =
        Car(id, "Brand", "Model", 2020, price, mileage, 5)

    private fun motorcycle(id: Int, licenseCategory: LicenseCategory) =
        Motorcycle(id, "Brand", "Model", 2020, 5000.0, 10000, 125, 11, MotorcycleStyle.NAKED, licenseCategory)

    @Test
    fun `indication price is the median of the comparable prices`() {
        val target = scooter(1)

        // Odd number of prices: the middle one, so the 5000 that is far off does not matter
        val odd = listOf(target, scooter(2, 1000.0), scooter(3, 5000.0), scooter(4, 1200.0))
        assertEquals(1200, scooterIndicator.indicate(target, odd).indicationPrice)

        // Even number of prices: the average of the two middle ones, (1200 + 1400) / 2
        val even = odd + scooter(5, 1400.0)
        assertEquals(1300, scooterIndicator.indicate(target, even).indicationPrice)
    }

    @Test
    fun `price is corrected for the difference in building year`() {
        // Our scooter is 2 years newer: 1000 + 2 × 8% = 1160
        val newer = scooter(1, year = 2022)
        val olderOthers = listOf(newer, scooter(2, year = 2020), scooter(3, year = 2020))
        assertEquals(1160, scooterIndicator.indicate(newer, olderOthers).indicationPrice)

        // Our scooter is 2 years older: 1000 - 2 × 8% = 840
        val older = scooter(1, year = 2018)
        val newerOthers = listOf(older, scooter(2, year = 2020), scooter(3, year = 2020))
        assertEquals(840, scooterIndicator.indicate(older, newerOthers).indicationPrice)
    }

    @Test
    fun `price is corrected for mileage, and kilometres count less for cars than for scooters`() {
        // The others drove 10,000 km more. Scooter: 1000 + 10 × 3% = 1300
        val scooter = scooter(1, mileage = 5000)
        val scooters = listOf(scooter, scooter(2, mileage = 15000), scooter(3, mileage = 15000))
        assertEquals(1300, scooterIndicator.indicate(scooter, scooters).indicationPrice)

        // Same 10,000 km difference for a car: 10000 + 10 × 0.5% = 10500
        val car = car(1, mileage = 50000)
        val cars = listOf(car, car(2, mileage = 60000), car(3, mileage = 60000))
        assertEquals(10500, carIndicator.indicate(car, cars).indicationPrice)
    }

    @Test
    fun `correction factor stays between 0_5 and 1_5`() {
        // 5 years newer and 50,000 km less would be +190%, but the factor stops at 1.5
        val muchBetter = scooter(1, year = 2023, mileage = 0)
        val oldOthers = listOf(muchBetter, scooter(2, year = 2018, mileage = 50000), scooter(3, year = 2018, mileage = 50000))
        assertEquals(1500, scooterIndicator.indicate(muchBetter, oldOthers).indicationPrice)

        // The other way round, the factor stops at 0.5
        val muchWorse = scooter(1, year = 2018, mileage = 50000)
        val newOthers = listOf(muchWorse, scooter(2, year = 2023, mileage = 0), scooter(3, year = 2023, mileage = 0))
        assertEquals(500, scooterIndicator.indicate(muchWorse, newOthers).indicationPrice)
    }

    @Test
    fun `exactly 15 percent above or below is fair, just over it is not`() {
        // The others give an indication price of 1000
        fun indicationFor(askingPrice: Double) =
            scooterIndicator.indicate(scooter(1, askingPrice), listOf(scooter(2), scooter(3)))

        assertEquals(15.0, indicationFor(1150.0).differencePercent)
        assertEquals(PriceLabel.FAIR, indicationFor(1150.0).label)
        assertEquals(15.1, indicationFor(1151.0).differencePercent)
        assertEquals(PriceLabel.TOO_EXPENSIVE, indicationFor(1151.0).label)

        assertEquals(-15.0, indicationFor(850.0).differencePercent)
        assertEquals(PriceLabel.FAIR, indicationFor(850.0).label)
        assertEquals(-15.1, indicationFor(849.0).differencePercent)
        assertEquals(PriceLabel.GOOD_DEAL, indicationFor(849.0).label)
    }

    @Test
    fun `fewer than 2 comparable listings gives NOT_ENOUGH_DATA`() {
        val target = scooter(1, year = 2020)
        // Scooter 2 is comparable, scooter 3 is 6 years older, so too far away
        val listings = listOf(target, scooter(2, year = 2021), scooter(3, year = 2014))

        val result = scooterIndicator.indicate(target, listings)

        assertEquals(PriceLabel.NOT_ENOUGH_DATA, result.label)
        assertNull(result.indicationPrice)
        assertNull(result.differencePercent)
        assertEquals(listOf(2), result.comparedWithIds, "the listing itself is never compared")

        // Exactly 5 years apart still counts, so then there is enough data
        val withFiveYears = listings + scooter(4, year = 2015)
        assertEquals(listOf(2, 4), scooterIndicator.indicate(target, withFiveYears).comparedWithIds)
    }

    @Test
    fun `a 25 km per hour scooter is never compared with a 45 km per hour scooter`() {
        val slow = scooter(1, maxSpeedKmh = 25)
        val fast = listOf(scooter(2, maxSpeedKmh = 45), scooter(3, maxSpeedKmh = 45), scooter(4, maxSpeedKmh = 45))

        val onlyFast = scooterIndicator.indicate(slow, listOf(slow) + fast)
        assertEquals(PriceLabel.NOT_ENOUGH_DATA, onlyFast.label)
        assertEquals(emptyList(), onlyFast.comparedWithIds)

        val mixed = listOf(slow) + fast + scooter(5, maxSpeedKmh = 25) + scooter(6, maxSpeedKmh = 25)
        assertEquals(listOf(5, 6), scooterIndicator.indicate(slow, mixed).comparedWithIds)
    }

    @Test
    fun `motorcycles are only compared within the same licence category`() {
        val target = motorcycle(1, LicenseCategory.A1)
        val listings = listOf(
            target,
            motorcycle(2, LicenseCategory.A1),
            motorcycle(3, LicenseCategory.A2),
            motorcycle(4, LicenseCategory.A1),
            motorcycle(5, LicenseCategory.A)
        )

        assertEquals(listOf(2, 4), motorcycleIndicator.indicate(target, listings).comparedWithIds)
    }
}
