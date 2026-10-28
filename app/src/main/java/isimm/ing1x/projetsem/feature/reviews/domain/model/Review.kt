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
)
