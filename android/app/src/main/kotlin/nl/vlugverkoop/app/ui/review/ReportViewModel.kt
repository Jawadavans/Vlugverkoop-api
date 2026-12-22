package nl.vlugverkoop.app.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.ReviewRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.ReportReason
import nl.vlugverkoop.app.data.model.ReportRequest
import nl.vlugverkoop.app.ui.common.messageRes

data class ReportUiState(
    val reason: ReportReason? = null,
    val details: String = "",
    val busy: Boolean = false,
    val error: Int? = null,
    val sent: Boolean = false
)

/** @param listingId the listing to report, or null to report the user [userId]. */
class ReportViewModel(
    private val repository: ReviewRepository,
    private val listingId: Int?,
    private val userId: Int?
) : ViewModel() {
    private val _state = MutableStateFlow(ReportUiState())
    val state = _state.asStateFlow()

    fun onReason(reason: ReportReason) = _state.update { it.copy(reason = reason, error = null) }

    fun onDetails(details: String) = _state.update { it.copy(details = details.take(MAX_LENGTH)) }

    fun send() {
        val state = state.value
        if (state.busy) return
        val reason = state.reason
        if (reason == null) {
            _state.update { it.copy(error = R.string.validation_reason) }
            return
        }
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                val report = ReportRequest(reason, state.details.trim())
                if (listingId != null) {
                    repository.reportListing(listingId, report)
                } else {
                    repository.reportUser(checkNotNull(userId), report)
                }
                _state.update { it.copy(busy = false, sent = true) }
            } catch (e: ApiException) {
                _state.update { it.copy(busy = false, error = e.messageRes()) }
            }
        }
    }

    private companion object {
        const val MAX_LENGTH = 500
    }
}
