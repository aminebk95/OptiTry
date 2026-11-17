package isimm.ing1x.projetsem.feature.dashboard.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.dashboard.domain.DashboardRepository
import isimm.ing1x.projetsem.feature.dashboard.domain.ShopStats
import isimm.ing1x.projetsem.feature.reviews.domain.ReviewRepository
import isimm.ing1x.projetsem.feature.reviews.domain.model.RatingBreakdown
import isimm.ing1x.projetsem.feature.reviews.domain.model.ShopReview
import isimm.ing1x.projetsem.feature.shop.domain.ShopRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DashboardUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    /** L'opticien n'a pas encore créé sa boutique. */
    val noShop: Boolean = false,
    val shopName: String = "",
    val stats: ShopStats? = null,
    val reviews: List<ShopReview> = emptyList(),
) {
    val breakdown: RatingBreakdown get() = RatingBreakdown.of(reviews.map { it.review.rating })
}

/** Accueil de l'opticien : indicateurs de la boutique et avis reçus. */
class DashboardViewModel(
    private val authRepository: AuthRepository,
    private val shopRepository: ShopRepository,
    private val dashboardRepository: DashboardRepository,
    private val reviewRepository: ReviewRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    /** Appelé à chaque affichage (les chiffres changent avec les commandes). */
    fun load(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = it.stats == null && !isRefresh && !it.noShop, isRefreshing = isRefresh, error = null)
            }
            runCatchingCancellable {
                val userId = authRepository.currentUserId() ?: error("Session expirée")
                val shop = shopRepository.getShopByOwner(userId) ?: return@runCatchingCancellable null
                val stats = async { dashboardRepository.myShopStats() }
                val reviews = async { reviewRepository.shopReviews(shop.id) }
                Triple(shop.name, stats.await(), reviews.await())
            }.onSuccess { data ->
                _uiState.update {
                    if (data == null) {
                        it.copy(isLoading = false, isRefreshing = false, noShop = true)
                    } else {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            noShop = false,
                            shopName = data.first,
                            stats = data.second,
                            reviews = data.third,
                        )
                    }
                }
            }.onFailure { e ->
                _uiState.update { it.copy(isLoading = false, isRefreshing = false, error = AppError.message(e)) }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                DashboardViewModel(c.authRepository, c.shopRepository, c.dashboardRepository, c.reviewRepository)
            }
        }
    }
}
