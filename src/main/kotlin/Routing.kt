package nl.vlugverkoop

import io.ktor.server.application.*
import io.ktor.server.routing.*
import nl.vlugverkoop.database.connectDatabase
import nl.vlugverkoop.rdw.RdwClient
import nl.vlugverkoop.repository.CarRepository
import nl.vlugverkoop.repository.ListingRepository
import nl.vlugverkoop.repository.MotorcycleRepository
import nl.vlugverkoop.repository.ScooterRepository
import nl.vlugverkoop.routes.carRoutes
import nl.vlugverkoop.routes.listingRoutes
import nl.vlugverkoop.routes.motorcycleRoutes
import nl.vlugverkoop.routes.plateRoutes
import nl.vlugverkoop.routes.priceIndicationRoutes
import nl.vlugverkoop.routes.scooterRoutes

fun Application.configureRouting() {
    val database = connectDatabase(
        url = environment.config.property("database.url").getString(),
        reset = environment.config.propertyOrNull("database.reset")?.getString().toBoolean()
    )

    // One HTTP client for all RDW lookups; closed when the server stops.
    val rdwClient = RdwClient.create()
    monitor.subscribe(ApplicationStopped) { rdwClient.close() }

    // One repository per vehicle type, shared by the normal routes and the price indication,
    // so a new or changed listing is also used when comparing prices.
    val carRepository = CarRepository(database)
    val scooterRepository = ScooterRepository(database)
    val motorcycleRepository = MotorcycleRepository(database)

    routing {
        carRoutes(carRepository)
        scooterRoutes(scooterRepository)
        motorcycleRoutes(motorcycleRepository)
        priceIndicationRoutes(scooterRepository, carRepository, motorcycleRepository)
        plateRoutes(rdwClient)
        listingRoutes(ListingRepository(database))
    }
}
