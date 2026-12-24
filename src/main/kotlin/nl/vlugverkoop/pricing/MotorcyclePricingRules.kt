package nl.vlugverkoop.pricing

import nl.vlugverkoop.model.Motorcycle

/**
 * Pricing rules for motorcycles.
 *
 * - Only motorcycles with the same licence category are compared: an A1 motorcycle is
 *   bought by different buyers than an A motorcycle, and the prices differ a lot.
 * - Mileage counts between a scooter and a car: a motorcycle usually lasts 50,000 to
 *   100,000 km, so every 1,000 km is worth about 1%.
 * - Age counts like a car: roughly 7% of the value every year.
 */
class MotorcyclePricingRules : PricingRules<Motorcycle> {

    override val percentPerYear: Double = PERCENT_PER_YEAR

    override val percentPer1000Km: Double = PERCENT_PER_1000_KM

    override fun isComparable(target: Motorcycle, other: Motorcycle): Boolean =
        target.licenseCategory == other.licenseCategory

    companion object {
        private const val PERCENT_PER_YEAR = 7.0
        private const val PERCENT_PER_1000_KM = 1.0
    }
}
