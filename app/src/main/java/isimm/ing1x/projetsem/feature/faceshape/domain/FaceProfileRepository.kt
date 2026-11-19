package isimm.ing1x.projetsem.feature.faceshape.domain

import isimm.ing1x.projetsem.feature.faceshape.domain.model.FaceShape
import isimm.ing1x.projetsem.feature.faceshape.domain.model.ModelFaceShape
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import kotlinx.serialization.json.JsonObject

/**
 * Profil enregistré. [probabilities] : les 5 probabilités du modèle (clés =
 * classes du modèle, « Heart »…) ; null pour une ancienne analyse heuristique.
 */
data class FaceProfile(
    val shape: FaceShape,
    val confidence: Double,
    val probabilities: Map<String, Double>?,
) {
    /**
     * Probabilités utilisables par le recommender : celles du modèle, sinon
     * 100 % sur la forme enregistrée (null si le modèle ne la connaît pas).
     */
    val effectiveProbabilities: Map<String, Double>?
        get() = probabilities ?: ModelFaceShape.of(shape)?.let { mapOf(it.key to 1.0) }
}

/** Forme du visage du client (table face_profiles, RLS : uniquement la sienne). */
interface FaceProfileRepository {
    suspend fun myFaceShape(userId: String): FaceShape?

    suspend fun myFaceProfile(userId: String): FaceProfile?

    /** Formes de monture conseillées (face_frame_match, score ≥ 1). */
    suspend fun suitableFrameShapes(face: FaceShape): Set<FrameShape>

    /** Formes idéales seulement (score ≥ 1,5), mises en avant dans le résultat. */
    suspend fun idealFrameShapes(face: FaceShape): Set<FrameShape>

    /**
     * Enregistre le résultat du modèle. Seuls la forme, la confiance et les
     * probabilités partent au serveur : jamais la photo.
     */
    suspend fun saveModelResult(shape: FaceShape, confidence: Double, probabilities: Map<String, Double>)

    /**
     * Enregistre le résultat de l'ancienne analyse heuristique (module web,
     * débranchée, gardée en repli). [measures] : mesures du module web.
     */
    suspend fun save(shape: FaceShape, confidence: Double, measures: JsonObject)
}
