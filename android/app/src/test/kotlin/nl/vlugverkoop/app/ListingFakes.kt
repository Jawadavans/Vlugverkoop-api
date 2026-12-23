package nl.vlugverkoop.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import nl.vlugverkoop.app.data.ListingRepository
import nl.vlugverkoop.app.data.SavedSearchRepository
import nl.vlugverkoop.app.data.SettingsStore
import nl.vlugverkoop.app.data.model.SavedSearch
import nl.vlugverkoop.app.data.model.SavedSearchRequest
import nl.vlugverkoop.app.ui.listings.ListingsViewModel
import nl.vlugverkoop.app.data.model.Car
import nl.vlugverkoop.app.data.model.District
import nl.vlugverkoop.app.data.model.DistrictChoice
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.ListingChange
import nl.vlugverkoop.app.data.model.ListingFilter
import nl.vlugverkoop.app.data.model.ListingStatus
import nl.vlugverkoop.app.data.model.NewListing
import nl.vlugverkoop.app.data.model.Person
import nl.vlugverkoop.app.data.model.PlateCheck
import nl.vlugverkoop.app.data.model.PriceIndication
import nl.vlugverkoop.app.data.model.PriceLabel
import nl.vlugverkoop.app.data.model.Vehicle
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/** ViewModels run on the main thread, which does not exist in a unit test: use a test one. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(UnconfinedTestDispatcher())
    override fun finished(description: Description) = Dispatchers.resetMain()
}

fun listing(id: Int = 1, price: Double = 5_000.0, version: Int = 0) = Listing(
    id = id,
    status = ListingStatus.AVAILABLE,
    version = version,
    price = price,
    seller = Person(7, "Sam"),
    district = District("Centrum", "Breda"),
    vehicle = Car("Opel", "Corsa", 2019, price, 60_000, 3_000.0, doors = 5)
)

/** Keeps saved searches in a list, like the server does. */
class FakeSearches : SavedSearchRepository {
    val saved = mutableListOf<SavedSearchRequest>()
    override suspend fun all(): List<SavedSearch> = emptyList()
    override suspend fun save(search: SavedSearchRequest) {
        saved.add(search)
    }

    override suspend fun delete(id: Int) = Unit
}

class FakeSettings(private var showMap: Boolean = false) : SettingsStore {
    override suspend fun showMap() = showMap
    override suspend fun setShowMap(value: Boolean) {
        showMap = value
    }
}

fun listingsViewModel(
    repository: ListingRepository,
    searches: SavedSearchRepository = FakeSearches(),
    settings: SettingsStore = FakeSettings()
) = ListingsViewModel(repository, searches, settings)

/** Answers what the test says; anything the test did not set up fails loudly. */
open class FakeListingRepository : ListingRepository {
    override suspend fun search(filter: ListingFilter): List<Listing> = error("not expected")
    override suspend fun get(id: Int): Listing = error("not expected")
    override suspend fun mine(): List<Listing> = error("not expected")
    override suspend fun districts(): List<DistrictChoice> = error("not expected")
    override suspend fun create(listing: NewListing): Listing = error("not expected")
    override suspend fun update(id: Int, change: ListingChange): Listing = error("not expected")
    override suspend fun delete(id: Int): Unit = error("not expected")
    override suspend fun addPhoto(id: Int, jpeg: ByteArray): Listing = error("not expected")
    override suspend fun deletePhoto(id: Int, photoId: Int): Unit = error("not expected")
    override suspend fun checkPlate(plate: String): PlateCheck = error("not expected")

    // Every listing screen asks for this, so it has a plain answer instead of an error
    override suspend fun priceIndication(vehicle: Vehicle) = PriceIndication(PriceLabel.NOT_ENOUGH_DATA)
}
