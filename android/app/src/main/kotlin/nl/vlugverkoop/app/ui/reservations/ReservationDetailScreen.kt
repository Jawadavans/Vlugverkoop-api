package nl.vlugverkoop.app.ui.reservations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.Reservation
import nl.vlugverkoop.app.data.model.ReservationAction
import nl.vlugverkoop.app.data.model.ReservationStatus
import nl.vlugverkoop.app.data.model.Role
import nl.vlugverkoop.app.ui.common.BusyButton
import nl.vlugverkoop.app.ui.common.LoadableContent
import nl.vlugverkoop.app.ui.common.ScreenScaffold
import nl.vlugverkoop.app.ui.common.currentLocale
import nl.vlugverkoop.app.ui.common.formatPrice

@Composable
fun ReservationDetailScreen(
    state: ReservationDetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onAction: (ReservationAction) -> Unit,
    onOpenListing: (Int) -> Unit,
    onMessageShown: () -> Unit,
    /** Shown under a completed sale. */
    review: @Composable (Reservation) -> Unit = {}
) {
    ScreenScaffold(
        title = stringResource(R.string.reservation_title),
        onBack = onBack,
        message = state.message,
        onMessageShown = onMessageShown
    ) { modifier ->
        LoadableContent(state.reservation, onRetry, modifier) { reservation ->
            Details(reservation, state.busy, onAction, onOpenListing, review)
        }
    }
}

@Composable
private fun Details(
    reservation: Reservation,
    busy: Boolean,
    onAction: (ReservationAction) -> Unit,
    onOpenListing: (Int) -> Unit,
    review: @Composable (Reservation) -> Unit
) {
    // The action waiting for "are you sure?"
    var asking by rememberSaveable { mutableStateOf<ReservationAction?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(reservation.listing.title, style = MaterialTheme.typography.headlineSmall)
        Text(formatPrice(reservation.price, currentLocale()), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(reservation.status.label),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        reservation.secondsLeft?.let { Text(timeLeftText(it)) }
        Text(stringResource(R.string.reservation_buyer, reservation.buyer.displayName))
        Text(stringResource(R.string.reservation_seller, reservation.listing.seller.displayName))
        if (reservation.yourRole == Role.SELLER) {
            Text(stringResource(R.string.reservation_you_sell))
        } else {
            Text(stringResource(R.string.reservation_you_buy))
        }

        TextButton(onClick = { onOpenListing(reservation.listing.id) }) {
            Text(stringResource(R.string.action_open_listing))
        }

        // Only what the server allows now
        reservation.actions.forEach { action ->
            if (action == ReservationAction.ACCEPT || action == ReservationAction.COMPLETE) {
                BusyButton(stringResource(action.label), busy, { asking = action })
            } else {
                OutlinedButton(onClick = { asking = action }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(action.label))
                }
            }
        }

        if (reservation.status == ReservationStatus.COMPLETED) {
            review(reservation)
        }
    }

    asking?.let { action ->
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text(stringResource(action.label)) },
            text = { Text(stringResource(R.string.confirm_action)) },
            confirmButton = {
                TextButton(onClick = {
                    asking = null
                    onAction(action)
                }) { Text(stringResource(R.string.action_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { asking = null }) { Text(stringResource(R.string.action_no)) }
            }
        )
    }
}
