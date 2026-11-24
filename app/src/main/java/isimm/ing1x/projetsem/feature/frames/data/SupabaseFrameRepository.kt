package isimm.ing1x.projetsem.feature.frames.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import isimm.ing1x.projetsem.core.supabase.StorageBuckets
import isimm.ing1x.projetsem.core.supabase.publicUrl
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.frames.domain.FrameRepository
import isimm.ing1x.projetsem.feature.frames.domain.model.Frame
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameGender
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameInput
import isimm.ing1x.projetsem.feature.frames.domain.model.FramePhoto
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private data class FramePhotoDto(
    val id: String,
    @SerialName("frame_id") val frameId: String,
    val path: String,
    val position: Int,
)

/** Ligne de la table frames (+ photos embarquées si demandées). */
@Serializable
private data class FrameDto(
    val id: String,
    @SerialName("shop_id") val shopId: String,
    val brand: String,
    val model: String,
    val description: String? = null,
    val price: Double,
    val stock: Int,
    val shape: FrameShape,
    val gender: FrameGender,
    val material: String = "",
    val color: String = "",
    @SerialName("color_hex") val colorHex: String? = null,
    @SerialName("lens_width_mm") val lensWidthMm: Int? = null,
    @SerialName("bridge_width_mm") val bridgeWidthMm: Int? = null,
    @SerialName("temple_length_mm") val templeLengthMm: Int? = null,
    @SerialName("model_path") val modelPath: String? = null,
    @SerialName("library_model_id") val libraryModelId: String? = null,
    @SerialName("thumbnail_path") val thumbnailPath: String? = null,
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("rating_avg") val ratingAvg: Double = 0.0,
    @SerialName("rating_count") val ratingCount: Int = 0,
    @SerialName("sales_count") val salesCount: Int = 0,
    @SerialName("view_count") val viewCount: Int = 0,
    @SerialName("frame_photos") val photos: List<FramePhotoDto> = emptyList(),
)

/**
 * Colonnes modifiables par l'opticien (cf. GRANT dans policies.sql) :
 * jamais les compteurs (notes, ventes, vues), calculés côté serveur.
 */
@Serializable
private data class FrameWriteDto(
    val brand: String,
    val model: String,
    val description: String?,
    val price: Double,
    val stock: Int,
    val shape: FrameShape,
    val gender: FrameGender,
    val material: String,
    val color: String,
    @SerialName("color_hex") val colorHex: String?,
    @SerialName("lens_width_mm") val lensWidthMm: Int?,
    @SerialName("bridge_width_mm") val bridgeWidthMm: Int?,
    @SerialName("temple_length_mm") val templeLengthMm: Int?,
    @SerialName("is_active") val isActive: Boolean,
)

@Serializable
private data class FrameInsertDto(
    @SerialName("shop_id") val shopId: String,
    val brand: String,
    val model: String,
    val description: String?,
    val price: Double,
    val stock: Int,
    val shape: FrameShape,
    val gender: FrameGender,
    val material: String,
    val color: String,
    @SerialName("color_hex") val colorHex: String?,
    @SerialName("lens_width_mm") val lensWidthMm: Int?,
    @SerialName("bridge_width_mm") val bridgeWidthMm: Int?,
    @SerialName("temple_length_mm") val templeLengthMm: Int?,
    @SerialName("is_active") val isActive: Boolean,
)

@Serializable
private data class PhotoInsertDto(
    @SerialName("frame_id") val frameId: String,
    val path: String,
    val position: Int,
)

@Serializable
private data class ThumbnailDto(@SerialName("thumbnail_path") val thumbnailPath: String?)

@Serializable
private data class ActiveDto(@SerialName("is_active") val isActive: Boolean)

/** Un seul modèle 3D à la fois (contrainte frames_one_model_ck). */
@Serializable
private data class LibraryModelDto(
    @SerialName("library_model_id") val libraryModelId: String?,
    @SerialName("model_path") val modelPath: String?,
)

class SupabaseFrameRepository(private val supabase: SupabaseClient) : FrameRepository {

    private val photosBucket get() = supabase.storage.from(StorageBuckets.FRAME_PHOTOS)

    override suspend fun getShopFrames(shopId: String): List<Frame> =
        supabase.from(FRAMES)
            .select {
                filter { eq("shop_id", shopId) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<FrameDto>()
            .map { it.toDomain() }

    override suspend fun getFrame(frameId: String): Frame =
        supabase.from(FRAMES)
            .select(Columns.raw("*, frame_photos(*)")) { filter { eq("id", frameId) } }
            .decodeSingle<FrameDto>()
            .toDomain()

    override suspend fun createFrame(shopId: String, input: FrameInput): Frame =
        supabase.from(FRAMES)
            .insert(input.toInsertDto(shopId)) { select() }
            .decodeSingle<FrameDto>()
            .toDomain()

    override suspend fun updateFrame(frameId: String, input: FrameInput): Frame {
        supabase.from(FRAMES).update(input.toWriteDto()) { filter { eq("id", frameId) } }
        return getFrame(frameId)
    }

    override suspend fun deleteFrame(frame: Frame) {
        val paths = supabase.from(PHOTOS)
            .select { filter { eq("frame_id", frame.id) } }
            .decodeList<FramePhotoDto>()
            .map { it.path }
        // D'abord la ligne (peut échouer si la monture a été vendue)…
        supabase.from(FRAMES).delete { filter { eq("id", frame.id) } }
        // …puis les fichiers (les lignes frame_photos sont supprimées en cascade).
        if (paths.isNotEmpty()) runCatchingCancellable { photosBucket.delete(paths) }
    }

    override suspend fun setActive(frameId: String, active: Boolean) {
        supabase.from(FRAMES).update(ActiveDto(active)) { filter { eq("id", frameId) } }
    }

    override suspend fun addPhoto(frame: Frame, jpeg: ByteArray): FramePhoto =
        uploadPhoto(frame, jpeg, "jpg", ContentType.Image.JPEG)

    override suspend fun addPngPhoto(frame: Frame, png: ByteArray): FramePhoto =
        uploadPhoto(frame, png, "png", ContentType.Image.PNG)

    override suspend fun setScannedModel(frame: Frame, glb: ByteArray, thumbnailPng: ByteArray?): Frame {
        val modelsBucket = supabase.storage.from(StorageBuckets.FRAME_MODELS)
        val path = StorageBuckets.frameModelPath(frame.shopId, frame.id)
        modelsBucket.upload(path, glb) { contentType = ContentType("model", "gltf-binary") }

        supabase.from(FRAMES).update(LibraryModelDto(libraryModelId = null, modelPath = path)) {
            filter { eq("id", frame.id) }
        }
        // Ancien modèle numérisé supprimé (sans bloquer si l'opération échoue).
        frame.modelPath?.let { old -> runCatchingCancellable { modelsBucket.delete(old) } }

        if (thumbnailPng != null && frame.photos.isEmpty()) {
            uploadPhoto(frame, thumbnailPng, "png", ContentType.Image.PNG)
        }
        return getFrame(frame.id)
    }

    private suspend fun uploadPhoto(frame: Frame, bytes: ByteArray, extension: String, type: ContentType): FramePhoto {
        val path = StorageBuckets.framePhotoPath(frame.shopId, frame.id, extension)
        photosBucket.upload(path, bytes) { contentType = type }

        val nextPosition = (photosOf(frame.id).maxOfOrNull { it.position } ?: -1) + 1
        val dto = supabase.from(PHOTOS)
            .insert(PhotoInsertDto(frame.id, path, nextPosition)) { select() }
            .decodeSingle<FramePhotoDto>()
        refreshThumbnail(frame.id)
        return dto.toDomain()
    }

    override suspend fun deletePhoto(frame: Frame, photo: FramePhoto) {
        supabase.from(PHOTOS).delete { filter { eq("id", photo.id) } }
        runCatchingCancellable { photosBucket.delete(photo.path) }
        refreshThumbnail(frame.id)
    }

    override suspend fun setLibraryModel(frameId: String, libraryModelId: String?) {
        supabase.from(FRAMES).update(LibraryModelDto(libraryModelId, modelPath = null)) {
            filter { eq("id", frameId) }
        }
    }

    private suspend fun photosOf(frameId: String): List<FramePhotoDto> =
        supabase.from(PHOTOS)
            .select {
                filter { eq("frame_id", frameId) }
                order("position", Order.ASCENDING)
            }
            .decodeList<FramePhotoDto>()

    /** La vignette (catalogue, recommandations) est la 1re photo. */
    private suspend fun refreshThumbnail(frameId: String) {
        val first = photosOf(frameId).firstOrNull()?.path
        supabase.from(FRAMES).update(ThumbnailDto(first)) { filter { eq("id", frameId) } }
    }

    private fun FramePhotoDto.toDomain() = FramePhoto(
        id = id,
        path = path,
        url = supabase.publicUrl(StorageBuckets.FRAME_PHOTOS, path).orEmpty(),
        position = position,
    )

    private fun FrameDto.toDomain() = Frame(
        id = id,
        shopId = shopId,
        brand = brand,
        model = model,
        description = description,
        price = price,
        stock = stock,
        shape = shape,
        gender = gender,
        material = material,
        color = color,
        colorHex = colorHex,
        lensWidthMm = lensWidthMm,
        bridgeWidthMm = bridgeWidthMm,
        templeLengthMm = templeLengthMm,
        modelPath = modelPath,
        libraryModelId = libraryModelId,
        thumbnailUrl = supabase.publicUrl(StorageBuckets.FRAME_PHOTOS, thumbnailPath),
        isActive = isActive,
        ratingAvg = ratingAvg,
        ratingCount = ratingCount,
        salesCount = salesCount,
        viewCount = viewCount,
        photos = photos.sortedBy { it.position }.map { it.toDomain() },
        modelUrl = supabase.publicUrl(StorageBuckets.FRAME_MODELS, modelPath),
    )

    private fun FrameInput.toWriteDto() = FrameWriteDto(
        brand, model, description, price, stock, shape, gender, material, color, colorHex,
        lensWidthMm, bridgeWidthMm, templeLengthMm, isActive,
    )

    private fun FrameInput.toInsertDto(shopId: String) = FrameInsertDto(
        shopId, brand, model, description, price, stock, shape, gender, material, color, colorHex,
        lensWidthMm, bridgeWidthMm, templeLengthMm, isActive,
    )

    private companion object {
        const val FRAMES = "frames"
        const val PHOTOS = "frame_photos"
    }
}
