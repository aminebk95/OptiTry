package isimm.ing1x.projetsem.feature.catalog.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.feature.catalog.ui.components.FrameCardView
import isimm.ing1x.projetsem.feature.catalog.ui.components.SectionHeader
import isimm.ing1x.projetsem.feature.catalog.ui.components.ShopLogo
import isimm.ing1x.projetsem.feature.faceshape.domain.model.FaceShape

/** Accueil client : recommandations expliquées, nouveautés, boutiques. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientHomeScreen(
    userName: String,
    onOpenFrame: (String) -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenShop: (String) -> Unit,
    onAnalyzeFace: () -> Unit,
    viewModel: ClientHomeViewModel = viewModel(factory = ClientHomeViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        val modifier = Modifier.padding(padding)
        when {
            state.isLoading -> LoadingView(modifier)
            state.error != null -> ErrorView(state.error!!, modifier, onRetry = { viewModel.load() })
            else -> PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.load(isRefresh = true) },
                modifier = modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item {
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            Text(
                                "Bonjour${userName.substringBefore(' ').takeIf { it.isNotBlank() }?.let { ", $it" }.orEmpty()} !",
                                style = MaterialTheme.typography.headlineMedium,
                            )
                            Text(
                                "Trouvez la monture qui vous va, essayez-la en direct.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    item { SearchShortcut(onOpenCatalog, Modifier.padding(horizontal = 16.dp)) }
                    item { FaceShapeCard(state.faceShape, onAnalyzeFace, Modifier.padding(horizontal = 16.dp)) }

                    if (state.recommendations.isNotEmpty()) {
                        item {
                            SectionHeader(
                                "Recommandé pour vous",
                                subtitle = if (state.faceShape != null) "Selon votre visage et vos goûts" else "Les mieux notées et les plus populaires",
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(state.recommendations, key = { it.card.id }) { reco ->
                                    FrameCardView(
                                        card = reco.card,
                                        isFavorite = reco.card.id in favorites,
                                        onClick = { onOpenFrame(reco.card.id) },
                                        onToggleFavorite = { viewModel.toggleFavorite(reco.card.id) },
                                        reason = reco.reasons.firstOrNull(),
                                        modifier = Modifier.width(180.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (state.newest.isNotEmpty()) {
                        item {
                            SectionHeader("Nouveautés", actionLabel = "Tout voir", onAction = onOpenCatalog,
                                modifier = Modifier.padding(start = 16.dp, end = 4.dp))
                        }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(state.newest, key = { it.id }) { card ->
                                    FrameCardView(
                                        card = card,
                                        isFavorite = card.id in favorites,
                                        onClick = { onOpenFrame(card.id) },
                                        onToggleFavorite = { viewModel.toggleFavorite(card.id) },
                                        modifier = Modifier.width(180.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (state.shops.isNotEmpty()) {
                        item { SectionHeader("Nos opticiens", modifier = Modifier.padding(horizontal = 16.dp)) }
                        items(state.shops, key = { it.id }) { shop ->
                            OutlinedCard(
                                onClick = { onOpenShop(shop.id) },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            ) {
                                ListItem(
                                    leadingContent = { ShopLogo(shop.logoUrl, shop.name, Modifier.size(48.dp)) },
                                    headlineContent = { Text(shop.name) },
                                    supportingContent = { Text("${shop.city} · ${shop.openingHours.ifBlank { shop.address }}") },
                                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchShortcut(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Search, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Text("Rechercher une marque, un modèle…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FaceShapeCard(faceShape: FaceShape?, onAnalyze: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Face, contentDescription = null, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                if (faceShape == null) {
                    Text("Quelles montures vous vont ?", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Analysez la forme de votre visage pour des recommandations sur mesure.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    Text("Visage ${faceShape.adjective}", style = MaterialTheme.typography.titleMedium)
                    Text("Vos recommandations en tiennent compte.", style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(onClick = onAnalyze) { Text(if (faceShape == null) "Analyser" else "Refaire") }
        }
    }
}
