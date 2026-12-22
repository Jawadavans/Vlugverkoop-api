package nl.vlugverkoop.app.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.Review
import nl.vlugverkoop.app.ui.common.BusyButton
import nl.vlugverkoop.app.ui.common.Loadable

/** Under a completed sale: the review, or for the buyer the form to write it. */
@Composable
fun ReviewSection(
    state: ReviewUiState,
    isBuyer: Boolean,
    onRating: (Int) -> Unit,
    onText: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: () -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider()
        Text(stringResource(R.string.review_title), style = MaterialTheme.typography.titleMedium)
        when (val review = state.review) {
            Loadable.Loading -> Text(stringResource(R.string.review_loading))
            is Loadable.Failed -> {
                Text(stringResource(review.message))
                TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
            }
            is Loadable.Loaded -> {
                val written = review.value
                when {
                    written != null -> WrittenReview(written)
                    isBuyer -> ReviewForm(state, onRating, onText, onSend)
                    else -> Text(stringResource(R.string.review_none_yet))
                }
            }
        }
    }
}

@Composable
fun WrittenReview(review: Review) {
    Column {
        Stars(review.rating)
        Text(review.text)
        Text(
            stringResource(R.string.review_by, review.buyerName),
            style = MaterialTheme.typography.bodySmall
        )
    }
}

/** Five stars, the first [rating] of them coloured. */
@Composable
fun Stars(rating: Int) {
    Row {
        val description = stringResource(R.string.review_stars, rating)
        (1..5).forEach { star ->
            Icon(
                Icons.Filled.Star,
                // Read out once for all five
                contentDescription = if (star == 1) description else null,
                tint = starColor(star <= rating)
            )
        }
    }
}

@Composable
private fun starColor(chosen: Boolean) =
    if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant

@Composable
private fun ReviewForm(state: ReviewUiState, onRating: (Int) -> Unit, onText: (String) -> Unit, onSend: () -> Unit) {
    Row {
        (1..5).forEach { star ->
            IconButton(onClick = { onRating(star) }) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = stringResource(R.string.review_stars, star),
                    tint = starColor(star <= state.rating)
                )
            }
        }
    }
    OutlinedTextField(
        value = state.text,
        onValueChange = onText,
        label = { Text(stringResource(R.string.review_text)) },
        minLines = 3,
        modifier = Modifier.fillMaxWidth()
    )
    state.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
    BusyButton(stringResource(R.string.action_send_review), state.busy, onSend)
}
