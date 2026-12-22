package nl.vlugverkoop.app.ui.reservations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.Reservation
import nl.vlugverkoop.app.data.model.Role
import nl.vlugverkoop.app.ui.common.EmptyMessage
import nl.vlugverkoop.app.ui.common.LoadableContent
import nl.vlugverkoop.app.ui.common.ScreenScaffold
import nl.vlugverkoop.app.ui.common.currentLocale
import nl.vlugverkoop.app.ui.common.formatPrice

@Composable
fun ReservationsScreen(
    state: ReservationsUiState,
    onRole: (Role) -> Unit,
    onRefresh: () -> Unit,
    onOpen: (Int) -> Unit
) {
    ScreenScaffold(
        title = stringResource(R.string.tab_reservations),
        actions = {
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, stringResource(R.string.action_refresh))
            }
        }
    ) { modifier ->
        Column(modifier.fillMaxSize()) {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Role.entries.forEach { role ->
                    FilterChip(
                        selected = state.role == role,
                        onClick = { onRole(role) },
                        label = {
                            Text(stringResource(if (role == Role.BUYER) R.string.role_buyer else R.string.role_seller))
                        }
                    )
                }
            }
            LoadableContent(state.reservations, onRefresh) { reservations ->
                if (reservations.isEmpty()) {
                    EmptyMessage(
                        stringResource(
                            if (state.role == Role.BUYER) R.string.reservations_empty_buyer
                            else R.string.reservations_empty_seller
                        )
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(reservations, key = { it.id }) { reservation ->
                            ReservationCard(reservation, onClick = { onOpen(reservation.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReservationCard(reservation: Reservation, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    reservation.listing.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(formatPrice(reservation.price, currentLocale()), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                stringResource(reservation.status.label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            val other = if (reservation.yourRole == Role.BUYER) reservation.listing.seller else reservation.buyer
            Text(stringResource(R.string.reservation_with, other.displayName))
            reservation.secondsLeft?.let { Text(timeLeftText(it), style = MaterialTheme.typography.bodySmall) }
        }
    }
}
