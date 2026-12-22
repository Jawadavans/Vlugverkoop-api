package nl.vlugverkoop

import nl.vlugverkoop.model.InvalidTransitionException
import nl.vlugverkoop.model.Reservation
import nl.vlugverkoop.model.ReservationExpiredException
import nl.vlugverkoop.model.ReservationState
import nl.vlugverkoop.model.Role
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

private val START: Instant = Instant.parse("2027-01-01T12:00:00Z")
private val TWO_DAYS: Duration = Duration.ofHours(48)
private val ONE_MILLI: Duration = Duration.ofMillis(1)

/** A clock that stands still at [START] plus [passed]. */
private fun clockAfter(passed: Duration = Duration.ZERO): Clock = Clock.fixed(START + passed, ZoneOffset.UTC)

/** The 48 hours of a request and of an accepted reservation. */
class ReservationExpiryTest {

    private val request = Reservation.request(clockAfter())

    @Test
    fun `a new request expires after exactly 48 hours`() {
        assertEquals(ReservationState.Requested, request.state)
        assertEquals(START + TWO_DAYS, request.expiresAt)

        assertEquals(request, request.expireIfDue(clockAfter(TWO_DAYS - ONE_MILLI)), "just before")
        assertEquals(ReservationState.Expired, request.expireIfDue(clockAfter(TWO_DAYS)).state, "exactly")
        assertEquals(ReservationState.Expired, request.expireIfDue(clockAfter(TWO_DAYS + ONE_MILLI)).state, "after")
    }

    @Test
    fun `the seller can answer until just before the deadline, and not on or after it`() {
        val justInTime = clockAfter(TWO_DAYS - ONE_MILLI)
        assertEquals(ReservationState.Accepted, request.accept(Role.SELLER, justInTime).state)
        assertEquals(ReservationState.Rejected, request.reject(Role.SELLER, justInTime).state)

        for (tooLate in listOf(clockAfter(TWO_DAYS), clockAfter(TWO_DAYS + ONE_MILLI))) {
            assertFailsWith<ReservationExpiredException> { request.accept(Role.SELLER, tooLate) }
            assertFailsWith<ReservationExpiredException> { request.reject(Role.SELLER, tooLate) }
            assertFailsWith<ReservationExpiredException> { request.cancel(Role.BUYER, tooLate) }
        }
    }

    @Test
    fun `accepting starts a new term of 48 hours`() {
        val acceptedAfter = Duration.ofHours(47)
        val accepted = request.accept(Role.SELLER, clockAfter(acceptedAfter))
        assertEquals(START + acceptedAfter + TWO_DAYS, accepted.expiresAt)

        val deadline = acceptedAfter + TWO_DAYS
        assertEquals(accepted, accepted.expireIfDue(clockAfter(deadline - ONE_MILLI)), "just before")
        val completed = accepted.complete(Role.SELLER, clockAfter(deadline - ONE_MILLI))
        assertEquals(ReservationState.Completed, completed.state)

        for (tooLate in listOf(clockAfter(deadline), clockAfter(deadline + ONE_MILLI))) {
            assertEquals(ReservationState.Expired, accepted.expireIfDue(tooLate).state)
            assertFailsWith<ReservationExpiredException> { accepted.complete(Role.SELLER, tooLate) }
            assertFailsWith<ReservationExpiredException> { accepted.cancel(Role.SELLER, tooLate) }
        }
    }

    @Test
    fun `a finished reservation never expires`() {
        val muchLater = clockAfter(Duration.ofDays(365))
        val completed = request.accept(Role.SELLER, clockAfter()).complete(Role.SELLER, clockAfter())
        val rejected = request.reject(Role.SELLER, clockAfter())

        for (finished in listOf(completed, rejected)) {
            assertEquals(finished, finished.expireIfDue(muchLater))
            // The answer is about the state, not about the time
            assertFailsWith<InvalidTransitionException> { finished.complete(Role.SELLER, muchLater) }
        }
    }
}
