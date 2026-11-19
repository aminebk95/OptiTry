package isimm.ing1x.projetsem.feature.faceshape.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceProfile
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceProfileRepository
import isimm.ing1x.projetsem.feature.faceshape.domain.model.ModelFaceShape
import isimm.ing1x.projetsem.feature.faceshape.domain.model.apiValue
import isimm.ing1x.projetsem.feature.faceshape.domain.model.FaceShape
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
private data class FaceShapeDto(val shape: FaceShape)

@Serializable
private data class FaceProfileDto(
    val shape: FaceShape,
    val confidence: Double,
    /** Clés = valeurs de l'enum face_shape (« coeur », « ronde »…). */
    val probabilities: Map<String, Double>? = null,
)

/** weight = score brut des règles (-2 à 2). */
@Serializable
private data class MatchDto(@SerialName("frame_shape") val frameShape: FrameShape, val weight: Double)

/** Résultat du modèle : ni photo ni mesure, seulement forme, confiance et probabilités. */
@Serializable
private data class ModelResultUpsertDto(
    val shape: FaceShape,
    val confidence: Double,
    val probabilities: Map<String, Double>,
    val measures: JsonObject,
    @SerialName("created_at") val createdAt: String,
)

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

    override suspend fun myFaceProfile(userId: String): FaceProfile? {
        val dto = try {
            supabase.from(TABLE)
                .select(Columns.list("shape", "confidence", "probabilities")) { filter { eq("user_id", userId) } }
                .decodeSingleOrNull<FaceProfileDto>()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // Base pas encore migrée (colonne probabilities absente) : profil sans probabilités.
            supabase.from(TABLE)
                .select(Columns.list("shape", "confidence")) { filter { eq("user_id", userId) } }
                .decodeSingleOrNull<FaceProfileDto>()
        }
        return dto?.let { dto ->
                FaceProfile(
                    shape = dto.shape,
                    confidence = dto.confidence,
                    // « coeur » -> « Heart » (classes du modèle)
                    probabilities = dto.probabilities?.mapNotNull { (k, v) ->
                        ModelFaceShape.entries.firstOrNull { it.faceShape.apiValue == k }?.let { it.key to v }
                    }?.toMap()?.takeIf { it.isNotEmpty() },
                )
            }
    }

    override suspend fun suitableFrameShapes(face: FaceShape): Set<FrameShape> =
        matches(face).filter { it.weight >= 1.0 }.map { it.frameShape }.toSet()

    override suspend fun idealFrameShapes(face: FaceShape): Set<FrameShape> =
        matches(face).filter { it.weight >= 1.5 }.map { it.frameShape }.toSet()

    override suspend fun saveModelResult(shape: FaceShape, confidence: Double, probabilities: Map<String, Double>) {
        try {
            upsertModelResult(shape, confidence, probabilities)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // Base pas encore migrée (colonne probabilities absente) : on mémorise
            // au moins la forme et la confiance (sans les probabilités).
            save(shape, confidence, JsonObject(emptyMap()))
        }
    }

    private suspend fun upsertModelResult(shape: FaceShape, confidence: Double, probabilities: Map<String, Double>) {
        supabase.from(TABLE).upsert(
            ModelResultUpsertDto(
                shape = shape,
                confidence = confidence.coerceIn(0.0, 1.0),
                probabilities = probabilities.mapNotNull { (k, v) ->
                    ModelFaceShape.fromKey(k)?.let { it.faceShape.apiValue to v }
                }.toMap(),
                // Plus de mesures : l'ancienne analyse en envoyait, pas le modèle.
                measures = JsonObject(emptyMap()),
                createdAt = java.time.OffsetDateTime.now().toString(),
            )
        ) { onConflict = "user_id" }
    }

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
                filter { eq("face_shape", face.apiValue) }
            }
            .decodeList<MatchDto>()

    private companion object {
        const val TABLE = "face_profiles"
    }
}
