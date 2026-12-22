package nl.vlugverkoop.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import nl.vlugverkoop.model.LicenseCategory
import nl.vlugverkoop.model.Motorcycle
import nl.vlugverkoop.model.MotorcycleStyle

/**
 * Data the Android app sends to create or update a motorcycle listing.
 * It has no id: the server decides the id.
 */
@Serializable
@SerialName("MOTORCYCLE")
data class CreateMotorcycleRequest(
    val brand: String,
    val model: String,
    val year: Int,
    val price: Double,
    val mileage: Int,
    val engineCc: Int,
    val powerKw: Int,
    val style: MotorcycleStyle,
    val licenseCategory: LicenseCategory
) : CreateVehicleRequest

/** Builds a motorcycle with the given [id] from this request. */
fun CreateMotorcycleRequest.toMotorcycle(id: Int): Motorcycle = Motorcycle(
    id = id,
    brand = brand.trim(),
    model = model.trim(),
    year = year,
    price = price,
    mileage = mileage,
    engineCc = engineCc,
    powerKw = powerKw,
    style = style,
    licenseCategory = licenseCategory
)
