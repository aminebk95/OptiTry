package isimm.ing1x.projetsem.feature.reviews.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.ui.components.EmptyView
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.reviews.domain.ReviewRepository
import isimm.ing1x.projetsem.feature.reviews.domain.model.RatingBreakdown
import isimm.ing1x.projetsem.feature.reviews.domain.model.ShopReview
import isimm.ing1x.projetsem.feature.shop.domain.ShopRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShopReviewsUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val reviews: List<ShopReview> = emptyList(),
) {
    val breakdown: RatingBreakdown get() = RatingBreakdown.of(reviews.map { it.review.rating })
}

/** Avis reçus par toutes les montures de la boutique de l'opticien. */
class ShopReviewsViewModel(
    private val authRepository: AuthRepository,
    private val shopRepository: ShopRepository,
    private val reviewRepository: ReviewRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ShopReviewsUiState())
    val uiState: StateFlow<ShopReviewsUiState> = _uiState.asStateFlow()

    fun load(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.reviews.isEmpty() && !isRefresh, isRefreshing = isRefresh, error = null) }
            runCatchingCancellable {
                val userId = authRepository.currentUserId() ?: error("Session expirée")
                val shop = shopRepository.getShopByOwner(userId) ?: return@runCatchingCancellable emptyList()
                reviewRepository.shopReviews(shop.id)
            }
                .onSuccess { list -> _uiState.update { it.copy(isLoading = false, isRefreshing = false, reviews = list) } }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, isRefreshing = false, error = AppError.message(e)) } }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                ShopReviewsViewModel(c.authRepository, c.shopRepository, c.reviewRepository)
            }
        }
    }
}

/**
 * Avis reçus par la boutique : note moyenne, répartition, liste.
 * (En Phase 8, ce contenu rejoint le tableau de bord de l'opticien.)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopReviewsScreen(viewModel: ShopReviewsViewModel = viewModel(factory = ShopReviewsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    Scaffold(topBar = { TopAppBar(title = { Text("Avis reçus") }) }) { padding ->
        val modifier = Modifier.padding(padding)
        when {
            state.isLoading -> LoadingView(modifier)
            state.error != null -> ErrorView(state.error!!, modifier, onRetry = { viewModel.load() })
            state.reviews.isEmpty() -> EmptyView(
                title = "Aucun avis pour l'instant",
                message = "Les clients peuvent noter vos montures après les avoir reçues.",
                icon = Icons.Outlined.RateReview,
                modifier = modifier,
            )
            else -> PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.load(isRefresh = true) },
                modifier = modifier,
            ) {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                            Column(Modifier.padding(16.dp)) { RatingBreakdownView(state.breakdown) }
                        }
                    }
                    items(state.reviews, key = { it.review.id }) { item ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                            Column(Modifier.padding(16.dp)) { ReviewItem(item.review, subtitle = item.frameName) }
                        }
                    }
                }
            }
        }
    }
}
