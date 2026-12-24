package nl.vlugverkoop.app

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import nl.vlugverkoop.app.data.ApiReviewRepository
import nl.vlugverkoop.app.data.ReviewRepository
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.ReportReason
import nl.vlugverkoop.app.data.model.ReportRequest
import nl.vlugverkoop.app.data.model.Review
import nl.vlugverkoop.app.data.model.SellerReviews
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.review.ReportViewModel
import nl.vlugverkoop.app.ui.review.ReviewViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ReviewTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private class Reviews : ReviewRepository {
        var stored: Review? = null
        var refuse = false
        val reported = mutableListOf<Pair<Int, ReportRequest>>()

        override suspend fun seller(userId: Int): SellerReviews = error("not expected")
        override suspend fun ofReservation(reservationId: Int) = stored
        override suspend fun add(reservationId: Int, rating: Int, text: String): Review {
            if (refuse) {
                // Written on another phone in the meantime
                stored = Review(2, "eerder", "Sam")
                throw ApiException(status = 409, code = "ALREADY_REVIEWED")
            }
            return Review(rating, text, "Sam").also { stored = it }
        }

        override suspend fun reportListing(listingId: Int, report: ReportRequest) {
            reported.add(listingId to report)
        }

        override suspend fun reportUser(userId: Int, report: ReportRequest): Unit =
            throw ApiException(status = null)
    }

    private fun review(repository: Reviews) = ReviewViewModel(repository, reservationId = 1).apply { refresh() }

    @Test
    fun `a review without stars or text is not sent`() {
        val repository = Reviews()
        val viewModel = review(repository)

        viewModel.onText("Netjes")
        viewModel.send()

        assertEquals(R.string.validation_review, viewModel.state.value.error)
        assertNull(repository.stored)
    }

    @Test
    fun `a sent review is shown`() {
        val viewModel = review(Reviews())

        viewModel.onRating(4)
        viewModel.onText(" Netjes ")
        viewModel.send()

        assertEquals(Loadable.Loaded(Review(4, "Netjes", "Sam")), viewModel.state.value.review)
    }

    @Test
    fun `when it was already reviewed, that review is shown with the reason`() {
        val repository = Reviews().apply { refuse = true }
        val viewModel = review(repository)

        viewModel.onRating(5)
        viewModel.onText("Netjes")
        viewModel.send()

        assertEquals(R.string.error_already_reviewed, viewModel.state.value.error)
        assertEquals(Loadable.Loaded(Review(2, "eerder", "Sam")), viewModel.state.value.review)
    }

    @Test
    fun `a report needs a reason and goes to the listing`() {
        val repository = Reviews()
        val viewModel = ReportViewModel(repository, listingId = 3, userId = null)

        viewModel.send()
        assertEquals(R.string.validation_reason, viewModel.state.value.error)

        viewModel.onReason(ReportReason.FRAUD)
        viewModel.onDetails("vooraf betalen")
        viewModel.send()

        assertEquals(listOf(3 to ReportRequest(ReportReason.FRAUD, "vooraf betalen")), repository.reported)
        assertTrue(viewModel.state.value.sent)
    }

    @Test
    fun `a report that does not arrive stays on screen`() {
        val viewModel = ReportViewModel(Reviews(), listingId = null, userId = 2)
        viewModel.onReason(ReportReason.SPAM)

        viewModel.send()

        assertEquals(R.string.error_no_connection, viewModel.state.value.error)
        assertEquals(false, viewModel.state.value.sent)
    }

    @Test
    fun `a reservation without a review is not an error`() = runTest {
        val api = ApiClient("http://10.0.2.2:8080", InMemorySessionStore(), MockEngine {
            respond("""{"errors":["no review"]}""", HttpStatusCode.NotFound)
        })

        assertNull(ApiReviewRepository(api).ofReservation(1))
    }
}
