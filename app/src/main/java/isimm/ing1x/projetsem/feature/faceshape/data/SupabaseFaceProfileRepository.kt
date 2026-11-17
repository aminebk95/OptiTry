package isimm.ing1x.projetsem.feature.faceshape.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceProfileRepository
import isimm.ing1x.projetsem.feature.faceshape.domain.model.FaceShape
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
private data class FaceShapeDto(val shape: FaceShape)

@Serializable
private data class MatchDto(@SerialName("frame_shape") val frameShape: FrameShape, val weight: Double)

/**
 * user_id : DEFAULT auth.uid() en base. created_at est renvoyé explicitement
 * pour dater la nouvelle analyse (un upsert ne réapplique pas le DEFAULT).
 */
@Serializable
private data class FaceProfileUpsertDto(
    val shape: FaceShape,
    val confidence: Double,
    val measures: JsonObject,
    @SerialName("created_at") val createdAt: String,
)

class SupabaseFaceProfileRepository(private val supabase: SupabaseClient) : FaceProfileRepository {

    override suspend fun myFaceShape(userId: String): FaceShape? =
        supabase.from(TABLE)
            .select(Columns.list("shape")) { filter { eq("user_id", userId) } }
            .decodeSingleOrNull<FaceShapeDto>()
            ?.shape

    override suspend fun suitableFrameShapes(face: FaceShape): Set<FrameShape> =
        matches(face).filter { it.weight >= 0.5 }.map { it.frameShape }.toSet()

    override suspend fun idealFrameShapes(face: FaceShape): Set<FrameShape> =
        matches(face).filter { it.weight >= 1.0 }.map { it.frameShape }.toSet()

    override suspend fun save(shape: FaceShape, confidence: Double, measures: JsonObject) {
        supabase.from(TABLE).upsert(
            FaceProfileUpsertDto(
                shape = shape,
                confidence = confidence.coerceIn(0.0, 1.0),
                measures = measures,
                createdAt = java.time.OffsetDateTime.now().toString(),
            )
        ) { onConflict = "user_id" }
    }

    private suspend fun matches(face: FaceShape): List<MatchDto> =
        supabase.from("face_frame_match")
            .select(Columns.list("frame_shape", "weight")) {
                filter { eq("face_shape", face.name.lowercase()) }
            }
            .decodeList<MatchDto>()

    private companion object {
        const val TABLE = "face_profiles"
    }
}
