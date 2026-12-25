package nl.vlugverkoop.app.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.SellerReviews
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.LoadableContent
import nl.vlugverkoop.app.ui.common.ScreenScaffold

/**
 * What buyers said about one seller.
 *
 * @param canReport false for yourself, and for a guest.
 */
@Composable
fun SellerScreen(
    state: Loadable<SellerReviews>,
    canReport: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onReport: () -> Unit
) {
    val name = (state as? Loadable.Loaded)?.value?.displayName
    ScreenScaffold(title = name ?: stringResource(R.string.seller_title), onBack = onBack) { modifier ->
        LoadableContent(state, onRetry, modifier) { seller ->
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    val average = seller.average
                    Text(
                        if (average == null) stringResource(R.string.seller_no_reviews)
                        else pluralStringResource(R.plurals.seller_average, seller.count, average, seller.count),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(seller.reviews) { review ->
                    Card(Modifier.fillMaxWidth()) {
                        Box(Modifier.padding(16.dp)) { WrittenReview(review) }
                    }
                }
                if (canReport) {
                    item {
                        TextButton(onClick = onReport) { Text(stringResource(R.string.action_report_user)) }
                    }
                }
            }
        }
    }
}
