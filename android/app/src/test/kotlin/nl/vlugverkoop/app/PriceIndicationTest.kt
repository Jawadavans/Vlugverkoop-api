package nl.vlugverkoop.app

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import nl.vlugverkoop.app.data.ApiListingRepository
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.cache.ListingCache
import nl.vlugverkoop.app.data.model.Car
import nl.vlugverkoop.app.data.model.DistrictChoice
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.NewListing
import nl.vlugverkoop.app.data.model.PriceIndication
import nl.vlugverkoop.app.data.model.PriceLabel
import nl.vlugverkoop.app.data.model.Vehicle
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.detail.ListingDetailViewModel
import nl.vlugverkoop.app.ui.form.ListingForm
import nl.vlugverkoop.app.ui.form.ListingFormViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PriceIndicationTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val fair = PriceIndication(PriceLabel.FAIR, 5_100, -2.0, listOf(2, 3))

    /** Listing 7 holds scooter 4: the two numbers differ on purpose. */
    @Test
    fun `asks with the number of the vehicle, at the address of its kind`() = runTest {
        val json = headersOf(HttpHeaders.ContentType, "application/json")
        val asked = mutableListOf<String>()
        val engine = MockEngine { request ->
            asked.add(request.url.encodedPath)
            if (request.url.encodedPath == "/listings/7") {
                respond(
                    """{"id":7,"status":"AVAILABLE","version":0,"price":2995.0,
                       "seller":{"id":1,"displayName":"Sanne"},
                       "district":{"name":"Centrum","city":"Breda"},
                       "vehicle":{"type":"SCOOTER","id":4,"brand":"Yamaha","model":"Neo's","year":2022,
                                  "price":2995.0,"mileage":1200,"estimatedValue":2000.0,
                                  "maxSpeedKmh":25,"plateColor":"BLUE"},
                       "photos":[]}""",
                    headers = json
                )
            } else {
                respond(
                    """{"vehicleId":4,"askingPrice":2995.0,"indicationPrice":null,
                       "differencePercent":null,"label":"NOT_ENOUGH_DATA","comparedWithIds":[]}""",
                    headers = json
                )
            }
        }
        val repository = ApiListingRepository(
            ApiClient("http://10.0.2.2:8080", InMemorySessionStore(), engine),
            object : ListingCache {
                override suspend fun save(listings: List<Listing>) = Unit
                override suspend fun load(): List<Listing> = emptyList()
            }
        )

        val indication = repository.priceIndication(repository.get(7).vehicle)
        repository.priceIndication((listing().vehicle as Car).copy(id = 9))

        assertEquals(PriceIndication(PriceLabel.NOT_ENOUGH_DATA), indication)
        assertEquals(
            listOf("/listings/7", "/scooters/4/price-indication", "/cars/9/price-indication"),
            asked
        )
    }

    private inner class Priced(var fails: Boolean = false) : FakeListingRepository() {
        var created = 0
        override suspend fun districts() = emptyList<DistrictChoice>()
        override suspend fun get(id: Int) = listing()
        override suspend fun create(listing: NewListing): Listing {
            created++
            return listing(id = 12)
        }

        override suspend fun priceIndication(vehicle: Vehicle): PriceIndication =
            if (fails) throw ApiException(status = null) else fair
    }

    // Seller 7 is you: your own listing shows the indication too
    private fun detail(repository: FakeListingRepository) = ListingDetailViewModel(
        repository, NoReservations, FakeFavorites(), FakeChats(), listingId = 1, userId = 7
    )

    @Test
    fun `the listing shows its price indication`() {
        val viewModel = detail(Priced())

        viewModel.refresh()

        assertEquals(Loadable.Loaded(fair), viewModel.state.value.price)
    }

    @Test
    fun `a failed indication leaves the listing on screen and can be tried again`() {
        val repository = Priced(fails = true)
        val viewModel = detail(repository)

        viewModel.refresh()

        assertEquals(Loadable.Failed(R.string.error_no_connection), viewModel.state.value.price)
        assertTrue(viewModel.state.value.listing is Loadable.Loaded)

        repository.fails = false
        viewModel.retryPrice()
        assertEquals(Loadable.Loaded(fair), viewModel.state.value.price)
    }

    private fun filledForm(repository: FakeListingRepository): ListingFormViewModel {
        val viewModel = ListingFormViewModel(repository, listingId = null, currentYear = 2026)
        viewModel.onChange(
            ListingForm(
                brand = "Opel", model = "Corsa", year = "2019", price = "5000",
                mileage = "60000", doors = "5", districtCode = "WK1"
            )
        )
        return viewModel
    }

    @Test
    fun `after placing, the form shows the indication until the seller goes on`() {
        val viewModel = filledForm(Priced())

        viewModel.save()

        assertEquals(12, viewModel.state.value.placed?.id)
        assertEquals(Loadable.Loaded(fair), viewModel.state.value.price)
        assertNull(viewModel.state.value.savedId)

        viewModel.done()
        assertEquals(12, viewModel.state.value.savedId)
        assertEquals(false, viewModel.state.value.changePrice)
    }

    @Test
    fun `changing the price goes on with the placed listing`() {
        val viewModel = filledForm(Priced())
        viewModel.save()

        viewModel.done(changePrice = true)

        assertEquals(12, viewModel.state.value.savedId)
        assertEquals(true, viewModel.state.value.changePrice)
    }

    @Test
    fun `a failed indication does not place the vehicle twice`() {
        val repository = Priced(fails = true)
        val viewModel = filledForm(repository)

        viewModel.save()
        viewModel.save()

        assertEquals(1, repository.created)
        assertEquals(12, viewModel.state.value.placed?.id)
        assertEquals(Loadable.Failed(R.string.error_no_connection), viewModel.state.value.price)
        assertNull(viewModel.state.value.message)
    }
}
