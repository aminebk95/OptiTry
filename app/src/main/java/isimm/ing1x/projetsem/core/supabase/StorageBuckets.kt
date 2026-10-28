package isimm.ing1x.projetsem.core.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.storage.storage
import java.util.UUID

/**
 * Buckets Storage (cf. supabase/policies.sql). Convention : le premier
 * dossier du chemin est l'id de la boutique, c'est ce que vérifient les
 * politiques d'écriture.
 *
 * Les noms de fichiers sont uniques (UUID) plutôt que réécrits : une image
 * remplacée change d'URL, le cache d'images (Coil) ne montre donc jamais
 * l'ancienne version.
 */
object StorageBuckets {
    const val SHOP_LOGOS = "shop-logos"
    const val FRAME_PHOTOS = "frame-photos"
    const val FRAME_MODELS = "frame-models"

    fun logoPath(shopId: String) = "$shopId/logo-${UUID.randomUUID()}.jpg"

    fun framePhotoPath(shopId: String, frameId: String, extension: String = "jpg") =
        "$shopId/$frameId/${UUID.randomUUID()}.$extension"

    fun frameModelPath(shopId: String, frameId: String) =
        "$shopId/$frameId/model-${UUID.randomUUID()}.glb"
}

/** URL publique d'un fichier (buckets publics en lecture). */
fun SupabaseClient.publicUrl(bucket: String, path: String?): String? =
    path?.takeIf { it.isNotBlank() }?.let { storage.from(bucket).publicUrl(it) }
