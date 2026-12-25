package nl.vlugverkoop.app.ui.listings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.DistrictChoice
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.VehicleType
import nl.vlugverkoop.app.ui.common.ChoiceField
import nl.vlugverkoop.app.ui.common.EmptyMessage
import nl.vlugverkoop.app.ui.common.FormField
import nl.vlugverkoop.app.ui.common.LoadableContent
import nl.vlugverkoop.app.ui.common.ScreenScaffold
import nl.vlugverkoop.app.ui.common.label
import nl.vlugverkoop.app.ui.map.DistrictMap
import nl.vlugverkoop.app.ui.map.toDistrictPins

@Composable
fun ListingsScreen(
    state: ListingsUiState,
    onSearch: (String) -> Unit,
    onType: (VehicleType?) -> Unit,
    onMinPrice: (String) -> Unit,
    onMaxPrice: (String) -> Unit,
    onApply: () -> Unit,
    onOpen: (Int) -> Unit,
    distance: DistanceActions = DistanceActions(),
    onToggleMap: () -> Unit = {},
    onSelectDistrict: (name: String, city: String) -> Unit = { _, _ -> },
    onMessageShown: () -> Unit = {},
    onSaveSearch: () -> Unit = {},
    onShowList: () -> Unit = {},
    isGuest: Boolean = false
) {
    // Back on the map goes to the list instead of leaving the app
    BackHandler(enabled = state.showMap, onBack = onShowList)
    ScreenScaffold(
        title = stringResource(R.string.listings_title),
        message = state.message,
        onMessageShown = onMessageShown,
        actions = {
            IconButton(onClick = onToggleMap) {
                if (state.showMap) {
                    Icon(Icons.AutoMirrored.Filled.List, stringResource(R.string.action_show_list))
                } else {
                    Icon(Icons.Filled.Place, stringResource(R.string.action_show_map))
                }
            }
        }
    ) { modifier ->
        Column(modifier.fillMaxSize()) {
            // The map needs the room, so there the filters stay as they are and are hidden
            if (!state.showMap) {
                Filters(state, onSearch, onType, onMinPrice, onMaxPrice, onApply)
                DistanceFilter(state, distance, isGuest, onSaveSearch)
            }
            if (state.offline) OfflineNotice(onApply)
            LoadableContent(state.listings, onRetry = onApply) { listings ->
                when {
                    state.showMap -> MapResult(listings, state.selectedDistrict, onSelectDistrict, onOpen)
                    listings.isEmpty() -> EmptyMessage(stringResource(R.string.listings_empty))
                    else -> ListingList(listings, onOpen)
                }
            }
        }
    }
}

@Composable
private fun ListingList(listings: List<Listing>, onOpen: (Int) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(listings, key = { it.id }) { listing ->
            ListingCard(listing, onClick = { onOpen(listing.id) })
        }
    }
}

/** The map on top; after tapping a district, its listings underneath. */
@Composable
private fun MapResult(
    listings: List<Listing>,
    selected: Pair<String, String>?,
    onSelectDistrict: (String, String) -> Unit,
    onOpen: (Int) -> Unit
) {
    val pins = remember(listings) { listings.toDistrictPins() }
    val pin = pins.find { it.name to it.city == selected }
    Column(Modifier.fillMaxSize()) {
        Text(
            stringResource(R.string.map_hint),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        DistrictMap(pins, onSelect = { onSelectDistrict(it.name, it.city) }, Modifier.weight(1f).fillMaxWidth())
        if (pin != null) {
            ListingList(pin.listings, onOpen, Modifier.weight(1f))
        }
    }
}

/** What the user can do with the distance filter. */
data class DistanceActions(
    val onToggle: () -> Unit = {},
    val onMyLocation: () -> Unit = {},
    val onDistrict: (DistrictChoice) -> Unit = {},
    val onMaxDistance: (Int?) -> Unit = {}
)

private val DISTANCES = listOf(null, 5, 10, 25, 50)

@Composable
private fun OfflineNotice(onRetry: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.offline_notice), Modifier.weight(1f))
            TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
        }
    }
}

/** Sorting and filtering on distance, from where you are or from a district you pick. */
@Composable
private fun DistanceFilter(
    state: ListingsUiState,
    actions: DistanceActions,
    isGuest: Boolean,
    onSaveSearch: () -> Unit
) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            FilterChip(
                selected = state.showDistance,
                onClick = actions.onToggle,
                label = { Text(stringResource(R.string.filter_distance)) }
            )
            // Saved searches belong to an account
            if (!isGuest) {
                TextButton(onClick = onSaveSearch) { Text(stringResource(R.string.action_save_search)) }
            }
        }
        if (!state.showDistance) return@Column

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = actions.onMyLocation, enabled = !state.locating) {
                Text(stringResource(R.string.action_my_location))
            }
            val origin = state.origin
            Text(
                when {
                    state.locating -> stringResource(R.string.distance_locating)
                    origin == null -> stringResource(R.string.distance_pick)
                    origin.district == null -> stringResource(R.string.distance_from_you)
                    else -> ""
                },
                style = MaterialTheme.typography.bodySmall
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val chosen = state.origin?.district
            ChoiceField(
                selectedText = chosen?.name.orEmpty(),
                options = state.districts,
                optionText = { stringResource(R.string.listing_district, it.name, it.city) },
                onSelect = actions.onDistrict,
                label = R.string.field_from_district,
                modifier = Modifier.weight(1f)
            )
            ChoiceField(
                selectedText = distanceText(state.maxDistanceKm),
                options = DISTANCES,
                optionText = { distanceText(it) },
                onSelect = actions.onMaxDistance,
                label = R.string.field_max_distance,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun distanceText(km: Int?): String =
    if (km == null) stringResource(R.string.distance_any) else stringResource(R.string.distance_km, km)

/** Search text, vehicle type and price. The button and "Search" on the keyboard apply them. */
@Composable
private fun Filters(
    state: ListingsUiState,
    onSearch: (String) -> Unit,
    onType: (VehicleType?) -> Unit,
    onMinPrice: (String) -> Unit,
    onMaxPrice: (String) -> Unit,
    onApply: () -> Unit
) {
    val focus = LocalFocusManager.current
    val search = {
        focus.clearFocus()
        onApply()
    }
    val apply = KeyboardActions(onSearch = { search() })
    val text = KeyboardOptions(imeAction = ImeAction.Search)
    val number = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Search)

    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FormField(
                state.search, onSearch, R.string.field_search, Modifier.weight(1f),
                keyboardOptions = text, keyboardActions = apply
            )
            Button(onClick = search) { Text(stringResource(R.string.action_search)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FormField(
                state.minPrice, onMinPrice, R.string.field_min_price, Modifier.weight(1f),
                keyboardOptions = number, keyboardActions = apply
            )
            FormField(
                state.maxPrice, onMaxPrice, R.string.field_max_price, Modifier.weight(1f),
                keyboardOptions = number, keyboardActions = apply
            )
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = state.type == null,
                onClick = { onType(null) },
                label = { Text(stringResource(R.string.type_all)) }
            )
            VehicleType.entries.forEach { type ->
                FilterChip(
                    selected = state.type == type,
                    onClick = { onType(type) },
                    label = { Text(stringResource(type.label)) }
                )
            }
        }
    }
}
