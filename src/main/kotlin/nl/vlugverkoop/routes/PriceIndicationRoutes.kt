package nl.vlugverkoop.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.dto.toResponse
import nl.vlugverkoop.model.Vehicle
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
 * The price indication endpoints for scooters, cars and motorcycles:
 * - GET /scooters/{id}/price-indication
 * - GET /cars/{id}/price-indication
 * - GET /motorcycles/{id}/price-indication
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
    priceIndicationRoute(
        basePath = "/scooters",
        notFoundMessage = SCOOTER_NOT_FOUND,
        indicator = PriceIndicator(ScooterPricingRules()),
        findById = scooters::getById,
        findAll = scooters::getAll
    )
    priceIndicationRoute(
        basePath = "/cars",
        notFoundMessage = CAR_NOT_FOUND,
        indicator = PriceIndicator(CarPricingRules()),
        findById = cars::getById,
        findAll = cars::getAll
    )
    priceIndicationRoute(
        basePath = "/motorcycles",
        notFoundMessage = MOTORCYCLE_NOT_FOUND,
        indicator = PriceIndicator(MotorcyclePricingRules()),
        findById = motorcycles::getById,
        findAll = motorcycles::getAll
    )
}

/**
 * Adds GET [basePath]/{id}/price-indication for one vehicle type.
 *
 * @param basePath the address of the vehicle type, e.g. "/scooters".
 * @param notFoundMessage the error message when no vehicle has the id.
 * @param indicator the price indicator with the rules of this vehicle type.
 * @param findById looks up one vehicle, e.g. `scooters::getById`.
 * @param findAll returns every vehicle of this type, e.g. `scooters::getAll`.
 */
private fun <T : Vehicle> Route.priceIndicationRoute(
    basePath: String,
    notFoundMessage: String,
    indicator: PriceIndicator<T>,
    findById: suspend (Int) -> T?,
    findAll: suspend () -> List<T>
) {
    get("$basePath/{id}/price-indication") {
        val id = call.parameters["id"]?.toIntOrNull()
        if (id == null) {
            call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_ID)))
            return@get
        }

        val vehicle = findById(id)
        if (vehicle == null) {
            call.respond(HttpStatusCode.NotFound, ValidationErrorResponse(listOf(notFoundMessage)))
            return@get
        }
        call.respond(indicator.indicate(vehicle, findAll()).toResponse())
    }
}
