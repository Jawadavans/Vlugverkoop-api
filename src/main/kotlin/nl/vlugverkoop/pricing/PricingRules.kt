package nl.vlugverkoop.pricing

import nl.vlugverkoop.model.Vehicle

/**
 * The pricing rules for one vehicle type.
 *
 * [PriceIndicator] runs the same algorithm for every vehicle type. Only the parts that
 * differ per type live here: which listings may be compared, and how strongly age and
 * mileage change the price. Swapping one set of rules for another changes how the price
 * is calculated without changing the algorithm itself (the Strategy pattern).
 *
 * @param T the vehicle type these rules are for.
 */
interface PricingRules<T : Vehicle> {

    /** How many percent the price changes for every year of difference in building year. */
    val percentPerYear: Double

    /** How many percent the price changes for every 1,000 km of difference in mileage. */
    val percentPer1000Km: Double

    /**
     * Checks whether [other] is in the same class as [target], so its price says something
     * about the value of [target]. Building year and the listing itself are already handled
     * by [PriceIndicator]; this only checks what is special for the vehicle type.
     */
    fun isComparable(target: T, other: T): Boolean
}
