package nl.vlugverkoop.model

import java.time.Clock
import java.time.Duration
import java.time.Instant

/** How long the seller has to answer, and after accepting how long there is to finish. */
val RESERVATION_TERM: Duration = Duration.ofHours(48)

/**
 * A reservation: its state and the moment that state runs out.
 *
 * It never changes: every action returns a new reservation. The clock is passed in, so a test
 * can choose what time it is.
 *
 * @property expiresAt on exactly this moment the reservation has expired. It only counts while
 * the state [ReservationState.canExpire].
 */
data class Reservation(val state: ReservationState, val expiresAt: Instant) {

    fun accept(by: Role, clock: Clock): Reservation {
        val now = clock.instant()
        requireNotExpired(now)
        // Accepting starts a new term of 48 hours
        return Reservation(state.accept(by), expiresAt = now + RESERVATION_TERM)
    }

    fun reject(by: Role, clock: Clock): Reservation {
        requireNotExpired(clock.instant())
        return copy(state = state.reject(by))
    }

    fun cancel(by: Role, clock: Clock): Reservation {
        requireNotExpired(clock.instant())
        return copy(state = state.cancel(by))
    }

    fun complete(by: Role, clock: Clock): Reservation {
        requireNotExpired(clock.instant())
        return copy(state = state.complete(by))
    }

    /** One of the four actions above, chosen by [action]. */
    fun perform(action: ReservationAction, by: Role, clock: Clock): Reservation = when (action) {
        ReservationAction.ACCEPT -> accept(by, clock)
        ReservationAction.REJECT -> reject(by, clock)
        ReservationAction.CANCEL -> cancel(by, clock)
        ReservationAction.COMPLETE -> complete(by, clock)
    }

    /**
     * What the system does: returns the expired reservation when the deadline has passed,
     * and this reservation unchanged otherwise.
     *
     * It returns instead of throwing, so the new state can be saved.
     */
    fun expireIfDue(clock: Clock): Reservation =
        if (isDue(clock.instant())) copy(state = state.expire()) else this

    private fun isDue(now: Instant): Boolean = state.canExpire && !now.isBefore(expiresAt)

    private fun requireNotExpired(now: Instant) {
        if (isDue(now)) {
            throw ReservationExpiredException()
        }
    }

    companion object {
        /** A new request: the seller has 48 hours to answer. */
        fun request(clock: Clock): Reservation =
            Reservation(ReservationState.Requested, clock.instant() + RESERVATION_TERM)
    }
}
