package isimm.ing1x.projetsem.feature.reviews.domain

import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameCard
import isimm.ing1x.projetsem.feature.reviews.domain.model.Review
import isimm.ing1x.projetsem.feature.reviews.domain.model.ShopReview

/**
 * Avis clients. La règle « noter seulement un article reçu » est imposée
 * CÔTÉ BASE (politique RLS d'insertion appelant can_review) : l'application
 * ne fait que l'anticiper pour afficher le bon bouton.
 */
interface ReviewRepository {
    /** Le client connecté a-t-il une commande LIVRÉE contenant cet article ? (RPC can_review) */
    suspend fun canReview(frameId: String): Boolean

    /** Avis du client connecté sur cet article, ou null. */
    suspend fun myReview(userId: String, frameId: String): Review?

    /** Crée l'avis, ou le modifie s'il existe déjà (un seul avis par article). */
    suspend fun save(existing: Review?, frameId: String, rating: Int, comment: String?)

    suspend fun delete(reviewId: String)

    /** Articles livrés pas encore notés (RPC frames_to_review) : invitation à noter. */
    suspend fun framesToReview(): List<FrameCard>

    /** Avis reçus par les montures d'une boutique (opticien). */
    suspend fun shopReviews(shopId: String): List<ShopReview>
}
