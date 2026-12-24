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
import nl.vlugverkoop.app.data.model.Review
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.messageRes

/**
 * @property review the review of this reservation, or null when there is none yet.
 * @property error what is wrong with the form, or why sending did not work.
 */
data class ReviewUiState(
    val review: Loadable<Review?> = Loadable.Loading,
    val rating: Int = 0,
    val text: String = "",
    val busy: Boolean = false,
    val error: Int? = null
)

class ReviewViewModel(private val repository: ReviewRepository, private val reservationId: Int) : ViewModel() {
    private val _state = MutableStateFlow(ReviewUiState())
    val state = _state.asStateFlow()

    fun refresh() {
        if (_state.value.review is Loadable.Failed) {
            _state.update { it.copy(review = Loadable.Loading) }
        }
        viewModelScope.launch { load() }
    }

    fun onRating(rating: Int) = _state.update { it.copy(rating = rating, error = null) }

    fun onText(text: String) = _state.update { it.copy(text = text.take(MAX_LENGTH), error = null) }

    fun send() {
        val state = state.value
        if (state.busy) return
        if (state.rating == 0 || state.text.isBlank()) {
            _state.update { it.copy(error = R.string.validation_review) }
            return
        }
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                val review = repository.add(reservationId, state.rating, state.text.trim())
                _state.update { it.copy(busy = false, review = Loadable.Loaded(review)) }
            } catch (e: ApiException) {
                _state.update { it.copy(busy = false, error = e.messageRes()) }
                // For example reviewed on another phone in the meantime: show that review
                load()
            }
        }
    }

    private suspend fun load() {
        try {
            val review = repository.ofReservation(reservationId)
            _state.update { it.copy(review = Loadable.Loaded(review)) }
        } catch (e: ApiException) {
            if (_state.value.review !is Loadable.Loaded) {
                _state.update { it.copy(review = Loadable.Failed(e.messageRes())) }
            }
        }
    }

    private companion object {
        const val MAX_LENGTH = 1000
    }
}
