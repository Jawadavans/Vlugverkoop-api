package nl.vlugverkoop.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * The same shapes as the JSON of the server. The app shows them directly: there is no second
 * set of classes to copy them into.
 */

@Serializable
data class User(val id: Int, val email: String, val displayName: String)

@Serializable
data class AuthResponse(val token: String, val user: User)

/** Another user as far as we may know: a name, never an email address. */
@Serializable
data class Person(val id: Int, val displayName: String)

/** The coordinates are the centre of the district: the app never gets the place of a vehicle. */
@Serializable
data class District(
    val name: String,
    val city: String,
    val centerLatitude: Double = 0.0,
    val centerLongitude: Double = 0.0
)

/** A district to pick by hand. */
@Serializable
data class DistrictChoice(
    val code: String,
    val name: String,
    val city: String,
    val centerLatitude: Double = 0.0,
    val centerLongitude: Double = 0.0
)

enum class VehicleType { CAR, MOTORCYCLE, SCOOTER }

enum class ListingStatus { AVAILABLE, RESERVED, SOLD, WITHDRAWN }

enum class MotorcycleStyle { NAKED, TOURING, SPORT, ENDURO, CHOPPER }

enum class LicenseCategory { A1, A2, A }

enum class PlateColor { BLUE, YELLOW }

/** The vehicle of a listing. In JSON the field "type" says which kind it is. */
@Serializable
sealed interface Vehicle {
    val brand: String
    val model: String
    val year: Int
    val price: Double
    val mileage: Int
    val estimatedValue: Double

    /** The number within its own kind (/cars/{id} and so on), not the number of the listing. */
    val id: Int
}

@Serializable
@SerialName("CAR")
data class Car(
    override val brand: String,
    override val model: String,
    override val year: Int,
    override val price: Double,
    override val mileage: Int,
    override val estimatedValue: Double,
    val doors: Int,
    override val id: Int = 0
) : Vehicle

@Serializable
@SerialName("MOTORCYCLE")
data class Motorcycle(
    override val brand: String,
    override val model: String,
    override val year: Int,
    override val price: Double,
    override val mileage: Int,
    override val estimatedValue: Double,
    val engineCc: Int,
    val powerKw: Int,
    val style: MotorcycleStyle,
    val licenseCategory: LicenseCategory,
    override val id: Int = 0
) : Vehicle

@Serializable
@SerialName("SCOOTER")
data class Scooter(
    override val brand: String,
    override val model: String,
    override val year: Int,
    override val price: Double,
    override val mileage: Int,
    override val estimatedValue: Double,
    val maxSpeedKmh: Int,
    val plateColor: PlateColor,
    override val id: Int = 0
) : Vehicle

val Vehicle.type: VehicleType
    get() = when (this) {
        is Car -> VehicleType.CAR
        is Motorcycle -> VehicleType.MOTORCYCLE
        is Scooter -> VehicleType.SCOOTER
    }

@Serializable
data class Listing(
    val id: Int,
    val status: ListingStatus,
    val version: Int,
    val price: Double,
    val seller: Person,
    val district: District,
    val vehicle: Vehicle,
    val photos: List<Int> = emptyList(),
    /** Only filled when searching from a point. */
    val distanceKm: Double? = null
) {
    val title: String get() = "${vehicle.brand} ${vehicle.model}"
}

enum class PriceLabel { GOOD_DEAL, FAIR, TOO_EXPENSIVE, NOT_ENOUGH_DATA }

/**
 * What the server thinks of an asking price, compared with similar vehicles.
 *
 * @property indicationPrice null when there is too little to compare with.
 * @property differencePercent how far the asking price is above (positive) or below the indication.
 */
@Serializable
data class PriceIndication(
    val label: PriceLabel,
    val indicationPrice: Int? = null,
    val differencePercent: Double? = null,
    val comparedWithIds: List<Int> = emptyList()
)

/**
 * What RDW knows about a licence plate. Exactly one of the three forms is filled,
 * the one that matches [vehicleType]. Fields RDW does not know are null or empty.
 */
@Serializable
data class PlateCheck(
    val vehicleType: VehicleType,
    val carForm: CarDetails? = null,
    val motorcycleForm: MotorcycleDetails? = null,
    val scooterForm: ScooterDetails? = null
)

@Serializable
data class CarDetails(val brand: String, val model: String, val year: Int? = null, val doors: Int? = null)

@Serializable
data class MotorcycleDetails(
    val brand: String,
    val model: String,
    val year: Int? = null,
    val engineCc: Int? = null,
    val powerKw: Int? = null
)

@Serializable
data class ScooterDetails(val brand: String, val model: String, val year: Int? = null, val maxSpeedKmh: Int? = null)
