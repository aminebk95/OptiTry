package isimm.ing1x.projetsem.feature.faceshape.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Règles « forme du visage -> forme de monture » (ml/face_shape_rules.json,
 * exporté par ml/optitry_recommender.py). Scores de -2 (à éviter) à 2 (idéal).
 */
@Serializable
data class FaceShapeRules(
    /** Classes du modèle, dans l'ordre de labels.txt (Heart, Oblong…). */
    @SerialName("face_shapes") val faceShapes: List<String>,
    /** Clés des formes de monture (rectangle, cat_eye…), dans l'ordre de référence. */
    @SerialName("frame_shapes") val frameShapes: List<String>,
    val rules: Map<String, FaceShapeRule>,
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): FaceShapeRules = json.decodeFromString(serializer(), text)
    }
}

@Serializable
data class FaceShapeRule(
    /** Nom français (« Rond », « Cœur »…). */
    val fr: String,
    val description: String,
    val goal: String,
    /** Score par clé de forme de monture ; absent = 0. */
    val scores: Map<String, Double>,
    val tips: List<String>,
)

/**
 * Classe de sortie du modèle (ordre de labels.txt) et sa correspondance avec
 * l'enum Postgres face_shape (Oblong = « rectangulaire », visage long).
 */
enum class ModelFaceShape(val key: String, val faceShape: FaceShape, val adjective: String) {
    HEART("Heart", FaceShape.COEUR, "en cœur"),
    OBLONG("Oblong", FaceShape.RECTANGULAIRE, "allongée"),
    OVAL("Oval", FaceShape.OVALE, "ovale"),
    ROUND("Round", FaceShape.RONDE, "ronde"),
    SQUARE("Square", FaceShape.CARREE, "carrée");

    companion object {
        fun fromKey(key: String): ModelFaceShape? = entries.firstOrNull { it.key == key }

        /** Classe du modèle d'une forme enregistrée (null pour « diamant », que le modèle ne prédit pas). */
        fun of(shape: FaceShape): ModelFaceShape? = entries.firstOrNull { it.faceShape == shape }
    }
}
