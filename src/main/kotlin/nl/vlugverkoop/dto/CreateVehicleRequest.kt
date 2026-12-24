package nl.vlugverkoop.dto

import kotlinx.serialization.Serializable
import nl.vlugverkoop.model.Vehicle

/**
 * The vehicle the app sends for a listing: a car, a motorcycle or a scooter.
 * In JSON the field "type" says which one it is (CAR, MOTORCYCLE or SCOOTER).
 *
 * The /cars, /motorcycles and /scooters routes receive the concrete class, so their JSON
 * has no "type" field and did not change.
 */
@Serializable
sealed interface CreateVehicleRequest

/**
 * Builds the vehicle of this request and checks it with the validation of its own type.
 *
 * The vehicle is null when it cannot even be built (a scooter with another top speed than
 * 25 or 45); then the message from the constructor is the only error.
 */
fun CreateVehicleRequest.validated(): Pair<Vehicle?, List<String>> = try {
    // The id is not used: the database chooses it
    when (this) {
        is CreateCarRequest -> toCar(0).let { it to it.validate() }
        is CreateMotorcycleRequest -> toMotorcycle(0).let { it to it.validate() }
        is CreateScooterRequest -> toScooter(0).let { it to it.validate() }
    }
} catch (e: IllegalArgumentException) {
    null to listOf(e.message ?: "invalid vehicle data")
}
