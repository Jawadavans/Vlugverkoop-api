package nl.vlugverkoop.app.ui.listings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.ui.common.EmptyMessage
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.LoadableContent
import nl.vlugverkoop.app.ui.common.ScreenScaffold

@Composable
fun MyListingsScreen(
    state: Loadable<List<Listing>>,
    onRetry: () -> Unit,
    onOpen: (Int) -> Unit,
    onNew: () -> Unit
) {
    ScreenScaffold(
        title = stringResource(R.string.tab_my_listings),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNew,
                // The button's own text is not read out by screen readers, so the icon carries it
                icon = { Icon(Icons.Filled.Add, stringResource(R.string.action_new_listing)) },
                text = { Text(stringResource(R.string.action_new_listing)) }
            )
        }
    ) { modifier ->
        LoadableContent(state, onRetry, modifier) { listings ->
            if (listings.isEmpty()) {
                EmptyMessage(stringResource(R.string.my_listings_empty))
            } else {
                LazyColumn(
                    // Room at the bottom, so the button does not cover the last card
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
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
