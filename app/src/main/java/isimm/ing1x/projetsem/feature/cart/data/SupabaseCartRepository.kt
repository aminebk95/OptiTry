package isimm.ing1x.projetsem.feature.cart.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import isimm.ing1x.projetsem.core.supabase.StorageBuckets
import isimm.ing1x.projetsem.core.supabase.publicUrl
import isimm.ing1x.projetsem.feature.cart.domain.CartCalculator
import isimm.ing1x.projetsem.feature.cart.domain.CartRepository
import isimm.ing1x.projetsem.feature.cart.domain.model.CartLine
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private data class CartShopDto(val name: String)

@Serializable
private data class CartFrameDto(
    val id: String,
    @SerialName("shop_id") val shopId: String,
    val brand: String,
    val model: String,
    val price: Double,
    val stock: Int,
    @SerialName("is_active") val isActive: Boolean,
    val shape: FrameShape,
    @SerialName("thumbnail_path") val thumbnailPath: String? = null,
    val shops: CartShopDto? = null,
)

@Serializable
private data class CartRowDto(
    @SerialName("frame_id") val frameId: String,
    val quantity: Int,
    /** null si la monture n'est plus visible (retirée du catalogue). */
    val frames: CartFrameDto? = null,
)

@Serializable
private data class QuantityDto(val quantity: Int)

@Serializable
private data class StockDto(val stock: Int)

/** user_id : DEFAULT auth.uid() en base (et vérifié par la RLS). */
@Serializable
private data class CartUpsertDto(@SerialName("frame_id") val frameId: String, val quantity: Int)

class SupabaseCartRepository(private val supabase: SupabaseClient) : CartRepository {

    private val _itemCount = MutableStateFlow(0)
    override val itemCount: StateFlow<Int> = _itemCount.asStateFlow()

    override suspend fun lines(): List<CartLine> {
        val rows = supabase.from(TABLE)
            .select(
                Columns.raw(
                    "frame_id, quantity, frames(id, shop_id, brand, model, price, stock, is_active, shape, thumbnail_path, shops(name))"
                )
            ) { order("added_at", Order.ASCENDING) }
            .decodeList<CartRowDto>()
        _itemCount.value = rows.sumOf { it.quantity }
        return rows.map { row ->
            val f = row.frames
            if (f == null) {
                // Monture retirée du catalogue : ligne signalée, à supprimer par le client.
                CartLine(row.frameId, "", "Article retiré", "Article", "plus disponible", 0.0, row.quantity, 0, false, FrameShape.WAYFARER, null)
            } else {
                CartLine(
                    frameId = f.id,
                    shopId = f.shopId,
                    shopName = f.shops?.name ?: "Boutique",
                    brand = f.brand,
                    model = f.model,
                    unitPrice = f.price,
                    quantity = row.quantity,
                    stock = f.stock,
                    isActive = f.isActive,
                    shape = f.shape,
                    thumbnailUrl = supabase.publicUrl(StorageBuckets.FRAME_PHOTOS, f.thumbnailPath),
                )
            }
        }
    }

    override suspend fun add(frameId: String) {
        val current = supabase.from(TABLE)
            .select(Columns.list("quantity")) { filter { eq("frame_id", frameId) } }
            .decodeSingleOrNull<QuantityDto>()?.quantity
        val stock = supabase.from("frames")
            .select(Columns.list("stock")) { filter { eq("id", frameId) } }
            .decodeSingle<StockDto>().stock
        if (stock == 0) error("Rupture de stock")
        upsert(frameId, CartCalculator.quantityAfterAdd(current, stock))
        refreshCount()
    }

    override suspend fun setQuantity(frameId: String, quantity: Int) {
        upsert(frameId, quantity.coerceIn(1, CartCalculator.MAX_QUANTITY))
        refreshCount()
    }

    override suspend fun remove(frameId: String) {
        supabase.from(TABLE).delete { filter { eq("frame_id", frameId) } }
        refreshCount()
    }

    override suspend fun refreshCount() {
        _itemCount.value = supabase.from(TABLE)
            .select(Columns.list("quantity"))
            .decodeList<QuantityDto>()
            .sumOf { it.quantity }
    }

    override fun clear() {
        _itemCount.value = 0
    }

    private suspend fun upsert(frameId: String, quantity: Int) {
        supabase.from(TABLE).upsert(CartUpsertDto(frameId, quantity)) {
            onConflict = "user_id,frame_id"
        }
    }

    private companion object {
        const val TABLE = "cart_items"
    }
}
