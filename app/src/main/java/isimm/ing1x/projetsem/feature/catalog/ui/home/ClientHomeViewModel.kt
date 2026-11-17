package isimm.ing1x.projetsem.feature.catalog.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.catalog.domain.CatalogRepository
import isimm.ing1x.projetsem.feature.catalog.domain.FavoritesRepository
import isimm.ing1x.projetsem.feature.catalog.domain.model.CatalogFilters
import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameCard
import isimm.ing1x.projetsem.feature.catalog.domain.model.RecommendedFrame
import isimm.ing1x.projetsem.feature.catalog.domain.model.SortOption
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceProfileRepository
import isimm.ing1x.projetsem.feature.reviews.domain.ReviewRepository
import isimm.ing1x.projetsem.feature.faceshape.domain.model.FaceShape
import isimm.ing1x.projetsem.feature.shop.domain.model.Shop
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ClientHomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    /** Erreur bloquante : aucune section n'a pu être chargée. */
    val error: String? = null,
    val faceShape: FaceShape? = null,
    val recommendations: List<RecommendedFrame> = emptyList(),
    val newest: List<FrameCard> = emptyList(),
    val shops: List<Shop> = emptyList(),
    /** Articles livrés pas encore notés : invitation à laisser un avis. */
    val toReview: List<FrameCard> = emptyList(),
    val message: String? = null,
)

class ClientHomeViewModel(
    private val authRepository: AuthRepository,
    private val catalogRepository: CatalogRepository,
    private val favoritesRepository: FavoritesRepository,
    private val faceProfileRepository: FaceProfileRepository,
    private val reviewRepository: ReviewRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ClientHomeUiState())
    val uiState: StateFlow<ClientHomeUiState> = _uiState.asStateFlow()

    val favoriteIds: StateFlow<Set<String>> = favoritesRepository.favoriteIds

    init {
        load()
    }

    private var loadedOnce = false

    /**
     * Appelé à chaque affichage de l'accueil : au retour d'un autre écran
     * (analyse du visage, commande, avis), les sections sont rafraîchies sans
     * écran de chargement.
     */
    fun onShown() {
        if (loadedOnce) load(isRefresh = true)
        loadedOnce = true
    }

    fun load(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = !isRefresh, isRefreshing = isRefresh, error = null) }
            val userId = authRepository.currentUserId()
            // Chaque section est indépendante : l'échec de l'une n'empêche pas les autres.
            val recos = async { runCatchingCancellable { userId?.let { catalogRepository.recommendations(it, 10) }.orEmpty() } }
            val newest = async { runCatchingCancellable { catalogRepository.search(CatalogFilters(sort = SortOption.NEWEST), limit = 10) } }
            val shops = async { runCatchingCancellable { catalogRepository.shops() } }
            val toReview = async { runCatchingCancellable { reviewRepository.framesToReview() } }
            val face = async { runCatchingCancellable { userId?.let { faceProfileRepository.myFaceShape(it) } } }
            launch { runCatchingCancellable { favoritesRepository.refresh() } }

            val results = listOf(recos.await(), newest.await(), shops.await())
            val allFailed = results.all { it.isFailure }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false,
                    error = if (allFailed) AppError.message(results.first().exceptionOrNull()!!) else null,
                    recommendations = recos.await().getOrDefault(emptyList()),
                    newest = newest.await().getOrDefault(emptyList()),
                    shops = shops.await().getOrDefault(emptyList()),
                    faceShape = face.await().getOrNull(),
                    toReview = toReview.await().getOrDefault(emptyList()),
                )
            }
        }
    }

    fun toggleFavorite(frameId: String) {
        viewModelScope.launch {
            runCatchingCancellable { favoritesRepository.toggle(frameId) }
                .onFailure { e -> _uiState.update { it.copy(message = AppError.message(e)) } }
        }
    }

    /** Avis publié depuis l'invitation : message et liste « À noter » rechargée. */
    fun onReviewChanged(message: String) {
        _uiState.update { it.copy(message = message) }
        load(isRefresh = true)
    }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                ClientHomeViewModel(
                    c.authRepository,
                    c.catalogRepository,
                    c.favoritesRepository,
                    c.faceProfileRepository,
                    c.reviewRepository,
                )
            }
        }
    }
}
