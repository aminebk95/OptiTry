package isimm.ing1x.projetsem.feature.faceshape.data.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.camera.core.ImageProxy
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Photos « droites » pour l'analyse : rotation de la caméra ou orientation
 * EXIF appliquée, taille raisonnable. Les images ne quittent jamais
 * l'appareil (pas d'écriture disque, pas d'envoi).
 */
object FacePhotos {
    /** Plus grand côté conservé : largement assez pour un visage recadré en 224 px. */
    private const val MAX_SIDE = 1600

    /**
     * Photo de CameraX (caméra frontale). L'image capturée par ImageCapture
     * n'est PAS miroir (contrairement à l'aperçu) : seule la rotation du
     * capteur est à appliquer.
     */
    fun fromCapture(image: ImageProxy): Bitmap = image.use {
        val bitmap = it.toBitmap()
        transform(bitmap, it.imageInfo.rotationDegrees, flipHorizontal = false)
    }

    /** Photo importée de la galerie, orientation EXIF appliquée. */
    suspend fun fromGallery(context: Context, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Image illisible" }

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Image illisible")

        val orientation = resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        val (degrees, flip) = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90 to false
            ExifInterface.ORIENTATION_ROTATE_180 -> 180 to false
            ExifInterface.ORIENTATION_ROTATE_270 -> 270 to false
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> 0 to true
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> 180 to true
            ExifInterface.ORIENTATION_TRANSPOSE -> 90 to true
            ExifInterface.ORIENTATION_TRANSVERSE -> 270 to true
            else -> 0 to false
        }
        transform(bitmap, degrees, flip)
    }

    /** Miroir horizontal éventuel, puis rotation ; réduit au besoin à [MAX_SIDE]. */
    private fun transform(src: Bitmap, degrees: Int, flipHorizontal: Boolean): Bitmap {
        val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(src.width, src.height))
        if (degrees == 0 && !flipHorizontal && scale == 1f) return src
        val matrix = Matrix().apply {
            if (flipHorizontal) postScale(-1f, 1f)
            postRotate(degrees.toFloat())
            if (scale < 1f) postScale(scale, scale)
        }
        val out = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
        if (out !== src) src.recycle()
        return out
    }
}
