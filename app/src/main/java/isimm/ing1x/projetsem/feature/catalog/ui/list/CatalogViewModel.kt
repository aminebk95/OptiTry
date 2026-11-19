package isimm.ing1x.projetsem.feature.catalog.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.navigation.CatalogRoute
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.catalog.domain.CatalogRepository
import isimm.ing1x.projetsem.feature.catalog.domain.FavoritesRepository
import isimm.ing1x.projetsem.feature.catalog.domain.model.CatalogFilters
import isimm.ing1x.projetsem.feature.catalog.domain.model.FilterOptions
import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameCard
import isimm.ing1x.projetsem.feature.catalog.domain.model.SortOption
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceProfileRepository
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceShapeRecommender
import isimm.ing1x.projetsem.feature.faceshape.domain.model.FaceShape
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CatalogUiState(
    val filters: CatalogFilters = CatalogFilters(),
    val results: List<FrameCard> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val options: FilterOptions = FilterOptions(),
    /** Forme du visage du client (null : pas encore analysée). */
    val faceShape: FaceShape? = null,
    val faceFrameShapes: Set<FrameShape>? = null,
    /** Probabilités du modèle (profil) : tri « Recommandé pour vous ». */
    val faceProbabilities: Map<String, Double>? = null,
    val message: String? = null,
)

@OptIn(FlowPreview::class)
class CatalogViewModel(
    initialShopId: String?,
    initialFaceMatch: Boolean,
    initialShape: FrameShape?,
    initialSort: SortOption?,
    private val authRepository: AuthRepository,
    private val catalogRepository: CatalogRepository,
    private val favoritesRepository: FavoritesRepository,
    private val faceProfileRepository: FaceProfileRepository,
    private val recommender: FaceShapeRecommender,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CatalogUiState(filters = CatalogFilters(
        shopId = initialShopId,
        faceMatchOnly = initialFaceMatch,
        shapes = setOfNotNull(initialShape),
        sort = initialSort ?: SortOption.NEWEST,
    )))
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()

    val favoriteIds: StateFlow<Set<String>> = favoritesRepository.favoriteIds

    private val filters = MutableStateFlow(_uiState.value.filters)
    private val retryTrigger = MutableStateFlow(0)

    init {
        loadSideData()
        // Nouvelle recherche à chaque changement (300 ms après la dernière frappe) ;
        // collectLatest annule la recherche précédente si l'utilisateur continue.
        viewModelScope.launch {
            combine(filters.debounce(300), retryTrigger) { f, _ -> f }.collectLatest { f -> search(f) }
        }
    }

    private suspend fun search(f: CatalogFilters) {
        _uiState.update { it.copy(isLoading = true, error = null) }
        runCatchingCancellable {
            val list = catalogRepository.search(f, _uiState.value.faceFrameShapes)
            val probs = _uiState.value.faceProbabilities
            // Même calcul et même ordre que le résultat de l'analyse.
            if (f.sort == SortOption.RECOMMENDED && probs != null) recommender.sortForCatalog(list, probs) { it.shape } else list
        }
            .onSuccess { list -> _uiState.update { it.copy(isLoading = false, results = list) } }
            .onFailure { e -> _uiState.update { it.copy(isLoading = false, error = AppError.message(e)) } }
    }

    private fun loadSideData() {
        viewModelScope.launch {
            runCatchingCancellable { catalogRepository.filterOptions() }
                .onSuccess { options -> _uiState.update { it.copy(options = options) } }
        }
        viewModelScope.launch {
            runCatchingCancellable {
                val userId = authRepository.currentUserId() ?: return@runCatchingCancellable
                val profile = faceProfileRepository.myFaceProfile(userId) ?: return@runCatchingCancellable
                val probs = profile.effectiveProbabilities
                // « Mon visage » = formes conseillées (score ≥ 1), comme le résultat de l'analyse.
                val shapes = probs?.let { recommender.analyze(it).recommendedShapes.toSet() }
                    ?: faceProfileRepository.suitableFrameShapes(profile.shape)
                _uiState.update { it.copy(faceShape = profile.shape, faceFrameShapes = shapes, faceProbabilities = probs) }
                // Filtre ou tri « visage » demandé dès l'ouverture : relancer avec le profil connu.
                val f = _uiState.value.filters
                if (f.faceMatchOnly || f.sort == SortOption.RECOMMENDED) retry()
            }
        }
    }

    fun setFilters(newFilters: CatalogFilters) {
        _uiState.update { it.copy(filters = newFilters) }
        filters.value = newFilters
    }

    fun onQueryChange(query: String) = setFilters(_uiState.value.filters.copy(query = query))

    fun onSortChange(sort: SortOption) {
        if (sort == SortOption.RECOMMENDED && _uiState.value.faceProbabilities == null) {
            _uiState.update { it.copy(message = "Trouvez d'abord vos lunettes idéales (accueil) pour ce tri.") }
            return
        }
        setFilters(_uiState.value.filters.copy(sort = sort))
    }

    fun toggleFaceMatch() {
        val state = _uiState.value
        if (state.faceShape == null) {
            _uiState.update { it.copy(message = "Trouvez d'abord vos lunettes idéales (accueil) pour utiliser ce filtre.") }
            return
        }
        setFilters(state.filters.copy(faceMatchOnly = !state.filters.faceMatchOnly))
    }

    fun retry() {
        retryTrigger.value++
    }

    fun toggleFavorite(frameId: String) {
        viewModelScope.launch {
            runCatchingCancellable { favoritesRepository.toggle(frameId) }
                .onFailure { e -> _uiState.update { it.copy(message = AppError.message(e)) } }
        }
    }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val route = createSavedStateHandle().toRoute<CatalogRoute>()
                val c = appContainer()
                CatalogViewModel(
                    route.shopId,
                    route.faceMatch,
                    FrameShape.entries.firstOrNull { it.name == route.shape },
                    SortOption.entries.firstOrNull { it.name == route.sort },
                    c.authRepository, c.catalogRepository, c.favoritesRepository, c.faceProfileRepository,
                    c.faceShapeRecommender,
                )
            }
        }
    }
}
