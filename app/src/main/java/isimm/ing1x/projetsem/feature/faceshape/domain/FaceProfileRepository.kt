package isimm.ing1x.projetsem.feature.faceshape.domain

import isimm.ing1x.projetsem.feature.faceshape.domain.model.FaceShape
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape

/** Forme du visage enregistrée (analyse complète en Phase 7). */
interface FaceProfileRepository {
    suspend fun myFaceShape(userId: String): FaceShape?

    /** Formes de monture adaptées (table face_frame_match, poids ≥ 0,5). */
    suspend fun suitableFrameShapes(face: FaceShape): Set<FrameShape>
}
