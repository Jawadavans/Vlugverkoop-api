package nl.vlugverkoop

import nl.vlugverkoop.model.InvalidTransitionException
import nl.vlugverkoop.model.ReservationState
import nl.vlugverkoop.model.ReservationState.Accepted
import nl.vlugverkoop.model.ReservationState.Cancelled
import nl.vlugverkoop.model.ReservationState.Completed
import nl.vlugverkoop.model.ReservationState.Expired
import nl.vlugverkoop.model.ReservationState.Rejected
import nl.vlugverkoop.model.ReservationState.Requested
import nl.vlugverkoop.model.Role
import nl.vlugverkoop.model.WrongRoleException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Which action leads from which state to which. Cancelling an open reservation is in ReservationCancelTest. */
class ReservationStateTest {

    private val states = listOf(Requested, Accepted, Rejected, Cancelled, Expired, Completed)

    private val actions: Map<String, ReservationState.(Role) -> ReservationState> = mapOf(
        "accept" to { role -> accept(role) },
        "reject" to { role -> reject(role) },
        "cancel" to { role -> cancel(role) },
        "complete" to { role -> complete(role) },
        "expire" to { _ -> expire() }
    )

    @Test
    fun `the seller accepts or rejects a request, and completes an accepted reservation`() {
        assertEquals(Accepted, Requested.accept(Role.SELLER))
        assertEquals(Rejected, Requested.reject(Role.SELLER))
        assertEquals(Completed, Accepted.complete(Role.SELLER))
    }

    @Test
    fun `an open reservation can expire`() {
        assertEquals(Expired, Requested.expire())
        assertEquals(Expired, Accepted.expire())
    }

    @Test
    fun `the buyer cannot accept, reject or complete`() {
        assertFailsWith<WrongRoleException> { Requested.accept(Role.BUYER) }
        assertFailsWith<WrongRoleException> { Requested.reject(Role.BUYER) }
        val error = assertFailsWith<WrongRoleException> { Accepted.complete(Role.BUYER) }
        assertEquals("the buyer cannot complete this reservation", error.message)
    }

    @Test
    fun `every other combination of state and action is refused`() {
        // The seven pairs that are in the table of the assignment
        val allowed = setOf(
            Requested to "accept", Requested to "reject", Requested to "cancel", Requested to "expire",
            Accepted to "complete", Accepted to "cancel", Accepted to "expire"
        )

        var refused = 0
        for (state in states) {
            for ((name, action) in actions) {
                if (state to name in allowed) continue
                for (role in Role.entries) {
                    val error = assertFailsWith<InvalidTransitionException>("$name on $state by $role") {
                        state.action(role)
                    }
                    assertEquals("cannot $name a reservation that is ${state.toString().uppercase()}", error.message)
                }
                refused++
            }
        }

        assertEquals(states.size * actions.size - allowed.size, refused)
    }
}
