package nl.vlugverkoop.app.ui.listings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.ListingStatus
import nl.vlugverkoop.app.data.model.type
import nl.vlugverkoop.app.ui.common.currentLocale
import nl.vlugverkoop.app.ui.common.formatNumber
import nl.vlugverkoop.app.ui.common.formatPrice
import nl.vlugverkoop.app.ui.common.label
import nl.vlugverkoop.app.ui.photo.Thumbnail

/** One listing in a list. */
@Composable
fun ListingCard(listing: Listing, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val locale = currentLocale()
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row {
            listing.photos.firstOrNull()?.let { Thumbnail(it) }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(listing.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text(
                        formatPrice(listing.price, locale),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    stringResource(
                        R.string.listing_summary,
                        stringResource(listing.vehicle.type.label),
                        listing.vehicle.year.toString(),
                        formatNumber(listing.vehicle.mileage, locale)
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                val district = stringResource(R.string.listing_district, listing.district.name, listing.district.city)
                Text(
                    listing.distanceKm?.let { stringResource(R.string.listing_distance, district, it) } ?: district,
                    style = MaterialTheme.typography.bodySmall
                )
                if (listing.status != ListingStatus.AVAILABLE) {
                    Text(
                        stringResource(listing.status.label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}
