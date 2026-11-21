package nl.vlugverkoop.dto

import kotlinx.serialization.Serializable
import nl.vlugverkoop.pricing.PriceIndication
import nl.vlugverkoop.pricing.PriceLabel

/**
 * The price indication of one listing, as it is sent to the Android app in JSON.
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
@Serializable
data class PriceIndicationResponse(
    val vehicleId: Int,
    val askingPrice: Double,
    val indicationPrice: Int?,
    val differencePercent: Double?,
    val label: PriceLabel,
    val comparedWithIds: List<Int>
)

/** Converts a PriceIndication into a PriceIndicationResponse. */
fun PriceIndication.toResponse(): PriceIndicationResponse = PriceIndicationResponse(
    vehicleId = vehicleId,
    askingPrice = askingPrice,
    indicationPrice = indicationPrice,
    differencePercent = differencePercent,
    label = label,
    comparedWithIds = comparedWithIds
)
