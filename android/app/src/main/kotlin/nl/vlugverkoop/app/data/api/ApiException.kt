package nl.vlugverkoop.app.data.api

import kotlinx.serialization.Serializable

/**
 * A request that did not work.
 *
 * @property status the HTTP status, or null when the server could not be reached at all.
 * @property code tells apart problems with the same status, such as EXPIRED and CHANGED.
 */
class ApiException(val status: Int?, val code: String? = null) :
    Exception("request failed: ${status ?: "no connection"} ${code.orEmpty()}")

/** The error answer of the server. Its English texts are for developers and are not shown. */
@Serializable
internal data class ErrorBody(val errors: List<String> = emptyList(), val code: String? = null)
