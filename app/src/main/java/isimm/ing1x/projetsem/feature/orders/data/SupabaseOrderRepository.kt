package isimm.ing1x.projetsem.feature.orders.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order as SortOrder
import isimm.ing1x.projetsem.core.supabase.StorageBuckets
import isimm.ing1x.projetsem.core.supabase.publicUrl
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import isimm.ing1x.projetsem.feature.orders.domain.OrderRepository
import isimm.ing1x.projetsem.feature.orders.domain.model.DeliveryMode
import isimm.ing1x.projetsem.feature.orders.domain.model.Order
import isimm.ing1x.projetsem.feature.orders.domain.model.OrderItem
import isimm.ing1x.projetsem.feature.orders.domain.model.OrderStatus
import isimm.ing1x.projetsem.feature.orders.domain.model.PaymentMethod
import isimm.ing1x.projetsem.feature.orders.domain.model.PaymentStatus
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.add

/**
 * Une commande avec, en une requête : boutique, client (nom/téléphone,
 * visible par l'opticien grâce à sa politique RLS) et articles.
 */
private const val ORDER_COLUMNS =
    "*, shops(name, phone, address, lat, lng), profiles(full_name, phone), " +
        "order_items(frame_id, quantity, unit_price, frames(brand, model, shape, thumbnail_path))"

@Serializable
private data class OrderShopDto(
    val name: String,
    val phone: String? = null,
    val address: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
)

@Serializable
private data class OrderClientDto(
    @SerialName("full_name") val fullName: String = "",
    val phone: String? = null,
)

@Serializable
private data class OrderFrameDto(
    val brand: String,
    val model: String,
    val shape: FrameShape,
    @SerialName("thumbnail_path") val thumbnailPath: String? = null,
)

@Serializable
private data class OrderItemDto(
    @SerialName("frame_id") val frameId: String,
    val quantity: Int,
    @SerialName("unit_price") val unitPrice: Double,
    val frames: OrderFrameDto? = null,
)

@Serializable
private data class OrderDto(
    val id: String,
    @SerialName("client_id") val clientId: String,
    @SerialName("shop_id") val shopId: String,
    val status: OrderStatus,
    @SerialName("delivery_mode") val deliveryMode: DeliveryMode,
    @SerialName("delivery_address") val deliveryAddress: String? = null,
    @SerialName("payment_method") val paymentMethod: PaymentMethod,
    @SerialName("payment_status") val paymentStatus: PaymentStatus,
    val total: Double,
    @SerialName("created_at") val createdAt: String,
    @SerialName("confirmed_at") val confirmedAt: String? = null,
    @SerialName("ready_at") val readyAt: String? = null,
    @SerialName("shipped_at") val shippedAt: String? = null,
    @SerialName("delivered_at") val deliveredAt: String? = null,
    @SerialName("cancelled_at") val cancelledAt: String? = null,
    val shops: OrderShopDto? = null,
    val profiles: OrderClientDto? = null,
    @SerialName("order_items") val items: List<OrderItemDto> = emptyList(),
)

@Serializable
private data class OrderIdDto(val id: String)

class SupabaseOrderRepository(private val supabase: SupabaseClient) : OrderRepository {

    override suspend fun placeOrder(mode: DeliveryMode, address: String?, payment: PaymentMethod): List<Order> {
        val created = supabase.postgrest
            .rpc("place_order", buildJsonObject {
                put("p_delivery_mode", mode.name)
                if (address != null) put("p_delivery_address", address) else put("p_delivery_address", JsonNull)
                put("p_payment_method", payment.name)
            })
            .decodeList<OrderIdDto>()
        if (created.isEmpty()) return emptyList()
        return supabase.from(TABLE)
            .select(Columns.raw(ORDER_COLUMNS)) { filter { isIn("id", created.map { it.id }) } }
            .decodeList<OrderDto>()
            .map { it.toDomain() }
            .sortedBy { it.shopName }
    }

    override suspend fun myOrders(): List<Order> = list { /* RLS : uniquement les siennes */ }

    override suspend fun shopOrders(shopId: String): List<Order> = list { eq("shop_id", shopId) }

    override suspend fun order(orderId: String): Order =
        supabase.from(TABLE)
            .select(Columns.raw(ORDER_COLUMNS)) { filter { eq("id", orderId) } }
            .decodeSingle<OrderDto>()
            .toDomain()

    override suspend fun updateStatus(orderId: String, status: OrderStatus): Order {
        supabase.postgrest.rpc("update_order_status", buildJsonObject {
            put("p_order_id", orderId)
            put("p_status", status.name)
        })
        return order(orderId)
    }

    override suspend fun cancelMyOrder(orderId: String): Order {
        supabase.postgrest.rpc("cancel_my_order", buildJsonObject { put("p_order_id", orderId) })
        return order(orderId)
    }

    override suspend fun recordSimulatedCardPayment(orderIds: List<String>, success: Boolean) {
        supabase.postgrest.rpc("simulate_card_payment", buildJsonObject {
            putJsonArray("p_order_ids") { orderIds.forEach { add(it) } }
            put("p_success", success)
        })
    }

    private suspend fun list(
        extraFilter: io.github.jan.supabase.postgrest.query.filter.PostgrestFilterBuilder.() -> Unit,
    ): List<Order> =
        supabase.from(TABLE)
            .select(Columns.raw(ORDER_COLUMNS)) {
                filter { extraFilter() }
                order("created_at", SortOrder.DESCENDING)
            }
            .decodeList<OrderDto>()
            .map { it.toDomain() }

    private fun OrderDto.toDomain() = Order(
        id = id,
        clientId = clientId,
        shopId = shopId,
        shopName = shops?.name ?: "Boutique",
        shopPhone = shops?.phone,
        shopAddress = shops?.address,
        shopLat = shops?.lat,
        shopLng = shops?.lng,
        clientName = profiles?.fullName?.takeIf { it.isNotBlank() },
        clientPhone = profiles?.phone,
        status = status,
        deliveryMode = deliveryMode,
        deliveryAddress = deliveryAddress,
        paymentMethod = paymentMethod,
        paymentStatus = paymentStatus,
        total = total,
        createdAt = createdAt,
        confirmedAt = confirmedAt,
        readyAt = readyAt,
        shippedAt = shippedAt,
        deliveredAt = deliveredAt,
        cancelledAt = cancelledAt,
        items = items.map { item ->
            OrderItem(
                frameId = item.frameId,
                brand = item.frames?.brand ?: "Article",
                model = item.frames?.model ?: "",
                shape = item.frames?.shape ?: FrameShape.WAYFARER,
                thumbnailUrl = supabase.publicUrl(StorageBuckets.FRAME_PHOTOS, item.frames?.thumbnailPath),
                quantity = item.quantity,
                unitPrice = item.unitPrice,
            )
        },
    )

    private companion object {
        const val TABLE = "orders"
    }
}
