package isimm.ing1x.projetsem.feature.cart.domain.model

import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape

/** Ligne du panier (table cart_items + infos de la monture). */
data class CartLine(
    val frameId: String,
    val shopId: String,
    val shopName: String,
    val brand: String,
    val model: String,
    val unitPrice: Double,
    val quantity: Int,
    val stock: Int,
    val isActive: Boolean,
    val shape: FrameShape,
    val thumbnailUrl: String?,
) {
    val displayName: String get() = "$brand $model"
    val lineTotal: Double get() = unitPrice * quantity
}

/** Problème bloquant sur une ligne : la commande serait refusée par place_order. */
enum class CartIssue(val message: String) {
    UNAVAILABLE("N'est plus en vente"),
    OUT_OF_STOCK("Rupture de stock"),
    NOT_ENOUGH_STOCK("Stock insuffisant"),
}

/** Lignes d'une même boutique = une future commande. */
data class ShopCartGroup(
    val shopId: String,
    val shopName: String,
    val lines: List<CartLine>,
) {
    val subtotal: Double get() = lines.sumOf { it.lineTotal }
    val itemCount: Int get() = lines.sumOf { it.quantity }
}

/** Panier calculé (cf. CartCalculator). */
data class CartSummary(
    val groups: List<ShopCartGroup>,
    val total: Double,
    val itemCount: Int,
    /** frameId -> problème ; vide si le panier peut être commandé. */
    val issues: Map<String, CartIssue>,
) {
    val isEmpty: Boolean get() = groups.isEmpty()
    val orderCount: Int get() = groups.size
    val canCheckout: Boolean get() = !isEmpty && issues.isEmpty()

    companion object {
        val EMPTY = CartSummary(emptyList(), 0.0, 0, emptyMap())
    }
}
