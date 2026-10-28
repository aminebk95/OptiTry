package isimm.ing1x.projetsem.feature.faceshape.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceProfileRepository
import isimm.ing1x.projetsem.feature.faceshape.domain.model.FaceShape
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private data class FaceShapeDto(val shape: FaceShape)

@Serializable
private data class MatchDto(@SerialName("frame_shape") val frameShape: FrameShape, val weight: Double)

class SupabaseFaceProfileRepository(private val supabase: SupabaseClient) : FaceProfileRepository {

    override suspend fun myFaceShape(userId: String): FaceShape? =
        supabase.from("face_profiles")
            .select(Columns.list("shape")) { filter { eq("user_id", userId) } }
            .decodeSingleOrNull<FaceShapeDto>()
            ?.shape

    override suspend fun suitableFrameShapes(face: FaceShape): Set<FrameShape> =
        supabase.from("face_frame_match")
            .select(Columns.list("frame_shape", "weight")) {
                filter { eq("face_shape", face.name.lowercase()) }
            }
            .decodeList<MatchDto>()
            .filter { it.weight >= 0.5 }
            .map { it.frameShape }
            .toSet()
}
