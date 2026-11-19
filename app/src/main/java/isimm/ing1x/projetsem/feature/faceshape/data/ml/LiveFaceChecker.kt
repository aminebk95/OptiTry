package isimm.ing1x.projetsem.feature.faceshape.data.ml

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceIssue
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceSelection
import java.io.Closeable

/**
 * Détection en direct sur l'aperçu (ML Kit, mode rapide) : sert seulement à
 * activer le bouton de capture quand UN visage, assez grand et entier, est
 * cadré. L'analyse elle-même refait une détection précise sur la photo.
 *
 * [onResult] est appelé sur le thread de l'analyseur : null = cadrage correct.
 */
class LiveFaceChecker(private val onResult: (FaceIssue?) -> Unit) : ImageAnalysis.Analyzer, Closeable {

    private val detector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .build()
    )

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(proxy: ImageProxy) {
        val media = proxy.image
        if (media == null) {
            proxy.close()
            return
        }
        val rotation = proxy.imageInfo.rotationDegrees
        // Dimensions de l'image « droite » (après rotation).
        val (w, h) = if (rotation % 180 == 0) proxy.width to proxy.height else proxy.height to proxy.width
        detector.process(InputImage.fromMediaImage(media, rotation))
            .addOnSuccessListener { faces ->
                val outcome = FaceSelection.select(faces.map(Face::toBox), w, h)
                onResult((outcome as? FaceSelection.Outcome.Rejected)?.issue)
            }
            // Une image suivante n'est fournie qu'après close() (KEEP_ONLY_LATEST).
            .addOnCompleteListener { proxy.close() }
    }

    override fun close() = detector.close()
}
