package nl.vlugverkoop.app

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import nl.vlugverkoop.app.data.ApiReservationRepository
import nl.vlugverkoop.app.data.ReservationRepository
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.Person
import nl.vlugverkoop.app.data.model.Reservation
import nl.vlugverkoop.app.data.model.ReservationAction
import nl.vlugverkoop.app.data.model.ReservationStatus
import nl.vlugverkoop.app.data.model.Role
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.reservations.ReservationDetailViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

fun reservation(
    status: ReservationStatus = ReservationStatus.REQUESTED,
    version: Int = 0,
    role: Role = Role.BUYER,
    actions: List<ReservationAction> = listOf(ReservationAction.CANCEL)
) = Reservation(
    id = 9,
    status = status,
    version = version,
    price = 5_000.0,
    secondsLeft = 7_260,
    yourRole = role,
    actions = actions,
    buyer = Person(3, "Kim"),
    listing = listing()
)

class ReservationTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @Test
    fun `a refused action shows why and the new status`() {
        val repository = object : ReservationRepository {
            var sentVersion = -1
            var reads = 0
            override suspend fun request(listingId: Int) = error("not expected")
            override suspend fun history(role: Role) = error("not expected")

            // The seller accepted between the first and the second read
            override suspend fun get(id: Int) =
                if (reads++ == 0) reservation() else reservation(ReservationStatus.ACCEPTED, version = 1)

            override suspend fun perform(id: Int, action: ReservationAction, version: Int): Reservation {
                sentVersion = version
                throw ApiException(status = 409, code = "CHANGED")
            }
        }
        val viewModel = ReservationDetailViewModel(repository, 9)
        viewModel.refresh()

        viewModel.perform(ReservationAction.CANCEL)

        assertEquals(0, repository.sentVersion)
        assertEquals(R.string.error_changed, viewModel.state.value.message)
        val shown = viewModel.state.value.reservation as Loadable.Loaded
        assertEquals(ReservationStatus.ACCEPTED, shown.value.status)
    }

    @Test
    fun `the history and the actions go to the right addresses`() = runTest {
        val requests = mutableListOf<HttpRequestData>()
        val api = ApiClient("http://server", InMemorySessionStore(), MockEngine { request ->
            requests.add(request)
            respond("", HttpStatusCode.NotFound)
        })
        val repository = ApiReservationRepository(api)

        listOf<suspend () -> Unit>(
            { repository.history(Role.SELLER) },
            { repository.request(4) },
            { repository.perform(9, ReservationAction.ACCEPT, version = 2) }
        ).forEach { call ->
            try {
                call()
            } catch (e: ApiException) {
                assertEquals(404, e.status)
            }
        }

        assertEquals(
            listOf(
                "GET http://server/me/reservations?role=seller",
                "POST http://server/listings/4/reservations",
                "POST http://server/reservations/9/accept"
            ),
            requests.map { "${it.method.value} ${it.url}" }
        )
    }
}
