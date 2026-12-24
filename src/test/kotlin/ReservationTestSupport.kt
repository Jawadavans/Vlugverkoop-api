package nl.vlugverkoop

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.serialization.json.Json
import nl.vlugverkoop.database.Listings
import nl.vlugverkoop.database.findReservation
import nl.vlugverkoop.dto.ErrorCode
import nl.vlugverkoop.dto.ListingResponse
import nl.vlugverkoop.dto.ReservationResponse
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.model.ListingStatus
import nl.vlugverkoop.model.ReservationStatus
import nl.vlugverkoop.model.status
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.assertEquals

/** The ids of the demo accounts. In the demo data listing 1, 4, 7 and 10 are Sanne's. */
const val SANNE = 1
const val DAAN = 2
const val NOOR = 3

/** The three demo users, each with their own logged-in client. */
class People(val sanne: HttpClient, val daan: HttpClient, val noor: HttpClient)

suspend fun ApplicationTestBuilder.people() = People(
    sanne = authorizedClient("sanne@example.com"),
    daan = authorizedClient("daan@example.com"),
    noor = authorizedClient("noor@example.com")
)

suspend fun HttpResponse.reservation(): ReservationResponse = Json.decodeFromString(bodyAsText())

suspend fun HttpResponse.errors(): List<String> =
    Json.decodeFromString<ValidationErrorResponse>(bodyAsText()).errors

suspend fun HttpResponse.code(): ErrorCode? = Json.decodeFromString<ValidationErrorResponse>(bodyAsText()).code

/** Asks for a listing and expects it to work. */
suspend fun HttpClient.reserve(listingId: Int): ReservationResponse {
    val response = post("/listings/$listingId/reservations")
    assertEquals(HttpStatusCode.Created, response.status, response.bodyAsText())
    return response.reservation()
}

/** Accept, reject, cancel or complete, with the version the user saw. */
suspend fun HttpClient.act(action: String, id: Int, version: Int): HttpResponse =
    postJson("/reservations/$id/$action", """{"version":$version}""")

suspend fun HttpClient.getReservation(id: Int): ReservationResponse = get("/reservations/$id").reservation()

suspend fun HttpClient.history(role: String): List<ReservationResponse> =
    Json.decodeFromString(get("/me/reservations?role=$role").bodyAsText())

suspend fun HttpClient.listingStatus(id: Int): ListingStatus =
    Json.decodeFromString<ListingResponse>(get("/listings/$id").bodyAsText()).status

/** Looks straight in the table, without a route that could expire something first. */
fun storedStatus(database: Database, reservationId: Int): ReservationStatus = transaction(database) {
    checkNotNull(findReservation(reservationId)).reservation.state.status
}

fun storedListingStatus(database: Database, listingId: Int): ListingStatus = transaction(database) {
    Listings.selectAll().where { Listings.id eq listingId }.single()[Listings.status]
}

/** A second connection to the same test database. */
fun openDatabase(url: String): Database = Database.connect(url, driver = "org.h2.Driver")
