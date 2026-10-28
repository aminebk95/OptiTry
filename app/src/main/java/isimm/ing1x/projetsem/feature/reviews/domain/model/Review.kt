package isimm.ing1x.projetsem.feature.reviews.domain.model

/** Avis d'un client sur un article (note 1 à 5 + commentaire facultatif). */
data class Review(
    val id: String,
    val userId: String,
    val frameId: String,
    val authorName: String,
    val rating: Int,
    val comment: String?,
    /** Date ISO-8601 (affichée au format court). */
    val createdAt: String,
    val updatedAt: String? = null,
) {
    /** Modifié après sa création (affiché « modifié »). */
    val isEdited: Boolean get() = updatedAt != null && updatedAt.take(19) != createdAt.take(19)
}

/** Avis vu par l'opticien : avec l'article concerné. */
data class ShopReview(
    val review: Review,
    val frameName: String,
)

/** Répartition des notes (5 étoiles -> n avis…) et moyenne, pour l'affichage. */
data class RatingBreakdown(
    val average: Double,
    val count: Int,
    /** index 0 = 1 étoile … index 4 = 5 étoiles */
    val countsByStar: List<Int>,
) {
    fun share(star: Int): Float = if (count == 0) 0f else countsByStar[star - 1].toFloat() / count

    companion object {
        fun of(ratings: List<Int>): RatingBreakdown {
            val counts = (1..5).map { star -> ratings.count { it == star } }
            return RatingBreakdown(
                average = if (ratings.isEmpty()) 0.0 else ratings.average(),
                count = ratings.size,
                countsByStar = counts,
            )
        }
    }
}
