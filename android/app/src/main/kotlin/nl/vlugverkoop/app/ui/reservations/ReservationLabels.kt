package nl.vlugverkoop.app.ui.reservations

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.ReservationAction
import nl.vlugverkoop.app.data.model.ReservationStatus

val ReservationStatus.label: Int
    get() = when (this) {
        ReservationStatus.REQUESTED -> R.string.reservation_requested
        ReservationStatus.ACCEPTED -> R.string.reservation_accepted
        ReservationStatus.REJECTED -> R.string.reservation_rejected
        ReservationStatus.CANCELLED -> R.string.reservation_cancelled
        ReservationStatus.EXPIRED -> R.string.reservation_expired
        ReservationStatus.COMPLETED -> R.string.reservation_completed
    }

val ReservationAction.label: Int
    get() = when (this) {
        ReservationAction.ACCEPT -> R.string.action_accept
        ReservationAction.REJECT -> R.string.action_reject
        ReservationAction.CANCEL -> R.string.action_cancel_reservation
        ReservationAction.COMPLETE -> R.string.action_complete
    }

private const val MINUTE_MILLIS = 60_000L

/**
 * The time left in words, counting down per minute. It starts from the seconds the server gave,
 * so a wrong clock on the phone does not matter.
 */
@Composable
fun timeLeftText(secondsLeft: Long): String {
    val left by produceState(secondsLeft, secondsLeft) {
        value = secondsLeft
        while (value > 0) {
            delay(MINUTE_MILLIS)
            value = (value - 60).coerceAtLeast(0)
        }
    }
    val hours = (left / 3600).toInt()
    val minutes = (left % 3600 / 60).toInt()
    return when {
        left <= 0 -> stringResource(R.string.time_left_none)
        hours > 0 -> stringResource(R.string.time_left_hours, hours, minutes)
        else -> stringResource(R.string.time_left_minutes, minutes.coerceAtLeast(1))
    }
}
