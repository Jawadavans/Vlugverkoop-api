package nl.vlugverkoop.pricing

import nl.vlugverkoop.dto.PriceIndicationResponse
import nl.vlugverkoop.model.Vehicle
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Estimates what a listing is roughly worth by looking at comparable listings.
 *
 * The algorithm is the same for every vehicle type. What differs per type is passed in
 * as [rules], so one class works for scooters, cars and motorcycles:
 *
 * 1. Find comparable listings: same type, not the listing itself, at most
 *    [MAX_YEAR_DIFFERENCE] years apart, and in the same class according to [rules].
 * 2. Correct the price of each comparable listing to our listing, for the difference in
 *    building year and mileage.
 * 3. The median of the corrected prices is the indication price.
 * 4. Compare the asking price with the indication price and choose a [PriceLabel].
 *
 * @param T the vehicle type.
 * @property rules the pricing rules for that vehicle type.
 */
class PriceIndicator<T : Vehicle>(private val rules: PricingRules<T>) {

    /**
     * Calculates the price indication for [vehicle].
     *
     * @param allVehicles every listing of the same type; [vehicle] itself may be in it.
     */
    fun indicate(vehicle: T, allVehicles: List<T>): PriceIndicationResponse {
        // Step 1: find the comparable listings
        val comparables = allVehicles.filter { other ->
            other.id != vehicle.id &&
                abs(other.year - vehicle.year) <= MAX_YEAR_DIFFERENCE &&
                rules.isComparable(vehicle, other)
        }
        val comparedWithIds = comparables.map { it.id }

        if (comparables.size < MIN_COMPARABLES) {
            return PriceIndicationResponse(
                vehicleId = vehicle.id,
                askingPrice = vehicle.price,
                indicationPrice = null,
                differencePercent = null,
                label = PriceLabel.NOT_ENOUGH_DATA,
                comparedWithIds = comparedWithIds
            )
        }

        // Step 2: correct every price to our listing
        val correctedPrices = comparables.map { other -> other.price * correctionFactor(vehicle, other) }

        // Step 3: the median is the indication price, in whole euros
        val indicationPrice = median(correctedPrices).roundToInt()

        // Step 4: the difference in percent decides the label
        val differencePercent = roundToOneDecimal((vehicle.price - indicationPrice) / indicationPrice * 100)

        return PriceIndicationResponse(
            vehicleId = vehicle.id,
            askingPrice = vehicle.price,
            indicationPrice = indicationPrice,
            differencePercent = differencePercent,
            label = labelFor(differencePercent),
            comparedWithIds = comparedWithIds
        )
    }

    /**
     * Returns the number to multiply the price of [other] with, so it fits [target].
     *
     * If [target] is newer, the price goes up; if it is older, it goes down.
     * If [target] has fewer kilometres, the price goes up; if it has more, it goes down.
     * The factor stays between [MIN_FACTOR] and [MAX_FACTOR], so one very different
     * listing can never give a crazy price.
     *
     * Example: [target] is 1 year newer and has 2,000 km less, with 8% per year and
     * 3% per 1,000 km: 1 + 0.08 + 0.06 = 1.14, so the price goes up 14%.
     */
    private fun correctionFactor(target: T, other: T): Double {
        val yearsNewer = target.year - other.year
        val thousandKmLess = (other.mileage - target.mileage) / KM_PER_STEP

        val factor = 1.0 +
            yearsNewer * rules.percentPerYear / 100 +
            thousandKmLess * rules.percentPer1000Km / 100

        return factor.coerceIn(MIN_FACTOR, MAX_FACTOR)
    }

    /** Returns the middle value; with an even number of values, the average of the two middle ones. */
    private fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) {
            sorted[middle]
        } else {
            (sorted[middle - 1] + sorted[middle]) / 2
        }
    }

    /** Rounds to one decimal, e.g. 12.345 becomes 12.3. */
    private fun roundToOneDecimal(value: Double): Double = (value * 10).roundToInt() / 10.0

    /** Chooses the label. Exactly 15% above or below still counts as [PriceLabel.FAIR]. */
    private fun labelFor(differencePercent: Double): PriceLabel = when {
        differencePercent < -FAIR_MARGIN_PERCENT -> PriceLabel.GOOD_DEAL
        differencePercent > FAIR_MARGIN_PERCENT -> PriceLabel.TOO_EXPENSIVE
        else -> PriceLabel.FAIR
    }

    companion object {
        /** Listings more than 5 years apart are too different to compare. */
        const val MAX_YEAR_DIFFERENCE = 5

        /** With fewer than 2 comparable listings, one odd listing would decide the price. */
        const val MIN_COMPARABLES = 2

        /** The price of a comparable listing is never corrected below half of it. */
        const val MIN_FACTOR = 0.5

        /** The price of a comparable listing is never corrected above one and a half times it. */
        const val MAX_FACTOR = 1.5

        /** Up to 15% above or below the indication price counts as a fair price. */
        const val FAIR_MARGIN_PERCENT = 15.0

        /** Mileage is corrected per 1,000 km. */
        private const val KM_PER_STEP = 1000.0
    }
}
