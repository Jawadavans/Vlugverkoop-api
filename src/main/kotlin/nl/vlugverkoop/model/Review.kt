package nl.vlugverkoop.model

import java.time.Instant

/** What a buyer said about the seller after a completed reservation. */
data class Review(val rating: Int, val text: String, val buyerName: String, val createdAt: Instant)

/** Why someone reports a listing or a user. */
enum class ReportReason { SPAM, FRAUD, OFFENSIVE, OTHER }
