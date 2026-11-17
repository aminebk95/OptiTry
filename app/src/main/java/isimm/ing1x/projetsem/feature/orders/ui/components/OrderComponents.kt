package isimm.ing1x.projetsem.feature.orders.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import isimm.ing1x.projetsem.core.util.formatDate
import isimm.ing1x.projetsem.core.util.formatPrice
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import isimm.ing1x.projetsem.feature.frames.ui.components.FrameThumbnail
import isimm.ing1x.projetsem.feature.orders.domain.OrderStatusFlow
import isimm.ing1x.projetsem.feature.orders.domain.model.Order
import isimm.ing1x.projetsem.feature.orders.domain.model.OrderStatus
import isimm.ing1x.projetsem.feature.orders.domain.model.PaymentStatus

/** Couleurs (fond, texte) associées à un statut de commande. */
@Composable
private fun statusColors(status: OrderStatus): Pair<Color, Color> {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.extraColors
    // Ambre = à traiter, bleu = en cours, vert = livrée, gris = annulée.
    return when (status) {
        OrderStatus.EN_ATTENTE -> x.warningContainer to x.onWarningContainer
        OrderStatus.CONFIRMEE, OrderStatus.PRETE, OrderStatus.EXPEDIEE -> c.primaryContainer to c.onPrimaryContainer
        OrderStatus.LIVREE -> c.tertiaryContainer to c.onTertiaryContainer
        OrderStatus.ANNULEE -> c.surfaceVariant to c.onSurfaceVariant
    }
}

@Composable
fun OrderStatusChip(status: OrderStatus, modifier: Modifier = Modifier) {
    val (bg, fg) = statusColors(status)
    Surface(color = bg, contentColor = fg, shape = MaterialTheme.shapes.small, modifier = modifier) {
        Text(status.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
    }
}

@Composable
fun PaymentStatusText(status: PaymentStatus, modifier: Modifier = Modifier) {
    val color = when (status) {
        PaymentStatus.PAYE -> MaterialTheme.colorScheme.tertiary
        PaymentStatus.ECHEC -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(status.label, style = MaterialTheme.typography.labelLarge, color = color, modifier = modifier)
}

/** Frise de suivi : étapes franchies cochées, avec leur date. */
@Composable
fun OrderTimeline(order: Order, modifier: Modifier = Modifier) {
    if (order.status == OrderStatus.ANNULEE) {
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium, modifier = modifier.fillMaxWidth()) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Info, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text(
                    "Commande annulée" + (order.cancelledAt?.let { " le ${formatDate(it)}" } ?: "") +
                        ". Le stock a été restitué à la boutique.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        return
    }
    val steps = OrderStatusFlow.timeline(order.deliveryMode)
    val currentIndex = steps.indexOf(order.status)
    Column(modifier) {
        steps.forEachIndexed { index, step ->
            val done = index <= currentIndex
            Row(verticalAlignment = Alignment.Top) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        if (done) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                    }
                    if (index < steps.lastIndex) {
                        Box(
                            Modifier
                                .width(2.dp)
                                .height(26.dp)
                                .background(if (index < currentIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.padding(top = 2.dp)) {
                    Text(
                        step.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (done) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    order.dateOf(step)?.let {
                        Text(formatDate(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Ligne d'article (panier, commande). */
@Composable
fun ArticleRow(
    title: String,
    subtitle: String,
    shape: FrameShape,
    thumbnailUrl: String?,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        FrameThumbnail(thumbnailUrl, shape, title, Modifier.size(56.dp).clip(MaterialTheme.shapes.small))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

/** Résumé d'une commande dans une liste. */
@Composable
fun OrderSummaryContent(order: Order, showClient: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(order.reference, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            OrderStatusChip(order.status)
        }
        Text(
            if (showClient) "${order.clientName ?: "Client"} · ${formatDate(order.createdAt)}"
            else "${order.shopName} · ${formatDate(order.createdAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            order.items.joinToString { if (it.quantity > 1) "${it.displayName} ×${it.quantity}" else it.displayName },
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(order.deliveryMode.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(formatPrice(order.total), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Bandeau signalant que le paiement par carte est une démonstration. */
@Composable
fun DemoPaymentBanner(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.extraColors.warningContainer,
        contentColor = MaterialTheme.extraColors.onWarningContainer,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Info, contentDescription = null)
            Spacer(Modifier.width(10.dp))
            Text(
                "Paiement de DÉMONSTRATION : aucune somme ne sera débitée et aucune donnée de carte n'est envoyée. " +
                    "Carte d'essai : 4242 4242 4242 4242 (acceptée) ou 4000 0000 0000 0002 (refusée).",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
