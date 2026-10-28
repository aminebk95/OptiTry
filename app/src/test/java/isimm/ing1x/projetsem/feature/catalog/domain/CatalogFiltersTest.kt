package isimm.ing1x.projetsem.feature.catalog.domain

import isimm.ing1x.projetsem.feature.catalog.domain.model.CatalogFilters
import isimm.ing1x.projetsem.feature.catalog.domain.model.SortOption
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameGender
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape.CARREE
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape.RECTANGULAIRE
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape.RONDE
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape.WAYFARER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CatalogFiltersTest {

    /** Formes conseillées pour un visage rond (cf. face_frame_match). */
    private val roundFace = setOf(RECTANGULAIRE, CARREE, WAYFARER)

    @Test
    fun `compteur de filtres actifs (recherche et tri exclus)`() {
        assertEquals(0, CatalogFilters(query = "atlas", sort = SortOption.PRICE_ASC).activeCount)
        val f = CatalogFilters(
            shapes = setOf(RONDE),
            genders = setOf(FrameGender.FEMME),
            minPrice = 100.0,
            maxPrice = 300.0,          // fourchette de prix = 1 seul filtre
            faceMatchOnly = true,
        )
        assertEquals(4, f.activeCount)
    }

    @Test
    fun `réinitialiser garde la recherche et le tri`() {
        val f = CatalogFilters(query = "pilote", sort = SortOption.RATING, shapes = setOf(RONDE), shopId = "s1")
        assertEquals(CatalogFilters(query = "pilote", sort = SortOption.RATING), f.cleared())
    }

    @Test
    fun `sans filtre visage, les formes choisies sont utilisées telles quelles`() {
        val f = CatalogFilters(shapes = setOf(RONDE))
        assertEquals(setOf(RONDE), f.effectiveShapes(roundFace))
    }

    @Test
    fun `filtre visage seul - formes adaptées au visage`() {
        val f = CatalogFilters(faceMatchOnly = true)
        assertEquals(roundFace, f.effectiveShapes(roundFace))
    }

    @Test
    fun `filtre visage et formes choisies - intersection`() {
        val f = CatalogFilters(faceMatchOnly = true, shapes = setOf(CARREE, RONDE))
        assertEquals(setOf(CARREE), f.effectiveShapes(roundFace))
    }

    @Test
    fun `intersection vide - aucun résultat possible (null)`() {
        val f = CatalogFilters(faceMatchOnly = true, shapes = setOf(RONDE))
        assertNull(f.effectiveShapes(roundFace))
    }

    @Test
    fun `forme du visage inconnue - le filtre visage est ignoré`() {
        val f = CatalogFilters(faceMatchOnly = true, shapes = setOf(RONDE))
        assertEquals(setOf(RONDE), f.effectiveShapes(null))
    }
}
