package isimm.ing1x.projetsem.feature.faceshape

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import isimm.ing1x.projetsem.feature.faceshape.data.ml.FaceShapeAnalyzer
import isimm.ing1x.projetsem.feature.faceshape.data.ml.FaceShapeClassifier
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceBox
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceCropGeometry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Inférence réelle sur l'appareil : le modèle embarqué se charge (signature
 * vérifiée à l'ouverture) et renvoie 5 probabilités de somme ≈ 1.
 *
 * ./gradlew :app:connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class FaceShapeClassifierTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val classifier = FaceShapeClassifier(context)

    @Test
    fun le_modele_renvoie_5_probabilites_de_somme_1() = runBlocking {
        assertEquals(listOf("Heart", "Oblong", "Oval", "Round", "Square"), classifier.labels)

        // Image synthétique : ovale clair sur fond gris, passée par le vrai prétraitement.
        val photo = Bitmap.createBitmap(640, 800, Bitmap.Config.ARGB_8888)
        Canvas(photo).apply {
            drawColor(Color.rgb(90, 90, 100))
            drawOval(200f, 220f, 440f, 560f, Paint().apply { color = Color.rgb(224, 172, 140) })
        }
        val input = FaceShapeAnalyzer.preprocess(photo, FaceBox(200f, 220f, 440f, 560f))
        assertEquals(FaceCropGeometry.MODEL_SIZE, input.width)
        assertEquals(FaceCropGeometry.MODEL_SIZE, input.height)

        val probs = classifier.classify(input)
        assertEquals(5, probs.size)
        assertTrue("valeurs hors [0, 1] : $probs", probs.values.all { it in 0.0..1.0 })
        assertEquals(1.0, probs.values.sum(), 1e-3)
    }

    @Test
    fun le_letterbox_garde_un_fond_noir_sans_etirer() {
        // Recadrage plus haut que large : bandes noires à gauche et à droite.
        val photo = Bitmap.createBitmap(400, 800, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        val input = FaceShapeAnalyzer.preprocess(photo, FaceBox(100f, 300f, 300f, 600f))
        assertEquals(Color.BLACK, input.getPixel(0, 112))
        assertEquals(Color.WHITE, input.getPixel(112, 112))
    }
}
