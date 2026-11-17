package isimm.ing1x.projetsem.feature.dashboard.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import isimm.ing1x.projetsem.feature.dashboard.domain.DashboardRepository
import isimm.ing1x.projetsem.feature.dashboard.domain.RankedFrame
import isimm.ing1x.projetsem.feature.dashboard.domain.ShopStats
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private data class RankedDto(
    val id: String,
    val brand: String,
    val model: String,
    @SerialName("view_count") val viewCount: Int? = null,
    @SerialName("sales_count") val salesCount: Int? = null,
)

/** Objet JSON renvoyé par la fonction SQL shop_dashboard(). */
@Serializable
private data class DashboardDto(
    @SerialName("orders_pending") val ordersPending: Int = 0,
    @SerialName("orders_in_progress") val ordersInProgress: Int = 0,
    @SerialName("items_sold") val itemsSold: Int = 0,
    val revenue: Double = 0.0,
    @SerialName("rating_avg") val ratingAvg: Double = 0.0,
    @SerialName("reviews_count") val reviewsCount: Int = 0,
    @SerialName("top_viewed") val topViewed: List<RankedDto> = emptyList(),
    @SerialName("top_sold") val topSold: List<RankedDto> = emptyList(),
)

class SupabaseDashboardRepository(private val supabase: SupabaseClient) : DashboardRepository {

    override suspend fun myShopStats(): ShopStats {
        val dto = supabase.postgrest.rpc("shop_dashboard").decodeAs<DashboardDto>()
        return ShopStats(
            ordersPending = dto.ordersPending,
            ordersInProgress = dto.ordersInProgress,
            itemsSold = dto.itemsSold,
            revenue = dto.revenue,
            ratingAvg = dto.ratingAvg,
            reviewsCount = dto.reviewsCount,
            topViewed = dto.topViewed.map { RankedFrame(it.id, "${it.brand} ${it.model}", it.viewCount ?: 0) },
            topSold = dto.topSold.map { RankedFrame(it.id, "${it.brand} ${it.model}", it.salesCount ?: 0) },
        )
    }
}
