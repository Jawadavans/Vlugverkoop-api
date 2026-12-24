package nl.vlugverkoop.app

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import nl.vlugverkoop.app.data.ApiListingRepository
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.cache.ListingCache
import nl.vlugverkoop.app.data.model.CarDetails
import nl.vlugverkoop.app.data.model.DistrictChoice
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.MotorcycleDetails
import nl.vlugverkoop.app.data.model.NewListing
import nl.vlugverkoop.app.data.model.PlateCheck
import nl.vlugverkoop.app.data.model.ScooterDetails
import nl.vlugverkoop.app.data.model.VehicleType
import nl.vlugverkoop.app.ui.common.messageRes
import nl.vlugverkoop.app.ui.form.ListingForm
import nl.vlugverkoop.app.ui.form.ListingFormViewModel
import nl.vlugverkoop.app.ui.form.filledWith
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** The licence plate check in the form. RDW itself is never asked: the server is faked. */
class PlateCheckTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val noCache = object : ListingCache {
        override suspend fun save(listings: List<Listing>) = Unit
        override suspend fun load(): List<Listing> = emptyList()
    }

    private fun repository(engine: MockEngine) =
        ApiListingRepository(ApiClient("http://10.0.2.2:8080", InMemorySessionStore(), engine), noCache)

    @Test
    fun `reads the answer of the server`() = runTest {
        var asked = ""
        val engine = MockEngine { request ->
            asked = request.url.encodedPath
            respond(
                """{"plate":"AB123C","vehicleType":"CAR","brand":"OPEL","model":"CORSA","year":2019,
                   "engineCc":1200,"doors":5,"powerKw":55.5,"maxSpeedKmh":170,"licenseCategory":null,
                   "a2Restriction":null,"carForm":{"brand":"OPEL","model":"CORSA","year":2019,"doors":5},
                   "motorcycleForm":null,"scooterForm":null}""",
                headers = json
            )
        }

        val found = repository(engine).checkPlate("AB123C")

        assertEquals("/plates/AB123C", asked)
        assertEquals(PlateCheck(VehicleType.CAR, carForm = CarDetails("OPEL", "CORSA", 2019, 5)), found)
    }

    @Test
    fun `every refusal of the check has its own message`() = runTest {
        val expected = mapOf(
            "PLATE_INVALID" to (HttpStatusCode.BadRequest to R.string.error_plate_invalid),
            "PLATE_NOT_FOUND" to (HttpStatusCode.NotFound to R.string.error_plate_not_found),
            "UNSUPPORTED_VEHICLE" to (HttpStatusCode.UnprocessableEntity to R.string.error_plate_unsupported),
            "RDW_UNAVAILABLE" to (HttpStatusCode.ServiceUnavailable to R.string.error_rdw_unavailable)
        )
        expected.forEach { (code, answer) ->
            val (status, message) = answer
            val engine = MockEngine { respond("""{"code":"$code","errors":["x"]}""", status, json) }

            val failure = try {
                repository(engine).checkPlate("AB123C")
                null
            } catch (e: ApiException) {
                e
            }

            assertEquals(code, message, failure?.messageRes())
        }
    }

    private class Plates(private val answer: () -> PlateCheck) : FakeListingRepository() {
        val asked = mutableListOf<String>()
        var created = 0
        override suspend fun districts() = emptyList<DistrictChoice>()
        override suspend fun checkPlate(plate: String): PlateCheck {
            asked.add(plate)
            return answer()
        }

        override suspend fun create(listing: NewListing): Listing {
            created++
            return listing(id = 12)
        }
    }

    private fun form(repository: Plates) = ListingFormViewModel(repository, listingId = null, currentYear = 2026)

    @Test
    fun `a found plate fills in the form and keeps what only the seller knows`() {
        val repository = Plates {
            PlateCheck(
                VehicleType.MOTORCYCLE,
                motorcycleForm = MotorcycleDetails("YAMAHA", "MT-07", 2021, 689, 54)
            )
        }
        val viewModel = form(repository)
        viewModel.onChange(ListingForm(price = "6500", mileage = "12000", districtCode = "WK1"))

        viewModel.onPlate(" ab-12.3 c ")
        viewModel.lookUpPlate()

        assertEquals(listOf("ab123c"), repository.asked)
        assertEquals(
            ListingForm(
                type = VehicleType.MOTORCYCLE, brand = "YAMAHA", model = "MT-07", year = "2021",
                price = "6500", mileage = "12000", engineCc = "689", powerKw = "54", districtCode = "WK1"
            ),
            viewModel.state.value.form
        )
        assertEquals(R.string.plate_filled, viewModel.state.value.plateMessage)
    }

    @Test
    fun `what RDW does not know stays as typed`() {
        val typed = ListingForm(model = "Neo's", year = "2020", maxSpeedKmh = 45)

        val filled = typed.filledWith(
            PlateCheck(VehicleType.SCOOTER, scooterForm = ScooterDetails("YAMAHA", "", null, null))
        )

        assertEquals(typed.copy(type = VehicleType.SCOOTER, brand = "YAMAHA"), filled)
    }

    @Test
    fun `a scooter without a known top speed says so`() {
        val viewModel = form(Plates {
            PlateCheck(VehicleType.SCOOTER, scooterForm = ScooterDetails("YAMAHA", "NEO", 2022, null))
        })

        viewModel.onPlate("AB123C")
        viewModel.lookUpPlate()

        assertEquals(R.string.plate_filled_no_speed, viewModel.state.value.plateMessage)
    }

    @Test
    fun `when the lookup fails the form stays and can still be saved`() {
        val repository = Plates { throw ApiException(status = 503, code = "RDW_UNAVAILABLE") }
        val viewModel = form(repository)
        val typed = ListingForm(
            brand = "Opel", model = "Corsa", year = "2019", price = "5000",
            mileage = "60000", doors = "5", districtCode = "WK1"
        )
        viewModel.onChange(typed)

        viewModel.onPlate("AB123C")
        viewModel.lookUpPlate()

        assertEquals(R.string.error_rdw_unavailable, viewModel.state.value.plateMessage)
        assertEquals(typed, viewModel.state.value.form)
        viewModel.save()
        assertEquals(1, repository.created)
    }

    @Test
    fun `without a plate nothing is looked up and placing works`() {
        val repository = Plates { error("not expected") }
        val viewModel = form(repository)

        viewModel.lookUpPlate()

        assertEquals(emptyList<String>(), repository.asked)
        assertEquals(R.string.error_plate_invalid, viewModel.state.value.plateMessage)
        viewModel.onPlate("")
        assertNull(viewModel.state.value.plateMessage)
        viewModel.onChange(
            ListingForm(
                brand = "Opel", model = "Corsa", year = "2019", price = "5000",
                mileage = "60000", doors = "5", districtCode = "WK1"
            )
        )
        viewModel.save()
        assertEquals(1, repository.created)
    }
}
