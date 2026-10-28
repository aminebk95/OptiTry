package isimm.ing1x.projetsem.feature.faceshape.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Forme du visage (enum Postgres face_shape). */
@Serializable
enum class FaceShape(val label: String, val adjective: String) {
    @SerialName("ovale") OVALE("Ovale", "ovale"),
    @SerialName("ronde") RONDE("Ronde", "rond"),
    @SerialName("carree") CARREE("Carrée", "carré"),
    @SerialName("rectangulaire") RECTANGULAIRE("Longue", "long"),
    @SerialName("coeur") COEUR("Cœur", "en cœur"),
    @SerialName("diamant") DIAMANT("Diamant", "diamant"),
}
