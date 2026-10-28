package isimm.ing1x.projetsem.feature.shop.domain

import isimm.ing1x.projetsem.feature.shop.domain.model.ShopForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopValidatorTest {

    private val valid = ShopForm(
        name = "Optique Ribat",
        address = "8 rue de l'Indépendance",
        city = "Monastir",
        phone = "+216 70 000 003",
        coordinates = "35.7770, 10.8262",
    )

    @Test
    fun `formulaire complet valide, champs nettoyés`() {
        val result = ShopValidator.validate(valid.copy(name = "  Optique Ribat  ", description = "   "))
        assertTrue(result is ShopValidation.Valid)
        val input = (result as ShopValidation.Valid).input
        assertEquals("Optique Ribat", input.name)
        assertNull(input.description)                 // vide -> null
        assertEquals(35.7770, input.lat!!, 1e-9)
        assertEquals(10.8262, input.lng!!, 1e-9)
    }

    @Test
    fun `coordonnées facultatives`() {
        val result = ShopValidator.validate(valid.copy(coordinates = ""))
        val input = (result as ShopValidation.Valid).input
        assertNull(input.lat)
        assertNull(input.lng)
    }

    @Test
    fun `champs obligatoires manquants`() {
        val result = ShopValidator.validate(ShopForm())
        val errors = (result as ShopValidation.Invalid).errors
        assertNotNull(errors.name)
        assertNotNull(errors.address)
        assertNotNull(errors.city)
        assertNotNull(errors.phone)
        assertNull(errors.coordinates)                // vide = non renseigné, pas une erreur
    }

    @Test
    fun `téléphone - au moins 6 chiffres`() {
        val errors = (ShopValidator.validate(valid.copy(phone = "12-34")) as ShopValidation.Invalid).errors
        assertNotNull(errors.phone)
    }

    @Test
    fun `formats de coordonnées acceptés (copiés depuis Google Maps)`() {
        assertEquals(35.777 to 10.8262, ShopValidator.parseCoordinates("35.777, 10.8262"))
        assertEquals(35.777 to 10.8262, ShopValidator.parseCoordinates("35.777,10.8262"))
        assertEquals(35.777 to 10.8262, ShopValidator.parseCoordinates(" 35,777 ; 10,8262 "))
        assertEquals(-33.9 to -70.1, ShopValidator.parseCoordinates("-33.9 -70.1"))
    }

    @Test
    fun `coordonnées invalides ou hors limites refusées`() {
        assertNull(ShopValidator.parseCoordinates("Monastir"))
        assertNull(ShopValidator.parseCoordinates("35.7770"))
        assertNull(ShopValidator.parseCoordinates("95.0, 10.0"))     // latitude > 90
        assertNull(ShopValidator.parseCoordinates("35.0, 190.0"))    // longitude > 180
        val errors = (ShopValidator.validate(valid.copy(coordinates = "abc")) as ShopValidation.Invalid).errors
        assertNotNull(errors.coordinates)
    }
}
