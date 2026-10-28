package isimm.ing1x.projetsem.feature.shop.domain

import isimm.ing1x.projetsem.feature.shop.domain.model.Shop
import isimm.ing1x.projetsem.feature.shop.domain.model.ShopInput

interface ShopRepository {
    /** Boutique de l'opticien [ownerId], ou null s'il ne l'a pas encore créée. */
    suspend fun getShopByOwner(ownerId: String): Shop?

    suspend fun getShop(shopId: String): Shop

    /** Toutes les boutiques (lecture publique). */
    suspend fun getShops(): List<Shop>

    suspend fun createShop(ownerId: String, input: ShopInput): Shop

    suspend fun updateShop(shopId: String, input: ShopInput): Shop

    /** Envoie le logo (JPEG) dans Storage et l'associe à la boutique. */
    suspend fun updateLogo(shop: Shop, jpeg: ByteArray): Shop
}
