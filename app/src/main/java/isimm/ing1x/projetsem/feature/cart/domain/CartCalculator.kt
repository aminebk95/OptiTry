package isimm.ing1x.projetsem.feature.cart.domain

import isimm.ing1x.projetsem.feature.cart.domain.model.CartIssue
import isimm.ing1x.projetsem.feature.cart.domain.model.CartLine
import isimm.ing1x.projetsem.feature.cart.domain.model.CartSummary
import isimm.ing1x.projetsem.feature.cart.domain.model.ShopCartGroup
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Calcul du panier (logique pure, cf. CartCalculatorTest) :
 *  - regroupement par boutique : chaque groupe deviendra UNE commande
 *    (même découpage que la fonction SQL place_order) ;
 *  - totaux arrondis au millime (3 décimales, comme numeric(12,3) en base) ;
 *  - détection des lignes que place_order refuserait (inactive, stock).
 *
 * Les montants affichés ici sont indicatifs : le prix réellement facturé est
 * recopié côté serveur au moment de la commande.
 */
object CartCalculator {

    const val MAX_QUANTITY = 10

    fun summarize(lines: List<CartLine>): CartSummary {
        if (lines.isEmpty()) return CartSummary.EMPTY
        val groups = lines
            .groupBy { it.shopId }
            .map { (shopId, shopLines) ->
                ShopCartGroup(shopId, shopLines.first().shopName, shopLines.sortedBy { it.displayName })
            }
            .sortedBy { it.shopName }
        return CartSummary(
            groups = groups,
            total = roundMillimes(lines.sumOf { it.lineTotal }),
            itemCount = lines.sumOf { it.quantity },
            issues = lines.mapNotNull { line -> issueOf(line)?.let { line.frameId to it } }.toMap(),
        )
    }

    fun issueOf(line: CartLine): CartIssue? = when {
        !line.isActive -> CartIssue.UNAVAILABLE
        line.stock == 0 -> CartIssue.OUT_OF_STOCK
        line.quantity > line.stock -> CartIssue.NOT_ENOUGH_STOCK
        else -> null
    }

    /** Quantité après ajout d'un exemplaire, bornée (contrainte CHECK quantity 1..10). */
    fun quantityAfterAdd(current: Int?, stock: Int): Int =
        ((current ?: 0) + 1).coerceAtMost(minOf(MAX_QUANTITY, stock.coerceAtLeast(1)))

    fun roundMillimes(amount: Double): Double =
        BigDecimal.valueOf(amount).setScale(3, RoundingMode.HALF_UP).toDouble()
}
