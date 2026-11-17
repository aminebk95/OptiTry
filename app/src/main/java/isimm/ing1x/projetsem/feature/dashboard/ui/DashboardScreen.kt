package isimm.ing1x.projetsem.feature.dashboard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import isimm.ing1x.projetsem.core.ui.components.EmptyView
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.core.ui.components.formatRating
import isimm.ing1x.projetsem.core.util.formatPrice
import isimm.ing1x.projetsem.feature.dashboard.domain.RankedFrame
import isimm.ing1x.projetsem.feature.dashboard.domain.ShopStats
import isimm.ing1x.projetsem.feature.reviews.ui.RatingBreakdownView
import isimm.ing1x.projetsem.feature.reviews.ui.ReviewItem

/** Nombre d'avis affichés avant « Voir tous les avis ». */
private const val REVIEWS_PREVIEW = 3

/**
 * Accueil de l'opticien : commandes à traiter, ventes, chiffre d'affaires,
 * note moyenne, articles les plus vus / vendus, avis reçus.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onOpenOrders: () -> Unit,
    onOpenFrame: (String) -> Unit,
    onGoToShop: () -> Unit,
    viewModel: DashboardViewModel = viewModel(factory = DashboardViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAllReviews by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.load() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Tableau de bord")
                        if (state.shopName.isNotBlank()) {
                            Text(state.shopName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
            )
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        val stats = state.stats
        when {
            state.isLoading -> LoadingView(modifier)
            state.error != null && stats == null -> ErrorView(state.error!!, modifier, onRetry = { viewModel.load() })
            state.noShop -> EmptyView(
                title = "Bienvenue sur OptiTry",
                message = "Créez votre boutique pour publier vos montures et recevoir des commandes.",
                icon = Icons.Outlined.Storefront,
                actionLabel = "Créer ma boutique",
                onAction = onGoToShop,
                modifier = modifier,
            )
            stats != null -> PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.load(isRefresh = true) },
                modifier = modifier,
            ) {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { StatsGrid(stats, onOpenOrders) }
                    item { RankingCard("Les plus vus", Icons.Outlined.Visibility, stats.topViewed, unit = "vues", onOpenFrame) }
                    item { RankingCard("Les plus vendus", Icons.Outlined.TrendingUp, stats.topSold, unit = "vendus", onOpenFrame) }
                    item {
                        Text("Avis reçus", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
                    }
                    if (state.reviews.isEmpty()) {
                        item {
                            Text(
                                "Aucun avis pour l'instant : les clients peuvent noter vos montures après les avoir reçues.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                                Column(Modifier.padding(16.dp)) { RatingBreakdownView(state.breakdown) }
                            }
                        }
                        val shown = if (showAllReviews) state.reviews else state.reviews.take(REVIEWS_PREVIEW)
                        items(shown, key = { it.review.id }) { item ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                                Column(Modifier.padding(16.dp)) { ReviewItem(item.review, subtitle = item.frameName) }
                            }
                        }
                        if (state.reviews.size > REVIEWS_PREVIEW) {
                            item {
                                TextButton(onClick = { showAllReviews = !showAllReviews }, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (showAllReviews) "Afficher moins" else "Voir tous les avis (${state.reviews.size})")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsGrid(stats: ShopStats, onOpenOrders: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                label = "À traiter",
                value = "${stats.ordersPending}",
                icon = Icons.Outlined.HourglassTop,
                highlighted = stats.ordersPending > 0,
                onClick = onOpenOrders,
                modifier = Modifier.weight(1f),
            )
            StatTile("En cours", "${stats.ordersInProgress}", Icons.Outlined.LocalShipping, onClick = onOpenOrders, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("Articles vendus", "${stats.itemsSold}", Icons.Outlined.ShoppingBag, modifier = Modifier.weight(1f))
            StatTile("Chiffre d'affaires", formatPrice(stats.revenue), Icons.Outlined.Payments, modifier = Modifier.weight(1f))
        }
        StatTile(
            label = "Note moyenne",
            value = if (stats.reviewsCount == 0) "—" else "${formatRating(stats.ratingAvg)} / 5 · ${stats.reviewsCount} avis",
            icon = Icons.Outlined.Star,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "Ventes et chiffre d'affaires : commandes livrées.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    // Mise en évidence = commandes qui attendent l'opticien (ambre, comme le statut « En attente »).
    val colors = if (highlighted) {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.extraColors.warningContainer,
            contentColor = MaterialTheme.extraColors.onWarningContainer,
        )
    } else {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    }
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (onClick != null) Card(onClick = onClick, colors = colors, modifier = modifier) { content() }
    else Card(colors = colors, modifier = modifier) { content() }
}

@Composable
private fun RankingCard(title: String, icon: ImageVector, items: List<RankedFrame>, unit: String, onOpenFrame: (String) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            if (items.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Pas encore de données.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider()
                TextButton(onClick = { onOpenFrame(item.frameId) }, modifier = Modifier.fillMaxWidth()) {
                    Text("${index + 1}.", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(28.dp))
                    Text(item.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${item.value} $unit", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
