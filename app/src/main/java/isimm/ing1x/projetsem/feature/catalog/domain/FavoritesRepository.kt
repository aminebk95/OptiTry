package isimm.ing1x.projetsem.feature.catalog.domain

import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameCard
import kotlinx.coroutines.flow.StateFlow

/**
 * Favoris du client. Les identifiants sont gardés en mémoire et partagés par
 * tous les écrans (le cœur d'une vignette est à jour partout).
 */
interface FavoritesRepository {
    val favoriteIds: StateFlow<Set<String>>

    /** Recharge les identifiants depuis la base. */
    suspend fun refresh()

    /** Ajoute ou retire (mise à jour immédiate de l'affichage, annulée en cas d'erreur). */
    suspend fun toggle(frameId: String)

    suspend fun favorites(): List<FrameCard>

    /** À appeler à la déconnexion. */
    fun clear()
}
