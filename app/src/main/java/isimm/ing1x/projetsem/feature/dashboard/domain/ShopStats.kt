package isimm.ing1x.projetsem.feature.dashboard.domain

/** Article du classement « plus vus » / « plus vendus ». */
data class RankedFrame(
    val frameId: String,
    val name: String,
    val value: Int,
)

/** Indicateurs d'une boutique (RPC shop_dashboard, calculés côté serveur sous RLS). */
data class ShopStats(
    val ordersPending: Int,
    val ordersInProgress: Int,
    /** Articles vendus (commandes LIVRÉES). */
    val itemsSold: Int,
    /** Chiffre d'affaires en DT (commandes LIVRÉES). */
    val revenue: Double,
    val ratingAvg: Double,
    val reviewsCount: Int,
    val topViewed: List<RankedFrame>,
    val topSold: List<RankedFrame>,
)

interface DashboardRepository {
    suspend fun myShopStats(): ShopStats
}
