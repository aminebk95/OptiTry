package isimm.ing1x.projetsem.feature.frames.domain

import isimm.ing1x.projetsem.feature.frames.domain.model.FrameForm
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FrameValidatorTest {

    private val valid = FrameForm(
        brand = "Atlas Vision",
        model = "Pilote",
        price = "449",
        stock = "5",
        shape = FrameShape.AVIATEUR,
        lensWidth = "58",
        bridgeWidth = "14",
        templeLength = "140",
        colorHex = "d4af37",
    )

    private fun errorsOf(form: FrameForm) = (FrameValidator.validate(form) as FrameValidation.Invalid).errors

    @Test
    fun `article valide converti en données typées`() {
        val input = (FrameValidator.validate(valid) as FrameValidation.Valid).input
        assertEquals(449.0, input.price, 0.0)
        assertEquals(5, input.stock)
        assertEquals(58, input.lensWidthMm)
        assertEquals("#D4AF37", input.colorHex)       // « # » ajouté, majuscules
        assertNull(input.description)
    }

    @Test
    fun `prix avec virgule décimale`() {
        val input = (FrameValidator.validate(valid.copy(price = "289,500")) as FrameValidation.Valid).input
        assertEquals(289.5, input.price, 1e-9)
    }

    @Test
    fun `champs obligatoires`() {
        val errors = errorsOf(FrameForm(stock = ""))
        assertNotNull(errors.brand)
        assertNotNull(errors.model)
        assertNotNull(errors.price)
        assertNotNull(errors.stock)
        assertNotNull(errors.shape)
    }

    @Test
    fun `prix et stock invalides`() {
        assertNotNull(errorsOf(valid.copy(price = "0")).price)
        assertNotNull(errorsOf(valid.copy(price = "-10")).price)
        assertNotNull(errorsOf(valid.copy(price = "abc")).price)
        assertNotNull(errorsOf(valid.copy(stock = "-1")).stock)
        assertNotNull(errorsOf(valid.copy(stock = "2.5")).stock)
    }

    @Test
    fun `mesures facultatives mais bornées comme dans la base`() {
        val noMeasures = valid.copy(lensWidth = "", bridgeWidth = "", templeLength = "")
        val input = (FrameValidator.validate(noMeasures) as FrameValidation.Valid).input
        assertNull(input.lensWidthMm)

        assertNotNull(errorsOf(valid.copy(lensWidth = "29")).lensWidth)
        assertNotNull(errorsOf(valid.copy(bridgeWidth = "31")).bridgeWidth)
        assertNotNull(errorsOf(valid.copy(templeLength = "99")).templeLength)
    }

    @Test
    fun `code couleur hexadécimal`() {
        assertNotNull(errorsOf(valid.copy(colorHex = "#12345")).colorHex)
        assertNotNull(errorsOf(valid.copy(colorHex = "noir")).colorHex)
    }

    @Test
    fun `lecture du marquage de branche`() {
        assertEquals(Triple(52, 18, 140), FrameValidator.parseMarking("52□18 140"))
        assertEquals(Triple(52, 18, 140), FrameValidator.parseMarking("52-18-140"))
        assertEquals(Triple(49, 21, 145), FrameValidator.parseMarking(" 49 21 145 "))
        assertNull(FrameValidator.parseMarking("52□18"))
        assertNull(FrameValidator.parseMarking("Pilote"))
    }
}
