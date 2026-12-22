package nl.vlugverkoop.pricing

import nl.vlugverkoop.model.Car

/**
 * Pricing rules for cars.
 *
 * - Every car is compared with every other car: we have no class like a speed class or a
 *   licence to split them on.
 * - Mileage counts lightly: a car easily drives 200,000 km or more, so 1,000 km is only a
 *   small part of its life.
 * - Age counts more: a car loses roughly 7% of its value every year.
 */
class CarPricingRules : PricingRules<Car> {

    override val percentPerYear: Double = PERCENT_PER_YEAR

    override val percentPer1000Km: Double = PERCENT_PER_1000_KM

    override fun isComparable(target: Car, other: Car): Boolean = true

    companion object {
        private const val PERCENT_PER_YEAR = 7.0
        private const val PERCENT_PER_1000_KM = 0.5
    }
}
