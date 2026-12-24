package nl.vlugverkoop.dto

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/**
 * Sent to the app when a request fails, so the app only has to read one error format.
 *
 * - Status 400: the request contains invalid data. The app shows each message under the matching input field.
 * - Status 404: the requested item does not exist.
 *
 * @property code only filled when the status alone does not say what is wrong.
 */
@Serializable
data class ValidationErrorResponse(
    val errors: List<String>,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val code: ErrorCode? = null
)
