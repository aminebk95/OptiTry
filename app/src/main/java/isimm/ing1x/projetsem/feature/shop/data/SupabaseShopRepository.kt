package isimm.ing1x.projetsem.feature.shop.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import isimm.ing1x.projetsem.core.supabase.StorageBuckets
import isimm.ing1x.projetsem.core.supabase.publicUrl
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.shop.domain.ShopRepository
import isimm.ing1x.projetsem.feature.shop.domain.model.Shop
import isimm.ing1x.projetsem.feature.shop.domain.model.ShopInput
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ligne de la table shops (lecture). */
@Serializable
private data class ShopDto(
    val id: String,
    @SerialName("owner_id") val ownerId: String,
    val name: String,
    val description: String? = null,
    val address: String,
    val city: String,
    val phone: String,
    @SerialName("opening_hours") val openingHours: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    @SerialName("logo_path") val logoPath: String? = null,
)

/**
 * Colonnes modifiables (cf. GRANT dans policies.sql : owner_id n'est
 * écrit qu'à la création, logo_path séparément).
 */
@Serializable
private data class ShopWriteDto(
    val name: String,
    val description: String?,
    val address: String,
    val city: String,
    val phone: String,
    @SerialName("opening_hours") val openingHours: String,
    val lat: Double?,
    val lng: Double?,
)

@Serializable
private data class ShopInsertDto(
    @SerialName("owner_id") val ownerId: String,
    val name: String,
    val description: String?,
    val address: String,
    val city: String,
    val phone: String,
    @SerialName("opening_hours") val openingHours: String,
    val lat: Double?,
    val lng: Double?,
)

@Serializable
private data class ShopLogoDto(@SerialName("logo_path") val logoPath: String?)

class SupabaseShopRepository(private val supabase: SupabaseClient) : ShopRepository {

    override suspend fun getShopByOwner(ownerId: String): Shop? =
        supabase.from(TABLE)
            .select { filter { eq("owner_id", ownerId) } }
            .decodeSingleOrNull<ShopDto>()
            ?.toDomain()

    override suspend fun getShop(shopId: String): Shop =
        supabase.from(TABLE)
            .select { filter { eq("id", shopId) } }
            .decodeSingle<ShopDto>()
            .toDomain()

    override suspend fun getShops(): List<Shop> =
        supabase.from(TABLE)
            .select { order("name", io.github.jan.supabase.postgrest.query.Order.ASCENDING) }
            .decodeList<ShopDto>()
            .map { it.toDomain() }

    override suspend fun createShop(ownerId: String, input: ShopInput): Shop =
        supabase.from(TABLE)
            .insert(
                ShopInsertDto(
                    ownerId = ownerId,
                    name = input.name,
                    description = input.description,
                    address = input.address,
                    city = input.city,
                    phone = input.phone,
                    openingHours = input.openingHours,
                    lat = input.lat,
                    lng = input.lng,
                )
            ) { select() }
            .decodeSingle<ShopDto>()
            .toDomain()

    override suspend fun updateShop(shopId: String, input: ShopInput): Shop =
        supabase.from(TABLE)
            .update(
                ShopWriteDto(
                    name = input.name,
                    description = input.description,
                    address = input.address,
                    city = input.city,
                    phone = input.phone,
                    openingHours = input.openingHours,
                    lat = input.lat,
                    lng = input.lng,
                )
            ) {
                select()
                filter { eq("id", shopId) }
            }
            .decodeSingle<ShopDto>()
            .toDomain()

    override suspend fun updateLogo(shop: Shop, jpeg: ByteArray): Shop {
        val bucket = supabase.storage.from(StorageBuckets.SHOP_LOGOS)
        val path = StorageBuckets.logoPath(shop.id)
        bucket.upload(path, jpeg) { contentType = ContentType.Image.JPEG }

        val updated = supabase.from(TABLE)
            .update(ShopLogoDto(path)) {
                select()
                filter { eq("id", shop.id) }
            }
            .decodeSingle<ShopDto>()
            .toDomain()

        // Ancien logo supprimé (sans bloquer si l'opération échoue).
        shop.logoPath?.let { old -> runCatchingCancellable { bucket.delete(old) } }
        return updated
    }

    private fun ShopDto.toDomain() = Shop(
        id = id,
        ownerId = ownerId,
        name = name,
        description = description,
        address = address,
        city = city,
        phone = phone,
        openingHours = openingHours,
        lat = lat,
        lng = lng,
        logoPath = logoPath,
        logoUrl = supabase.publicUrl(StorageBuckets.SHOP_LOGOS, logoPath),
    )

    private companion object {
        const val TABLE = "shops"
    }
}
