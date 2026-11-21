package nl.vlugverkoop.pricing

import nl.vlugverkoop.model.Scooter

/**
 * Pricing rules for scooters.
 *
 * - Only scooters with the same top speed are compared: a 25 km/h scooter (blue plate)
 *   and a 45 km/h scooter (yellow plate) need a different licence and insurance, so they
 *   are a different market.
 * - Mileage counts heavily: a scooter is built for short trips and is often worn out after
 *   20,000 to 30,000 km, so every 1,000 km is a large part of its life.
 * - Age counts heavily too: a cheap scooter loses a lot of value every year.
 */
class ScooterPricingRules : PricingRules<Scooter> {

    override val percentPerYear: Double = PERCENT_PER_YEAR

    override val percentPer1000Km: Double = PERCENT_PER_1000_KM

    override fun isComparable(target: Scooter, other: Scooter): Boolean =
        target.maxSpeedKmh == other.maxSpeedKmh

    companion object {
        private const val PERCENT_PER_YEAR = 8.0
        private const val PERCENT_PER_1000_KM = 3.0
    }
}
