package isimm.ing1x.projetsem.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormattersTest {

    @Test
    fun `prix entier sans décimales`() {
        assertEquals("289 DT", formatPrice(289.0))
        assertEquals("300 DT", formatPrice(300.0))
    }

    @Test
    fun `prix avec millimes, virgule décimale`() {
        assertEquals("12,500 DT", formatPrice(12.5))
        assertEquals("0,750 DT", formatPrice(0.75))
    }

    @Test
    fun `saisie décimale avec point ou virgule`() {
        assertEquals(12.5, parseDecimal("12,5")!!, 1e-9)
        assertEquals(12.5, parseDecimal(" 12.5 ")!!, 1e-9)
        assertNull(parseDecimal("douze"))
    }
}
