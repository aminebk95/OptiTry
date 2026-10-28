package isimm.ing1x.projetsem.feature.orders.domain

import isimm.ing1x.projetsem.feature.orders.domain.model.DeliveryMode
import isimm.ing1x.projetsem.feature.orders.domain.model.Order
import isimm.ing1x.projetsem.feature.orders.domain.model.OrderStatus
import isimm.ing1x.projetsem.feature.orders.domain.model.PaymentMethod

interface OrderRepository {
    /**
     * Valide le panier (RPC place_order) : transaction côté serveur, une
     * commande par boutique, stock décrémenté, prix copiés, panier vidé.
     */
    suspend fun placeOrder(mode: DeliveryMode, address: String?, payment: PaymentMethod): List<Order>

    /** Commandes du client connecté, plus récentes d'abord. */
    suspend fun myOrders(): List<Order>

    /** Commandes reçues par une boutique (opticien). */
    suspend fun shopOrders(shopId: String): List<Order>

    suspend fun order(orderId: String): Order

    /** Opticien : RPC update_order_status (propriétaire + transition vérifiés en base). */
    suspend fun updateStatus(orderId: String, status: OrderStatus): Order

    /** Client : RPC cancel_my_order (stock restitué). */
    suspend fun cancelMyOrder(orderId: String): Order

    /** RPC simulate_card_payment : marque PAYE ou ECHEC (démonstration). */
    suspend fun recordSimulatedCardPayment(orderIds: List<String>, success: Boolean)
}
