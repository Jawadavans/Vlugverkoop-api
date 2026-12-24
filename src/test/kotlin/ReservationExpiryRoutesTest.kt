package nl.vlugverkoop

import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import nl.vlugverkoop.database.connectDatabase
import nl.vlugverkoop.dto.ErrorCode
import nl.vlugverkoop.model.ListingStatus
import nl.vlugverkoop.model.ReservationStatus
import nl.vlugverkoop.reservation.ReservationService
import nl.vlugverkoop.reservation.startExpiryTask
import nl.vlugverkoop.security.PasswordHasher
import java.nio.file.Files
import java.sql.DriverManager
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private val TWO_DAYS: Duration = Duration.ofHours(48)
private val ONE_MILLI: Duration = Duration.ofMillis(1)

/** What happens when the 48 hours are over. */
class ReservationExpiryRoutesTest {

    @Test
    fun `just before 48 hours a request can be accepted, on 48 hours and after it cannot`() {
        val url = newTestDatabaseUrl()
        val clock = MutableClock()
        testApplication {
            configureClockApp(clock, url)
            val people = people()
            val database = openDatabase(url)

            val before = people.daan.reserve(1)
            clock.advance(TWO_DAYS - ONE_MILLI)
            assertEquals(HttpStatusCode.OK, people.sanne.act("accept", before.id, 0).status)

            for ((listingId, extra) in listOf(4 to Duration.ZERO, 7 to ONE_MILLI)) {
                val late = people.daan.reserve(listingId)
                clock.advance(TWO_DAYS + extra)

                val response = people.sanne.act("accept", late.id, 0)

                assertEquals(HttpStatusCode.Conflict, response.status)
                assertEquals(listOf("the reservation has expired"), response.errors())
                assertEquals(ErrorCode.EXPIRED, response.code())
                // The 409 did not undo saving that it expired
                assertEquals(ReservationStatus.EXPIRED, storedStatus(database, late.id))
                assertEquals(ListingStatus.AVAILABLE, storedListingStatus(database, listingId))
            }
        }
    }

    @Test
    fun `an accept that waits for a lock past the deadline is too late`() {
        val url = newTestDatabaseUrl() + ";LOCK_TIMEOUT=5000"
        val clock = MutableClock()
        testApplication {
            configureClockApp(clock, url)
            val people = people()
            val database = openDatabase(url)
            val made = people.daan.reserve(1)
            clock.advance(TWO_DAYS - ONE_MILLI)

            coroutineScope {
                DriverManager.getConnection(url).use { other ->
                    other.autoCommit = false
                    other.createStatement().execute("SELECT * FROM listings WHERE id = 1 FOR UPDATE")

                    // Sent in time, but it has to wait for the lock
                    val accept = async(Dispatchers.Default) { people.sanne.act("accept", made.id, 0) }
                    delay(500)
                    clock.advance(ONE_MILLI)
                    other.rollback()

                    assertEquals(listOf("the reservation has expired"), accept.await().errors())
                }
            }
            assertEquals(ReservationStatus.EXPIRED, storedStatus(database, made.id))
            assertEquals(ListingStatus.AVAILABLE, storedListingStatus(database, 1))
        }
    }

    @Test
    fun `the background task stops with the server`() {
        var task: Job? = null
        testApplication {
            environment { config = testSettings(newTestDatabaseUrl()) }
            application {
                val database = connectDatabase(newTestDatabaseUrl(), reset = false, passwords = PasswordHasher(4))
                task = startExpiryTask(ReservationService(database, MutableClock()), 10.milliseconds)
            }
            startApplication()
            assertTrue(checkNotNull(task).isActive)
        }
        assertTrue(checkNotNull(task).isCancelled)
    }

    @Test
    fun `accepting starts a new term, after which the listing is available again`() {
        val url = newTestDatabaseUrl()
        val clock = MutableClock()
        testApplication {
            configureClockApp(clock, url)
            val people = people()
            val database = openDatabase(url)
            val made = people.daan.reserve(1)
            clock.advance(Duration.ofHours(47))
            people.sanne.act("accept", made.id, 0)

            clock.advance(TWO_DAYS - ONE_MILLI)
            assertEquals(ReservationStatus.ACCEPTED, people.daan.getReservation(made.id).status)

            clock.advance(ONE_MILLI)
            val complete = people.sanne.act("complete", made.id, 1)

            assertEquals(HttpStatusCode.Conflict, complete.status)
            assertEquals(listOf("the reservation has expired"), complete.errors())
            assertEquals(ReservationStatus.EXPIRED, storedStatus(database, made.id))
            assertEquals(ListingStatus.AVAILABLE, storedListingStatus(database, 1))
        }
    }

    @Test
    fun `an expired reservation does not block a new buyer, also before the task has run`() {
        val url = newTestDatabaseUrl()
        val clock = MutableClock()
        testApplication {
            configureClockApp(clock, url)
            val people = people()
            val database = openDatabase(url)
            val daans = people.daan.reserve(1)
            people.sanne.act("accept", daans.id, 0)
            clock.advance(TWO_DAYS)
            // Nothing has looked at it yet
            assertEquals(ReservationStatus.ACCEPTED, storedStatus(database, daans.id))

            val noors = people.noor.reserve(1)

            assertEquals(ReservationStatus.REQUESTED, noors.status)
            assertEquals(ReservationStatus.EXPIRED, storedStatus(database, daans.id))
            assertEquals(ListingStatus.AVAILABLE, storedListingStatus(database, 1))
        }
    }

    @Test
    fun `reading a reservation never shows it as open after its time`() = testApplication {
        val clock = MutableClock()
        configureClockApp(clock)
        val people = people()
        val first = people.daan.reserve(1)
        val second = people.daan.reserve(4)
        clock.advance(TWO_DAYS)

        assertEquals(ReservationStatus.EXPIRED, people.daan.getReservation(first.id).status)
        assertEquals(
            listOf(ReservationStatus.EXPIRED, ReservationStatus.EXPIRED),
            people.daan.history("buyer").map { it.status }
        )
        assertEquals(second.id, people.daan.history("buyer")[0].id, "newest first")
    }

    @Test
    fun `the background task expires reservations without any request`() {
        val url = newTestDatabaseUrl()
        val clock = MutableClock()
        testApplication {
            configureClockApp(clock, url, expiryInterval = 20.milliseconds)
            val people = people()
            val database = openDatabase(url)
            val made = people.daan.reserve(1)
            people.sanne.act("accept", made.id, 0)

            clock.advance(TWO_DAYS)

            runBlocking {
                withTimeout(10.seconds) {
                    while (storedStatus(database, made.id) != ReservationStatus.EXPIRED) delay(20)
                }
            }
            assertEquals(ListingStatus.AVAILABLE, storedListingStatus(database, 1))
        }
    }

    @Test
    fun `a reservation survives a restart and then still expires on time`() {
        val directory = Files.createTempDirectory("vlugverkoop-restart")
        val url = "jdbc:h2:file:$directory/db"
        val clock = MutableClock()
        var id = 0
        testApplication {
            configureClockApp(clock, url)
            id = people().daan.reserve(1).id
        }

        // The server is off while 47 hours pass
        clock.advance(Duration.ofHours(47))
        testApplication {
            configureClockApp(clock, url)
            val people = people()
            val after = people.daan.getReservation(id)
            assertEquals(ReservationStatus.REQUESTED, after.status)
            assertEquals(3600, after.secondsLeft)
        }

        clock.advance(Duration.ofHours(1))
        testApplication {
            configureClockApp(clock, url)
            startApplication()
            // Read straight from the table: the task that runs at startup must have done it
            val database = openDatabase(url)
            runBlocking {
                withTimeout(10.seconds) {
                    while (storedStatus(database, id) != ReservationStatus.EXPIRED) delay(20)
                }
            }
            assertEquals(HttpStatusCode.OK, client.get("/listings/1").status)
        }
        directory.toFile().deleteRecursively()
    }
}
