package isimm.ing1x.projetsem.feature.cart.ui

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.core.util.formatPrice
import isimm.ing1x.projetsem.feature.cart.domain.CartCalculator
import isimm.ing1x.projetsem.feature.cart.domain.model.CartIssue
import isimm.ing1x.projetsem.feature.cart.domain.model.CartLine
import isimm.ing1x.projetsem.feature.cart.domain.model.CartSummary
import isimm.ing1x.projetsem.feature.cart.domain.model.ShopCartGroup
import isimm.ing1x.projetsem.feature.orders.ui.components.ArticleRow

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

    Scaffold(
        topBar = { TopAppBar(title = { Text("Mon panier") }) },
        bottomBar = { if (!state.summary.isEmpty) CheckoutBar(state.summary, onCheckout) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when {
            state.isLoading -> LoadingView(modifier)
            state.error != null -> ErrorView(state.error!!, modifier, onRetry = viewModel::load)
            state.summary.isEmpty -> EmptyView(
                title = "Votre panier est vide",
                message = "Essayez des montures virtuellement, puis ajoutez vos préférées au panier.",
                icon = Icons.Outlined.ShoppingCart,
                actionLabel = "Parcourir le catalogue",
                onAction = onBrowse,
                modifier = modifier,
            )
            else -> LazyColumn(
                modifier = modifier,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.summary.orderCount > 1) {
                    item {
                        Text(
                            "Vos articles viennent de ${state.summary.orderCount} boutiques : " +
                                "une commande sera créée par boutique.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(state.summary.groups, key = { it.shopId }) { group ->
                    ShopGroupCard(
                        group = group,
                        issues = state.summary.issues,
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

@Composable
private fun ShopGroupCard(
    group: ShopCartGroup,
    issues: Map<String, CartIssue>,
    busyFrameId: String?,
    onOpenFrame: (String) -> Unit,
    onQuantity: (String, Int) -> Unit,
    onRemove: (String) -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Storefront, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(group.shopName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(formatPrice(group.subtotal), style = MaterialTheme.typography.titleSmall)
            }
            group.lines.forEach { line ->
                HorizontalDivider(Modifier.padding(vertical = 10.dp))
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
    Column {
        ArticleRow(
            title = line.displayName,
            subtitle = formatPrice(line.unitPrice) + if (line.quantity > 1) " × ${line.quantity}" else "",
            shape = line.shape,
            thumbnailUrl = line.thumbnailUrl,
            modifier = Modifier.clickable(onClick = onOpen),
        ) {
            IconButton(onClick = onRemove, enabled = !isBusy) {
                Icon(Icons.Outlined.Delete, contentDescription = "Retirer ${line.displayName} du panier")
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 68.dp)) {
            QuantityStepper(
                quantity = line.quantity,
                max = minOf(CartCalculator.MAX_QUANTITY, line.stock.coerceAtLeast(line.quantity)),
                enabled = !isBusy && line.isActive,
                onChange = onQuantity,
            )
            Spacer(Modifier.width(8.dp))
            if (isBusy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        }
        if (issue != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 68.dp, top = 4.dp)) {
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

@Composable
private fun QuantityStepper(quantity: Int, max: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    // « – » cerclé (action secondaire), « + » plein (action principale).
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedIconButton(onClick = { onChange(quantity - 1) }, enabled = enabled, modifier = Modifier.size(32.dp)) {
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

@Composable
private fun CheckoutBar(summary: CartSummary, onCheckout: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 8.dp,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Total (${summary.itemCount} article${if (summary.itemCount > 1) "s" else ""})", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(formatPrice(summary.total), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = onCheckout, enabled = summary.canCheckout, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(if (summary.canCheckout) "Passer commande" else "Corrigez les articles signalés")
            }
        }
    }
}
