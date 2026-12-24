package nl.vlugverkoop.app.ui.detail

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import nl.vlugverkoop.app.data.model.Car
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.ListingStatus
import nl.vlugverkoop.app.data.model.Motorcycle
import nl.vlugverkoop.app.data.model.Scooter
import nl.vlugverkoop.app.data.model.type
import nl.vlugverkoop.app.ui.common.BusyButton
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.LoadableContent
import nl.vlugverkoop.app.ui.common.PriceIndicationCard
import nl.vlugverkoop.app.ui.common.ScreenScaffold
import nl.vlugverkoop.app.ui.common.currentLocale
import nl.vlugverkoop.app.ui.common.formatNumber
import nl.vlugverkoop.app.ui.common.formatPrice
import nl.vlugverkoop.app.ui.common.label
import nl.vlugverkoop.app.ui.photo.PhotoButtons
import nl.vlugverkoop.app.ui.photo.Photos

@Composable
fun ListingDetailScreen(
    state: ListingDetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onReserve: () -> Unit,
    onMessageShown: () -> Unit,
    onTakePhoto: () -> Unit = {},
    onPickPhoto: (Uri) -> Unit = {},
    onDeletePhoto: (Int) -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    onOpenSeller: (Int) -> Unit = {},
    onReport: () -> Unit = {},
    onChat: () -> Unit = {},
    onRetryPrice: () -> Unit = {},
    isGuest: Boolean = false,
    onLogin: () -> Unit = {}
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val listing = (state.listing as? Loadable.Loaded)?.value
    val canChange = state.isOwn && listing?.status == ListingStatus.AVAILABLE
    var photoToDelete by rememberSaveable { mutableStateOf<Int?>(null) }
    // The system's own picker: it needs no permission to read the gallery
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPickPhoto(uri)
    }

    ScreenScaffold(
        title = listing?.title ?: stringResource(R.string.detail_title),
        onBack = onBack,
        message = state.message,
        onMessageShown = onMessageShown,
        actions = {
            state.favorite?.let { favorite ->
                IconButton(onClick = onToggleFavorite) {
                    if (favorite) {
                        Icon(Icons.Filled.Favorite, stringResource(R.string.action_unfavorite))
                    } else {
                        Icon(Icons.Filled.FavoriteBorder, stringResource(R.string.action_favorite))
                    }
                }
            }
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
            val price = @Composable { PriceIndicationCard(state.price, onRetryPrice) }
            val actions = @Composable {
                when {
                    isGuest -> GuestActions(onLogin)
                    !state.isOwn -> BuyerActions(it.status, state.busy, onReserve, onChat, onReport)
                }
            }
            Details(it, state.isOwn, onOpenSeller, price, actions) {
                Photos(it.photos, canChange, state.busy, onDelete = { id -> photoToDelete = id })
                if (canChange) {
                    PhotoButtons(
                        busy = state.busy,
                        onTakePhoto = onTakePhoto,
                        onPickPhoto = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    )
                }
            }
        }
    }

    photoToDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { photoToDelete = null },
            title = { Text(stringResource(R.string.photo_delete_title)) },
            confirmButton = {
                TextButton(onClick = {
                    photoToDelete = null
                    onDeletePhoto(id)
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { photoToDelete = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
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
private fun Details(
    listing: Listing,
    isOwn: Boolean,
    onOpenSeller: (Int) -> Unit,
    priceIndication: @Composable () -> Unit,
    actions: @Composable () -> Unit,
    photos: @Composable () -> Unit
) {
    val locale = currentLocale()
    val vehicle = listing.vehicle
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        photos()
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
        priceIndication()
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

        TextButton(onClick = { onOpenSeller(listing.seller.id) }) {
            Text(
                if (isOwn) stringResource(R.string.action_my_reviews)
                else stringResource(R.string.action_seller_reviews, listing.seller.displayName)
            )
        }

        actions()
    }
}

/** A guest can see everything here, but has to log in to do something with it. */
@Composable
private fun GuestActions(onLogin: () -> Unit) {
    Text(stringResource(R.string.guest_hint), style = MaterialTheme.typography.bodyMedium)
    Button(onClick = onLogin, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.action_log_in))
    }
}

/** What you can do with the listing of someone else. */
@Composable
private fun BuyerActions(
    status: ListingStatus,
    busy: Boolean,
    onReserve: () -> Unit,
    onChat: () -> Unit,
    onReport: () -> Unit
) {
    if (status == ListingStatus.AVAILABLE) {
        BusyButton(stringResource(R.string.action_reserve), busy, onReserve)
        Text(stringResource(R.string.reserve_hint), style = MaterialTheme.typography.bodySmall)
    }
    OutlinedButton(onClick = onChat, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.action_chat))
    }
    TextButton(onClick = onReport) { Text(stringResource(R.string.action_report_listing)) }
}

/** A name on the left and its value on the right. */
@Composable
private fun Fact(name: Int, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(name), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
