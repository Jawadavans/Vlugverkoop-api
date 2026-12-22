package nl.vlugverkoop.app

import nl.vlugverkoop.app.data.location.GeoPoint
import nl.vlugverkoop.app.data.model.District
import nl.vlugverkoop.app.data.model.DistrictChoice
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.ListingFilter
import nl.vlugverkoop.app.ui.form.Field
import nl.vlugverkoop.app.ui.form.ListingForm
import nl.vlugverkoop.app.ui.listings.ListingsViewModel
import nl.vlugverkoop.app.ui.map.toDistrictPins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class DistanceTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private class Searches : FakeListingRepository() {
        var last = ListingFilter()
        override suspend fun search(filter: ListingFilter): List<Listing> {
            last = filter
            return emptyList()
        }

        override suspend fun districts() = listOf(BREDA)
    }

    @Test
    fun `picking a district measures from its centre`() {
        val repository = Searches()
        val viewModel = ListingsViewModel(repository)

        viewModel.toggleDistance()
        viewModel.onDistrict(viewModel.state.value.districts.single())
        viewModel.onMaxDistance(10)

        assertEquals(GeoPoint(51.59, 4.78), repository.last.origin)
        assertEquals(10, repository.last.maxDistanceKm)
    }

    @Test
    fun `without a location the user is told to pick a district`() {
        val repository = Searches()
        val viewModel = ListingsViewModel(repository)
        viewModel.toggleDistance()

        viewModel.useMyLocation { null }

        assertEquals(R.string.error_no_location, viewModel.state.value.message)
        assertNull(viewModel.state.value.origin)
        assertFalse(viewModel.state.value.locating)
    }

    @Test
    fun `closing the distance filter stops filtering on distance`() {
        val repository = Searches()
        val viewModel = ListingsViewModel(repository)
        viewModel.toggleDistance()
        viewModel.useMyLocation { GeoPoint(51.0, 5.0) }

        viewModel.toggleDistance()

        assertNull(repository.last.origin)
    }

    @Test
    fun `a new listing needs a district or a location`() {
        val empty = ListingForm()
        val located = ListingForm(location = GeoPoint(51.0, 5.0))

        assertEquals(R.string.validation_district, empty.errors(2026, locationRequired = true)[Field.LOCATION])
        assertNull(located.errors(2026, locationRequired = true)[Field.LOCATION])
    }

    @Test
    fun `listings in one district share one point on the map`() {
        val centre = District("Centrum", "Breda", 51.59, 4.78)
        val other = District("Noord", "Tilburg", 51.57, 5.07)

        val pins = listOf(
            listing(1).copy(district = centre),
            listing(2).copy(district = other),
            listing(3).copy(district = centre)
        ).toDistrictPins()

        assertEquals(listOf("Centrum", "Noord"), pins.map { it.name })
        assertEquals(listOf(1, 3), pins.first().listings.map { it.id })
        assertEquals(51.59, pins.first().latitude, 0.0)
    }

    private companion object {
        val BREDA = DistrictChoice("WK1", "Centrum", "Breda", 51.59, 4.78)
    }
}
