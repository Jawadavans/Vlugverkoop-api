package nl.vlugverkoop.app.ui.photo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.ListingRepository

/** @property done true once the photo is on the server, so the camera can close. */
data class CameraUiState(val busy: Boolean = false, val message: Int? = null, val done: Boolean = false)

class CameraViewModel(private val listings: ListingRepository, private val listingId: Int) : ViewModel() {
    private val _state = MutableStateFlow(CameraUiState())
    val state = _state.asStateFlow()

    fun upload(read: suspend () -> ByteArray?) {
        if (state.value.busy) return
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            val problem = listings.uploadPhoto(listingId, read)
            _state.update { it.copy(busy = false, message = problem, done = problem == null) }
        }
    }

    fun captureFailed() = _state.update { it.copy(message = R.string.error_camera) }

    fun messageShown() = _state.update { it.copy(message = null) }
}
