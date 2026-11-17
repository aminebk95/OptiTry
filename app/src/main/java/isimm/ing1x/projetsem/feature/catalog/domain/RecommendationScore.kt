package isimm.ing1x.projetsem.feature.catalog.domain

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Formule du score de recommandation — implémentation de RÉFÉRENCE de la
 * fonction SQL recommend_frames (supabase/functions.sql), avec les mêmes
 * constantes. Elle sert à tester la formule (RecommendationScoreTest) et à
 * l'expliquer dans l'application ; le classement réel est calculé côté serveur.
 *
 *   score = (wF·forme + wP·préférences + wQ·qualité) / (wF + wP + wQ)
 *
 * Un critère sans données (pas de forme du visage, pas de favoris ni
 * d'achats) a un poids nul : les autres se partagent tout le score.
 */
object RecommendationScore {

    const val WEIGHT_FACE = 0.45
    const val WEIGHT_PREFERENCES = 0.30
    const val WEIGHT_QUALITY = 0.25

    /** C de la moyenne bayésienne : « nombre d'avis fictifs » à la moyenne globale. */
    const val BAYES_PRIOR_COUNT = 5.0

    /**
     * Note bayésienne = (C·m + n·moyenne) / (C + n), m = moyenne de tous les
     * avis. Un article avec un seul avis 5/5 reste proche de m : il ne passe
     * pas devant un 4,6/5 noté par 40 clients.
     */
    fun bayesianRating(average: Double, count: Int, globalMean: Double): Double =
        (BAYES_PRIOR_COUNT * globalMean + count * average) / (BAYES_PRIOR_COUNT + count)

    /** Qualité ∈ [0, 1] : 70 % note bayésienne (ramenée de [1, 5] à [0, 1]) + 30 % popularité. */
    fun quality(bayesianRating: Double, popularity: Double): Double =
        0.7 * (bayesianRating - 1) / 4 + 0.3 * popularity.coerceIn(0.0, 1.0)

    /** Proximité du prix avec le prix médian des articles aimés : 1 = identique, 0 = écart ≥ 100 %. */
    fun priceFit(price: Double, likedMedianPrice: Double?): Double {
        if (likedMedianPrice == null || likedMedianPrice <= 0) return 0.0
        return max(0.0, 1 - abs(price - likedMedianPrice) / likedMedianPrice)
    }

    /**
     * Préférences ∈ [0, 1] d'après les favoris et achats : marque (40 %),
     * couleur (30 %), prix (30 %). Une part de 50 % des articles aimés
     * suffit pour le maximum.
     */
    fun preferences(brandShare: Double, colorShare: Double, priceFit: Double): Double =
        0.4 * min(brandShare * 2, 1.0) + 0.3 * min(colorShare * 2, 1.0) + 0.3 * priceFit

    fun combine(face: Double, preferences: Double, quality: Double, hasFaceShape: Boolean, hasPreferences: Boolean): Double {
        val wFace = if (hasFaceShape) WEIGHT_FACE else 0.0
        val wPref = if (hasPreferences) WEIGHT_PREFERENCES else 0.0
        return (wFace * face + wPref * preferences + WEIGHT_QUALITY * quality) / (wFace + wPref + WEIGHT_QUALITY)
    }
}
