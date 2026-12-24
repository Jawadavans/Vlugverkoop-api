package nl.vlugverkoop.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Review(val rating: Int, val text: String, val buyerName: String)

@Serializable
data class ReviewRequest(val rating: Int, val text: String)

/** @property average null while there are no reviews. */
@Serializable
data class SellerReviews(
    val userId: Int,
    val displayName: String,
    val average: Double? = null,
    val count: Int,
    val reviews: List<Review>
)

enum class ReportReason { SPAM, FRAUD, OFFENSIVE, OTHER }

@Serializable
data class ReportRequest(val reason: ReportReason, val details: String)
