package isimm.ing1x.projetsem.feature.cart.ui

import isimm.ing1x.projetsem.core.ui.components.ListSkeleton
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import isimm.ing1x.projetsem.core.ui.components.BrandCard
import isimm.ing1x.projetsem.core.ui.components.CardShape
import isimm.ing1x.projetsem.core.ui.components.IconCircle
import isimm.ing1x.projetsem.core.ui.components.PageHeader
import isimm.ing1x.projetsem.core.ui.components.SectionCard
import isimm.ing1x.projetsem.core.ui.components.WhiteButton
import isimm.ing1x.projetsem.core.ui.components.WhitePill
import isimm.ing1x.projetsem.feature.frames.ui.components.FrameThumbnail
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.EmptyView
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.util.formatPrice
import isimm.ing1x.projetsem.feature.cart.domain.CartCalculator
import isimm.ing1x.projetsem.feature.cart.domain.model.CartIssue
import isimm.ing1x.projetsem.feature.cart.domain.model.CartLine
import isimm.ing1x.projetsem.feature.cart.domain.model.CartSummary
import isimm.ing1x.projetsem.feature.cart.domain.model.ShopCartGroup

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartScreen(
    onCheckout: () -> Unit,
    onOpenFrame: (String) -> Unit,
    onBrowse: () -> Unit,
    viewModel: CartViewModel = viewModel(factory = CartViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { viewModel.load() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }

    val summary = state.summary
    Scaffold(
        topBar = {
            PageHeader(
                title = "Mon panier",
                subtitle = if (summary.isEmpty) null
                else "${summary.itemCount} article${if (summary.itemCount > 1) "s" else ""} · " +
                    "${summary.groups.size} boutique${if (summary.groups.size > 1) "s" else ""}",
                modifier = Modifier.statusBarsPadding(),
            )
        },
        bottomBar = { if (!summary.isEmpty) CheckoutBar(summary, onCheckout) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when {
            state.isLoading -> ListSkeleton(modifier, rows = 3)
            state.error != null -> ErrorView(state.error!!, modifier, onRetry = viewModel::load)
            summary.isEmpty -> EmptyView(
                title = "Votre panier attend sa première paire",
                message = "Essayez des montures dans le miroir virtuel, puis ajoutez vos préférées ici.",
                icon = Icons.Outlined.ShoppingCart,
                actionLabel = "Parcourir le catalogue",
                onAction = onBrowse,
                modifier = modifier,
            )
            else -> LazyColumn(
                modifier = modifier,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (summary.orderCount > 1) {
                    item { MultiShopNote(summary.orderCount) }
                }
                items(summary.groups, key = { it.shopId }) { group ->
                    ShopGroupCard(
                        group = group,
                        issues = summary.issues,
                        busyFrameId = state.busyFrameId,
                        onOpenFrame = onOpenFrame,
                        onQuantity = viewModel::setQuantity,
                        onRemove = viewModel::remove,
                    )
                }
            }
        }
    }
}

/** Plusieurs boutiques = plusieurs commandes : on le dit avant la validation. */
@Composable
private fun MultiShopNote(orderCount: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
            .padding(16.dp),
    ) {
        IconCircle(Icons.Outlined.Info, container = MaterialTheme.colorScheme.surfaceContainerLowest, content = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Text(
            "Vos articles viennent de $orderCount boutiques : une commande sera créée par boutique.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun ShopGroupCard(
    group: ShopCartGroup,
    issues: Map<String, CartIssue>,
    busyFrameId: String?,
    onOpenFrame: (String) -> Unit,
    onQuantity: (String, Int) -> Unit,
    onRemove: (String) -> Unit,
) {
    SectionCard(
        title = group.shopName,
        icon = Icons.Outlined.Storefront,
        trailing = { Text(formatPrice(group.subtotal), style = MaterialTheme.typography.titleSmall) },
    ) {
        group.lines.forEachIndexed { index, line ->
            if (index > 0) HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh)
            CartLineRow(
                line = line,
                issue = issues[line.frameId],
                isBusy = busyFrameId == line.frameId,
                onOpen = { if (line.isActive) onOpenFrame(line.frameId) },
                onQuantity = { onQuantity(line.frameId, it) },
                onRemove = { onRemove(line.frameId) },
            )
        }
    }
}

@Composable
private fun CartLineRow(
    line: CartLine,
    issue: CartIssue?,
    isBusy: Boolean,
    onOpen: () -> Unit,
    onQuantity: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    Row(verticalAlignment = Alignment.Top) {
        FrameThumbnail(
            line.thumbnailUrl,
            line.shape,
            line.displayName,
            Modifier
                .size(84.dp)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable(onClickLabel = "Voir l'article", onClick = onOpen),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    line.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(top = 4.dp),
                )
                IconButton(onClick = onRemove, enabled = !isBusy, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = "Retirer ${line.displayName} du panier",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    formatPrice(line.unitPrice),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                if (isBusy) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                QuantityStepper(
                    quantity = line.quantity,
                    max = minOf(CartCalculator.MAX_QUANTITY, line.stock.coerceAtLeast(line.quantity)),
                    enabled = !isBusy && line.isActive,
                    onChange = onQuantity,
                )
            }
            if (issue != null) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when (issue) {
                            CartIssue.NOT_ENOUGH_STOCK -> "${issue.message} : plus que ${line.stock} disponible(s)"
                            else -> "${issue.message} : retirez cet article"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

/** Sélecteur de quantité en pilule grise : « – » blanc, « + » plein (action principale). */
@Composable
private fun QuantityStepper(quantity: Int, max: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(4.dp),
    ) {
        FilledIconButton(
            onClick = { onChange(quantity - 1) },
            enabled = enabled,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier.size(32.dp),
        ) {
            Icon(Icons.Outlined.Remove, contentDescription = "Diminuer la quantité", modifier = Modifier.size(16.dp))
        }
        Text(
            "$quantity",
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(32.dp),
        )
        FilledIconButton(onClick = { onChange(quantity + 1) }, enabled = enabled && quantity < max, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Outlined.Add, contentDescription = "Augmenter la quantité", modifier = Modifier.size(16.dp))
        }
    }
}

/** Total dans la carte marine, bouton blanc : la dernière étape avant la validation. */
@Composable
private fun CheckoutBar(summary: CartSummary, onCheckout: () -> Unit) {
    BrandCard(
        modifier = Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
        contentPadding = 20.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Total · ${summary.itemCount} article${if (summary.itemCount > 1) "s" else ""}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.extraColors.onBrandMuted,
                )
                Text(formatPrice(summary.total), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.extraColors.onBrand)
            }
            if (summary.orderCount > 1) WhitePill("${summary.orderCount} commandes")
        }
        Spacer(Modifier.height(16.dp))
        WhiteButton(
            text = if (summary.canCheckout) "Passer commande" else "Corrigez les articles signalés",
            onClick = onCheckout,
            enabled = summary.canCheckout,
        )
    }
}
