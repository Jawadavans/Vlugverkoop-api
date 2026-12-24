package nl.vlugverkoop.app.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.SavedSearch
import nl.vlugverkoop.app.ui.common.EmptyMessage
import nl.vlugverkoop.app.ui.common.LoadableContent
import nl.vlugverkoop.app.ui.common.ScreenScaffold
import nl.vlugverkoop.app.ui.common.currentLocale
import nl.vlugverkoop.app.ui.common.formatPrice
import nl.vlugverkoop.app.ui.common.label

/** Tap a search to run it again. */
@Composable
fun SearchesScreen(
    state: SearchesUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRun: (SavedSearch) -> Unit,
    onDelete: (Int) -> Unit,
    onMessageShown: () -> Unit
) {
    ScreenScaffold(
        title = stringResource(R.string.searches_title),
        onBack = onBack,
        message = state.message,
        onMessageShown = onMessageShown
    ) { modifier ->
        LoadableContent(state.searches, onRetry, modifier) { searches ->
            if (searches.isEmpty()) {
                EmptyMessage(stringResource(R.string.searches_empty))
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(searches, key = { it.id }) { search ->
                        Card(onClick = { onRun(search) }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Description(search)
                                }
                                IconButton(onClick = { onDelete(search.id) }) {
                                    Icon(Icons.Filled.Delete, stringResource(R.string.search_delete))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** What the search looks for, one filter per line. */
@Composable
private fun Description(search: SavedSearch) {
    val locale = currentLocale()
    Text(
        stringResource(search.type?.label ?: R.string.type_all),
        style = MaterialTheme.typography.titleMedium
    )
    search.search?.let { Text(stringResource(R.string.search_words, it)) }
    search.minPrice?.let { Text(stringResource(R.string.search_from_price, formatPrice(it, locale))) }
    search.maxPrice?.let { Text(stringResource(R.string.search_to_price, formatPrice(it, locale))) }
    val km = search.maxDistanceKm
    val district = search.districtName
    when {
        km != null && district != null -> Text(stringResource(R.string.search_within_district, km, district))
        km != null -> Text(stringResource(R.string.search_within_you, km))
        district != null -> Text(stringResource(R.string.search_nearest_district, district))
    }
}
