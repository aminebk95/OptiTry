package isimm.ing1x.projetsem.feature.auth.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneValidatorTest {

    @Test
    fun `numeros valides`() {
        for (n in listOf("20 123 456", "20123456", "+216 20 123 456", "+216 20 000 001", "+33 6 12 34 56 78", "(+216) 98-765-432")) {
            assertNull(n, PhoneValidator.error(n))
        }
    }

    @Test
    fun `numeros invalides`() {
        for (n in listOf("", "   ", "1234", "20 123 45", "+216 2012345", "abc12345", "+216 20 123 4567", "2012345678")) {
            assertNotNull(n, PhoneValidator.error(n))
        }
    }

    @Test
    fun `normalisation sans separateurs`() {
        assertEquals("+21620123456", PhoneValidator.normalize(" +216 20.123-456 "))
    }

    @Test
    fun `isValid accepte null comme absent`() {
        assertFalse(PhoneValidator.isValid(null))
        assertTrue(PhoneValidator.isValid("+216 70 000 001"))
    }
}
