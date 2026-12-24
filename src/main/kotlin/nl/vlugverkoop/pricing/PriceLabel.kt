package nl.vlugverkoop.pricing

/**
 * Tells the buyer how the asking price of a listing compares to its indication price.
 */
enum class PriceLabel {
    /** The asking price is more than 15% below the indication price. */
    GOOD_DEAL,

    /** The asking price is within 15% of the indication price (15% itself counts as fair). */
    FAIR,

    /** The asking price is more than 15% above the indication price. */
    TOO_EXPENSIVE,

    /** Fewer than 2 comparable listings were found, so no reliable indication can be given. */
    NOT_ENOUGH_DATA
}
