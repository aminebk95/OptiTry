package isimm.ing1x.projetsem.feature.orders.ui.checkout

import isimm.ing1x.projetsem.core.ui.components.ListSkeleton
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import isimm.ing1x.projetsem.core.ui.components.fadeInUp
import isimm.ing1x.projetsem.core.ui.components.popIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import isimm.ing1x.projetsem.core.ui.components.BrandCard
import isimm.ing1x.projetsem.core.ui.components.CardShape
import isimm.ing1x.projetsem.core.ui.components.FieldShape
import isimm.ing1x.projetsem.core.ui.components.IconCircle
import isimm.ing1x.projetsem.core.ui.components.PageHeader
import isimm.ing1x.projetsem.core.ui.components.SectionCard
import isimm.ing1x.projetsem.core.ui.components.WhiteButton
import isimm.ing1x.projetsem.core.ui.components.WhitePill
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
            // Après la validation, pas de retour : la commande est passée.
            if (state.result == null) {
                PageHeader(
                    title = "Validation",
                    subtitle = "Réception, paiement et récapitulatif",
                    onBack = { if (!state.isSubmitting) onBack() },
                    modifier = Modifier.statusBarsPadding(),
                )
            }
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
            state.isLoading -> ListSkeleton(modifier, rows = 3)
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
        // Téléphone obligatoire : un compte Google n'en fournit pas, et sans lui
        // l'opticien (ou le livreur) ne peut pas joindre le client.
        SectionCard("Contact", Icons.Outlined.Phone) {
            OutlinedTextField(
                shape = FieldShape,
                value = state.phone,
                onValueChange = viewModel::setPhone,
                label = { Text("Téléphone *") },
                placeholder = { Text("20 123 456") },
                leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
                isError = state.phoneError != null,
                supportingText = {
                    Text(state.phoneError ?: "L'opticien vous appelle pour le retrait ou la livraison. Enregistré dans votre profil.")
                },
                singleLine = true,
                enabled = !state.isSubmitting,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SectionCard("Réception", Icons.Outlined.LocalShipping) {
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DeliveryMode.entries.forEach { mode ->
                    Choice(
                        selected = state.deliveryMode == mode,
                        icon = if (mode == DeliveryMode.RETRAIT) Icons.Outlined.Storefront else Icons.Outlined.Home,
                        title = mode.label,
                        subtitle = if (mode == DeliveryMode.RETRAIT) "Gratuit · l'opticien vous prévient quand c'est prêt"
                        else "À l'adresse de votre choix",
                        enabled = !state.isSubmitting,
                        onClick = { viewModel.setDeliveryMode(mode) },
                    )
                }
            }
            if (state.deliveryMode == DeliveryMode.LIVRAISON) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    shape = FieldShape,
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

        SectionCard("Paiement", Icons.Outlined.Payments) {
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentMethod.entries.forEach { method ->
                    Choice(
                        selected = state.paymentMethod == method,
                        icon = if (method == PaymentMethod.A_LA_LIVRAISON) Icons.Outlined.Payments else Icons.Outlined.CreditCard,
                        title = method.label,
                        subtitle = if (method == PaymentMethod.A_LA_LIVRAISON) "Espèces ou carte au moment de la réception"
                        else "Simulation : aucun débit réel",
                        enabled = !state.isSubmitting,
                        onClick = { viewModel.setPaymentMethod(method) },
                    )
                }
            }
            if (state.paymentMethod == PaymentMethod.CARTE_SIMULEE) {
                Spacer(Modifier.height(12.dp))
                CardForm(state, viewModel)
            }
        }

        SectionCard("Récapitulatif", Icons.AutoMirrored.Outlined.ReceiptLong) {
            state.summary.groups.forEachIndexed { index, group ->
                if (index > 0) Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(group.shopName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            group.lines.joinToString { if (it.quantity > 1) "${it.displayName} ×${it.quantity}" else it.displayName },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(formatPrice(group.subtotal), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // Total et paiement dans la carte marine : le moment clé du parcours.
        BrandCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Total à régler", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.extraColors.onBrandMuted)
                    Text(formatPrice(state.summary.total), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.extraColors.onBrand)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WhitePill(state.deliveryMode.label)
                if (state.summary.orderCount > 1) WhitePill("${state.summary.orderCount} commandes")
            }
            Spacer(Modifier.height(20.dp))
            WhiteButton(
                text = if (state.paymentMethod == PaymentMethod.CARTE_SIMULEE) "Payer (simulation)" else "Confirmer la commande",
                onClick = viewModel::submit,
                isLoading = state.isSubmitting,
                enabled = state.summary.canCheckout,
            )
        }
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
            shape = FieldShape,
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
                shape = FieldShape,
                value = card.expiry,
                onValueChange = { viewModel.setCard(card.copy(expiry = it.filter(Char::isDigit).take(4))) },
                label = { Text("MM/AA") },
                visualTransformation = ExpiryTransformation,
                isError = errors.expiry != null,
                supportingText = errors.expiry?.let { { Text(it) } },
                singleLine = true,
                enabled = enabled,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                shape = FieldShape,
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
            shape = FieldShape,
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
        Spacer(Modifier.height(24.dp))
        // Fin du parcours d'achat : la coche « pop » dans son halo, puis le récapitulatif arrive.
        IconCircle(
            if (declined == null) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
            size = 112.dp,
            container = if (declined == null) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
            content = if (declined == null) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.popIn(),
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
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                shape = CardShape,
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).fadeInUp(400 + index * 80),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconCircle(Icons.AutoMirrored.Outlined.ReceiptLong, size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Commande ${order.reference}", style = MaterialTheme.typography.titleSmall)
                        Text("${order.shopName} · ${order.deliveryMode.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(formatPrice(order.total), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Button(onClick = onOpenOrders, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Suivre mes commandes") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onContinueShopping, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Continuer mes achats") }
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

/**
 * Option en tuile : icône ronde, titre, explication et pastille de
 * sélection. La tuile choisie est cerclée de la couleur de marque.
 */
@Composable
private fun Choice(selected: Boolean, icon: ImageVector, title: String, subtitle: String, enabled: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) c.primaryContainer.copy(alpha = 0.45f) else c.background)
            .border(if (selected) 1.5.dp else 0.dp, if (selected) c.primary else Color.Transparent, shape)
            .selectable(selected = selected, enabled = enabled, onClick = onClick, role = Role.RadioButton)
            .padding(12.dp),
    ) {
        IconCircle(
            icon,
            size = 40.dp,
            container = if (selected) c.primary else c.surfaceContainerLowest,
            content = if (selected) c.onPrimary else c.onSurfaceVariant,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        RadioButton(selected = selected, onClick = null, enabled = enabled)
    }
}
