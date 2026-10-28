package isimm.ing1x.projetsem.feature.reviews.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import isimm.ing1x.projetsem.feature.catalog.data.CARD_COLUMNS
import isimm.ing1x.projetsem.feature.catalog.data.FrameCardDto
import isimm.ing1x.projetsem.feature.catalog.data.toCard
import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameCard
import isimm.ing1x.projetsem.feature.reviews.domain.ReviewRepository
import isimm.ing1x.projetsem.feature.reviews.domain.model.Review
import isimm.ing1x.projetsem.feature.reviews.domain.model.ShopReview
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
private data class ReviewFrameDto(val brand: String, val model: String)

@Serializable
private data class ReviewRowDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("frame_id") val frameId: String,
    val rating: Int,
    val comment: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String? = null,
    val frames: ReviewFrameDto? = null,
)

/** user_id : DEFAULT auth.uid() côté base ; la RLS vérifie aussi l'achat livré. */
@Serializable
private data class ReviewInsertDto(
    @SerialName("frame_id") val frameId: String,
    val rating: Int,
    val comment: String?,
)

/** Seules ces colonnes sont modifiables (GRANT update (rating, comment)). */
@Serializable
private data class ReviewUpdateDto(val rating: Int, val comment: String?)

@Serializable
private data class ToReviewDto(@SerialName("frame_id") val frameId: String)

@Serializable
private data class PublicProfileDto(val id: String, @SerialName("full_name") val fullName: String = "")

class SupabaseReviewRepository(private val supabase: SupabaseClient) : ReviewRepository {

    override suspend fun canReview(frameId: String): Boolean {
        val result = supabase.postgrest.rpc("can_review", buildJsonObject { put("p_frame_id", frameId) })
        // Une fonction SQL booléenne renvoie le corps JSON brut « true » ou « false ».
        return result.data.trim() == "true"
    }

    override suspend fun myReview(userId: String, frameId: String): Review? =
        supabase.from(TABLE)
            .select {
                filter {
                    eq("user_id", userId)
                    eq("frame_id", frameId)
                }
            }
            .decodeSingleOrNull<ReviewRowDto>()
            ?.toDomain("Vous")

    override suspend fun save(existing: Review?, frameId: String, rating: Int, comment: String?) {
        if (existing == null) {
            supabase.from(TABLE).insert(ReviewInsertDto(frameId, rating, comment))
        } else {
            supabase.from(TABLE).update(ReviewUpdateDto(rating, comment)) { filter { eq("id", existing.id) } }
        }
    }

    override suspend fun delete(reviewId: String) {
        supabase.from(TABLE).delete { filter { eq("id", reviewId) } }
    }

    override suspend fun framesToReview(): List<FrameCard> {
        val ids = supabase.postgrest.rpc("frames_to_review").decodeList<ToReviewDto>().map { it.frameId }
        if (ids.isEmpty()) return emptyList()
        return supabase.from("frames")
            .select(Columns.raw(CARD_COLUMNS)) { filter { isIn("id", ids) } }
            .decodeList<FrameCardDto>()
            .map { it.toCard(supabase) }
    }

    override suspend fun shopReviews(shopId: String): List<ShopReview> {
        // Jointure interne : seuls les avis portant sur une monture de CETTE boutique.
        val rows = supabase.from(TABLE)
            .select(Columns.raw("*, frames!inner(brand, model, shop_id)")) {
                filter { eq("frames.shop_id", shopId) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<ReviewRowDto>()
        if (rows.isEmpty()) return emptyList()
        val names = supabase.from("public_profiles")
            .select { filter { isIn("id", rows.map { it.userId }.distinct()) } }
            .decodeList<PublicProfileDto>()
            .associate { it.id to it.fullName }
        return rows.map { row ->
            ShopReview(
                review = row.toDomain(names[row.userId]?.takeIf(String::isNotBlank) ?: "Client OptiTry"),
                frameName = row.frames?.let { "${it.brand} ${it.model}" } ?: "Article",
            )
        }
    }

    private fun ReviewRowDto.toDomain(author: String) = Review(
        id = id,
        userId = userId,
        frameId = frameId,
        authorName = author,
        rating = rating,
        comment = comment,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private companion object {
        const val TABLE = "reviews"
    }
}
