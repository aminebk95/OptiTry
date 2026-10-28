package isimm.ing1x.projetsem.feature.orders.domain

import isimm.ing1x.projetsem.feature.orders.domain.model.DeliveryMode
import isimm.ing1x.projetsem.feature.orders.domain.model.DeliveryMode.LIVRAISON
import isimm.ing1x.projetsem.feature.orders.domain.model.DeliveryMode.RETRAIT
import isimm.ing1x.projetsem.feature.orders.domain.model.OrderStatus
import isimm.ing1x.projetsem.feature.orders.domain.model.OrderStatus.ANNULEE
import isimm.ing1x.projetsem.feature.orders.domain.model.OrderStatus.CONFIRMEE
import isimm.ing1x.projetsem.feature.orders.domain.model.OrderStatus.EN_ATTENTE
import isimm.ing1x.projetsem.feature.orders.domain.model.OrderStatus.EXPEDIEE
import isimm.ing1x.projetsem.feature.orders.domain.model.OrderStatus.LIVREE
import isimm.ing1x.projetsem.feature.orders.domain.model.OrderStatus.PRETE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderStatusFlowTest {

    /**
     * Matrice complète attendue = celle de la fonction SQL order_transition_allowed.
     * (de, vers, mode) autorisés ; tout le reste doit être refusé.
     */
    private val allowed = setOf(
        Triple(EN_ATTENTE, CONFIRMEE, RETRAIT), Triple(EN_ATTENTE, CONFIRMEE, LIVRAISON),
        Triple(EN_ATTENTE, ANNULEE, RETRAIT), Triple(EN_ATTENTE, ANNULEE, LIVRAISON),
        Triple(CONFIRMEE, PRETE, RETRAIT),
        Triple(CONFIRMEE, EXPEDIEE, LIVRAISON),
        Triple(CONFIRMEE, ANNULEE, RETRAIT), Triple(CONFIRMEE, ANNULEE, LIVRAISON),
        Triple(PRETE, LIVREE, RETRAIT), Triple(PRETE, LIVREE, LIVRAISON),
        Triple(PRETE, ANNULEE, RETRAIT), Triple(PRETE, ANNULEE, LIVRAISON),
        Triple(EXPEDIEE, LIVREE, RETRAIT), Triple(EXPEDIEE, LIVREE, LIVRAISON),
    )

    @Test
    fun `toutes les transitions correspondent à la fonction SQL`() {
        for (from in OrderStatus.entries) for (to in OrderStatus.entries) for (mode in DeliveryMode.entries) {
            assertEquals(
                "$from -> $to ($mode)",
                Triple(from, to, mode) in allowed,
                OrderStatusFlow.isAllowed(from, to, mode),
            )
        }
    }

    @Test
    fun `pas d'annulation après expédition ni après livraison`() {
        assertFalse(OrderStatusFlow.isAllowed(EXPEDIEE, ANNULEE, LIVRAISON))
        assertFalse(OrderStatusFlow.isAllowed(LIVREE, ANNULEE, RETRAIT))
    }

    @Test
    fun `le client annule seulement avant préparation`() {
        assertTrue(OrderStatusFlow.clientCanCancel(EN_ATTENTE))
        assertTrue(OrderStatusFlow.clientCanCancel(CONFIRMEE))
        assertFalse(OrderStatusFlow.clientCanCancel(PRETE))
        assertFalse(OrderStatusFlow.clientCanCancel(EXPEDIEE))
    }

    @Test
    fun `frise de suivi selon le mode de réception`() {
        assertEquals(listOf(EN_ATTENTE, CONFIRMEE, PRETE, LIVREE), OrderStatusFlow.timeline(RETRAIT))
        assertEquals(listOf(EN_ATTENTE, CONFIRMEE, EXPEDIEE, LIVREE), OrderStatusFlow.timeline(LIVRAISON))
    }
}
