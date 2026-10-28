package isimm.ing1x.projetsem.feature.catalog.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.navigation.FrameDetailRoute
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.cart.domain.CartRepository
import isimm.ing1x.projetsem.feature.catalog.domain.CatalogRepository
import isimm.ing1x.projetsem.feature.catalog.domain.FavoritesRepository
import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameDetail
import isimm.ing1x.projetsem.feature.catalog.domain.model.RecommendedFrame
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FrameDetailUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val detail: FrameDetail? = null,
    val similar: List<RecommendedFrame> = emptyList(),
    val isAddingToCart: Boolean = false,
    /** Ajout réussi : message avec l'action « Voir le panier ». */
    val addedToCart: Boolean = false,
    val message: String? = null,
)

class FrameDetailViewModel(
    private val frameId: String,
    private val catalogRepository: CatalogRepository,
    private val favoritesRepository: FavoritesRepository,
    private val cartRepository: CartRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FrameDetailUiState())
    val uiState: StateFlow<FrameDetailUiState> = _uiState.asStateFlow()

    val favoriteIds: StateFlow<Set<String>> = favoritesRepository.favoriteIds

    init {
        load()
        // Une vue comptée par ouverture de la fiche (pas à chaque rechargement).
        viewModelScope.launch { runCatchingCancellable { catalogRepository.recordView(frameId) } }
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatchingCancellable { catalogRepository.detail(frameId) }
                .onSuccess { detail -> _uiState.update { it.copy(isLoading = false, detail = detail) } }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, error = AppError.message(e)) } }
            // Section secondaire : son échec ne bloque pas la fiche.
            runCatchingCancellable { catalogRepository.similar(frameId, 8) }
                .onSuccess { list -> _uiState.update { it.copy(similar = list) } }
        }
    }

    fun toggleFavorite(id: String = frameId) {
        viewModelScope.launch {
            runCatchingCancellable { favoritesRepository.toggle(id) }
                .onFailure { e -> _uiState.update { it.copy(message = AppError.message(e)) } }
        }
    }

    fun addToCart() {
        if (_uiState.value.isAddingToCart) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAddingToCart = true) }
            runCatchingCancellable { cartRepository.add(frameId) }
                .onSuccess { _uiState.update { it.copy(isAddingToCart = false, addedToCart = true) } }
                .onFailure { e -> _uiState.update { it.copy(isAddingToCart = false, message = AppError.message(e)) } }
        }
    }

    fun addedToCartShown() = _uiState.update { it.copy(addedToCart = false) }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val route = createSavedStateHandle().toRoute<FrameDetailRoute>()
                val c = appContainer()
                FrameDetailViewModel(route.frameId, c.catalogRepository, c.favoritesRepository, c.cartRepository)
            }
        }
    }
}
