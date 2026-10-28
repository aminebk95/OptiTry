package isimm.ing1x.projetsem.feature.catalog.data

import io.github.jan.supabase.SupabaseClient
import isimm.ing1x.projetsem.core.supabase.StorageBuckets
import isimm.ing1x.projetsem.core.supabase.publicUrl
import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameCard
import isimm.ing1x.projetsem.feature.catalog.domain.model.RecommendedFrame
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Colonnes d'une vignette, avec le nom de la boutique (jointure PostgREST). */
internal const val CARD_COLUMNS =
    "id, shop_id, brand, model, price, shape, thumbnail_path, rating_avg, rating_count, stock, " +
        "model_path, library_model_id, created_at, shops(name, city)"

@Serializable
internal data class ShopRefDto(val name: String, val city: String)

@Serializable
internal data class FrameCardDto(
    val id: String,
    @SerialName("shop_id") val shopId: String,
    val brand: String,
    val model: String,
    val price: Double,
    val shape: FrameShape,
    @SerialName("thumbnail_path") val thumbnailPath: String? = null,
    @SerialName("rating_avg") val ratingAvg: Double = 0.0,
    @SerialName("rating_count") val ratingCount: Int = 0,
    val stock: Int? = null,
    @SerialName("model_path") val modelPath: String? = null,
    @SerialName("library_model_id") val libraryModelId: String? = null,
    val shops: ShopRefDto? = null,
)

/** Ligne renvoyée par les RPC recommend_frames / similar_frames. */
@Serializable
internal data class RecommendationDto(
    val id: String,
    @SerialName("shop_id") val shopId: String,
    val brand: String,
    val model: String,
    val price: Double,
    val shape: FrameShape,
    @SerialName("thumbnail_path") val thumbnailPath: String? = null,
    @SerialName("rating_avg") val ratingAvg: Double = 0.0,
    @SerialName("rating_count") val ratingCount: Int = 0,
    val score: Double = 0.0,
    val reasons: List<String> = emptyList(),
)

internal fun FrameCardDto.toCard(supabase: SupabaseClient) = FrameCard(
    id = id,
    shopId = shopId,
    brand = brand,
    model = model,
    price = price,
    shape = shape,
    thumbnailUrl = supabase.publicUrl(StorageBuckets.FRAME_PHOTOS, thumbnailPath),
    ratingAvg = ratingAvg,
    ratingCount = ratingCount,
    stock = stock,
    shopName = shops?.name,
    shopCity = shops?.city,
    has3dModel = modelPath != null || libraryModelId != null,
)

internal fun RecommendationDto.toRecommended(supabase: SupabaseClient) = RecommendedFrame(
    card = FrameCard(
        id = id,
        shopId = shopId,
        brand = brand,
        model = model,
        price = price,
        shape = shape,
        thumbnailUrl = supabase.publicUrl(StorageBuckets.FRAME_PHOTOS, thumbnailPath),
        ratingAvg = ratingAvg,
        ratingCount = ratingCount,
    ),
    score = score,
    reasons = reasons,
)
