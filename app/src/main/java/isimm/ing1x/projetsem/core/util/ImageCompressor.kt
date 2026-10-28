package isimm.ing1x.projetsem.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Prépare une photo choisie par l'utilisateur avant envoi dans Storage :
 * redimensionnée (côté max [maxSize] px), orientation EXIF appliquée, JPEG.
 * Une photo de téléphone (~4 Mo) passe ainsi à ~200 Ko : envoi rapide,
 * stockage limité (bucket frame-photos plafonné à 5 Mo par fichier).
 */
class ImageCompressor(context: Context) {

    private val resolver = context.applicationContext.contentResolver

    suspend fun compressToJpeg(uri: Uri, maxSize: Int = 1280, quality: Int = 85): ByteArray =
        withContext(Dispatchers.IO) {
            val bitmap = decodeScaled(uri, maxSize)
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                bitmap.recycle()
                out.toByteArray()
            }
        }

    private fun decodeScaled(uri: Uri, maxSize: Int): Bitmap =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder applique l'orientation EXIF et réduit à la volée.
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                val size = info.size
                val scale = maxSize.toFloat() / max(size.width, size.height)
                if (scale < 1f) {
                    decoder.setTargetSize((size.width * scale).roundToInt(), (size.height * scale).roundToInt())
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            // API 26-27 : réduction par puissance de 2 (orientation EXIF non gérée).
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSize) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) }
                ?: error("Image illisible")
        }
}
