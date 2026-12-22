package nl.vlugverkoop.dto

import kotlinx.serialization.Serializable
import nl.vlugverkoop.model.DistrictDetails

/** A district a seller can pick by hand. */
@Serializable
data class DistrictChoiceResponse(val code: String, val name: String, val city: String)

/** Converts a stored district into a choice for the app. */
fun DistrictDetails.toResponse(): DistrictChoiceResponse = DistrictChoiceResponse(code, name, city)
