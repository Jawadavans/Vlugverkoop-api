package nl.vlugverkoop.app.ui.common

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.PriceIndication
import nl.vlugverkoop.app.data.model.PriceLabel

@get:StringRes
private val PriceLabel.text: Int
    get() = when (this) {
        PriceLabel.GOOD_DEAL -> R.string.price_good_deal
        PriceLabel.FAIR -> R.string.price_fair
        PriceLabel.TOO_EXPENSIVE -> R.string.price_too_expensive
        PriceLabel.NOT_ENOUGH_DATA -> R.string.price_not_enough_data
    }

/**
 * The price indication of the server, on the listing and right after placing one.
 * "Too little to compare with" is an answer; a failed request is shown as a failure.
 */
@Composable
fun PriceIndicationCard(state: Loadable<PriceIndication>, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.price_title), style = MaterialTheme.typography.titleMedium)
            when (state) {
                Loadable.Loading -> Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.price_loading))
                }

                is Loadable.Failed -> {
                    Text(stringResource(R.string.price_failed))
                    Text(stringResource(state.message), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
                }

                is Loadable.Loaded -> Verdict(state.value)
            }
        }
    }
}

@Composable
private fun Verdict(indication: PriceIndication) {
    Text(stringResource(indication.label.text), style = MaterialTheme.typography.titleLarge)
    val price = indication.indicationPrice
    if (price == null) {
        Text(stringResource(R.string.price_not_enough_data_hint), style = MaterialTheme.typography.bodySmall)
        return
    }
    Text(stringResource(R.string.price_around, formatPrice(price.toDouble(), currentLocale())))
    indication.differencePercent?.let { percent ->
        Text(
            when {
                percent > 0 -> stringResource(R.string.price_above, percent)
                percent < 0 -> stringResource(R.string.price_below, -percent)
                else -> stringResource(R.string.price_equal)
            }
        )
    }
    val count = indication.comparedWithIds.size
    Text(
        pluralStringResource(R.plurals.price_compared, count, count),
        style = MaterialTheme.typography.bodySmall
    )
}
