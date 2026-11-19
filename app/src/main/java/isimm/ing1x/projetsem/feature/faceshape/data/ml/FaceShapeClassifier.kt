package isimm.ing1x.projetsem.feature.faceshape.data.ml

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceCropGeometry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * Modèle de forme du visage (ml/faceshape.tflite, EfficientNetB0 float16),
 * exécuté sur l'appareil avec LiteRT. Une seule instance pour toute l'appli
 * (AppContainer) : le modèle (~8 Mo) est chargé au premier usage.
 *
 * Entrée : float32 [1, 224, 224, 3], RGB, pixels BRUTS 0–255 (la
 * normalisation est dans le modèle). Sortie : float32 [1, 5], probabilités
 * dans l'ordre de labels.txt.
 */
class FaceShapeClassifier(context: Context) {

    private val assets: AssetManager = context.applicationContext.assets

    /** Classes de sortie, dans l'ordre du modèle (labels.txt). */
    val labels: List<String> by lazy {
        assets.open(LABELS).bufferedReader().readLines().map(String::trim).filter(String::isNotEmpty)
    }

    private val interpreter: Interpreter by lazy {
        Interpreter(loadModel(), Interpreter.Options().setNumThreads(4)).also { checkSignature(it) }
    }

    /** L'interpréteur n'est pas utilisable par deux threads à la fois. */
    private val mutex = Mutex()

    /**
     * Probabilités pour une image déjà prétraitée ([FaceCropGeometry.MODEL_SIZE]²,
     * letterbox). Exécuté hors du thread de l'interface.
     */
    suspend fun classify(input: Bitmap): Map<String, Double> = withContext(Dispatchers.Default) {
        require(input.width == SIZE && input.height == SIZE) { "Image ${input.width}x${input.height}, attendu ${SIZE}x$SIZE" }
        val buffer = toInputBuffer(input)
        val output = Array(1) { FloatArray(labels.size) }
        mutex.withLock { interpreter.run(buffer, output) }
        labels.zip(output[0].toList()).associate { (label, p) -> label to p.toDouble() }
    }

    private fun loadModel(): MappedByteBuffer =
        assets.openFd(MODEL).use { fd ->
            FileInputStream(fd.fileDescriptor).channel.use { channel ->
                channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
            }
        }

    /** Garde-fou : le modèle embarqué correspond bien à la spécification. */
    private fun checkSignature(interpreter: Interpreter) {
        val input = interpreter.getInputTensor(0)
        val output = interpreter.getOutputTensor(0)
        check(input.shape().contentEquals(intArrayOf(1, SIZE, SIZE, 3)) && input.dataType() == DataType.FLOAT32) {
            "Entrée du modèle inattendue : ${input.shape().contentToString()} ${input.dataType()}"
        }
        check(output.shape().contentEquals(intArrayOf(1, labels.size))) {
            "Sortie du modèle inattendue : ${output.shape().contentToString()} pour ${labels.size} classes"
        }
    }

    companion object {
        private const val MODEL = "ml/faceshape.tflite"
        private const val LABELS = "ml/labels.txt"
        private const val SIZE = FaceCropGeometry.MODEL_SIZE

        /** RGB float32 0–255 brut, sans normalisation (elle est dans le modèle). */
        fun toInputBuffer(bitmap: Bitmap): ByteBuffer {
            val pixels = IntArray(SIZE * SIZE)
            bitmap.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
            val buffer = ByteBuffer.allocateDirect(SIZE * SIZE * 3 * 4).order(ByteOrder.nativeOrder())
            for (p in pixels) {
                buffer.putFloat(((p shr 16) and 0xFF).toFloat())
                buffer.putFloat(((p shr 8) and 0xFF).toFloat())
                buffer.putFloat((p and 0xFF).toFloat())
            }
            buffer.rewind()
            return buffer
        }
    }
}
