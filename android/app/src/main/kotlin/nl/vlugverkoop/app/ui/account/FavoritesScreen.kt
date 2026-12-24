package nl.vlugverkoop.app.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.ui.common.EmptyMessage
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.LoadableContent
import nl.vlugverkoop.app.ui.common.ScreenScaffold
import nl.vlugverkoop.app.ui.listings.ListingCard

@Composable
fun FavoritesScreen(
    state: Loadable<List<Listing>>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (Int) -> Unit
) {
    ScreenScaffold(title = stringResource(R.string.favorites_title), onBack = onBack) { modifier ->
        LoadableContent(state, onRetry, modifier) { listings ->
            if (listings.isEmpty()) {
                EmptyMessage(stringResource(R.string.favorites_empty))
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
