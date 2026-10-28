package isimm.ing1x.projetsem.feature.orders.domain.payment

import isimm.ing1x.projetsem.feature.orders.domain.model.Order
import isimm.ing1x.projetsem.feature.orders.domain.model.PaymentMethod

/** Données saisies pour un paiement par carte. */
data class CardDetails(
    val number: String,
    /** « MM/AA » */
    val expiry: String,
    val cvv: String,
    val holder: String,
)

sealed interface PaymentResult {
    /** Payé (simulation acceptée). */
    data object Paid : PaymentResult
    /** Rien à payer maintenant (paiement à la livraison / en boutique). */
    data object PayLater : PaymentResult
    /** Refusé : les commandes existent, le paiement pourra être retenté. */
    data class Declined(val reason: String) : PaymentResult
}

/**
 * Point d'extension du paiement. Implémentations actuelles :
 *  - CashOnDeliveryProvider : règlement à la réception ;
 *  - SimulatedCardProvider : carte bancaire SIMULÉE (aucun débit réel).
 * Une vraie passerelle tunisienne (Konnect, Flouci…) s'ajouterait ici :
 * création du paiement via une Edge Function, redirection vers la page de la
 * banque, puis confirmation par webhook signé côté serveur (seul habilité à
 * écrire payment_status). Cf. docs/decisions.md (D8).
 */
interface PaymentProvider {
    val method: PaymentMethod

    /** true : aucun argent réel n'est en jeu (affiché clairement dans l'interface). */
    val isSimulation: Boolean

    suspend fun pay(orders: List<Order>, card: CardDetails?): PaymentResult
}
