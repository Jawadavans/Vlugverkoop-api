package nl.vlugverkoop.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import nl.vlugverkoop.app.data.location.GeoPoint

/* What the app sends. Empty (null) fields are left out of the JSON. */

/** Not data classes: toString() of a data class would print the password. */
@Serializable
class LoginRequest(val email: String, val password: String)

@Serializable
class RegisterRequest(val email: String, val password: String, val displayName: String)

@Serializable
data class UpdateProfileRequest(val displayName: String)

/** The vehicle of a new or changed listing. The server decides ids and the plate colour. */
@Serializable
sealed interface VehicleInput

@Serializable
@SerialName("CAR")
data class CarInput(
    val brand: String,
    val model: String,
    val year: Int,
    val price: Double,
    val mileage: Int,
    val doors: Int
) : VehicleInput

@Serializable
@SerialName("MOTORCYCLE")
data class MotorcycleInput(
    val brand: String,
    val model: String,
    val year: Int,
    val price: Double,
    val mileage: Int,
    val engineCc: Int,
    val powerKw: Int,
    val style: MotorcycleStyle,
    val licenseCategory: LicenseCategory
) : VehicleInput

@Serializable
@SerialName("SCOOTER")
data class ScooterInput(
    val brand: String,
    val model: String,
    val year: Int,
    val price: Double,
    val mileage: Int,
    val maxSpeedKmh: Int
) : VehicleInput

/** A new listing: with a district picked by hand, or with the coordinates of the phone. */
@Serializable
data class NewListing(
    val vehicle: VehicleInput,
    val districtCode: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
)

/** @property version the version the seller was looking at; no district keeps the current one. */
@Serializable
data class ListingChange(
    val version: Int,
    val vehicle: VehicleInput,
    val districtCode: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
)

/** What to search for. Empty fields are not used. */
data class ListingFilter(
    val search: String = "",
    val type: VehicleType? = null,
    val minPrice: Double? = null,
    val maxPrice: Double? = null,
    /** The point to measure distances from, or null. */
    val origin: GeoPoint? = null,
    val maxDistanceKm: Int? = null
)
