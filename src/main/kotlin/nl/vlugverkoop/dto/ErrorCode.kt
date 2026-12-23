package nl.vlugverkoop.dto

/**
 * Says which problem it is, for the cases that share a status code. The app uses it to show
 * a text in the language of the user; the English `errors` are for developers.
 */
enum class ErrorCode {
    /** The listing is reserved, sold or withdrawn. */
    NOT_AVAILABLE,

    /** This buyer already has an open request for the listing. */
    ALREADY_REQUESTED,

    /** The 48 hours are over. */
    EXPIRED,

    /** Someone else changed it; load it again. */
    CHANGED,

    /** The action does not exist in this state. */
    INVALID_STATE,

    /** Two changes at the same moment; try again. */
    BUSY,

    /** You cannot reserve your own listing. */
    OWN_LISTING,

    /** This action belongs to the other side. */
    WRONG_ROLE,

    /** The listing already has the maximum number of photos. */
    TOO_MANY_PHOTOS,

    /** You already keep the maximum number of searches. */
    TOO_MANY_SEARCHES,

    /** This reservation has a review already. */
    ALREADY_REVIEWED,

    /** A new position while you are not (or no longer) sharing your location. */
    NOT_SHARING
}
