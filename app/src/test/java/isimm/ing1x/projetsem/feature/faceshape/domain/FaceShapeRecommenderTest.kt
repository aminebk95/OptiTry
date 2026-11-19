package isimm.ing1x.projetsem.feature.faceshape.domain

import isimm.ing1x.projetsem.feature.faceshape.domain.model.FaceShapeRules
import isimm.ing1x.projetsem.feature.faceshape.domain.model.ModelFaceShape
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Mêmes cas que le __main__ de ml/optitry_recommender.py. Valeurs attendues
 * obtenues en exécutant le script Python de référence.
 */
class FaceShapeRecommenderTest {

    /** Règles lues dans le vrai fichier ml/ (répertoire de travail des tests = app/). */
    private val rules = FaceShapeRules.parse(File("../ml/face_shape_rules.json").readText())
    private val recommender = FaceShapeRecommender(rules)

    private data class TestFrame(val id: Int, val name: String, val shape: FrameShape)

    private val catalog = listOf(
        TestFrame(1, "Wayfarer acétate noir", FrameShape.WAYFARER),
        TestFrame(2, "Monture ronde dorée", FrameShape.RONDE),
        TestFrame(3, "Rectangle acétate écaille", FrameShape.RECTANGULAIRE),
        TestFrame(4, "Aviateur métal", FrameShape.AVIATEUR),
        TestFrame(5, "Cat-eye rouge", FrameShape.PAPILLON),
        TestFrame(6, "Sans monture titane", FrameShape.SANS_MONTURE),
    )

    private val roundFace = mapOf("Heart" to .03, "Oblong" to .02, "Oval" to .10, "Round" to .80, "Square" to .05)
    private val mixedFace = mapOf("Heart" to .05, "Oblong" to .05, "Oval" to .42, "Round" to .38, "Square" to .10)

    @Test
    fun `cas 1 - visage rond net`() {
        val r = recommender.analyze(roundFace)
        assertEquals("Votre visage est de forme ronde (80%).", r.summary)
        assertFalse(r.isMixed)
        assertNull(r.secondaryShape)
        assertEquals(ModelFaceShape.ROUND, r.mainShape)
        assertEquals(
            listOf(FrameShape.WAYFARER, FrameShape.CARREE, FrameShape.RECTANGULAIRE, FrameShape.GEOMETRIQUE),
            r.recommendedShapes,
        )
        assertEquals(listOf(FrameShape.RONDE), r.avoidShapes)

        val scores = recommender.frameScores(roundFace)
        val expected = mapOf(
            "rectangle" to 1.73, "square" to 1.74, "round" to -1.32, "oval" to -0.56, "cat_eye" to 0.94,
            "aviator" to 0.33, "browline" to 0.88, "wayfarer" to 1.8, "geometric" to 1.59,
            "oversized" to 0.01, "rimless" to -0.63,
        )
        expected.forEach { (k, v) -> assertEquals(k, v, scores.getValue(k), 1e-9) }

        val ranked = recommender.rank(catalog, roundFace, { it.shape })
        assertEquals(listOf(1, 3, 5, 4), ranked.map { it.item.id })
        assertEquals(listOf(1.8, 1.73, 0.94, 0.33), ranked.map { it.score })
        assertEquals(
            listOf(MatchLabel.IDEAL, MatchLabel.IDEAL, MatchLabel.POSSIBLE, MatchLabel.POSSIBLE),
            ranked.map { it.label },
        )
    }

    @Test
    fun `cas 2 - visage mixte ovale et rond`() {
        val r = recommender.analyze(mixedFace)
        assertEquals("Votre visage est entre ovale (42%) et rond (38%).", r.summary)
        assertTrue(r.isMixed)
        assertEquals(ModelFaceShape.OVAL, r.mainShape)
        assertEquals(ModelFaceShape.ROUND, r.secondaryShape)
        assertEquals(
            listOf(FrameShape.WAYFARER, FrameShape.CARREE, FrameShape.RECTANGULAIRE, FrameShape.AVIATEUR),
            r.recommendedShapes,
        )
        assertTrue(r.avoidShapes.isEmpty())

        val ranked = recommender.rank(catalog, mixedFace, { it.shape })
        assertEquals(listOf(1, 3, 4, 5, 6, 2), ranked.map { it.item.id })
        assertEquals(listOf(1.6, 1.45, 1.09, 0.9, 0.14, 0.01), ranked.map { it.score })
        assertEquals(
            listOf(
                MatchLabel.IDEAL, MatchLabel.RECOMMENDED, MatchLabel.RECOMMENDED,
                MatchLabel.POSSIBLE, MatchLabel.POSSIBLE, MatchLabel.POSSIBLE,
            ),
            ranked.map { it.label },
        )
    }

    @Test
    fun `les montures deconseillees sont masquees par defaut et visibles sur demande`() {
        val all = recommender.rank(catalog, roundFace, { it.shape }, includeDiscouraged = true)
        assertEquals(listOf(1, 3, 5, 4, 6, 2), all.map { it.item.id })
        assertEquals(MatchLabel.DISCOURAGED, all.last().label)
    }

    /**
     * Le tri « Recommandé pour vous » du catalogue donne exactement l'ordre
     * du recommender (les montures ≥ 0 d'abord, dans le même ordre, puis
     * les déconseillées).
     */
    @Test
    fun `le tri du catalogue suit le meme ordre que le recommender`() {
        for (probs in listOf(roundFace, mixedFace)) {
            val sorted = recommender.sortForCatalog(catalog.reversed(), probs) { it.shape }
            val reference = recommender.rank(catalog, probs, { it.shape })
            assertEquals(reference.map { it.item.id }, sorted.take(reference.size).map { it.id })
            assertEquals(catalog.size, sorted.size)
        }
    }

    @Test
    fun `seuils des etiquettes`() {
        assertEquals(MatchLabel.IDEAL, MatchLabel.of(1.5))
        assertEquals(MatchLabel.RECOMMENDED, MatchLabel.of(1.0))
        assertEquals(MatchLabel.POSSIBLE, MatchLabel.of(0.0))
        assertEquals(MatchLabel.DISCOURAGED, MatchLabel.of(-0.01))
    }

    @Test
    fun `le JSON couvre les 11 formes de monture de l'application`() {
        assertEquals(FrameShape.entries.map { it.ruleKey }.toSet(), rules.frameShapes.toSet())
        assertEquals(ModelFaceShape.entries.map { it.key }, rules.faceShapes)
        // Ordre des classes du modèle = labels.txt
        assertEquals(rules.faceShapes, File("../ml/labels.txt").readLines().map(String::trim).filter(String::isNotEmpty))
    }
}
