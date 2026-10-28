package isimm.ing1x.projetsem.feature.reviews.domain

import isimm.ing1x.projetsem.feature.reviews.domain.model.RatingBreakdown
import isimm.ing1x.projetsem.feature.reviews.domain.model.Review
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewValidatorTest {

    @Test
    fun `note obligatoire entre 1 et 5`() {
        assertNotNull(ReviewValidator.ratingError(0))     // aucune étoile choisie
        assertNotNull(ReviewValidator.ratingError(6))
        (1..5).forEach { assertNull(ReviewValidator.ratingError(it)) }
    }

    @Test
    fun `commentaire facultatif, 1000 caractères maximum (espaces exclus)`() {
        assertNull(ReviewValidator.commentError(""))
        assertNull(ReviewValidator.commentError("  " + "a".repeat(1000) + "  "))
        assertNotNull(ReviewValidator.commentError("a".repeat(1001)))
    }

    @Test
    fun `commentaire vide enregistré comme null`() {
        assertNull(ReviewValidator.normalizeComment("   "))
        assertEquals("Parfaites !", ReviewValidator.normalizeComment("  Parfaites !  "))
    }

    @Test
    fun `répartition des notes`() {
        val b = RatingBreakdown.of(listOf(5, 5, 4, 3, 5))
        assertEquals(4.4, b.average, 1e-9)
        assertEquals(5, b.count)
        assertEquals(listOf(0, 0, 1, 1, 3), b.countsByStar)
        assertEquals(0.6f, b.share(5), 1e-6f)
        assertEquals(0f, RatingBreakdown.of(emptyList()).share(5), 0f)
    }

    @Test
    fun `avis modifié détecté par les dates`() {
        val r = Review("r", "u", "f", "Salma", 5, null, createdAt = "2026-10-01T10:00:00.123+00:00")
        assertFalse(r.copy(updatedAt = "2026-10-01T10:00:00.456+00:00").isEdited)  // même seconde = création
        assertTrue(r.copy(updatedAt = "2026-10-05T08:30:00+00:00").isEdited)
    }
}
