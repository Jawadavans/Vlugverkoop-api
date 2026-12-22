package nl.vlugverkoop.app.ui.listings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.VehicleType
import nl.vlugverkoop.app.ui.common.EmptyMessage
import nl.vlugverkoop.app.ui.common.FormField
import nl.vlugverkoop.app.ui.common.LoadableContent
import nl.vlugverkoop.app.ui.common.ScreenScaffold
import nl.vlugverkoop.app.ui.common.label

@Composable
fun ListingsScreen(
    state: ListingsUiState,
    onSearch: (String) -> Unit,
    onType: (VehicleType?) -> Unit,
    onMinPrice: (String) -> Unit,
    onMaxPrice: (String) -> Unit,
    onApply: () -> Unit,
    onOpen: (Int) -> Unit
) {
    ScreenScaffold(title = stringResource(R.string.listings_title)) { modifier ->
        Column(modifier.fillMaxSize()) {
            Filters(state, onSearch, onType, onMinPrice, onMaxPrice, onApply)
            LoadableContent(state.listings, onRetry = onApply) { listings ->
                if (listings.isEmpty()) {
                    EmptyMessage(stringResource(R.string.listings_empty))
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(listings, key = { it.id }) { listing ->
                            ListingCard(listing, onClick = { onOpen(listing.id) })
                        }
                    }
                }
            }
        }
    }
}

/** Search text, vehicle type and price. "Search" on the keyboard applies them. */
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
    val apply = KeyboardActions(onSearch = {
        focus.clearFocus()
        onApply()
    })
    val text = KeyboardOptions(imeAction = ImeAction.Search)
    val number = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Search)

    Column(Modifier.padding(horizontal = 16.dp)) {
        FormField(
            state.search, onSearch, R.string.field_search,
            keyboardOptions = text, keyboardActions = apply
        )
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
