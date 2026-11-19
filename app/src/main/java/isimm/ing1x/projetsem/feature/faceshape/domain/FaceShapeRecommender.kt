package isimm.ing1x.projetsem.feature.faceshape.domain

import isimm.ing1x.projetsem.feature.faceshape.domain.model.FaceShapeRules
import isimm.ing1x.projetsem.feature.faceshape.domain.model.ModelFaceShape
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import kotlin.math.round
import kotlin.math.roundToInt

/** Étiquette d'adéquation d'une monture (seuils de optitry_recommender.py). */
enum class MatchLabel(val label: String) {
    IDEAL("Idéal"),
    RECOMMENDED("Recommandé"),
    POSSIBLE("Possible"),
    DISCOURAGED("Déconseillé");

    companion object {
        fun of(score: Double): MatchLabel = when {
            score >= 1.5 -> IDEAL
            score >= 1.0 -> RECOMMENDED
            score >= 0.0 -> POSSIBLE
            else -> DISCOURAGED
        }
    }
}

/** Résultat expliqué d'une analyse (équivalent du dict de recommend_from_probs). */
data class FaceShapeAnalysis(
    val mainShape: ModelFaceShape,
    /** Probabilité de la forme principale (0..1). */
    val confidence: Double,
    /** Deuxième forme, seulement si le visage est « mixte ». */
    val secondaryShape: ModelFaceShape?,
    val isMixed: Boolean,
    val summary: String,
    val description: String,
    val goal: String,
    val tips: List<String>,
    /** Formes conseillées (score ≥ 1, sinon les 3 meilleures), meilleure d'abord. */
    val recommendedShapes: List<FrameShape>,
    /** Formes à éviter (score ≤ -0,75), meilleure d'abord. */
    val avoidShapes: List<FrameShape>,
    /** Score par forme de monture (arrondi à 3 décimales, comme le script Python). */
    val frameScores: Map<FrameShape, Double>,
)

/** Monture notée pour un visage. */
data class RankedItem<T>(val item: T, val score: Double, val label: MatchLabel)

/**
 * Moteur de recommandation, portage fidèle de ml/optitry_recommender.py.
 *
 * Règle du contraste des opticiens : la monture compense la forme du visage.
 * Les règles des 5 classes sont combinées, pondérées par les probabilités du
 * modèle, car un visage est souvent « entre deux » formes.
 *
 * [probabilities] : clés = classes du modèle (« Heart », « Round »…).
 */
class FaceShapeRecommender(private val rules: FaceShapeRules) {

    /**
     * frame_scores[f] = Σ_forme (p[forme] / Σ p) × score[forme][f] (absent = 0),
     * arrondi à 3 décimales. Ordre des clés = frame_shapes du JSON.
     */
    fun frameScores(probabilities: Map<String, Double>): Map<String, Double> {
        val total = rules.faceShapes.sumOf { probabilities[it] ?: 0.0 }.takeIf { it != 0.0 } ?: 1.0
        return rules.frameShapes.associateWith { frame ->
            val raw = rules.faceShapes.sumOf { face ->
                (probabilities[face] ?: 0.0) / total * (rules.rules[face]?.scores?.get(frame) ?: 0.0)
            }
            round3(raw)
        }
    }

    fun analyze(probabilities: Map<String, Double>): FaceShapeAnalysis {
        // Tri stable par probabilité décroissante (ordre des classes en cas d'égalité).
        val ranked = rules.faceShapes.map { it to (probabilities[it] ?: 0.0) }.sortedByDescending { it.second }
        val (mainKey, p1) = ranked[0]
        val (secondKey, p2) = ranked[1]
        val mixed = p1 < MIN_CONFIDENCE || (p1 - p2) < MIN_GAP

        val scores = frameScores(probabilities)
        val ordered = scores.entries.sortedByDescending { it.value }
        val recommended = ordered.filter { it.value >= 1.0 }.map { it.key }
            .ifEmpty { ordered.take(3).map { it.key } }
        val avoid = ordered.filter { it.value <= -0.75 }.map { it.key }

        val main = requireNotNull(ModelFaceShape.fromKey(mainKey)) { "Classe inconnue : $mainKey" }
        val second = requireNotNull(ModelFaceShape.fromKey(secondKey)) { "Classe inconnue : $secondKey" }
        val mainRule = rule(mainKey)
        val summary = if (mixed) {
            "Votre visage est entre ${mainRule.fr.lowercase()} (${percent(p1)}) et " +
                "${rule(secondKey).fr.lowercase()} (${percent(p2)})."
        } else {
            "Votre visage est de forme ${main.adjective} (${percent(p1)})."
        }

        return FaceShapeAnalysis(
            mainShape = main,
            confidence = round3(p1),
            secondaryShape = if (mixed) second else null,
            isMixed = mixed,
            summary = summary,
            description = mainRule.description,
            goal = mainRule.goal,
            tips = mainRule.tips,
            recommendedShapes = recommended.mapNotNull(FrameShape::fromRuleKey),
            avoidShapes = avoid.mapNotNull(FrameShape::fromRuleKey),
            frameScores = scores.entries.mapNotNull { (k, v) -> FrameShape.fromRuleKey(k)?.let { it to v } }.toMap(),
        )
    }

    /**
     * Montures triées par score décroissant (tri stable : l'ordre d'origine
     * départage les égalités, comme sorted() en Python). Celles dont la forme
     * n'a pas de règle sont ignorées ; les déconseillées (< 0) sont exclues
     * sauf si [includeDiscouraged].
     */
    fun <T> rank(
        items: List<T>,
        probabilities: Map<String, Double>,
        shapeOf: (T) -> FrameShape,
        includeDiscouraged: Boolean = false,
    ): List<RankedItem<T>> {
        val scores = frameScores(probabilities)
        return items
            .mapNotNull { item -> scores[shapeOf(item).ruleKey]?.let { RankedItem(item, it, MatchLabel.of(it)) } }
            .sortedByDescending { it.score }
            .filter { includeDiscouraged || it.score >= 0.0 }
    }

    /**
     * Tri « Recommandé pour vous » du catalogue : même calcul et même ordre
     * que [rank], sans masquer les déconseillées (elles passent en fin de
     * liste). Les formes sans règle sont gardées, en dernier.
     */
    fun <T> sortForCatalog(items: List<T>, probabilities: Map<String, Double>, shapeOf: (T) -> FrameShape): List<T> {
        val ranked = rank(items, probabilities, shapeOf, includeDiscouraged = true).map { it.item }
        return ranked + (items - ranked.toSet())
    }

    private fun rule(key: String) =requireNotNull(rules.rules[key]) { "Pas de règle pour $key" }

    companion object {
        /** Visage « mixte » si la forme principale est sous 45 %… */
        const val MIN_CONFIDENCE = 0.45
        /** … ou à moins de 15 points de la deuxième. */
        const val MIN_GAP = 0.15

        private fun round3(x: Double): Double = round(x * 1000.0) / 1000.0

        /** « 80% » (format Python {:.0%}). */
        private fun percent(p: Double): String = "${(p * 100).roundToInt()}%"
    }
}
