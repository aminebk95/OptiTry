package isimm.ing1x.projetsem.feature.orders.domain.model

import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import kotlinx.serialization.Serializable

/** Statut d'une commande (enum Postgres order_status). */
@Serializable
enum class OrderStatus(val label: String) {
    EN_ATTENTE("En attente"),
    CONFIRMEE("Confirmée"),
    PRETE("Prête à retirer"),
    EXPEDIEE("Expédiée"),
    LIVREE("Livrée"),
    ANNULEE("Annulée"),
}

@Serializable
enum class DeliveryMode(val label: String) {
    RETRAIT("Retrait en boutique"),
    LIVRAISON("Livraison à domicile"),
}

@Serializable
enum class PaymentMethod(val label: String) {
    A_LA_LIVRAISON("À la livraison / en boutique"),
    CARTE_SIMULEE("Carte bancaire (démonstration)"),
}

@Serializable
enum class PaymentStatus(val label: String) {
    EN_ATTENTE("À régler"),
    PAYE("Payée"),
    ECHEC("Paiement refusé"),
    REMBOURSE("Remboursée"),
}

data class OrderItem(
    val frameId: String,
    val brand: String,
    val model: String,
    val shape: FrameShape,
    val thumbnailUrl: String?,
    val quantity: Int,
    /** Prix au moment de l'achat (copié par place_order). */
    val unitPrice: Double,
) {
    val displayName: String get() = "$brand $model"
    val lineTotal: Double get() = unitPrice * quantity
}

data class Order(
    val id: String,
    val clientId: String,
    val shopId: String,
    val shopName: String,
    val shopPhone: String?,
    val shopAddress: String?,
    val shopLat: Double?,
    val shopLng: Double?,
    val clientName: String?,
    val clientPhone: String?,
    val status: OrderStatus,
    val deliveryMode: DeliveryMode,
    val deliveryAddress: String?,
    val paymentMethod: PaymentMethod,
    val paymentStatus: PaymentStatus,
    val total: Double,
    val createdAt: String,
    val confirmedAt: String?,
    val readyAt: String?,
    val shippedAt: String?,
    val deliveredAt: String?,
    val cancelledAt: String?,
    val items: List<OrderItem>,
) {
    /** Référence courte affichée : « #4F2A9C ». */
    val reference: String get() = "#" + id.replace("-", "").takeLast(6).uppercase()
    val itemCount: Int get() = items.sumOf { it.quantity }

    /** Date du passage à un statut (null si pas encore atteint). */
    fun dateOf(status: OrderStatus): String? = when (status) {
        OrderStatus.EN_ATTENTE -> createdAt
        OrderStatus.CONFIRMEE -> confirmedAt
        OrderStatus.PRETE -> readyAt
        OrderStatus.EXPEDIEE -> shippedAt
        OrderStatus.LIVREE -> deliveredAt
        OrderStatus.ANNULEE -> cancelledAt
    }
}
