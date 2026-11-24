package isimm.ing1x.projetsem.feature.frames.data.ml

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.camera.core.ImageProxy
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import isimm.ing1x.projetsem.core.util.UprightPhotos
import isimm.ing1x.projetsem.feature.frames.domain.CropBox
import isimm.ing1x.projetsem.feature.frames.domain.CropBoxGeometry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt

/** Résultat de la détection : photo détourée (fond transparent) + cadre automatique. */
class GlassesDetection(val cutout: Bitmap, val autoBox: CropBox)

/** Le module ML Kit n'est pas encore installé par Google Play services. */
class SegmentationModuleUnavailableException : Exception("Module de détection indisponible")

/**
 * Scanner de lunettes : ML Kit Subject Segmentation (calcul sur l'appareil)
 * sépare la monture du fond, puis le résultat recadré est exporté en PNG
 * transparent, prêt à être envoyé comme photo de l'article.
 */
class GlassesScanner(context: Context) {

    private val appContext = context.applicationContext

    private val segmenter by lazy {
        SubjectSegmentation.getClient(
            SubjectSegmenterOptions.Builder().enableForegroundConfidenceMask().build(),
        )
    }

    /** Photo de CameraX remise droite et réduite (hors du fil principal). */
    suspend fun fromCapture(image: ImageProxy): Bitmap =
        withContext(Dispatchers.Default) { UprightPhotos.fromCapture(image) }

    /** Photo importée de la galerie, orientation EXIF appliquée et réduite. */
    suspend fun fromGallery(uri: Uri): Bitmap = UprightPhotos.fromGallery(appContext, uri)

    /**
     * S'assure que le module de détourage est installé par Google Play
     * services (téléchargé une seule fois, ~quelques Mo) et attend la fin de
     * l'installation. [onProgress] reçoit le pourcentage téléchargé (null si
     * inconnu). false si l'installation échoue ou dépasse [MODULE_TIMEOUT_MS].
     */
    suspend fun ensureModule(onProgress: (Int?) -> Unit = {}): Boolean {
        val client = ModuleInstall.getClient(appContext)
        val available = runCatching { client.areModulesAvailable(segmenter).awaitTask().areModulesAvailable() }
            .getOrDefault(false)
        if (available) return true
        onProgress(null)
        return withTimeoutOrNull(MODULE_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                lateinit var listener: InstallStatusListener
                fun finish(ok: Boolean) {
                    client.unregisterListener(listener)
                    if (cont.isActive) cont.resume(ok)
                }
                listener = InstallStatusListener { update ->
                    update.progressInfo?.let { info ->
                        if (info.totalBytesToDownload > 0) {
                            onProgress((info.bytesDownloaded * 100 / info.totalBytesToDownload).toInt().coerceIn(0, 100))
                        }
                    }
                    when (update.installState) {
                        InstallState.STATE_COMPLETED -> finish(true)
                        InstallState.STATE_FAILED, InstallState.STATE_CANCELED -> {
                            Log.w(TAG, "Installation du module échouée (code ${update.errorCode})")
                            finish(false)
                        }
                        else -> Unit
                    }
                }
                val request = ModuleInstallRequest.newBuilder().addApi(segmenter).setListener(listener).build()
                client.installModules(request)
                    .addOnSuccessListener { response -> if (response.areModulesAlreadyInstalled()) finish(true) }
                    .addOnFailureListener { e ->
                        Log.w(TAG, "Installation du module de détourage impossible", e)
                        finish(false)
                    }
                cont.invokeOnCancellation { client.unregisterListener(listener) }
            }
        } ?: false
    }

    /**
     * Détoure le sujet principal de [photo] (déjà droite et réduite, cf.
     * UprightPhotos). null si rien d'assez grand n'est détecté.
     * Si le module n'est pas encore là, attend son installation puis
     * réessaie une fois. L'appel ML Kit est asynchrone ; le traitement du
     * masque se fait hors du fil principal.
     */
    suspend fun detect(photo: Bitmap, onModuleProgress: (Int?) -> Unit = {}): GlassesDetection? {
        val mask = try {
            segment(photo)
        } catch (e: SegmentationModuleUnavailableException) {
            if (!ensureModule(onModuleProgress)) throw e
            segment(photo)
        } ?: return null
        return withContext(Dispatchers.Default) {
            val width = photo.width
            val height = photo.height
            val box = CropBoxGeometry.autoBox(mask, width, height) ?: return@withContext null

            // Alpha = confiance du masque : bords doux, fond transparent.
            val pixels = IntArray(width * height)
            photo.getPixels(pixels, 0, width, 0, 0, width, height)
            for (i in pixels.indices) {
                val alpha = (mask[i].coerceIn(0f, 1f) * 255).roundToInt()
                pixels[i] = (alpha shl 24) or (pixels[i] and 0x00FFFFFF)
            }
            val cutout = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            cutout.setPixels(pixels, 0, width, 0, 0, width, height)
            GlassesDetection(cutout, box)
        }
    }

    /** Masque de confiance (une valeur 0..1 par pixel), ou null si ML Kit n'en rend pas. */
    private suspend fun segment(photo: Bitmap): FloatArray? = suspendCancellableCoroutine { cont ->
        segmenter.process(InputImage.fromBitmap(photo, 0))
            .addOnSuccessListener { result ->
                val buffer = result.foregroundConfidenceMask
                if (buffer == null) {
                    cont.resume(null)
                } else {
                    buffer.rewind()
                    val mask = FloatArray(buffer.remaining())
                    buffer.get(mask)
                    cont.resume(mask.takeIf { it.size == photo.width * photo.height })
                }
            }
            .addOnFailureListener { e ->
                if (e is MlKitException && e.errorCode == MlKitException.UNAVAILABLE) {
                    cont.resumeWithException(SegmentationModuleUnavailableException())
                } else {
                    cont.resumeWithException(e)
                }
            }
    }

    /** Attend une Task Google Play services. */
    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
    }

    /** Partie de [cutout] dans [box], sans fond (pour l'aperçu). */
    suspend fun crop(cutout: Bitmap, box: CropBox): Bitmap = withContext(Dispatchers.Default) {
        val (x, y, w, h) = box.toPixels(cutout.width, cutout.height)
        Bitmap.createBitmap(cutout, x, y, w, h)
    }

    /**
     * Recadre [cutout] sur [box] et l'écrit en PNG transparent dans le cache
     * de l'application. Le fichier est supprimé une fois envoyé.
     */
    suspend fun export(cutout: Bitmap, box: CropBox): File {
        var image = crop(cutout, box)
        return withContext(Dispatchers.IO) {
            var png = image.toPng()
            // Bucket frame-photos plafonné à 5 Mo par fichier : on réduit si besoin.
            while (png.size > MAX_PNG_BYTES && image.width > 64) {
                image = Bitmap.createScaledBitmap(image, (image.width * 0.8f).toInt(), (image.height * 0.8f).toInt(), true)
                png = image.toPng()
            }
            val dir = File(appContext.cacheDir, CACHE_DIR).apply { mkdirs() }
            File(dir, "lunette-${UUID.randomUUID()}.png").apply { writeBytes(png) }
        }
    }

    private fun Bitmap.toPng(): ByteArray = ByteArrayOutputStream().use { out ->
        compress(Bitmap.CompressFormat.PNG, 100, out)
        out.toByteArray()
    }

    private companion object {
        const val TAG = "GlassesScanner"
        const val CACHE_DIR = "glasses-scan"
        const val MAX_PNG_BYTES = 4_500_000

        /** Attente maximale du téléchargement du module (connexion lente). */
        const val MODULE_TIMEOUT_MS = 180_000L
    }
}
