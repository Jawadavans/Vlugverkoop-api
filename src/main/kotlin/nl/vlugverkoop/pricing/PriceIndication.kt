package nl.vlugverkoop.pricing

/**
 * The result of [PriceIndicator] for one listing.
 *
 * This is a domain object: it knows nothing about JSON or the app. The routes turn it
 * into a [nl.vlugverkoop.dto.PriceIndicationResponse] before sending it.
 *
 * @property vehicleId id of the listing the indication is for.
 * @property askingPrice the price the seller asks.
 * @property indicationPrice what the listing is roughly worth, in whole euros;
 *   null when the label is [PriceLabel.NOT_ENOUGH_DATA].
 * @property differencePercent how many percent the asking price is above (positive) or
 *   below (negative) the indication price, with one decimal; null when there is not enough data.
 * @property label the verdict on the asking price.
 * @property comparedWithIds ids of the listings the indication is based on.
 */
data class PriceIndication(
    val vehicleId: Int,
    val askingPrice: Double,
    val indicationPrice: Int?,
    val differencePercent: Double?,
    val label: PriceLabel,
    val comparedWithIds: List<Int>
)
