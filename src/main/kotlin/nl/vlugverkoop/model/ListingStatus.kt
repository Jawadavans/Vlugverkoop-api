package nl.vlugverkoop.model

/** Whether the vehicle of a listing can still be bought. */
enum class ListingStatus {
    /** Buyers can see the listing and ask to reserve it. */
    AVAILABLE,

    /** The seller accepted a reservation. */
    RESERVED,

    /** The vehicle was picked up. */
    SOLD,

    /** The seller took the listing down, but it is kept for the history. */
    WITHDRAWN
}
