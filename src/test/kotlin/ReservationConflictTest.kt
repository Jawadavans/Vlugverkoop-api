package nl.vlugverkoop

import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import nl.vlugverkoop.database.Reservations
import nl.vlugverkoop.database.connectDatabase
import nl.vlugverkoop.database.findReservation
import nl.vlugverkoop.database.findReservationsOfListing
import nl.vlugverkoop.dto.ErrorCode
import nl.vlugverkoop.dto.ListingResponse
import nl.vlugverkoop.model.ListingStatus
import nl.vlugverkoop.model.ReservationAction
import nl.vlugverkoop.model.ReservationStatus
import nl.vlugverkoop.model.status
import nl.vlugverkoop.reservation.ReservationService
import nl.vlugverkoop.security.PasswordHasher
import org.jetbrains.exposed.v1.exceptions.ExposedSQLException
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Often enough that two requests really overlap many times. */
private const val ROUNDS = 30

private const val DUPLICATE_KEY = "23505"

private fun statusesOf(database: Database, listingId: Int) = transaction(database) {
    findReservationsOfListing(listingId).map { it.reservation.state.status }
}

private fun versionOf(database: Database, reservationId: Int) = transaction(database) {
    checkNotNull(findReservation(reservationId)).version
}

/** Writes a row directly, as code that skips every check would do. */
private fun insertRow(database: Database, buyerId: Int, accepted: Int?, open: Int?) = transaction(database) {
    maxAttempts = 1
    Reservations.insert {
        it[listingId] = 1
        it[Reservations.buyerId] = buyerId
        it[status] = if (accepted != null) ReservationStatus.ACCEPTED else ReservationStatus.REQUESTED
        it[price] = 1.0
        it[createdAt] = 0
        it[expiresAt] = 0
        it[acceptedListingId] = accepted
        it[openBuyerId] = open
    }
}

private const val NEW_SCOOTER =
    """{"vehicle":{"type":"SCOOTER","brand":"Vespa","model":"Sprint","year":2022,"price":2900.0,
        "mileage":100,"maxSpeedKmh":25},"districtCode":"WK075800"}"""

/** Two things at the same moment. */
class ReservationConflictTest {

    @Test
    fun `of two accepts over two database connections exactly one succeeds`() = runBlocking {
        val url = newTestDatabaseUrl()
        val first = connectDatabase(url, reset = false, passwords = PasswordHasher(4))
        val second = openDatabase(url)
        val clock = MutableClock()
        val services = listOf(ReservationService(first, clock), ReservationService(second, clock))

        repeat(ROUNDS) { round ->
            val ids = listOf(services[0].request(1, DAAN), services[0].request(1, NOOR))

            val results = coroutineScope {
                ids.mapIndexed { index, id ->
                    async(Dispatchers.IO) {
                        runCatching { services[index].perform(ReservationAction.ACCEPT, id, SANNE, 0) }
                    }
                }.awaitAll()
            }

            assertEquals(1, results.count { it.isSuccess }, "round $round: $results")
            val statuses = ids.map { storedStatus(first, it) }.sorted()
            assertEquals(listOf(ReservationStatus.ACCEPTED, ReservationStatus.REJECTED), statuses, "round $round")
            assertEquals(ListingStatus.RESERVED, storedListingStatus(first, 1))

            // Cancel the winner, so the next round starts with an available listing
            val winner = ids.single { storedStatus(first, it) == ReservationStatus.ACCEPTED }
            services[0].perform(ReservationAction.CANCEL, winner, SANNE, versionOf(first, winner))
        }
    }

    @Test
    fun `of cancelling and accepting at the same moment exactly one succeeds`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureClockApp(MutableClock(), url)
            val people = people()
            val database = openDatabase(url)

            repeat(ROUNDS) { round ->
                val made = people.daan.reserve(1)

                val statuses = coroutineScope {
                    listOf(
                        async(Dispatchers.Default) { people.sanne.act("accept", made.id, 0).status },
                        async(Dispatchers.Default) { people.daan.act("cancel", made.id, 0).status }
                    ).awaitAll()
                }

                assertEquals(
                    listOf(HttpStatusCode.OK, HttpStatusCode.Conflict),
                    statuses.sortedBy { it.value },
                    "round $round"
                )
                // Reset: when accepting won, the listing is reserved
                if (storedStatus(database, made.id) == ReservationStatus.ACCEPTED) {
                    assertEquals(HttpStatusCode.OK, people.daan.act("cancel", made.id, 1).status)
                }
                assertEquals(ListingStatus.AVAILABLE, storedListingStatus(database, 1))
            }
        }
    }

    @Test
    fun `a request during accepting never stays open on a reserved listing`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureClockApp(MutableClock(), url)
            val people = people()
            val database = openDatabase(url)

            repeat(ROUNDS) { round ->
                val daans = people.daan.reserve(1)

                val (accept, request) = coroutineScope {
                    val accept = async(Dispatchers.Default) { people.sanne.act("accept", daans.id, 0).status }
                    val request = async(Dispatchers.Default) { people.noor.post("/listings/1/reservations").status }
                    accept.await() to request.await()
                }

                assertEquals(HttpStatusCode.OK, accept, "round $round")
                assertTrue(
                    request == HttpStatusCode.Created || request == HttpStatusCode.Conflict,
                    "round $round: $request"
                )
                assertTrue(ReservationStatus.REQUESTED !in statusesOf(database, 1), "round $round")
                assertEquals(HttpStatusCode.OK, people.sanne.act("cancel", daans.id, 1).status)
            }
        }
    }

    @Test
    fun `deleting during a request never leaves an open reservation on a listing that is gone`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureClockApp(MutableClock(), url)
            val people = people()
            val database = openDatabase(url)

            repeat(ROUNDS) { round ->
                val created = people.sanne.postJson("/listings", NEW_SCOOTER)
                val id = Json.decodeFromString<ListingResponse>(created.bodyAsText()).id

                val (delete, request) = coroutineScope {
                    val delete = async(Dispatchers.Default) { people.sanne.delete("/listings/$id").status }
                    val request = async(Dispatchers.Default) { people.daan.post("/listings/$id/reservations").status }
                    delete.await() to request.await()
                }

                assertEquals(HttpStatusCode.NoContent, delete, "round $round")
                if (request == HttpStatusCode.Created) {
                    // The request came first: the listing is kept as history and the request is rejected
                    assertEquals(ListingStatus.WITHDRAWN, storedListingStatus(database, id))
                    assertEquals(listOf(ReservationStatus.REJECTED), statusesOf(database, id))
                } else {
                    assertEquals(HttpStatusCode.NotFound, request, "round $round")
                    assertEquals(HttpStatusCode.NotFound, people.sanne.get("/listings/$id").status)
                    assertEquals(emptyList(), statusesOf(database, id))
                }
            }
        }
    }

    @Test
    fun `changing the price during a request keeps one of the two prices`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureClockApp(MutableClock(), url)
            val people = people()

            repeat(10) { version ->
                val price = 20000.0 + version
                val (change, made) = coroutineScope {
                    val change = async(Dispatchers.Default) {
                        people.sanne.put("/listings/1") {
                            contentType(ContentType.Application.Json)
                            setBody(
                                """{"version":${version * 1},"vehicle":{"type":"CAR","brand":"Volkswagen",
                                    "model":"Polo","year":2021,"price":$price,"mileage":31000,"doors":5}}"""
                            )
                        }.status
                    }
                    val made = async(Dispatchers.Default) { people.daan.reserve(1) }
                    change.await() to made.await()
                }

                assertEquals(HttpStatusCode.OK, change)
                val expected = setOf(price, if (version == 0) 18750.0 else price - 1)
                assertTrue(made.price in expected, "${made.price} not in $expected")
                assertEquals(HttpStatusCode.OK, people.daan.act("cancel", made.id, 0).status)
            }
        }
    }

    @Test
    fun `the database refuses a second accepted reservation, even when the code skips the check`() {
        val database = connectDatabase(newTestDatabaseUrl(), reset = false, passwords = PasswordHasher(4))
        insertRow(database, DAAN, accepted = 1, open = null)

        val error = assertFailsWith<ExposedSQLException> { insertRow(database, NOOR, accepted = 1, open = null) }

        assertEquals(DUPLICATE_KEY, error.sqlState)
    }

    @Test
    fun `the database refuses a second open request of the same buyer`() {
        val database = connectDatabase(newTestDatabaseUrl(), reset = false, passwords = PasswordHasher(4))
        insertRow(database, DAAN, accepted = null, open = DAAN)

        val error = assertFailsWith<ExposedSQLException> { insertRow(database, DAAN, accepted = null, open = DAAN) }

        assertEquals(DUPLICATE_KEY, error.sqlState)
        // Another buyer is fine
        insertRow(database, NOOR, accepted = null, open = NOOR)
    }

    @Test
    fun `H2 accepts any number of NULLs in a unique index`() {
        val database = connectDatabase(newTestDatabaseUrl(), reset = false, passwords = PasswordHasher(4))

        // Three finished reservations of one buyer on one listing
        repeat(3) { insertRow(database, DAAN, accepted = null, open = null) }

        assertEquals(3, statusesOf(database, 1).size)
    }

    @Test
    fun `waiting too long for a lock gives 409 and not 500`() {
        val url = newTestDatabaseUrl() + ";LOCK_TIMEOUT=100"
        testApplication {
            configureClockApp(MutableClock(), url)
            val daan = authorizedClient("daan@example.com")

            // Another transaction holds the listing and does not let go
            DriverManager.getConnection(url).use { other ->
                other.autoCommit = false
                other.createStatement().execute("SELECT * FROM listings WHERE id = 1 FOR UPDATE")

                val response = daan.post("/listings/1/reservations")

                assertEquals(HttpStatusCode.Conflict, response.status)
                assertEquals(ErrorCode.BUSY, response.code())
                assertEquals(
                    listOf("someone else was changing this at the same moment, try again"),
                    response.errors()
                )
                other.rollback()
            }
            // And afterwards it simply works
            daan.reserve(1)
        }
    }
}
