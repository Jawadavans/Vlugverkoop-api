package nl.vlugverkoop.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.pricing.CarPricingRules
import nl.vlugverkoop.pricing.MotorcyclePricingRules
import nl.vlugverkoop.pricing.PriceIndicator
import nl.vlugverkoop.pricing.ScooterPricingRules
import nl.vlugverkoop.repository.CarRepository
import nl.vlugverkoop.repository.MotorcycleRepository
import nl.vlugverkoop.repository.ScooterRepository

private const val SCOOTER_NOT_FOUND = "Scooter not found"
private const val CAR_NOT_FOUND = "Car not found"
private const val MOTORCYCLE_NOT_FOUND = "Motorcycle not found"

/**
 * The price indication endpoints for scooters, cars and motorcycles.
 *
 * Each endpoint uses the same [PriceIndicator] algorithm with the rules of its own
 * vehicle type. The repositories must be the same ones the other routes use, so new
 * and changed listings are part of the comparison.
 *
 * Error handling:
 * - 404 Not Found: the vehicle does not exist (body is a [ValidationErrorResponse]).
 * - 400 Bad Request: the id is not a whole number (body is a [ValidationErrorResponse]).
 */
fun Route.priceIndicationRoutes(
    scooters: ScooterRepository,
    cars: CarRepository,
    motorcycles: MotorcycleRepository
) {
    val scooterIndicator = PriceIndicator(ScooterPricingRules())
    val carIndicator = PriceIndicator(CarPricingRules())
    val motorcycleIndicator = PriceIndicator(MotorcyclePricingRules())

    // GET /scooters/{id}/price-indication → what this scooter is roughly worth
    get("/scooters/{id}/price-indication") {
        val id = call.parameters["id"]?.toIntOrNull()
        if (id == null) {
            call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_ID)))
            return@get
        }

        val scooter = scooters.getById(id)
        if (scooter == null) {
            call.respond(HttpStatusCode.NotFound, ValidationErrorResponse(listOf(SCOOTER_NOT_FOUND)))
            return@get
        }
        call.respond(scooterIndicator.indicate(scooter, scooters.getAll()))
    }

    // GET /cars/{id}/price-indication → what this car is roughly worth
    get("/cars/{id}/price-indication") {
        val id = call.parameters["id"]?.toIntOrNull()
        if (id == null) {
            call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_ID)))
            return@get
        }

        val car = cars.getById(id)
        if (car == null) {
            call.respond(HttpStatusCode.NotFound, ValidationErrorResponse(listOf(CAR_NOT_FOUND)))
            return@get
        }
        call.respond(carIndicator.indicate(car, cars.getAll()))
    }

    // GET /motorcycles/{id}/price-indication → what this motorcycle is roughly worth
    get("/motorcycles/{id}/price-indication") {
        val id = call.parameters["id"]?.toIntOrNull()
        if (id == null) {
            call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_ID)))
            return@get
        }

        val motorcycle = motorcycles.getById(id)
        if (motorcycle == null) {
            call.respond(HttpStatusCode.NotFound, ValidationErrorResponse(listOf(MOTORCYCLE_NOT_FOUND)))
            return@get
        }
        call.respond(motorcycleIndicator.indicate(motorcycle, motorcycles.getAll()))
    }
}
