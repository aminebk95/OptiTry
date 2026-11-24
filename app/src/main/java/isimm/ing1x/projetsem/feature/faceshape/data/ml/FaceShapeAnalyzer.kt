package isimm.ing1x.projetsem.feature.faceshape.data.ml

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceBox
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceCropGeometry
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceIssue
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceSelection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Issue d'une analyse de photo. */
sealed interface FaceShapeOutcome {
    /** Probabilités par classe du modèle (« Heart »…). */
    data class Success(val probabilities: Map<String, Double>) : FaceShapeOutcome
    data class Rejected(val issue: FaceIssue) : FaceShapeOutcome
}

/**
 * Chaîne complète, 100 % sur l'appareil (aucune image envoyée au serveur) :
 * détection ML Kit (mode précis) -> plus grand visage -> boîte élargie ->
 * recadrage -> letterbox 224 sur fond noir -> modèle. Une seule inférence
 * par photo.
 *
 * La photo reçue doit déjà être « droite » (rotation caméra / EXIF
 * appliquée) : cf. UprightPhotos.
 */
class FaceShapeAnalyzer(private val classifier: FaceShapeClassifier) {

    private val detector: FaceDetector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .build()
        )
    }

    suspend fun analyze(photo: Bitmap): FaceShapeOutcome = withContext(Dispatchers.Default) {
        val faces = detector.process(InputImage.fromBitmap(photo, 0)).await()
        when (val selection = FaceSelection.select(faces.map(Face::toBox), photo.width, photo.height)) {
            is FaceSelection.Outcome.Rejected -> FaceShapeOutcome.Rejected(selection.issue)
            is FaceSelection.Outcome.Ok -> {
                val input = preprocess(photo, selection.face)
                try {
                    FaceShapeOutcome.Success(classifier.classify(input))
                } finally {
                    input.recycle()
                }
            }
        }
    }

    companion object {
        /** Recadrage élargi + letterbox 224×224 sur fond noir (jamais d'étirement). */
        fun preprocess(photo: Bitmap, face: FaceBox): Bitmap {
            val box = FaceCropGeometry.expand(face.left, face.top, face.right, face.bottom, photo.width, photo.height)
            val lb = FaceCropGeometry.letterbox(box.width, box.height)
            val size = FaceCropGeometry.MODEL_SIZE
            val crop = Bitmap.createBitmap(photo, box.left, box.top, box.width, box.height)
            val scaled = scaleSmooth(crop, lb.scaledWidth, lb.scaledHeight)
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            Canvas(out).apply {
                drawColor(Color.BLACK)
                drawBitmap(scaled, lb.offsetX.toFloat(), lb.offsetY.toFloat(), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            if (scaled !== crop) scaled.recycle()
            if (crop !== photo) crop.recycle()
            return out
        }

        /**
         * Réduction lissée : divisions par 2 successives puis ajustement final
         * (un bilinéaire direct de 1000 px à 224 px crénelerait l'image).
         */
        private fun scaleSmooth(src: Bitmap, width: Int, height: Int): Bitmap {
            var current = src
            while (current.width / 2 >= width && current.height / 2 >= height) {
                val half = Bitmap.createScaledBitmap(current, current.width / 2, current.height / 2, true)
                if (current !== src) current.recycle()
                current = half
            }
            if (current.width == width && current.height == height) return current
            val result = Bitmap.createScaledBitmap(current, width, height, true)
            if (current !== src) current.recycle()
            return result
        }
    }
}

fun Face.toBox(): FaceBox = boundingBox.let { FaceBox(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) }

/** Attend le résultat d'une tâche Play Services (ML Kit) sans bloquer. */
suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}
