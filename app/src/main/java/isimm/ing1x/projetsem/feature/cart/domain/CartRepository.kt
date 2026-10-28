package isimm.ing1x.projetsem.feature.cart.domain

import isimm.ing1x.projetsem.feature.cart.domain.model.CartLine
import kotlinx.coroutines.flow.StateFlow

/** Panier du client connecté (table cart_items, RLS : uniquement le sien). */
interface CartRepository {
    /** Nombre d'articles (badge de l'onglet Panier). */
    val itemCount: StateFlow<Int>

    suspend fun lines(): List<CartLine>

    /** Ajoute un exemplaire (quantité bornée par le stock et par 10). */
    suspend fun add(frameId: String)

    suspend fun setQuantity(frameId: String, quantity: Int)

    suspend fun remove(frameId: String)

    /** Recharge le compteur (après une commande, le serveur a vidé le panier). */
    suspend fun refreshCount()

    fun clear()
}
