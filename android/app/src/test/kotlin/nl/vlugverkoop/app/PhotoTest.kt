package nl.vlugverkoop.app

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.test.runTest
import nl.vlugverkoop.app.data.ReservationRepository
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.Reservation
import nl.vlugverkoop.app.data.model.ReservationAction
import nl.vlugverkoop.app.data.model.Role
import nl.vlugverkoop.app.data.session.Session
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.detail.ListingDetailViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

internal object NoReservations : ReservationRepository {
    override suspend fun request(listingId: Int): Reservation = error("not expected")
    override suspend fun history(role: Role): List<Reservation> = error("not expected")
    override suspend fun get(id: Int): Reservation = error("not expected")
    override suspend fun perform(id: Int, action: ReservationAction, version: Int): Reservation =
        error("not expected")
}

class PhotoTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @Test
    fun `the client for pictures sends the token only to our own server`() = runTest {
        val sent = mutableMapOf<String, String?>()
        val engine = MockEngine { request ->
            sent[request.url.host] = request.headers[HttpHeaders.Authorization]
            respond("")
        }
        val session = InMemorySessionStore(Session("the-token", 7, "Sam"))
        val images = ApiClient("http://10.0.2.2:8080", session, engine).imageClient

        images.get("http://10.0.2.2:8080/photos/1")
        images.get("http://elsewhere.example/photos/1")

        assertEquals("Bearer the-token", sent["10.0.2.2"])
        assertNull(sent["elsewhere.example"])
    }

    /** Keeps the photo ids of one listing, like the server does. */
    private class WithPhotos(private val refuse: Boolean = false) : FakeListingRepository() {
        var photos = emptyList<Int>()
        override suspend fun get(id: Int) = listing().copy(photos = photos)
        override suspend fun addPhoto(id: Int, jpeg: ByteArray): Listing {
            if (refuse) throw ApiException(status = 409, code = "TOO_MANY_PHOTOS")
            photos = photos + (photos.size + 1)
            return get(id)
        }
    }

    private fun detail(repository: FakeListingRepository) =
        ListingDetailViewModel(repository, NoReservations, FakeFavorites(), FakeChats(), listingId = 1, userId = 7)

    private fun ListingDetailViewModel.photos() = (state.value.listing as Loadable.Loaded).value.photos

    @Test
    fun `an added photo shows up`() {
        val viewModel = detail(WithPhotos())

        viewModel.addPhoto { byteArrayOf(1) }

        assertEquals(listOf(1), viewModel.photos())
        assertNull(viewModel.state.value.message)
    }

    @Test
    fun `a file that is not a picture and a full listing give their own message`() {
        val notAPicture = detail(WithPhotos())
        val full = detail(WithPhotos(refuse = true))

        notAPicture.addPhoto { null }
        full.addPhoto { byteArrayOf(1) }

        assertEquals(R.string.error_photo_unreadable, notAPicture.state.value.message)
        assertEquals(R.string.error_too_many_photos, full.state.value.message)
        assertEquals(false, full.state.value.busy)
    }
}
