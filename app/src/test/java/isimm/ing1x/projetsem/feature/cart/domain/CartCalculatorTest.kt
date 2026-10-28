package isimm.ing1x.projetsem.feature.cart.domain

import isimm.ing1x.projetsem.feature.cart.domain.model.CartIssue
import isimm.ing1x.projetsem.feature.cart.domain.model.CartLine
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CartCalculatorTest {

    private fun line(
        id: String,
        shop: String,
        price: Double,
        qty: Int = 1,
        stock: Int = 10,
        active: Boolean = true,
    ) = CartLine(id, shop, "Boutique $shop", "Marque", "Modèle $id", price, qty, stock, active, FrameShape.RONDE, null)

    @Test
    fun `panier vide`() {
        val s = CartCalculator.summarize(emptyList())
        assertTrue(s.isEmpty)
        assertFalse(s.canCheckout)
        assertEquals(0, s.orderCount)
    }

    @Test
    fun `regroupement par boutique - une commande par boutique`() {
        val s = CartCalculator.summarize(
            listOf(line("f1", "B", 359.0), line("f2", "A", 239.0), line("f3", "B", 100.0, qty = 2))
        )
        assertEquals(2, s.orderCount)
        assertEquals(listOf("A", "B"), s.groups.map { it.shopId })     // triées par nom de boutique
        assertEquals(239.0, s.groups[0].subtotal, 0.0)
        assertEquals(559.0, s.groups[1].subtotal, 0.0)                 // 359 + 2 × 100
        assertEquals(4, s.itemCount)
        assertEquals(798.0, s.total, 0.0)
        assertTrue(s.canCheckout)
    }

    @Test
    fun `total arrondi au millime`() {
        val s = CartCalculator.summarize(listOf(line("f1", "A", 0.1, qty = 3), line("f2", "A", 0.2)))
        assertEquals(0.5, s.total, 0.0)                                // et non 0.5000000000000001
        assertEquals(12.346, CartCalculator.roundMillimes(12.3455), 0.0)
    }

    @Test
    fun `lignes que place_order refuserait`() {
        val s = CartCalculator.summarize(
            listOf(
                line("ok", "A", 10.0, qty = 2, stock = 2),
                line("trop", "A", 10.0, qty = 3, stock = 2),
                line("vide", "A", 10.0, stock = 0),
                line("retire", "A", 10.0, active = false),
            )
        )
        assertEquals(
            mapOf(
                "trop" to CartIssue.NOT_ENOUGH_STOCK,
                "vide" to CartIssue.OUT_OF_STOCK,
                "retire" to CartIssue.UNAVAILABLE,
            ),
            s.issues,
        )
        assertFalse(s.canCheckout)
    }

    @Test
    fun `ajout au panier borné par le stock et par 10`() {
        assertEquals(1, CartCalculator.quantityAfterAdd(null, stock = 5))
        assertEquals(3, CartCalculator.quantityAfterAdd(2, stock = 5))
        assertEquals(5, CartCalculator.quantityAfterAdd(5, stock = 5))  // déjà tout le stock
        assertEquals(10, CartCalculator.quantityAfterAdd(10, stock = 50)) // CHECK quantity <= 10
    }
}
