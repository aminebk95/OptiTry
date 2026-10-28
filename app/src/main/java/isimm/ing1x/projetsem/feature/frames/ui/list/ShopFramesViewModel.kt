package isimm.ing1x.projetsem.feature.frames.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.frames.domain.FrameRepository
import isimm.ing1x.projetsem.feature.frames.domain.model.Frame
import isimm.ing1x.projetsem.feature.shop.domain.ShopRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ShopFramesUiState {
    data object Loading : ShopFramesUiState
    /** L'opticien n'a pas encore créé sa boutique. */
    data object NoShop : ShopFramesUiState
    data class Error(val message: String) : ShopFramesUiState
    data class Content(val frames: List<Frame>, val isRefreshing: Boolean = false) : ShopFramesUiState
}

class ShopFramesViewModel(
    private val authRepository: AuthRepository,
    private val shopRepository: ShopRepository,
    private val frameRepository: FrameRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<ShopFramesUiState>(ShopFramesUiState.Loading)
    val uiState: StateFlow<ShopFramesUiState> = _uiState.asStateFlow()

    /** Appelé à chaque affichage de l'écran (retour depuis l'édition compris). */
    fun load() {
        viewModelScope.launch {
            // Liste déjà affichée : rafraîchissement discret, sans écran de chargement.
            _uiState.update { current ->
                if (current is ShopFramesUiState.Content) current.copy(isRefreshing = true)
                else ShopFramesUiState.Loading
            }
            runCatchingCancellable {
                val userId = authRepository.currentUserId() ?: error("Session expirée")
                val shop = shopRepository.getShopByOwner(userId) ?: return@runCatchingCancellable null
                frameRepository.getShopFrames(shop.id)
            }.onSuccess { frames ->
                _uiState.value = if (frames == null) ShopFramesUiState.NoShop else ShopFramesUiState.Content(frames)
            }.onFailure { e ->
                _uiState.value = ShopFramesUiState.Error(AppError.message(e))
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                ShopFramesViewModel(c.authRepository, c.shopRepository, c.frameRepository)
            }
        }
    }
}
