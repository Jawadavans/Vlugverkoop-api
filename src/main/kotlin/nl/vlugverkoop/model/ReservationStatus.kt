package nl.vlugverkoop.model

/** The name of a state, as it is stored and sent. The behaviour is in [ReservationState]. */
enum class ReservationStatus(val state: ReservationState) {
    REQUESTED(ReservationState.Requested),
    ACCEPTED(ReservationState.Accepted),
    REJECTED(ReservationState.Rejected),
    CANCELLED(ReservationState.Cancelled),
    EXPIRED(ReservationState.Expired),
    COMPLETED(ReservationState.Completed)
}

/** The name of this state. */
val ReservationState.status: ReservationStatus
    get() = ReservationStatus.entries.first { it.state == this }

/** What a buyer or seller can ask for. Each one is a route: POST /reservations/{id}/accept. */
enum class ReservationAction { ACCEPT, REJECT, CANCEL, COMPLETE }

/** The next state, or an exception when this person may not do this now. */
fun ReservationState.perform(action: ReservationAction, by: Role): ReservationState = when (action) {
    ReservationAction.ACCEPT -> accept(by)
    ReservationAction.REJECT -> reject(by)
    ReservationAction.CANCEL -> cancel(by)
    ReservationAction.COMPLETE -> complete(by)
}

/**
 * The actions this person can take in this state. The app shows exactly these buttons, so the
 * rules are written down in one place only.
 */
fun ReservationState.allowedActions(by: Role): List<ReservationAction> =
    ReservationAction.entries.filter { runCatching { perform(it, by) }.isSuccess }
