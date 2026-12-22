package nl.vlugverkoop

import io.ktor.server.application.*
import io.ktor.server.routing.*
import nl.vlugverkoop.database.connectDatabase
import nl.vlugverkoop.location.LocationResolver
import nl.vlugverkoop.pdok.PdokClient
import nl.vlugverkoop.rdw.RdwClient
import nl.vlugverkoop.repository.CarRepository
import nl.vlugverkoop.repository.DistrictRepository
import nl.vlugverkoop.repository.ListingRepository
import nl.vlugverkoop.repository.MotorcycleRepository
import nl.vlugverkoop.repository.ScooterRepository
import nl.vlugverkoop.repository.UserRepository
import nl.vlugverkoop.routes.accountRoutes
import nl.vlugverkoop.routes.carRoutes
import nl.vlugverkoop.routes.listingChangeRoutes
import nl.vlugverkoop.routes.listingRoutes
import nl.vlugverkoop.routes.motorcycleRoutes
import nl.vlugverkoop.routes.plateRoutes
import nl.vlugverkoop.routes.priceIndicationRoutes
import nl.vlugverkoop.routes.scooterRoutes
import nl.vlugverkoop.security.PasswordHasher
import nl.vlugverkoop.security.TokenService
import nl.vlugverkoop.security.configureSecurity

private const val DEFAULT_PASSWORD_COST = 12

/** The module named in application.yaml: the application with the real PDOK. */
fun Application.configureRouting() {
    configureRoutes(
        PdokClient.create(
            baseUrl = setting("pdok.baseUrl"),
            referer = setting("pdok.referer")
        )
    )
}

/** Builds everything. A test calls this with a fake PDOK, so it never uses the real service. */
fun Application.configureRoutes(pdokClient: PdokClient) {
    // The secret first: without it the server must not start, and nothing is reset
    val tokens = TokenService(environment.config.propertyOrNull("jwt.secret")?.getString().orEmpty())
    val passwords = PasswordHasher(
        environment.config.propertyOrNull("password.cost")?.getString()?.toInt() ?: DEFAULT_PASSWORD_COST
    )

    val database = connectDatabase(
        url = setting("database.url"),
        reset = environment.config.propertyOrNull("database.reset")?.getString().toBoolean(),
        passwords = passwords
    )

    // One HTTP client per outside service; closed when the server stops.
    val rdwClient = RdwClient.create()
    monitor.subscribe(ApplicationStopped) {
        rdwClient.close()
        pdokClient.close()
    }

    // One repository per vehicle type, shared by the normal routes and the price indication,
    // so a new or changed listing is also used when comparing prices.
    val carRepository = CarRepository(database)
    val scooterRepository = ScooterRepository(database)
    val motorcycleRepository = MotorcycleRepository(database)

    val users = UserRepository(database)
    val listings = ListingRepository(database)
    val districts = DistrictRepository(database)

    // Before the routes, because the routes use it
    configureSecurity(tokens, users)

    routing {
        accountRoutes(users, passwords, tokens)
        carRoutes(carRepository)
        scooterRoutes(scooterRepository)
        motorcycleRoutes(motorcycleRepository)
        priceIndicationRoutes(scooterRepository, carRepository, motorcycleRepository)
        plateRoutes(rdwClient)
        listingRoutes(listings, districts)
        listingChangeRoutes(listings, LocationResolver(districts, pdokClient))
    }
}

private fun Application.setting(name: String): String = environment.config.property(name).getString()
