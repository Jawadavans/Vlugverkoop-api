package nl.vlugverkoop.app.ui.reservations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.vlugverkoop.app.data.ReservationRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.Reservation
import nl.vlugverkoop.app.data.model.Role
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.messageRes

/** The history as buyer or as seller. */
data class ReservationsUiState(
    val role: Role = Role.BUYER,
    val reservations: Loadable<List<Reservation>> = Loadable.Loading
)

class ReservationsViewModel(private val repository: ReservationRepository) : ViewModel() {
    private val _state = MutableStateFlow(ReservationsUiState())
    val state = _state.asStateFlow()

    private var loading: Job? = null

    fun onRole(role: Role) {
        if (role == state.value.role) return
        // The list of the other side must not stay on screen
        _state.value = ReservationsUiState(role)
        refresh()
    }

    fun refresh() {
        loading?.cancel()
        val role = state.value.role
        if (state.value.reservations !is Loadable.Loaded) {
            _state.update { it.copy(reservations = Loadable.Loading) }
        }
        loading = viewModelScope.launch {
            val result = try {
                Loadable.Loaded(repository.history(role))
            } catch (e: ApiException) {
                Loadable.Failed(e.messageRes())
            }
            _state.update { it.copy(reservations = result) }
        }
    }
}
