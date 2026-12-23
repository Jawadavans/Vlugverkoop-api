package nl.vlugverkoop

import io.ktor.server.application.*
import io.ktor.server.routing.*
import nl.vlugverkoop.database.connectDatabase
import nl.vlugverkoop.location.LocationResolver
import nl.vlugverkoop.pdok.PdokClient
import nl.vlugverkoop.photo.PhotoStorage
import nl.vlugverkoop.repository.PhotoRepository
import nl.vlugverkoop.repository.FavoriteRepository
import nl.vlugverkoop.repository.SavedSearchRepository
import nl.vlugverkoop.routes.accountExtraRoutes
import nl.vlugverkoop.routes.photoRoutes
import java.nio.file.Path
import nl.vlugverkoop.rdw.RdwClient
import nl.vlugverkoop.reservation.ReservationService
import nl.vlugverkoop.reservation.startExpiryTask
import nl.vlugverkoop.reservation.startPeriodicTask
import nl.vlugverkoop.repository.CarRepository
import nl.vlugverkoop.repository.DistrictRepository
import nl.vlugverkoop.repository.ListingRepository
import nl.vlugverkoop.repository.LiveLocationRepository
import nl.vlugverkoop.repository.MotorcycleRepository
import nl.vlugverkoop.repository.ReservationRepository
import nl.vlugverkoop.repository.ReportRepository
import nl.vlugverkoop.repository.ReviewRepository
import nl.vlugverkoop.routes.reviewRoutes
import nl.vlugverkoop.repository.ScooterRepository
import nl.vlugverkoop.repository.UserRepository
import nl.vlugverkoop.routes.accountRoutes
import nl.vlugverkoop.repository.ChatRepository
import nl.vlugverkoop.routes.carRoutes
import nl.vlugverkoop.routes.chatRoutes
import nl.vlugverkoop.routes.listingChangeRoutes
import nl.vlugverkoop.routes.listingRoutes
import nl.vlugverkoop.routes.liveLocationRoutes
import nl.vlugverkoop.routes.motorcycleRoutes
import nl.vlugverkoop.routes.plateRoutes
import nl.vlugverkoop.routes.priceIndicationRoutes
import nl.vlugverkoop.routes.reservationRoutes
import nl.vlugverkoop.routes.scooterRoutes
import nl.vlugverkoop.security.PasswordHasher
import nl.vlugverkoop.security.TokenService
import nl.vlugverkoop.security.configureSecurity
import java.time.Clock
import java.time.ZoneOffset
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private const val DEFAULT_PASSWORD_COST = 12

private val EXPIRY_INTERVAL = 1.minutes

/** The module named in application.yaml: the application with the real PDOK and clock. */
fun Application.configureRouting() {
    configureRoutes(
        PdokClient.create(
            baseUrl = setting("pdok.baseUrl"),
            referer = setting("pdok.referer")
        )
    )
}

/**
 * Builds everything. A test calls this with a fake PDOK, so it never uses the real service,
 * and with its own clock, so it can let reservations expire.
 */
fun Application.configureRoutes(
    pdokClient: PdokClient,
    // Whole milliseconds, because that is what the database stores
    clock: Clock = Clock.tickMillis(ZoneOffset.UTC),
    expiryInterval: Duration = EXPIRY_INTERVAL
) {
    // The secret first: without it the server must not start, and nothing is reset
    val tokens = TokenService(environment.config.propertyOrNull("jwt.secret")?.getString().orEmpty())
    val passwords = PasswordHasher(
        environment.config.propertyOrNull("password.cost")?.getString()?.toInt() ?: DEFAULT_PASSWORD_COST
    )

    val reset = environment.config.propertyOrNull("database.reset")?.getString().toBoolean()
    val database = connectDatabase(
        url = setting("database.url"),
        reset = reset,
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

    // Pictures are processed without a screen
    System.setProperty("java.awt.headless", "true")
    val photoStorage = PhotoStorage(Path.of(setting("photos.directory")))
    if (reset) photoStorage.clear()

    val users = UserRepository(database)
    val listings = ListingRepository(database, clock)
    val districts = DistrictRepository(database)
    val reservations = ReservationRepository(database, listings)
    val reservationService = ReservationService(database, clock)
    val chats = ChatRepository(database, clock)
    val liveLocations = LiveLocationRepository(database, clock)
    // Separately, so a failing one does not stop the other
    startExpiryTask(reservationService, expiryInterval)
    startPeriodicTask(expiryInterval) { liveLocations.removeEnded() }

    // Before the routes, because the routes use it
    configureSecurity(tokens, users)

    routing {
        accountRoutes(users, passwords, tokens)
        carRoutes(carRepository)
        scooterRoutes(scooterRepository)
        motorcycleRoutes(motorcycleRepository)
        priceIndicationRoutes(scooterRepository, carRepository, motorcycleRepository)
        plateRoutes(rdwClient)
        listingRoutes(listings, districts, reservations)
        listingChangeRoutes(listings, LocationResolver(districts, pdokClient), photoStorage)
        photoRoutes(listings, PhotoRepository(database, clock), photoStorage, reservations)
        accountExtraRoutes(
            listings, reservations, FavoriteRepository(database), SavedSearchRepository(database), districts
        )
        reservationRoutes(reservationService, reservations, clock)
        chatRoutes(chats, listings, reservations)
        liveLocationRoutes(chats, liveLocations, clock)
        reviewRoutes(
            users, listings, reservations, ReviewRepository(database, clock), ReportRepository(database, clock)
        )
    }
}

private fun Application.setting(name: String): String = environment.config.property(name).getString()
