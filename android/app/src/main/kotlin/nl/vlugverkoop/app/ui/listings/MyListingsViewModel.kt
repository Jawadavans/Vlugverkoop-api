package nl.vlugverkoop.app.ui.listings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import nl.vlugverkoop.app.data.ListingRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.messageRes

class MyListingsViewModel(private val repository: ListingRepository) : ViewModel() {
    private val _state = MutableStateFlow<Loadable<List<Listing>>>(Loadable.Loading)
    val state = _state.asStateFlow()

    fun refresh() {
        if (_state.value !is Loadable.Loaded) _state.value = Loadable.Loading
        viewModelScope.launch {
            _state.value = try {
                Loadable.Loaded(repository.mine())
            } catch (e: ApiException) {
                Loadable.Failed(e.messageRes())
            }
        }
    }
}
