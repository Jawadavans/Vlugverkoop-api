package nl.vlugverkoop.app.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.vlugverkoop.app.data.SavedSearchRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.SavedSearch
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.messageRes

data class SearchesUiState(
    val searches: Loadable<List<SavedSearch>> = Loadable.Loading,
    val message: Int? = null
)

class SearchesViewModel(private val repository: SavedSearchRepository) : ViewModel() {
    private val _state = MutableStateFlow(SearchesUiState())
    val state = _state.asStateFlow()

    fun refresh() {
        if (_state.value.searches !is Loadable.Loaded) {
            _state.update { it.copy(searches = Loadable.Loading) }
        }
        viewModelScope.launch { load() }
    }

    fun delete(id: Int) {
        viewModelScope.launch {
            try {
                repository.delete(id)
            } catch (e: ApiException) {
                _state.update { it.copy(message = e.messageRes()) }
            }
            load()
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }

    private suspend fun load() {
        val result = try {
            Loadable.Loaded(repository.all())
        } catch (e: ApiException) {
            Loadable.Failed(e.messageRes())
        }
        _state.update { it.copy(searches = result) }
    }
}
