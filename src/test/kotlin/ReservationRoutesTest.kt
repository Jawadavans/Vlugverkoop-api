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
import nl.vlugverkoop.dto.ErrorCode
import nl.vlugverkoop.model.ListingStatus
import nl.vlugverkoop.model.ReservationAction
import nl.vlugverkoop.model.ReservationStatus
import nl.vlugverkoop.model.Role
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

private const val CHANGED = "the reservation was changed in the meantime, check the new data and try again"

/** The Volkswagen Polo of demo listing 1 with another price. */
private const val NEW_PRICE =
    """{"version":0,"vehicle":{"type":"CAR","brand":"Volkswagen","model":"Polo","year":2021,
        "price":9999.0,"mileage":31000,"doors":5}}"""

/** The rules of reservations, through the routes. */
class ReservationRoutesTest {

    @Test
    fun `a request is visible to the buyer and the seller only`() = testApplication {
        configureClockApp(MutableClock())
        val people = people()

        val made = people.daan.reserve(1)

        assertEquals(ReservationStatus.REQUESTED, made.status)
        assertEquals(0, made.version)
        assertEquals(18750.0, made.price)
        assertEquals(Role.BUYER, made.yourRole)
        assertEquals(listOf(ReservationAction.CANCEL), made.actions)
        assertEquals("Daan", made.buyer.displayName)
        assertEquals("Sanne", made.listing.seller.displayName)
        assertEquals(48 * 3600, made.secondsLeft)
        assertEquals("2027-01-06T12:00:00Z", made.expiresAt)

        val forSeller = people.sanne.getReservation(made.id)
        assertEquals(Role.SELLER, forSeller.yourRole)
        assertEquals(listOf(ReservationAction.ACCEPT, ReservationAction.REJECT), forSeller.actions)

        assertEquals(listOf(made.id), people.daan.history("buyer").map { it.id })
        assertEquals(listOf(made.id), people.sanne.history("seller").map { it.id })
        assertEquals(emptyList(), people.daan.history("seller"))
        assertEquals(emptyList(), people.noor.history("buyer"))
        assertEquals(emptyList(), people.noor.history("seller"))

        // Someone else cannot tell it exists
        assertEquals(HttpStatusCode.NotFound, people.noor.get("/reservations/${made.id}").status)
        assertEquals(HttpStatusCode.NotFound, people.noor.act("cancel", made.id, 0).status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/reservations/${made.id}").status)
        assertEquals(HttpStatusCode.Unauthorized, client.post("/listings/1/reservations").status)
        assertEquals(ListingStatus.AVAILABLE, client.listingStatus(1), "asking does not reserve")
        assertFalse("example.com" in people.sanne.get("/reservations/${made.id}").bodyAsText())
    }

    @Test
    fun `requests that are not allowed are refused`() = testApplication {
        configureClockApp(MutableClock())
        val people = people()

        val own = people.sanne.post("/listings/1/reservations")
        assertEquals(HttpStatusCode.Forbidden, own.status)
        assertEquals(listOf("you cannot reserve your own listing"), own.errors())
        assertEquals(ErrorCode.OWN_LISTING, own.code())

        assertEquals(HttpStatusCode.NotFound, people.daan.post("/listings/99/reservations").status)
        assertEquals(HttpStatusCode.BadRequest, people.daan.post("/listings/abc/reservations").status)

        val first = people.daan.reserve(1)
        val second = people.daan.post("/listings/1/reservations")
        assertEquals(HttpStatusCode.Conflict, second.status)
        assertEquals(listOf("you already have an open request for this listing"), second.errors())
        assertEquals(ErrorCode.ALREADY_REQUESTED, second.code())

        assertEquals(HttpStatusCode.BadRequest, people.daan.get("/me/reservations").status)
        assertEquals(HttpStatusCode.BadRequest, people.daan.get("/me/reservations?role=thief").status)
        for (body in listOf("{}", "nonsense")) {
            val response = people.daan.postJson("/reservations/${first.id}/cancel", body)
            assertEquals(HttpStatusCode.BadRequest, response.status, body)
        }

        people.noor.reserve(4)
        assertEquals(HttpStatusCode.OK, people.sanne.act("accept", people.noor.history("buyer")[0].id, 0).status)
        val reserved = people.daan.post("/listings/4/reservations")
        assertEquals(HttpStatusCode.Conflict, reserved.status)
        assertEquals(listOf("this listing is not available"), reserved.errors())
        assertEquals(ErrorCode.NOT_AVAILABLE, reserved.code())
    }

    @Test
    fun `the price of the moment of asking is kept`() = testApplication {
        configureClockApp(MutableClock())
        val people = people()
        val made = people.daan.reserve(1)

        val changed = people.sanne.put("/listings/1") {
            contentType(ContentType.Application.Json)
            setBody(NEW_PRICE)
        }
        assertEquals(HttpStatusCode.OK, changed.status)

        val after = people.daan.getReservation(made.id)
        assertEquals(18750.0, after.price)
        assertEquals(9999.0, after.listing.price)
    }

    @Test
    fun `accepting reserves the listing and rejects the others, completing sells it`() = testApplication {
        configureClockApp(MutableClock())
        val people = people()
        val daans = people.daan.reserve(1)
        val noors = people.noor.reserve(1)

        val accepted = people.sanne.act("accept", daans.id, daans.version).reservation()

        assertEquals(ReservationStatus.ACCEPTED, accepted.status)
        assertEquals(1, accepted.version)
        assertEquals(listOf(ReservationAction.CANCEL, ReservationAction.COMPLETE), accepted.actions)
        assertEquals(ListingStatus.RESERVED, client.listingStatus(1))
        assertEquals(ReservationStatus.REJECTED, people.noor.getReservation(noors.id).status)

        val completed = people.sanne.act("complete", daans.id, accepted.version).reservation()
        assertEquals(ReservationStatus.COMPLETED, completed.status)
        assertNull(completed.secondsLeft)
        assertEquals(emptyList(), completed.actions)
        assertEquals(ListingStatus.SOLD, client.listingStatus(1))
        assertEquals(HttpStatusCode.Conflict, people.noor.post("/listings/1/reservations").status)
    }

    @Test
    fun `cancelling an accepted reservation makes the listing available again`() = testApplication {
        configureClockApp(MutableClock())
        val people = people()

        for ((buyerCancels, listingId) in listOf(true to 1, false to 4)) {
            val made = people.daan.reserve(listingId)
            people.sanne.act("accept", made.id, 0)
            val canceller = if (buyerCancels) people.daan else people.sanne

            val cancelled = canceller.act("cancel", made.id, 1).reservation()

            assertEquals(ReservationStatus.CANCELLED, cancelled.status)
            assertEquals(ListingStatus.AVAILABLE, client.listingStatus(listingId))
            // And the buyer may ask again
            people.daan.reserve(listingId)
        }
    }

    @Test
    fun `each side can only do its own actions, in the right state`() = testApplication {
        configureClockApp(MutableClock())
        val people = people()
        val made = people.daan.reserve(1)

        val buyerAccepts = people.daan.act("accept", made.id, 0)
        assertEquals(HttpStatusCode.Forbidden, buyerAccepts.status)
        assertEquals(listOf("the buyer cannot accept this reservation"), buyerAccepts.errors())
        assertEquals(ErrorCode.WRONG_ROLE, buyerAccepts.code())
        assertEquals(HttpStatusCode.Forbidden, people.daan.act("reject", made.id, 0).status)
        assertEquals(HttpStatusCode.Forbidden, people.sanne.act("cancel", made.id, 0).status)

        val tooEarly = people.sanne.act("complete", made.id, 0)
        assertEquals(HttpStatusCode.Conflict, tooEarly.status)
        assertEquals(listOf("cannot complete a reservation that is REQUESTED"), tooEarly.errors())
        assertEquals(ErrorCode.INVALID_STATE, tooEarly.code())

        assertEquals(ReservationStatus.REJECTED, people.sanne.act("reject", made.id, 0).reservation().status)
        assertEquals(HttpStatusCode.Conflict, people.daan.act("cancel", made.id, 1).status)
        assertEquals(ListingStatus.AVAILABLE, client.listingStatus(1))
    }

    @Test
    fun `an action with an old version is refused and changes nothing`() = testApplication {
        configureClockApp(MutableClock())
        val people = people()
        val made = people.daan.reserve(1)
        assertEquals(HttpStatusCode.OK, people.sanne.act("accept", made.id, 0).status)

        // The buyer still has the screen from before the seller accepted
        val stale = people.daan.act("cancel", made.id, 0)

        assertEquals(HttpStatusCode.Conflict, stale.status)
        assertEquals(listOf(CHANGED), stale.errors())
        assertEquals(ErrorCode.CHANGED, stale.code())
        assertEquals(ReservationStatus.ACCEPTED, people.daan.getReservation(made.id).status)
        assertEquals(ListingStatus.RESERVED, client.listingStatus(1))
        // After looking again it works
        assertEquals(HttpStatusCode.OK, people.daan.act("cancel", made.id, 1).status)
    }

    @Test
    fun `deleting a listing with reservations only withdraws it, and the history stays`() = testApplication {
        configureClockApp(MutableClock())
        val people = people()
        val made = people.daan.reserve(1)

        assertEquals(HttpStatusCode.NoContent, people.sanne.delete("/listings/1").status)

        assertEquals(ListingStatus.WITHDRAWN, people.sanne.listingStatus(1))
        val history = people.daan.getReservation(made.id)
        assertEquals(ReservationStatus.REJECTED, history.status)
        assertEquals(ListingStatus.WITHDRAWN, history.listing.status)
        // The buyer can still look it up, others cannot
        assertEquals(ListingStatus.WITHDRAWN, people.daan.listingStatus(1))
        assertEquals(HttpStatusCode.NotFound, people.noor.get("/listings/1").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/listings/1").status)
        assertEquals(HttpStatusCode.NotFound, people.noor.post("/listings/1/reservations").status)
        assertEquals(HttpStatusCode.Conflict, people.sanne.delete("/listings/1").status)
    }

    @Test
    fun `a reserved or sold listing cannot be deleted`() = testApplication {
        configureClockApp(MutableClock())
        val people = people()
        val made = people.daan.reserve(1)
        people.sanne.act("accept", made.id, 0)

        val reserved = people.sanne.delete("/listings/1")
        assertEquals(HttpStatusCode.Conflict, reserved.status)

        people.sanne.act("complete", made.id, 1)
        assertEquals(HttpStatusCode.Conflict, people.sanne.delete("/listings/1").status)
        assertEquals(ListingStatus.SOLD, client.listingStatus(1))
    }
}
