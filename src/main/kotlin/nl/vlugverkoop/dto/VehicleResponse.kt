package nl.vlugverkoop.dto

import kotlinx.serialization.Serializable
import nl.vlugverkoop.model.Car
import nl.vlugverkoop.model.Motorcycle
import nl.vlugverkoop.model.Scooter
import nl.vlugverkoop.model.Vehicle

/**
 * The vehicle inside a listing: a car, a motorcycle or a scooter.
 *
 * In JSON the field "type" says which one it is (CAR, MOTORCYCLE or SCOOTER).
 * The /cars, /motorcycles and /scooters routes answer with the concrete class,
 * so their JSON has no "type" field and did not change.
 */
@Serializable
sealed interface VehicleResponse

/** Converts any vehicle into the response of its own type. */
fun Vehicle.toVehicleResponse(): VehicleResponse = when (this) {
    is Car -> toResponse()
    is Motorcycle -> toResponse()
    is Scooter -> toResponse()
    else -> error("Unknown vehicle type ${this::class.simpleName}")
}
