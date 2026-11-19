package isimm.ing1x.projetsem.feature.faceshape.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class FaceCropGeometryTest {

    @Test
    fun `la boite est elargie de 25 pct sur les cotes, 45 pct en haut, 25 pct en bas`() {
        // Visage 200 x 200 en (400, 400) dans une image 1000 x 1200.
        val box = FaceCropGeometry.expand(400f, 400f, 600f, 600f, 1000, 1200)
        assertEquals(PixelBox(left = 350, top = 310, right = 650, bottom = 650), box)
    }

    @Test
    fun `la boite elargie est limitee aux bords de l'image`() {
        val box = FaceCropGeometry.expand(10f, 20f, 210f, 220f, 230, 240)
        assertEquals(PixelBox(left = 0, top = 0, right = 230, bottom = 240), box)
    }

    @Test
    fun `letterbox portrait - hauteur 224, largeur proportionnelle, centree`() {
        // 300 x 340 (boîte élargie typique : plus haute que large)
        val lb = FaceCropGeometry.letterbox(300, 340)
        assertEquals(224, lb.scaledHeight)
        assertEquals(198, lb.scaledWidth) // 300 × 224 / 340 = 197,6
        assertEquals((224 - 198) / 2, lb.offsetX)
        assertEquals(0, lb.offsetY)
    }

    @Test
    fun `letterbox ne deforme jamais - le ratio est conserve`() {
        for ((w, h) in listOf(100 to 400, 640 to 480, 224 to 224, 1000 to 999)) {
            val lb = FaceCropGeometry.letterbox(w, h)
            assertEquals(224, maxOf(lb.scaledWidth, lb.scaledHeight))
            assertEquals(w.toDouble() / h, lb.scaledWidth.toDouble() / lb.scaledHeight, 0.02)
        }
    }

    @Test
    fun `selection - aucun, plusieurs, trop petit, coupe, ok`() {
        val big = FaceBox(300f, 300f, 700f, 800f)
        assertEquals(FaceSelection.Outcome.Rejected(FaceIssue.NO_FACE), FaceSelection.select(emptyList(), 1000, 1200))
        assertEquals(
            FaceSelection.Outcome.Rejected(FaceIssue.MULTIPLE_FACES),
            FaceSelection.select(listOf(big, FaceBox(0f, 0f, 300f, 350f)), 1000, 1200),
        )
        // Un petit visage au fond n'empêche pas l'analyse : on garde le plus grand.
        assertEquals(
            FaceSelection.Outcome.Ok(big),
            FaceSelection.select(listOf(FaceBox(0f, 0f, 60f, 70f), big), 1000, 1200),
        )
        assertEquals(
            FaceSelection.Outcome.Rejected(FaceIssue.TOO_SMALL),
            FaceSelection.select(listOf(FaceBox(0f, 0f, 100f, 120f)), 1000, 1200),
        )
        assertEquals(
            FaceSelection.Outcome.Rejected(FaceIssue.CUT_OFF),
            FaceSelection.select(listOf(FaceBox(-100f, 300f, 400f, 800f)), 1000, 1200),
        )
    }
}
