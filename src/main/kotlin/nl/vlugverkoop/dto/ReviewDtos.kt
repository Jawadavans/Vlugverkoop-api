package nl.vlugverkoop.dto

import kotlinx.serialization.Serializable
import nl.vlugverkoop.model.ReportReason
import nl.vlugverkoop.model.Review
import nl.vlugverkoop.model.Validatable

private const val MAX_REVIEW_LENGTH = 1000
private const val MAX_DETAILS_LENGTH = 500

@Serializable
data class ReviewRequest(val rating: Int, val text: String) : Validatable {
    override fun validate(): List<String> {
        val errors = mutableListOf<String>()
        if (rating !in 1..5) errors.add("rating must be 1 to 5")
        if (text.isBlank() || text.length > MAX_REVIEW_LENGTH) {
            errors.add("text must be 1 to $MAX_REVIEW_LENGTH characters")
        }
        return errors
    }
}

/** [details] may be left out: the reason already says what kind of problem it is. */
@Serializable
data class ReportRequest(val reason: ReportReason, val details: String = "") : Validatable {
    override fun validate(): List<String> =
        if (details.length > MAX_DETAILS_LENGTH) {
            listOf("details may be at most $MAX_DETAILS_LENGTH characters")
        } else {
            emptyList()
        }
}

@Serializable
data class ReviewResponse(val rating: Int, val text: String, val buyerName: String, val createdAt: String)

/** @property average null while there are no reviews. */
@Serializable
data class SellerReviewsResponse(
    val userId: Int,
    val displayName: String,
    val average: Double?,
    val count: Int,
    val reviews: List<ReviewResponse>
)

fun Review.toResponse() = ReviewResponse(rating, text, buyerName, createdAt.toString())
