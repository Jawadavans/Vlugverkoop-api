package nl.vlugverkoop.model

/** The action does not exist in this state, for example completing a rejected reservation. */
class InvalidTransitionException(action: String, state: ReservationState) :
    RuntimeException("cannot $action a reservation that is ${state.toString().uppercase()}")

/** The action exists, but this person may not do it, for example a buyer who accepts. */
class WrongRoleException(role: Role, action: String) :
    RuntimeException("the ${role.name.lowercase()} cannot $action this reservation")

/** The deadline has passed. */
class ReservationExpiredException : RuntimeException("the reservation has expired")
