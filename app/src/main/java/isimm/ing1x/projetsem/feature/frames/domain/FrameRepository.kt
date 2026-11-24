package isimm.ing1x.projetsem.feature.frames.domain

import isimm.ing1x.projetsem.feature.frames.domain.model.Frame
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameInput
import isimm.ing1x.projetsem.feature.frames.domain.model.FramePhoto

/** Gestion des articles d'une boutique (côté opticien). */
interface FrameRepository {
    /** Toutes les montures de la boutique, actives ou non, plus récentes d'abord. */
    suspend fun getShopFrames(shopId: String): List<Frame>

    /** Une monture avec ses photos (triées par position). */
    suspend fun getFrame(frameId: String): Frame

    suspend fun createFrame(shopId: String, input: FrameInput): Frame

    suspend fun updateFrame(frameId: String, input: FrameInput): Frame

    /**
     * Supprime la monture et ses fichiers. Échoue si elle a déjà été vendue
     * (clé étrangère) : il faut alors la désactiver.
     */
    suspend fun deleteFrame(frame: Frame)

    suspend fun setActive(frameId: String, active: Boolean)

    /** Ajoute une photo (JPEG) ; la 1re photo devient la vignette. */
    suspend fun addPhoto(frame: Frame, jpeg: ByteArray): FramePhoto

    /** Ajoute une photo détourée (PNG transparent, scanner de lunettes). */
    suspend fun addPngPhoto(frame: Frame, png: ByteArray): FramePhoto

    suspend fun deletePhoto(frame: Frame, photo: FramePhoto)

    /** Associe un modèle de la bibliothèque (null pour retirer le modèle 3D). */
    suspend fun setLibraryModel(frameId: String, libraryModelId: String?)

    /**
     * Modèle numérisé (page add-frame) : envoie le .glb dans frame-models et
     * le lie à l'article (remplace l'éventuel modèle précédent). La miniature
     * PNG devient la vignette si l'article n'a encore aucune photo.
     */
    suspend fun setScannedModel(frame: Frame, glb: ByteArray, thumbnailPng: ByteArray?): Frame
}
