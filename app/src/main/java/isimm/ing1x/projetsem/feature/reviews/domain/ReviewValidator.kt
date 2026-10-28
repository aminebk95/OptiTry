package isimm.ing1x.projetsem.feature.reviews.domain

/**
 * Règles de saisie d'un avis (logique pure, cf. ReviewValidatorTest),
 * identiques aux contraintes CHECK de la table reviews.
 */
object ReviewValidator {

    const val MAX_COMMENT = 1000

    /** Libellé de chaque note, affiché sous les étoiles. */
    fun ratingLabel(rating: Int): String = when (rating) {
        1 -> "Décevant"
        2 -> "Moyen"
        3 -> "Correct"
        4 -> "Très bien"
        5 -> "Excellent"
        else -> "Touchez une étoile"
    }

    fun ratingError(rating: Int): String? = if (rating !in 1..5) "Choisissez une note de 1 à 5 étoiles." else null

    fun commentError(comment: String): String? =
        if (comment.trim().length > MAX_COMMENT) "$MAX_COMMENT caractères maximum." else null

    /** Commentaire enregistré : espaces retirés, vide -> null. */
    fun normalizeComment(comment: String): String? = comment.trim().ifEmpty { null }
}
