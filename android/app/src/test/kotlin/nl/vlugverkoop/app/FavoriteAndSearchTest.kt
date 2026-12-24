package nl.vlugverkoop.app

import nl.vlugverkoop.app.data.FavoriteRepository
import nl.vlugverkoop.app.data.ReservationRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.location.GeoPoint
import nl.vlugverkoop.app.data.model.DistrictChoice
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.ListingFilter
import nl.vlugverkoop.app.data.model.Reservation
import nl.vlugverkoop.app.data.model.ReservationAction
import nl.vlugverkoop.app.data.model.Role
import nl.vlugverkoop.app.data.model.SavedSearch
import nl.vlugverkoop.app.data.model.VehicleType
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.detail.ListingDetailViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FakeFavorites(private val refuse: Boolean = false) : FavoriteRepository {
    val ids = mutableSetOf<Int>()
    override suspend fun all() = ids.map { listing(it) }
    override suspend fun add(listingId: Int) {
        if (refuse) throw ApiException(status = null)
        ids.add(listingId)
    }

    override suspend fun remove(listingId: Int) {
        ids.remove(listingId)
    }
}

private object OnlyListings : ReservationRepository {
    override suspend fun request(listingId: Int): Reservation = error("not expected")
    override suspend fun history(role: Role): List<Reservation> = error("not expected")
    override suspend fun get(id: Int): Reservation = error("not expected")
    override suspend fun perform(id: Int, action: ReservationAction, version: Int): Reservation =
        error("not expected")
}

class FavoriteAndSearchTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private fun detail(favorites: FavoriteRepository, userId: Int?): ListingDetailViewModel {
        val repository = object : FakeListingRepository() {
            // The seller of this listing has id 7
            override suspend fun get(id: Int) = listing()
        }
        return ListingDetailViewModel(repository, OnlyListings, favorites, FakeChats(), listingId = 1, userId = userId)
            .apply { refresh() }
    }

    @Test
    fun `the heart marks and unmarks a listing`() {
        val favorites = FakeFavorites()
        val viewModel = detail(favorites, userId = 2)

        viewModel.toggleFavorite()
        assertEquals(setOf(1), favorites.ids)
        assertEquals(true, viewModel.state.value.favorite)

        viewModel.toggleFavorite()
        assertTrue(favorites.ids.isEmpty())
        assertEquals(false, viewModel.state.value.favorite)
    }

    @Test
    fun `a guest sees the listing, without a heart and without asking for favourites`() {
        var asked = false
        val favorites = object : FavoriteRepository {
            override suspend fun all(): List<Listing> {
                asked = true
                return emptyList()
            }

            override suspend fun add(listingId: Int) = Unit
            override suspend fun remove(listingId: Int) = Unit
        }

        val state = detail(favorites, userId = null).state.value

        assertEquals(Loadable.Loaded(listing()), state.listing)
        assertEquals(false, state.isOwn)
        assertEquals(null, state.favorite)
        assertEquals(false, asked)
    }

    @Test
    fun `the heart goes back when the server cannot be reached`() {
        val viewModel = detail(FakeFavorites(refuse = true), userId = 2)

        viewModel.toggleFavorite()

        assertEquals(false, viewModel.state.value.favorite)
        assertEquals(R.string.error_no_connection, viewModel.state.value.message)
    }

    @Test
    fun `your own listing has no heart`() {
        assertNull(detail(FakeFavorites(), userId = 7).state.value.favorite)
    }

    private class Searching : FakeListingRepository() {
        var last = ListingFilter()
        var offline = false
        override suspend fun search(filter: ListingFilter): List<Listing> {
            last = filter
            if (offline) throw ApiException(status = null)
            return listOf(listing(1))
        }

        override suspend fun districts() = listOf(DistrictChoice("WK1", "Centrum", "Breda", 51.59, 4.78))
        override suspend fun cached() = listOf(listing(9))
    }

    @Test
    fun `a saved search keeps the district and never the position of the phone`() {
        val searches = FakeSearches()
        val viewModel = listingsViewModel(Searching(), searches)
        viewModel.toggleDistance()
        viewModel.useMyLocation { GeoPoint(51.1234, 4.5678) }
        viewModel.onMaxDistance(10)

        viewModel.saveSearch()

        val saved = searches.saved.single()
        assertEquals(10, saved.maxDistanceKm)
        assertNull(saved.districtCode)
        assertFalse("51.1234" in saved.toString())
    }

    @Test
    fun `running a saved search fills the filters and measures from its district`() {
        val repository = Searching()
        val viewModel = listingsViewModel(repository)

        viewModel.run(SavedSearch(1, VehicleType.SCOOTER, maxPrice = 2000.0, maxDistanceKm = 5, districtCode = "WK1"))

        assertEquals("2000", viewModel.state.value.maxPrice)
        assertEquals(VehicleType.SCOOTER, repository.last.type)
        assertEquals(GeoPoint(51.59, 4.78), repository.last.origin)
        assertEquals(5, repository.last.maxDistanceKm)
    }

    @Test
    fun `a saved search by distance without a district asks for the location`() {
        val viewModel = listingsViewModel(Searching())

        viewModel.run(SavedSearch(1, maxDistanceKm = 5))

        assertTrue(viewModel.state.value.needsLocation)
    }

    @Test
    fun `without a connection the list from last time is shown`() {
        val repository = Searching().apply { offline = true }
        val viewModel = listingsViewModel(repository)

        viewModel.refresh()

        assertTrue(viewModel.state.value.offline)
        assertEquals(listOf(9), (viewModel.state.value.listings as Loadable.Loaded).value.map { it.id })

        // With a filter the app cannot use the old list
        viewModel.onType(VehicleType.CAR)
        assertFalse(viewModel.state.value.offline)
        assertEquals(Loadable.Failed(R.string.error_no_connection), viewModel.state.value.listings)
    }
}
