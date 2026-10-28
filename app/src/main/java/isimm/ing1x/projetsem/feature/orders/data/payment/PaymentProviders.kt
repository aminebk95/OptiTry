package isimm.ing1x.projetsem.feature.orders.data.payment

import isimm.ing1x.projetsem.feature.orders.domain.OrderRepository
import isimm.ing1x.projetsem.feature.orders.domain.model.Order
import isimm.ing1x.projetsem.feature.orders.domain.model.PaymentMethod
import isimm.ing1x.projetsem.feature.orders.domain.payment.CardDetails
import isimm.ing1x.projetsem.feature.orders.domain.payment.CardValidator
import isimm.ing1x.projetsem.feature.orders.domain.payment.PaymentProvider
import isimm.ing1x.projetsem.feature.orders.domain.payment.PaymentResult
import kotlinx.coroutines.delay

/** Règlement à la livraison ou au retrait en boutique : rien à faire maintenant. */
class CashOnDeliveryProvider : PaymentProvider {
    override val method = PaymentMethod.A_LA_LIVRAISON
    override val isSimulation = false

    override suspend fun pay(orders: List<Order>, card: CardDetails?): PaymentResult = PaymentResult.PayLater
}

/**
 * Carte bancaire SIMULÉE : aucune banque n'est contactée, aucune donnée de
 * carte ne quitte le téléphone. On contrôle la saisie, on simule le délai
 * d'autorisation, puis on enregistre le résultat via la RPC
 * simulate_card_payment. La carte DECLINED_TEST_CARD est toujours refusée.
 */
class SimulatedCardProvider(private val orderRepository: OrderRepository) : PaymentProvider {
    override val method = PaymentMethod.CARTE_SIMULEE
    override val isSimulation = true

    override suspend fun pay(orders: List<Order>, card: CardDetails?): PaymentResult {
        requireNotNull(card) { "Carte requise" }
        require(!CardValidator.validate(card).hasErrors) { "Carte invalide" }
        delay(SIMULATED_AUTH_DELAY_MS)
        val accepted = CardValidator.digitsOnly(card.number) != CardValidator.DECLINED_TEST_CARD
        orderRepository.recordSimulatedCardPayment(orders.map { it.id }, success = accepted)
        return if (accepted) {
            PaymentResult.Paid
        } else {
            PaymentResult.Declined("Paiement refusé par la banque (carte de test de refus).")
        }
    }

    private companion object {
        const val SIMULATED_AUTH_DELAY_MS = 1_500L
    }
}
