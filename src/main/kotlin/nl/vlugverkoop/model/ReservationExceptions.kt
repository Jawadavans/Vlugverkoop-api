package nl.vlugverkoop.model

/** The action does not exist in this state, for example completing a rejected reservation. */
class InvalidTransitionException(action: String, state: ReservationState) :
    RuntimeException("cannot $action a reservation that is ${state.toString().uppercase()}")

/** The action exists, but this person may not do it, for example a buyer who accepts. */
class WrongRoleException(role: Role, action: String) :
    RuntimeException("the ${role.name.lowercase()} cannot $action this reservation")

/** The deadline has passed. */
class ReservationExpiredException : RuntimeException("the reservation has expired")

/** There is no such reservation, or it is not yours. Both look the same from outside. */
class ReservationNotFoundException : RuntimeException("Reservation not found")

/** There is no such listing, or it was withdrawn. */
class ListingNotFoundException : RuntimeException("Listing not found")

class OwnListingException : RuntimeException("you cannot reserve your own listing")

class ListingNotAvailableException : RuntimeException("this listing is not available")

class DuplicateRequestException : RuntimeException("you already have an open request for this listing")

/** The version in the request is not the current one. */
class ReservationChangedException :
    RuntimeException("the reservation was changed in the meantime, check the new data and try again")
