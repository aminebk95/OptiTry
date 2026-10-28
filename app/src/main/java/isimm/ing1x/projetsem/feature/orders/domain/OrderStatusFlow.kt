package isimm.ing1x.projetsem.feature.orders.domain

import isimm.ing1x.projetsem.feature.orders.domain.model.DeliveryMode
import isimm.ing1x.projetsem.feature.orders.domain.model.Order
import isimm.ing1x.projetsem.feature.orders.domain.model.OrderStatus
import isimm.ing1x.projetsem.feature.orders.domain.model.PaymentMethod
import isimm.ing1x.projetsem.feature.orders.domain.model.PaymentStatus

/**
 * Cycle de vie d'une commande, côté application (logique pure, cf. OrderStatusFlowTest).
 * Reflet EXACT de la fonction SQL order_transition_allowed : l'interface ne
 * propose que les actions que la base acceptera (la base reste l'autorité).
 *
 *   EN_ATTENTE -> CONFIRMEE | ANNULEE
 *   CONFIRMEE  -> PRETE (retrait) | EXPEDIEE (livraison) | ANNULEE
 *   PRETE      -> LIVREE | ANNULEE
 *   EXPEDIEE   -> LIVREE
 */
object OrderStatusFlow {

    fun isAllowed(from: OrderStatus, to: OrderStatus, mode: DeliveryMode): Boolean = when (from) {
        OrderStatus.EN_ATTENTE -> to == OrderStatus.CONFIRMEE || to == OrderStatus.ANNULEE
        OrderStatus.CONFIRMEE -> to == OrderStatus.ANNULEE ||
            (to == OrderStatus.PRETE && mode == DeliveryMode.RETRAIT) ||
            (to == OrderStatus.EXPEDIEE && mode == DeliveryMode.LIVRAISON)
        OrderStatus.PRETE -> to == OrderStatus.LIVREE || to == OrderStatus.ANNULEE
        OrderStatus.EXPEDIEE -> to == OrderStatus.LIVREE
        OrderStatus.LIVREE, OrderStatus.ANNULEE -> false
    }

    /** Actions proposées à l'opticien, l'avancement d'abord, l'annulation en dernier. */
    fun nextStatuses(order: Order): List<OrderStatus> =
        OrderStatus.entries
            .filter { isAllowed(order.status, it, order.deliveryMode) }
            .sortedBy { it == OrderStatus.ANNULEE }

    /** Le client peut annuler tant que la commande n'est ni prête ni expédiée (cf. cancel_my_order). */
    fun clientCanCancel(status: OrderStatus): Boolean =
        status == OrderStatus.EN_ATTENTE || status == OrderStatus.CONFIRMEE

    /** Étapes affichées dans la frise de suivi, selon le mode de réception. */
    fun timeline(mode: DeliveryMode): List<OrderStatus> = listOf(
        OrderStatus.EN_ATTENTE,
        OrderStatus.CONFIRMEE,
        if (mode == DeliveryMode.RETRAIT) OrderStatus.PRETE else OrderStatus.EXPEDIEE,
        OrderStatus.LIVREE,
    )

    /** Libellé de l'action pour l'opticien. */
    fun actionLabel(to: OrderStatus): String = when (to) {
        OrderStatus.CONFIRMEE -> "Confirmer la commande"
        OrderStatus.PRETE -> "Marquer prête à retirer"
        OrderStatus.EXPEDIEE -> "Marquer expédiée"
        OrderStatus.LIVREE -> "Marquer livrée"
        OrderStatus.ANNULEE -> "Annuler la commande"
        OrderStatus.EN_ATTENTE -> to.label
    }

    /** Paiement par carte (simulé) encore possible : non payé, commande active. */
    fun canPayByCard(order: Order): Boolean =
        order.paymentMethod == PaymentMethod.CARTE_SIMULEE &&
            order.status != OrderStatus.ANNULEE &&
            (order.paymentStatus == PaymentStatus.EN_ATTENTE || order.paymentStatus == PaymentStatus.ECHEC)
}
