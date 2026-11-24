package isimm.ing1x.projetsem.feature.catalog.ui.favorites

import androidx.compose.material3.MaterialTheme
import isimm.ing1x.projetsem.core.ui.theme.spacing
import isimm.ing1x.projetsem.core.ui.components.rememberEntranceTracker
import isimm.ing1x.projetsem.core.ui.components.listEntrance
import isimm.ing1x.projetsem.core.ui.components.FrameGridSkeleton
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.statusBarsPadding
import isimm.ing1x.projetsem.core.ui.components.PageHeader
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
import isimm.ing1x.projetsem.feature.catalog.domain.FavoritesRepository
import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameCard
import isimm.ing1x.projetsem.feature.catalog.ui.components.FrameCardView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface FavoritesUiState {
    data object Loading : FavoritesUiState
    data class Error(val message: String) : FavoritesUiState
    data class Content(val frames: List<FrameCard>) : FavoritesUiState
}

class FavoritesViewModel(private val favoritesRepository: FavoritesRepository) : ViewModel() {

    private val _uiState = MutableStateFlow<FavoritesUiState>(FavoritesUiState.Loading)
    val uiState: StateFlow<FavoritesUiState> = _uiState.asStateFlow()

    val favoriteIds: StateFlow<Set<String>> = favoritesRepository.favoriteIds

    fun load() {
        viewModelScope.launch {
            if (_uiState.value !is FavoritesUiState.Content) _uiState.value = FavoritesUiState.Loading
            runCatchingCancellable {
                favoritesRepository.refresh()
                favoritesRepository.favorites()
            }
                .onSuccess { _uiState.value = FavoritesUiState.Content(it) }
                .onFailure { _uiState.value = FavoritesUiState.Error(AppError.message(it)) }
        }
    }

    /** Retirer un favori depuis cette liste : il reste affiché (cœur vide) jusqu'au prochain affichage. */
    fun toggleFavorite(frameId: String) {
        viewModelScope.launch { runCatchingCancellable { favoritesRepository.toggle(frameId) } }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { FavoritesViewModel(appContainer().favoritesRepository) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    onOpenFrame: (String) -> Unit,
    onBrowse: () -> Unit,
    viewModel: FavoritesViewModel = viewModel(factory = FavoritesViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteIds.collectAsStateWithLifecycle()

    val entrance = rememberEntranceTracker()
    LaunchedEffect(Unit) { viewModel.load() }

    Scaffold(
        topBar = {
            val count = (state as? FavoritesUiState.Content)?.frames?.size ?: 0
            PageHeader(
                title = "Mes favoris",
                subtitle = if (count == 0) null
                else "$count monture${if (count > 1) "s" else ""} · elles affinent vos recommandations",
                modifier = Modifier.statusBarsPadding(),
            )
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (val s = state) {
            FavoritesUiState.Loading -> FrameGridSkeleton(modifier, rows = 2)
            is FavoritesUiState.Error -> ErrorView(s.message, modifier, onRetry = viewModel::load)
            is FavoritesUiState.Content -> if (s.frames.isEmpty()) {
                EmptyView(
                    title = "Votre vitrine est vide",
                    message = "Touchez le cœur d'une monture pour la retrouver ici. Vos favoris affinent aussi vos recommandations.",
                    icon = Icons.Outlined.FavoriteBorder,
                    actionLabel = "Parcourir le catalogue",
                    onAction = onBrowse,
                    modifier = modifier,
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(160.dp),
                    contentPadding = PaddingValues(MaterialTheme.spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.md),
                    modifier = modifier,
                ) {
                    itemsIndexed(s.frames, key = { _, card -> card.id }) { index, card ->
                        FrameCardView(
                            card = card,
                            isFavorite = card.id in favorites,
                            onClick = { onOpenFrame(card.id) },
                            onToggleFavorite = { viewModel.toggleFavorite(card.id) },
                            modifier = Modifier.listEntrance(entrance, card.id, index),
                        )
                    }
                }
            }
        }
    }
}
