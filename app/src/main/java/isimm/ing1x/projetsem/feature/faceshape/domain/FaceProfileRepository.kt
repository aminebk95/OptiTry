package isimm.ing1x.projetsem.feature.faceshape.domain

import isimm.ing1x.projetsem.feature.faceshape.domain.model.FaceShape
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import kotlinx.serialization.json.JsonObject

/** Forme du visage du client (table face_profiles, RLS : uniquement la sienne). */
interface FaceProfileRepository {
    suspend fun myFaceShape(userId: String): FaceShape?

    /** Formes de monture adaptées (table face_frame_match, poids ≥ 0,5). */
    suspend fun suitableFrameShapes(face: FaceShape): Set<FrameShape>

    /** Formes idéales seulement (poids = 1), mises en avant dans le résultat. */
    suspend fun idealFrameShapes(face: FaceShape): Set<FrameShape>

    /**
     * Enregistre le résultat d'une analyse (remplace le précédent : un seul
     * profil par client). [measures] : mesures envoyées par le module web.
     */
    suspend fun save(shape: FaceShape, confidence: Double, measures: JsonObject)
}
