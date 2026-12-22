package nl.vlugverkoop.app.ui.reservations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.vlugverkoop.app.data.ReservationRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.Reservation
import nl.vlugverkoop.app.data.model.ReservationAction
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.messageRes

data class ReservationDetailUiState(
    val reservation: Loadable<Reservation> = Loadable.Loading,
    val busy: Boolean = false,
    val message: Int? = null
)

class ReservationDetailViewModel(
    private val repository: ReservationRepository,
    private val reservationId: Int
) : ViewModel() {
    private val _state = MutableStateFlow(ReservationDetailUiState())
    val state = _state.asStateFlow()

    fun refresh() {
        if (_state.value.reservation is Loadable.Failed) {
            _state.update { it.copy(reservation = Loadable.Loading) }
        }
        viewModelScope.launch { load() }
    }

    /** Sends the version that is on screen: if it is out of date, the server refuses with 409. */
    fun perform(action: ReservationAction) {
        val shown = (state.value.reservation as? Loadable.Loaded)?.value ?: return
        if (state.value.busy) return
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                val changed = repository.perform(reservationId, action, shown.version)
                _state.update { it.copy(reservation = Loadable.Loaded(changed), busy = false) }
            } catch (e: ApiException) {
                // Refused: say why, and show how things are now
                _state.update { it.copy(busy = false, message = e.messageRes()) }
                load()
            }
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }

    private suspend fun load() {
        try {
            val reservation = repository.get(reservationId)
            _state.update { it.copy(reservation = Loadable.Loaded(reservation)) }
        } catch (e: ApiException) {
            // Keep what is on screen when only a refresh fails
            if (_state.value.reservation !is Loadable.Loaded) {
                _state.update { it.copy(reservation = Loadable.Failed(e.messageRes())) }
            }
        }
    }
}
