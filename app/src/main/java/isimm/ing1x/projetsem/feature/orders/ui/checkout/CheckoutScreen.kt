package isimm.ing1x.projetsem.feature.orders.ui.checkout

import isimm.ing1x.projetsem.core.ui.components.fadeInUp
import isimm.ing1x.projetsem.core.ui.components.popIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.ui.components.LoadingButton
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.core.util.formatPrice
import isimm.ing1x.projetsem.feature.orders.domain.model.DeliveryMode
import isimm.ing1x.projetsem.feature.orders.domain.model.PaymentMethod
import isimm.ing1x.projetsem.feature.orders.domain.payment.CardValidator
import isimm.ing1x.projetsem.feature.orders.domain.payment.PaymentResult
import isimm.ing1x.projetsem.feature.orders.ui.components.CardNumberTransformation
import isimm.ing1x.projetsem.feature.orders.ui.components.DemoPaymentBanner
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import isimm.ing1x.projetsem.feature.catalog.domain.model.RecommendedFrame
import isimm.ing1x.projetsem.feature.catalog.ui.components.FrameCardView
import isimm.ing1x.projetsem.feature.orders.ui.components.ExpiryTransformation

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutScreen(
    onBack: () -> Unit,
    onOpenOrders: () -> Unit,
    onContinueShopping: () -> Unit,
    onOpenFrame: (String) -> Unit,
    viewModel: CheckoutViewModel = viewModel(factory = CheckoutViewModel.Factory),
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.result == null) "Validation de la commande" else "Commande") },
                navigationIcon = {
                    if (state.result == null) {
                        IconButton(onClick = onBack, enabled = !state.isSubmitting) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        val result = state.result
        when {
            result != null -> ConfirmationView(
                result = result,
                alsoLike = state.alsoLike,
                favorites = favorites,
                onOpenOrders = onOpenOrders,
                onContinueShopping = onContinueShopping,
                onOpenFrame = onOpenFrame,
                onToggleFavorite = viewModel::toggleFavorite,
                modifier = modifier,
            )
            state.isLoading -> LoadingView(modifier)
            state.error != null -> ErrorView(state.error!!, modifier, onRetry = viewModel::load)
            else -> CheckoutForm(state, viewModel, modifier)
        }
    }
}

@Composable
private fun CheckoutForm(state: CheckoutUiState, viewModel: CheckoutViewModel, modifier: Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Section("Réception") {
            Column(Modifier.selectableGroup()) {
                DeliveryMode.entries.forEach { mode ->
                    Choice(
                        selected = state.deliveryMode == mode,
                        title = mode.label,
                        subtitle = if (mode == DeliveryMode.RETRAIT) "Gratuit · l'opticien vous prévient quand c'est prêt"
                        else "À l'adresse de votre choix",
                        enabled = !state.isSubmitting,
                        onClick = { viewModel.setDeliveryMode(mode) },
                    )
                }
            }
            if (state.deliveryMode == DeliveryMode.LIVRAISON) {
                OutlinedTextField(
                    value = state.address,
                    onValueChange = viewModel::setAddress,
                    label = { Text("Adresse de livraison *") },
                    placeholder = { Text("N°, rue, code postal, ville") },
                    isError = state.addressError != null,
                    supportingText = state.addressError?.let { { Text(it) } },
                    minLines = 2,
                    enabled = !state.isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Section("Paiement") {
            Column(Modifier.selectableGroup()) {
                PaymentMethod.entries.forEach { method ->
                    Choice(
                        selected = state.paymentMethod == method,
                        title = method.label,
                        subtitle = if (method == PaymentMethod.A_LA_LIVRAISON) "Espèces ou carte au moment de la réception"
                        else "Simulation : aucun débit réel",
                        enabled = !state.isSubmitting,
                        onClick = { viewModel.setPaymentMethod(method) },
                    )
                }
            }
            if (state.paymentMethod == PaymentMethod.CARTE_SIMULEE) CardForm(state, viewModel)
        }

        Section("Récapitulatif") {
            state.summary.groups.forEach { group ->
                Row {
                    Column(Modifier.weight(1f)) {
                        Text(group.shopName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            group.lines.joinToString { if (it.quantity > 1) "${it.displayName} ×${it.quantity}" else it.displayName },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(formatPrice(group.subtotal), style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(8.dp))
            }
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            Row {
                Text("Total", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(formatPrice(state.summary.total), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            if (state.summary.orderCount > 1) {
                Text(
                    "${state.summary.orderCount} commandes seront créées (une par boutique).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        LoadingButton(
            text = if (state.paymentMethod == PaymentMethod.CARTE_SIMULEE) "Payer ${formatPrice(state.summary.total)} (simulation)"
            else "Confirmer la commande",
            onClick = viewModel::submit,
            isLoading = state.isSubmitting,
            enabled = state.summary.canCheckout,
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun CardForm(state: CheckoutUiState, viewModel: CheckoutViewModel) {
    val card = state.card
    val errors = state.cardErrors
    val enabled = !state.isSubmitting
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DemoPaymentBanner()
        OutlinedTextField(
            value = card.number,
            onValueChange = { viewModel.setCard(card.copy(number = it.filter(Char::isDigit).take(19))) },
            label = { Text("Numéro de carte") },
                visualTransformation = CardNumberTransformation,
            leadingIcon = { Icon(Icons.Outlined.CreditCard, contentDescription = null) },
            isError = errors.number != null,
            supportingText = errors.number?.let { { Text(it) } },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = card.expiry,
                onValueChange = { viewModel.setCard(card.copy(expiry = it.filter(Char::isDigit).take(4))) },
                label = { Text("Expiration (MM/AA)") },
                visualTransformation = ExpiryTransformation,
                isError = errors.expiry != null,
                supportingText = errors.expiry?.let { { Text(it) } },
                singleLine = true,
                enabled = enabled,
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
                enabled = enabled,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            value = card.holder,
            onValueChange = { viewModel.setCard(card.copy(holder = it)) },
            label = { Text("Titulaire de la carte") },
            isError = errors.holder != null,
            supportingText = errors.holder?.let { { Text(it) } },
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}


@Composable
private fun ConfirmationView(
    result: CheckoutResult,
    alsoLike: List<RecommendedFrame>,
    favorites: Set<String>,
    onOpenOrders: () -> Unit,
    onContinueShopping: () -> Unit,
    onOpenFrame: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier,
) {
    val declined = result.payment as? PaymentResult.Declined
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Icon(
            if (declined == null) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = if (declined == null) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
            // Fin du parcours d'achat : la coche « pop », puis le récapitulatif arrive.
            modifier = Modifier.popIn().size(72.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            when {
                declined != null -> "Commande enregistrée, paiement refusé"
                result.orders.size > 1 -> "${result.orders.size} commandes confirmées !"
                else -> "Commande confirmée !"
            },
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fadeInUp(200),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            when (result.payment) {
                PaymentResult.Paid -> "Paiement accepté (simulation). L'opticien va préparer votre commande."
                PaymentResult.PayLater -> "Vous réglerez à la réception. L'opticien va préparer votre commande."
                is PaymentResult.Declined -> "${declined!!.reason} Vous pouvez réessayer depuis le détail de la commande."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fadeInUp(300),
        )
        Spacer(Modifier.height(24.dp))
        result.orders.forEachIndexed { index, order ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).fadeInUp(400 + index * 80),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Commande ${order.reference}", style = MaterialTheme.typography.titleSmall)
                        Text("${order.shopName} · ${order.deliveryMode.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(formatPrice(order.total), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Button(onClick = onOpenOrders, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Suivre mes commandes") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onContinueShopping, modifier = Modifier.fillMaxWidth()) { Text("Continuer mes achats") }
        if (alsoLike.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            Text("Vous aimerez aussi", style = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                items(alsoLike, key = { it.card.id }) { reco ->
                    FrameCardView(
                        card = reco.card,
                        isFavorite = reco.card.id in favorites,
                        onClick = { onOpenFrame(reco.card.id) },
                        onToggleFavorite = { onToggleFavorite(reco.card.id) },
                        reason = reco.reasons.firstOrNull(),
                        modifier = Modifier.width(170.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun Choice(selected: Boolean, title: String, subtitle: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, enabled = enabled, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 6.dp),
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
