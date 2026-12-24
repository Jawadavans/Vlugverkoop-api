package nl.vlugverkoop.app.data

import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.ReportRequest
import nl.vlugverkoop.app.data.model.Review
import nl.vlugverkoop.app.data.model.ReviewRequest
import nl.vlugverkoop.app.data.model.SellerReviews

/** Reviews of sellers and reporting abuse. */
interface ReviewRepository {
    suspend fun seller(userId: Int): SellerReviews

    /** @return null while the reservation has no review. */
    suspend fun ofReservation(reservationId: Int): Review?
    suspend fun add(reservationId: Int, rating: Int, text: String): Review
    suspend fun reportListing(listingId: Int, report: ReportRequest)
    suspend fun reportUser(userId: Int, report: ReportRequest)
}

class ApiReviewRepository(private val api: ApiClient) : ReviewRepository {

    override suspend fun seller(userId: Int): SellerReviews = api.call(HttpMethod.Get, "users/$userId/reviews")

    override suspend fun ofReservation(reservationId: Int): Review? = try {
        api.call<Review>(HttpMethod.Get, "reservations/$reservationId/review")
    } catch (e: ApiException) {
        if (e.status != 404) throw e
        null
    }

    override suspend fun add(reservationId: Int, rating: Int, text: String): Review =
        api.call(HttpMethod.Post, "reservations/$reservationId/review", ReviewRequest(rating, text))

    override suspend fun reportListing(listingId: Int, report: ReportRequest) =
        send("listings/$listingId/reports", report)

    override suspend fun reportUser(userId: Int, report: ReportRequest) = send("users/$userId/reports", report)

    private suspend fun send(path: String, report: ReportRequest) {
        api.send(HttpMethod.Post, path) {
            contentType(ContentType.Application.Json)
            setBody(report)
        }
    }
}
