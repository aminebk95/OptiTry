package isimm.ing1x.projetsem.feature.catalog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationScoreTest {

    private val globalMean = 4.2

    @Test
    fun `note bayésienne - un seul 5 sur 5 ne dépasse pas un 4,6 sur 40 avis`() {
        val single = RecommendationScore.bayesianRating(5.0, 1, globalMean)
        val many = RecommendationScore.bayesianRating(4.6, 40, globalMean)
        assertEquals(4.333, single, 0.001)        // (5×4,2 + 5) / 6
        assertEquals(4.556, many, 0.001)          // (5×4,2 + 40×4,6) / 45
        assertTrue(many > single)
    }

    @Test
    fun `sans avis, la note bayésienne vaut la moyenne globale`() {
        assertEquals(globalMean, RecommendationScore.bayesianRating(0.0, 0, globalMean), 1e-9)
    }

    @Test
    fun `qualité ramenée entre 0 et 1`() {
        assertEquals(1.0, RecommendationScore.quality(5.0, 1.0), 1e-9)
        assertEquals(0.0, RecommendationScore.quality(1.0, 0.0), 1e-9)
        assertEquals(0.7 * 0.75 + 0.3 * 0.5, RecommendationScore.quality(4.0, 0.5), 1e-9)
    }

    @Test
    fun `proximité de prix`() {
        assertEquals(1.0, RecommendationScore.priceFit(300.0, 300.0), 1e-9)
        assertEquals(0.5, RecommendationScore.priceFit(150.0, 300.0), 1e-9)
        assertEquals(0.0, RecommendationScore.priceFit(700.0, 300.0), 1e-9)   // borné à 0
        assertEquals(0.0, RecommendationScore.priceFit(300.0, null), 1e-9)    // pas d'historique
    }

    @Test
    fun `préférences - la moitié des articles aimés de la même marque suffit`() {
        assertEquals(0.4, RecommendationScore.preferences(0.5, 0.0, 0.0), 1e-9)
        assertEquals(0.4, RecommendationScore.preferences(1.0, 0.0, 0.0), 1e-9)
        assertEquals(1.0, RecommendationScore.preferences(0.5, 0.5, 1.0), 1e-9)
    }

    @Test
    fun `tous les critères - pondération 45, 30, 25 pourcent`() {
        val score = RecommendationScore.combine(face = 1.0, preferences = 0.5, quality = 0.8, hasFaceShape = true, hasPreferences = true)
        assertEquals(0.45 * 1.0 + 0.30 * 0.5 + 0.25 * 0.8, score, 1e-9)
    }

    @Test
    fun `sans forme du visage ni historique - seule la qualité compte`() {
        val score = RecommendationScore.combine(face = 1.0, preferences = 1.0, quality = 0.6, hasFaceShape = false, hasPreferences = false)
        assertEquals(0.6, score, 1e-9)
    }

    @Test
    fun `une monture adaptée au visage passe devant une monture mieux notée mais inadaptée`() {
        val adaptee = RecommendationScore.combine(1.0, 0.0, 0.5, hasFaceShape = true, hasPreferences = false)
        val inadaptee = RecommendationScore.combine(0.0, 0.0, 0.9, hasFaceShape = true, hasPreferences = false)
        assertTrue(adaptee > inadaptee)
    }
}
