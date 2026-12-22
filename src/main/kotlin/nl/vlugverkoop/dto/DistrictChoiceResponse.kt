package nl.vlugverkoop.dto

import kotlinx.serialization.Serializable
import nl.vlugverkoop.model.DistrictDetails

/** A district a user can pick by hand. The coordinates are its centre. */
@Serializable
data class DistrictChoiceResponse(
    val code: String,
    val name: String,
    val city: String,
    val centerLatitude: Double,
    val centerLongitude: Double
)

/** Converts a stored district into a choice for the app. */
fun DistrictDetails.toResponse(): DistrictChoiceResponse = DistrictChoiceResponse(code, name, city, centerLatitude, centerLongitude)
