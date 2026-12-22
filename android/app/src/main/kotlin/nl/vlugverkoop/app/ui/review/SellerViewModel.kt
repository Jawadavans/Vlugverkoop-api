package nl.vlugverkoop.app.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import nl.vlugverkoop.app.data.ReviewRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.SellerReviews
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.messageRes

class SellerViewModel(private val repository: ReviewRepository, private val userId: Int) : ViewModel() {
    private val _state = MutableStateFlow<Loadable<SellerReviews>>(Loadable.Loading)
    val state = _state.asStateFlow()

    fun refresh() {
        if (_state.value !is Loadable.Loaded) _state.value = Loadable.Loading
        viewModelScope.launch {
            _state.value = try {
                Loadable.Loaded(repository.seller(userId))
            } catch (e: ApiException) {
                Loadable.Failed(e.messageRes())
            }
        }
    }
}
