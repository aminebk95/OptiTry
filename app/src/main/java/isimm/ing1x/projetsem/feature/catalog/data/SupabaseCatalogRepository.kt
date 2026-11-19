package isimm.ing1x.projetsem.feature.catalog.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import isimm.ing1x.projetsem.feature.catalog.domain.CatalogRepository
import isimm.ing1x.projetsem.feature.catalog.domain.model.CatalogFilters
import isimm.ing1x.projetsem.feature.catalog.domain.model.FilterOptions
import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameCard
import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameDetail
import isimm.ing1x.projetsem.feature.catalog.domain.model.RecommendedFrame
import isimm.ing1x.projetsem.feature.catalog.domain.model.SortOption
import isimm.ing1x.projetsem.feature.frames.domain.FrameRepository
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import isimm.ing1x.projetsem.feature.frames.domain.model.apiValue
import isimm.ing1x.projetsem.feature.reviews.domain.model.Review
import isimm.ing1x.projetsem.feature.shop.domain.ShopRepository
import isimm.ing1x.projetsem.feature.shop.domain.model.Shop
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
private data class OptionRowDto(val brand: String, val color: String = "", val price: Double)

@Serializable
private data class ReviewDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("frame_id") val frameId: String,
    val rating: Int,
    val comment: String? = null,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
private data class PublicProfileDto(
    val id: String,
    @SerialName("full_name") val fullName: String = "",
)

class SupabaseCatalogRepository(
    private val supabase: SupabaseClient,
    private val frameRepository: FrameRepository,
    private val shopRepository: ShopRepository,
) : CatalogRepository {

    override suspend fun search(filters: CatalogFilters, faceShapes: Set<FrameShape>?, limit: Int): List<FrameCard> {
        val shapes = filters.effectiveShapes(faceShapes) ?: return emptyList()
        return supabase.from("frames")
            .select(Columns.raw(CARD_COLUMNS)) {
                filter {
                    eq("is_active", true)
                    val query = sanitize(filters.query)
                    if (query.isNotEmpty()) {
                        or {
                            ilike("brand", "%$query%")
                            ilike("model", "%$query%")
                        }
                    }
                    if (shapes.isNotEmpty()) isIn("shape", shapes.map { it.apiValue })
                    if (filters.genders.isNotEmpty()) isIn("gender", filters.genders.map { it.apiValue })
                    if (filters.brands.isNotEmpty()) isIn("brand", filters.brands.toList())
                    if (filters.colors.isNotEmpty()) isIn("color", filters.colors.toList())
                    filters.shopId?.let { eq("shop_id", it) }
                    filters.minPrice?.let { gte("price", it) }
                    filters.maxPrice?.let { lte("price", it) }
                }
                when (filters.sort) {
                    SortOption.NEWEST -> order("created_at", Order.DESCENDING)
                    SortOption.PRICE_ASC -> order("price", Order.ASCENDING)
                    SortOption.PRICE_DESC -> order("price", Order.DESCENDING)
                    SortOption.RATING -> {
                        order("rating_avg", Order.DESCENDING)
                        order("rating_count", Order.DESCENDING)
                    }
                    SortOption.POPULAR -> order("sales_count", Order.DESCENDING)
                    // Ordre final calculé dans l'application (CatalogViewModel) ;
                    // à score égal, les plus récentes d'abord.
                    SortOption.RECOMMENDED -> order("created_at", Order.DESCENDING)
                }
                limit(limit.toLong())
            }
            .decodeList<FrameCardDto>()
            .map { it.toCard(supabase) }
    }

    override suspend fun filterOptions(): FilterOptions = coroutineScope {
        val rows = async {
            supabase.from("frames")
                .select(Columns.list("brand", "color", "price")) { filter { eq("is_active", true) } }
                .decodeList<OptionRowDto>()
        }
        val shops = async { shopRepository.getShops() }
        val list = rows.await()
        FilterOptions(
            brands = list.map { it.brand }.distinct().sorted(),
            colors = list.map { it.color }.filter { it.isNotBlank() }.distinct().sorted(),
            shops = shops.await(),
            maxPrice = list.maxOfOrNull { it.price } ?: 0.0,
        )
    }

    override suspend fun recommendations(userId: String, limit: Int): List<RecommendedFrame> =
        supabase.postgrest
            .rpc("recommend_frames", buildJsonObject {
                put("p_user_id", userId)
                put("p_limit", limit)
            })
            .decodeList<RecommendationDto>()
            .map { it.toRecommended(supabase) }

    override suspend fun similar(frameId: String, limit: Int): List<RecommendedFrame> =
        supabase.postgrest
            .rpc("similar_frames", buildJsonObject {
                put("p_frame_id", frameId)
                put("p_limit", limit)
            })
            .decodeList<RecommendationDto>()
            .map { it.toRecommended(supabase) }

    override suspend fun shops(): List<Shop> = shopRepository.getShops()

    override suspend fun detail(frameId: String): FrameDetail = coroutineScope {
        val frame = frameRepository.getFrame(frameId)
        val shop = async { shopRepository.getShop(frame.shopId) }
        val reviews = async { reviewsOf(frameId) }
        FrameDetail(frame = frame, shop = shop.await(), reviews = reviews.await())
    }

    override suspend fun recordView(frameId: String) {
        supabase.postgrest.rpc("increment_frame_view", buildJsonObject { put("p_frame_id", frameId) })
    }

    /** Derniers avis, avec le nom des auteurs (vue public_profiles : nom seulement). */
    private suspend fun reviewsOf(frameId: String): List<Review> {
        val rows = supabase.from("reviews")
            .select {
                filter { eq("frame_id", frameId) }
                order("created_at", Order.DESCENDING)
                limit(20)
            }
            .decodeList<ReviewDto>()
        if (rows.isEmpty()) return emptyList()
        val names = supabase.from("public_profiles")
            .select { filter { isIn("id", rows.map { it.userId }.distinct()) } }
            .decodeList<PublicProfileDto>()
            .associate { it.id to it.fullName }
        return rows.map {
            Review(
                id = it.id,
                userId = it.userId,
                frameId = it.frameId,
                authorName = names[it.userId]?.takeIf(String::isNotBlank) ?: "Client OptiTry",
                rating = it.rating,
                comment = it.comment,
                createdAt = it.createdAt,
            )
        }
    }

    /** Caractères réservés de la syntaxe de filtre PostgREST (or=, ilike) retirés. */
    private fun sanitize(query: String): String =
        query.trim().replace(Regex("""[,()%_*:"\\]"""), " ").trim()
}
