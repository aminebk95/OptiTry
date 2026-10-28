package isimm.ing1x.projetsem.feature.cart.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.cart.domain.CartCalculator
import isimm.ing1x.projetsem.feature.cart.domain.CartRepository
import isimm.ing1x.projetsem.feature.cart.domain.model.CartSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CartUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val summary: CartSummary = CartSummary.EMPTY,
    /** Ligne en cours de modification (indicateur et boutons désactivés). */
    val busyFrameId: String? = null,
    val message: String? = null,
)

class CartViewModel(private val cartRepository: CartRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(CartUiState())
    val uiState: StateFlow<CartUiState> = _uiState.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.summary.isEmpty, error = null) }
            runCatchingCancellable { CartCalculator.summarize(cartRepository.lines()) }
                .onSuccess { summary -> _uiState.update { it.copy(isLoading = false, summary = summary) } }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, error = AppError.message(e)) } }
        }
    }

    fun setQuantity(frameId: String, quantity: Int) = mutate(frameId) {
        if (quantity <= 0) cartRepository.remove(frameId) else cartRepository.setQuantity(frameId, quantity)
    }

    fun remove(frameId: String) = mutate(frameId) { cartRepository.remove(frameId) }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    private fun mutate(frameId: String, action: suspend () -> Unit) {
        if (_uiState.value.busyFrameId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(busyFrameId = frameId) }
            runCatchingCancellable {
                action()
                CartCalculator.summarize(cartRepository.lines())
            }
                .onSuccess { summary -> _uiState.update { it.copy(busyFrameId = null, summary = summary) } }
                .onFailure { e -> _uiState.update { it.copy(busyFrameId = null, message = AppError.message(e)) } }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { CartViewModel(appContainer().cartRepository) }
        }
    }
}
