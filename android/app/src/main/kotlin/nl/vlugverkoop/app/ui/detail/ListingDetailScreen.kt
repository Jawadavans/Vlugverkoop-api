package nl.vlugverkoop.app.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import nl.vlugverkoop.app.data.model.Car
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.ListingStatus
import nl.vlugverkoop.app.data.model.Motorcycle
import nl.vlugverkoop.app.data.model.Scooter
import nl.vlugverkoop.app.data.model.type
import nl.vlugverkoop.app.ui.common.BusyButton
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.LoadableContent
import nl.vlugverkoop.app.ui.common.ScreenScaffold
import nl.vlugverkoop.app.ui.common.currentLocale
import nl.vlugverkoop.app.ui.common.formatNumber
import nl.vlugverkoop.app.ui.common.formatPrice
import nl.vlugverkoop.app.ui.common.label

@Composable
fun ListingDetailScreen(
    state: ListingDetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onReserve: () -> Unit,
    onMessageShown: () -> Unit
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val listing = (state.listing as? Loadable.Loaded)?.value
    val canChange = state.isOwn && listing?.status == ListingStatus.AVAILABLE

    ScreenScaffold(
        title = listing?.title ?: stringResource(R.string.detail_title),
        onBack = onBack,
        message = state.message,
        onMessageShown = onMessageShown,
        actions = {
            if (canChange) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, stringResource(R.string.action_edit))
                }
                IconButton(onClick = { confirmDelete = true }, enabled = !state.busy) {
                    Icon(Icons.Filled.Delete, stringResource(R.string.action_delete))
                }
            }
        }
    ) { modifier ->
        LoadableContent(state.listing, onRetry, modifier) {
            Details(it, state.isOwn, state.busy, onReserve)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun Details(listing: Listing, isOwn: Boolean, busy: Boolean, onReserve: () -> Unit) {
    val locale = currentLocale()
    val vehicle = listing.vehicle
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            formatPrice(listing.price, locale),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            stringResource(listing.status.label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary
        )
        HorizontalDivider()

        Fact(R.string.detail_type, stringResource(vehicle.type.label))
        Fact(R.string.field_year, vehicle.year.toString())
        Fact(R.string.field_mileage, stringResource(R.string.detail_km, formatNumber(vehicle.mileage, locale)))
        when (vehicle) {
            is Car -> Fact(R.string.field_doors, vehicle.doors.toString())
            is Motorcycle -> {
                Fact(R.string.field_engine_cc, formatNumber(vehicle.engineCc, locale))
                Fact(R.string.field_power_kw, vehicle.powerKw.toString())
                Fact(R.string.field_style, stringResource(vehicle.style.label))
                Fact(R.string.detail_license, vehicle.licenseCategory.name)
            }
            is Scooter -> {
                Fact(R.string.field_max_speed, stringResource(R.string.speed_value, vehicle.maxSpeedKmh))
                Fact(R.string.detail_plate, stringResource(vehicle.plateColor.label))
            }
        }
        Fact(R.string.detail_estimated_value, formatPrice(vehicle.estimatedValue, locale))
        HorizontalDivider()

        Fact(
            R.string.detail_seller,
            if (isOwn) stringResource(R.string.detail_you) else listing.seller.displayName
        )
        Fact(
            R.string.detail_location,
            stringResource(R.string.listing_district, listing.district.name, listing.district.city)
        )

        if (!isOwn && listing.status == ListingStatus.AVAILABLE) {
            BusyButton(stringResource(R.string.action_reserve), busy, onReserve)
            Text(stringResource(R.string.reserve_hint), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** A name on the left and its value on the right. */
@Composable
private fun Fact(name: Int, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(name), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
