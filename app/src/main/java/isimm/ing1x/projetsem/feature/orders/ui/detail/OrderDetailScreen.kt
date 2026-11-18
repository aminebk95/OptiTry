package isimm.ing1x.projetsem.feature.orders.ui.detail

import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import isimm.ing1x.projetsem.core.ui.components.PageHeader
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.ui.components.LoadingButton
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.core.util.MapsLauncher
import isimm.ing1x.projetsem.core.util.formatDate
import isimm.ing1x.projetsem.core.util.formatPrice
import isimm.ing1x.projetsem.feature.orders.domain.OrderStatusFlow
import isimm.ing1x.projetsem.feature.orders.domain.model.DeliveryMode
import isimm.ing1x.projetsem.feature.orders.domain.model.Order
import isimm.ing1x.projetsem.feature.orders.domain.model.OrderStatus
import isimm.ing1x.projetsem.feature.orders.domain.payment.CardValidator
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import isimm.ing1x.projetsem.feature.orders.domain.model.OrderItem
import isimm.ing1x.projetsem.feature.reviews.ui.ReviewEditorSheet
import kotlinx.coroutines.launch
import isimm.ing1x.projetsem.feature.orders.ui.components.ArticleRow
import isimm.ing1x.projetsem.feature.orders.ui.components.CardNumberTransformation
import isimm.ing1x.projetsem.feature.orders.ui.components.DemoPaymentBanner
import isimm.ing1x.projetsem.feature.orders.ui.components.ExpiryTransformation
import isimm.ing1x.projetsem.feature.orders.ui.components.OrderStatusChip
import isimm.ing1x.projetsem.feature.orders.ui.components.OrderTimeline
import isimm.ing1x.projetsem.feature.orders.ui.components.PaymentStatusText

/** Marine du logo : carte de résumé identique en mode clair et sombre. */
private val BrandNavy = Color(0xFF021769)
private val BrandNavyLight = Color(0xFF2A44B8)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderDetailScreen(
    onBack: () -> Unit,
    viewModel: OrderDetailViewModel = viewModel(factory = OrderDetailViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val asShop = viewModel.asShop

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }

    // Article dont l'avis est en cours de saisie (commande livrée).
    var reviewing by remember { mutableStateOf<OrderItem?>(null) }
    reviewing?.let { item ->
        ReviewEditorSheet(
            frameId = item.frameId,
            frameName = item.displayName,
            onDismiss = { reviewing = null },
            onDone = { message ->
                reviewing = null
                scope.launch { snackbar.showSnackbar(message) }
            },
        )
    }

    val order = state.order
    Scaffold(
        topBar = {
            PageHeader(
                title = order?.let { "Commande ${it.reference}" } ?: "Commande",
                subtitle = order?.let { "Passée le ${formatDate(it.createdAt)}" },
                onBack = onBack,
                modifier = Modifier.statusBarsPadding(),
            )
        },
        bottomBar = { if (order != null) ActionsBar(order, asShop, state.isUpdating, viewModel) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when {
            state.isLoading -> LoadingView(modifier)
            state.error != null && order == null -> ErrorView(state.error!!, modifier, onRetry = viewModel::load)
            order != null -> Column(
                modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SummaryCard(order)
                Block("Suivi", Icons.Outlined.Timeline) { OrderTimeline(order) }
                Block("Articles", Icons.Outlined.ShoppingBag) {
                    order.items.forEachIndexed { i, item ->
                        if (i > 0) HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh)
                        ArticleRow(
                            title = item.displayName,
                            subtitle = "${item.quantity} × ${formatPrice(item.unitPrice)}",
                            shape = item.shape,
                            thumbnailUrl = item.thumbnailUrl,
                        ) { Text(formatPrice(item.lineTotal), style = MaterialTheme.typography.bodyMedium) }
                        // Commande reçue : le client peut noter chaque article.
                        if (!asShop && order.status == OrderStatus.LIVREE) {
                            TextButton(onClick = { reviewing = item }, modifier = Modifier.padding(start = 60.dp)) {
                                Icon(Icons.Outlined.RateReview, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Noter / modifier mon avis")
                            }
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Total", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(formatPrice(order.total), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Block("Réception et paiement", Icons.Outlined.LocalShipping) {
                    InfoLine("Mode", order.deliveryMode.label)
                    order.deliveryAddress?.let { InfoLine("Adresse", it) }
                    InfoLine("Paiement", order.paymentMethod.label)
                    Row(Modifier.padding(vertical = 4.dp)) {
                        Text("État", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(90.dp))
                        PaymentStatusText(order.paymentStatus)
                    }
                }
                if (asShop) ClientBlock(order) else ShopBlock(order)
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    // Dialogues et feuille de paiement
    state.pendingStatus?.let { status ->
        AlertDialog(
            onDismissRequest = viewModel::dismissPendingStatus,
            title = { Text("Annuler cette commande ?") },
            text = { Text("Le client sera informé et le stock des articles sera restitué.") },
            confirmButton = { TextButton(onClick = { viewModel.applyStatus(status) }, colors = destructiveColors()) { Text("Annuler la commande") } },
            dismissButton = { TextButton(onClick = viewModel::dismissPendingStatus) { Text("Retour") } },
        )
    }
    if (state.showCancelDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.showCancelDialog(false) },
            title = { Text("Annuler votre commande ?") },
            text = {
                Text(
                    "La commande sera annulée" +
                        (if (order?.paymentStatus == isimm.ing1x.projetsem.feature.orders.domain.model.PaymentStatus.PAYE) " et remboursée (simulation)." else ".")
                )
            },
            confirmButton = { TextButton(onClick = viewModel::cancel, colors = destructiveColors()) { Text("Annuler la commande") } },
            dismissButton = { TextButton(onClick = { viewModel.showCancelDialog(false) }) { Text("Retour") } },
        )
    }
    if (state.showPaySheet && order != null) PaySheet(order, state, viewModel)
}

/** Texte rouge : une action destructive ne doit pas ressembler à l'action principale. */
@Composable
private fun destructiveColors() = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)

@Composable
private fun DestructiveButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, colors = destructiveColors(), modifier = Modifier.fillMaxWidth()) {
        Text(label)
    }
}

@Composable
private fun ActionsBar(order: Order, asShop: Boolean, isUpdating: Boolean, viewModel: OrderDetailViewModel) {
    val actions: List<@Composable () -> Unit> = buildList {
        if (asShop) {
            OrderStatusFlow.nextStatuses(order).forEach { next ->
                add {
                    if (next == OrderStatus.ANNULEE) {
                        DestructiveButton(OrderStatusFlow.actionLabel(next), enabled = !isUpdating) { viewModel.requestStatus(next) }
                    } else {
                        LoadingButton(OrderStatusFlow.actionLabel(next), { viewModel.requestStatus(next) }, isLoading = isUpdating)
                    }
                }
            }
        } else {
            if (OrderStatusFlow.canPayByCard(order)) {
                add { LoadingButton("Payer par carte (simulation)", { viewModel.showPaySheet(true) }, isLoading = isUpdating) }
            }
            if (OrderStatusFlow.clientCanCancel(order.status)) {
                add {
                    DestructiveButton("Annuler la commande", enabled = !isUpdating) { viewModel.showCancelDialog(true) }
                }
            }
        }
    }
    if (actions.isEmpty()) return
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        shadowElevation = 12.dp,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { actions.forEach { it() } }
    }
}

@Composable
private fun ShopBlock(order: Order) {
    val context = LocalContext.current
    Block("Boutique", Icons.Outlined.Storefront) {
        PersonRow(order.shopName, order.shopAddress)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            order.shopPhone?.let { phone ->
                FilledTonalButton(onClick = { dial(context, phone) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Call, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Appeler")
                }
            }
            if (order.deliveryMode == DeliveryMode.RETRAIT) {
                FilledTonalButton(
                    onClick = { MapsLauncher.openDirections(context, order.shopLat, order.shopLng, order.shopAddress ?: order.shopName) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Directions, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Itinéraire")
                }
            }
        }
    }
}

@Composable
private fun ClientBlock(order: Order) {
    val context = LocalContext.current
    Block("Client", Icons.Outlined.Person) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PersonRow(order.clientName ?: "Client OptiTry", order.clientPhone, Modifier.weight(1f))
            // Appel en un geste : bouton rond plein, comme les actions rapides.
            order.clientPhone?.let { phone ->
                FilledIconButton(onClick = { dial(context, phone) }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Call, contentDescription = "Appeler $phone")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaySheet(order: Order, state: OrderDetailUiState, viewModel: OrderDetailViewModel) {
    val card = state.card
    val errors = state.cardErrors
    ModalBottomSheet(onDismissRequest = { viewModel.showPaySheet(false) }) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Payer ${formatPrice(order.total)}", style = MaterialTheme.typography.titleLarge)
            DemoPaymentBanner()
            OutlinedTextField(
                value = card.number,
                onValueChange = { viewModel.setCard(card.copy(number = it.filter(Char::isDigit).take(19))) },
                label = { Text("Numéro de carte") },
                visualTransformation = CardNumberTransformation,
                isError = errors.number != null,
                supportingText = errors.number?.let { { Text(it) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = card.expiry,
                    onValueChange = { viewModel.setCard(card.copy(expiry = it.filter(Char::isDigit).take(4))) },
                    label = { Text("MM/AA") },
                visualTransformation = ExpiryTransformation,
                    isError = errors.expiry != null,
                    supportingText = errors.expiry?.let { { Text(it) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = card.cvv,
                    onValueChange = { viewModel.setCard(card.copy(cvv = it.filter(Char::isDigit).take(3))) },
                    label = { Text("CVV") },
                    isError = errors.cvv != null,
                    supportingText = errors.cvv?.let { { Text(it) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = card.holder,
                onValueChange = { viewModel.setCard(card.copy(holder = it)) },
                label = { Text("Titulaire") },
                isError = errors.holder != null,
                supportingText = errors.holder?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            Button(onClick = viewModel::payByCard, enabled = !state.isUpdating, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(if (state.isUpdating) "Autorisation en cours…" else "Payer (simulation)")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * Carte marine en tête du détail : statut, total et nombre d'articles, les
 * informations qu'on cherche en premier (même style que la carte du
 * chiffre d'affaires du tableau de bord).
 */
@Composable
private fun SummaryCard(order: Order) {
    val shape = RoundedCornerShape(28.dp)
    val count = order.items.sumOf { it.quantity }
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(20.dp, shape, ambientColor = BrandNavy.copy(alpha = 0.35f), spotColor = BrandNavy.copy(alpha = 0.35f))
            .background(Brush.linearGradient(listOf(BrandNavy, BrandNavyLight)), shape)
            .padding(24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Total", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.weight(1f))
            OrderStatusChip(order.status)
        }
        Spacer(Modifier.height(4.dp))
        Text(formatPrice(order.total), style = MaterialTheme.typography.displaySmall, color = Color.White)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WhitePill("$count article(s)")
            WhitePill(order.deliveryMode.label)
            WhitePill(order.paymentStatus.label)
        }
    }
}

@Composable
private fun WhitePill(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = Color.White,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.15f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** Initiale dans un rond + nom + ligne secondaire (client, boutique). */
@Composable
private fun PersonRow(name: String, detail: String?, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(44.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        ) {
            Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(name, style = MaterialTheme.typography.titleSmall)
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/** Carte blanche avec son titre précédé d'une icône dans un rond bleuté. */
@Composable
private fun Block(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(36.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(90.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun dial(context: android.content.Context, phone: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) }
}
