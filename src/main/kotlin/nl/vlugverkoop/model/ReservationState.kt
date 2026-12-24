package nl.vlugverkoop.model

/** The two people in a reservation. */
enum class Role { BUYER, SELLER }

/**
 * The state of a reservation, as an object that knows what may happen next (State pattern).
 *
 * Every action is refused here. A state overrides only the actions it allows, so the states
 * at the end of the line override nothing. Every action returns the next state.
 *
 * Time is not checked here: [Reservation] does that.
 */
sealed interface ReservationState {

    /** True when this state has a deadline. */
    val canExpire: Boolean get() = false

    fun accept(by: Role): ReservationState = refuse("accept")
    fun reject(by: Role): ReservationState = refuse("reject")
    fun cancel(by: Role): ReservationState = refuse("cancel")
    fun complete(by: Role): ReservationState = refuse("complete")

    /** Only the system does this, so there is no role. */
    fun expire(): ReservationState = refuse("expire")

    private fun refuse(action: String): Nothing = throw InvalidTransitionException(action, this)

    /** A buyer asked for the vehicle; the seller has not answered yet. */
    data object Requested : ReservationState {
        override val canExpire = true

        override fun accept(by: Role): ReservationState {
            requireRole(by, "accept", Role.SELLER)
            return Accepted
        }

        override fun reject(by: Role): ReservationState {
            requireRole(by, "reject", Role.SELLER)
            return Rejected
        }

        /** The seller does not cancel a request; the seller rejects it. */
        override fun cancel(by: Role): ReservationState {
            requireRole(by, "cancel", Role.BUYER)
            return Cancelled
        }

        override fun expire(): ReservationState = Expired
    }

    /** The seller said yes; the vehicle waits for this buyer. */
    data object Accepted : ReservationState {
        override val canExpire = true

        override fun complete(by: Role): ReservationState {
            requireRole(by, "complete", Role.SELLER)
            return Completed
        }

        /** After the yes, both sides may still back out. */
        override fun cancel(by: Role): ReservationState {
            requireRole(by, "cancel", Role.BUYER, Role.SELLER)
            return Cancelled
        }

        override fun expire(): ReservationState = Expired
    }

    data object Rejected : ReservationState
    data object Cancelled : ReservationState
    data object Expired : ReservationState
    data object Completed : ReservationState
}

/** Stops when the person with role [by] is not one of the [allowed] roles. */
private fun requireRole(by: Role, action: String, vararg allowed: Role) {
    if (by !in allowed) {
        throw WrongRoleException(by, action)
    }
}
