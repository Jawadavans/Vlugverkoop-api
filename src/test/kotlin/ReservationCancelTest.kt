package nl.vlugverkoop

import nl.vlugverkoop.model.Reservation
import nl.vlugverkoop.model.ReservationState
import nl.vlugverkoop.model.Role
import nl.vlugverkoop.model.WrongRoleException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Cancelling an open reservation. */
class ReservationCancelTest {

    private val clock = Clock.fixed(Instant.parse("2027-01-01T12:00:00Z"), ZoneOffset.UTC)
    private val request = Reservation.request(clock)
    private val accepted = request.accept(Role.SELLER, clock)

    @Test
    fun `the buyer can cancel a request`() {
        val cancelled = request.cancel(Role.BUYER, clock)

        assertEquals(ReservationState.Cancelled, cancelled.state)
        assertEquals(request.expiresAt, cancelled.expiresAt, "cancelling does not move the deadline")
    }

    @Test
    fun `the seller cannot cancel a request, only reject it`() {
        val error = assertFailsWith<WrongRoleException> { request.cancel(Role.SELLER, clock) }

        assertEquals("the seller cannot cancel this reservation", error.message)
    }

    @Test
    fun `the buyer can cancel an accepted reservation`() {
        assertEquals(ReservationState.Cancelled, accepted.cancel(Role.BUYER, clock).state)
    }

    @Test
    fun `the seller can cancel an accepted reservation`() {
        assertEquals(ReservationState.Cancelled, accepted.cancel(Role.SELLER, clock).state)
    }
}
