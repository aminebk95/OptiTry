package isimm.ing1x.projetsem.feature.frames.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CropBoxGeometryTest {

    private val box = CropBox(100f, 100f, 300f, 200f)
    private val imageW = 400f
    private val imageH = 300f
    private val minSize = 20f

    private fun drag(handle: BoxHandle, dx: Float, dy: Float, from: CropBox = box) =
        CropBoxGeometry.drag(from, handle, dx, dy, imageW, imageH, minSize)

    // --- Prise des poignées --------------------------------------------------

    @Test
    fun hitTest_findsCornerAndSideHandles() {
        assertEquals(BoxHandle.TOP_LEFT, CropBoxGeometry.hitTest(box, 104f, 97f, 10f))
        assertEquals(BoxHandle.BOTTOM_RIGHT, CropBoxGeometry.hitTest(box, 300f, 200f, 10f))
        assertEquals(BoxHandle.TOP, CropBoxGeometry.hitTest(box, 200f, 105f, 10f))
        assertEquals(BoxHandle.LEFT, CropBoxGeometry.hitTest(box, 95f, 150f, 10f))
    }

    @Test
    fun hitTest_insideIsMove_outsideIsNothing() {
        assertEquals(BoxHandle.MOVE, CropBoxGeometry.hitTest(box, 160f, 140f, 10f))
        assertNull(CropBoxGeometry.hitTest(box, 20f, 20f, 10f))
    }

    // --- Glissements --------------------------------------------------------

    @Test
    fun cornerHandle_movesTwoEdges() {
        assertEquals(CropBox(90f, 80f, 300f, 200f), drag(BoxHandle.TOP_LEFT, -10f, -20f))
    }

    @Test
    fun sideHandle_movesOnlyItsEdge() {
        assertEquals(CropBox(100f, 100f, 350f, 200f), drag(BoxHandle.RIGHT, 50f, 40f))
    }

    @Test
    fun handle_staysInsideImage() {
        assertEquals(CropBox(0f, 0f, 300f, 200f), drag(BoxHandle.TOP_LEFT, -500f, -500f))
        assertEquals(CropBox(100f, 100f, imageW, imageH), drag(BoxHandle.BOTTOM_RIGHT, 999f, 999f))
    }

    @Test
    fun handle_cannotCrossOppositeEdge() {
        val shrunk = drag(BoxHandle.LEFT, 1000f, 0f)
        assertEquals(300f - minSize, shrunk.left)
        assertEquals(300f, shrunk.right)
    }

    @Test
    fun move_keepsSizeAndStaysInsideImage() {
        assertEquals(CropBox(130f, 110f, 330f, 210f), drag(BoxHandle.MOVE, 30f, 10f))
        val pushed = drag(BoxHandle.MOVE, 1000f, -1000f)
        assertEquals(CropBox(200f, 0f, 400f, 100f), pushed)
        assertEquals(box.width, pushed.width)
    }

    // --- Cadre automatique --------------------------------------------------

    private fun mask(width: Int, height: Int, fill: (Int, Int) -> Boolean) =
        FloatArray(width * height) { i -> if (fill(i % width, i / width)) 0.9f else 0f }

    @Test
    fun autoBox_wrapsSubjectWithMargin() {
        // Sujet de x 20..79, y 30..59 dans une image 100 × 100 ; marge 0 pour le calcul exact.
        val m = mask(100, 100) { x, y -> x in 20..79 && y in 30..59 }
        val result = CropBoxGeometry.autoBox(m, 100, 100, marginRatio = 0f)
        assertEquals(CropBox(20f, 30f, 80f, 60f), result)

        val withMargin = CropBoxGeometry.autoBox(m, 100, 100, marginRatio = 0.05f)
        assertEquals(CropBox(15f, 25f, 85f, 65f), withMargin)
    }

    @Test
    fun autoBox_ignoresIsolatedNoise() {
        val m = mask(200, 200) { x, y -> (x in 50..149 && y in 80..119) || (x == 5 && y == 5) }
        val result = CropBoxGeometry.autoBox(m, 200, 200, marginRatio = 0f)
        assertNotNull(result)
        assertEquals(CropBox(50f, 80f, 150f, 120f), result)
    }

    @Test
    fun autoBox_nothingDetected_returnsNull() {
        assertNull(CropBoxGeometry.autoBox(FloatArray(100 * 100), 100, 100))
        // Quelques pixels seulement : en dessous de la couverture minimale.
        val tiny = mask(100, 100) { x, y -> x in 10..12 && y in 10..12 }
        assertNull(CropBoxGeometry.autoBox(tiny, 100, 100))
    }

    @Test
    fun toPixels_isClampedAndNonEmpty() {
        assertArrayEquals(intArrayOf(0, 10, 50, 1), CropBox(-5f, 10.2f, 50f, 10.3f).toPixels(100, 100))
    }
}
