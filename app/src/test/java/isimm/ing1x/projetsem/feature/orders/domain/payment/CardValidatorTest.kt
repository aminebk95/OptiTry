package isimm.ing1x.projetsem.feature.orders.domain.payment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class CardValidatorTest {

    private val today = YearMonth.of(2026, 10)
    private val valid = CardDetails("4242 4242 4242 4242", "12/28", "123", "Salma Ben Ali")

    @Test
    fun `algorithme de Luhn`() {
        assertTrue(CardValidator.luhnValid("4242 4242 4242 4242"))
        assertTrue(CardValidator.luhnValid(CardValidator.DECLINED_TEST_CARD)) // valide, mais refusée en simulation
        assertTrue(CardValidator.luhnValid("5555555555554444"))
        assertFalse(CardValidator.luhnValid("4242 4242 4242 4241"))           // un chiffre faux
        assertFalse(CardValidator.luhnValid("1234"))                         // trop court
    }

    @Test
    fun `carte valide`() {
        assertFalse(CardValidator.validate(valid, today).hasErrors)
    }

    @Test
    fun `date d'expiration`() {
        assertNull(CardValidator.validate(valid.copy(expiry = "10/26"), today).expiry)      // mois en cours : valide
        assertNotNull(CardValidator.validate(valid.copy(expiry = "09/26"), today).expiry)   // expirée
        assertNotNull(CardValidator.validate(valid.copy(expiry = "13/28"), today).expiry)   // mois 13
        assertNull(CardValidator.validate(valid.copy(expiry = "1228"), today).expiry)       // saisie sans « / »
        assertNotNull(CardValidator.validate(valid.copy(expiry = "1/28"), today).expiry)    // format
    }

    @Test
    fun `CVV et titulaire`() {
        val errors = CardValidator.validate(valid.copy(cvv = "12", holder = " "), today)
        assertNotNull(errors.cvv)
        assertNotNull(errors.holder)
    }

    @Test
    fun `mise en forme du numéro par groupes de 4`() {
        assertEquals("4242 4242 4242 4242", CardValidator.formatNumber("4242424242424242"))
        assertEquals("4242 42", CardValidator.formatNumber("4242-42"))
    }
}
