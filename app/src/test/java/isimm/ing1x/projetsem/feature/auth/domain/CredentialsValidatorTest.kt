package isimm.ing1x.projetsem.feature.auth.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CredentialsValidatorTest {

    @Test
    fun `email valide accepté (espaces autour tolérés)`() {
        assertNull(CredentialsValidator.validateEmail("client1@demo.optitry.tn"))
        assertNull(CredentialsValidator.validateEmail("  salma.benali+test@gmail.com "))
    }

    @Test
    fun `email vide ou mal formé refusé`() {
        assertEquals("Saisissez votre email.", CredentialsValidator.validateEmail(""))
        assertEquals("Saisissez votre email.", CredentialsValidator.validateEmail("   "))
        listOf("salma", "salma@", "@gmail.com", "salma@gmail", "sal ma@gmail.com").forEach {
            assertEquals("Adresse email invalide.", CredentialsValidator.validateEmail(it))
        }
    }

    @Test
    fun `nouveau mot de passe - au moins 8 caractères avec lettre et chiffre`() {
        assertNull(CredentialsValidator.validateNewPassword("OptiTry2026!"))
        assertNull(CredentialsValidator.validateNewPassword("abcdefg1"))
        assertNotNull(CredentialsValidator.validateNewPassword("abc1"))          // trop court
        assertNotNull(CredentialsValidator.validateNewPassword("abcdefgh"))      // pas de chiffre
        assertNotNull(CredentialsValidator.validateNewPassword("12345678"))      // pas de lettre
    }

    @Test
    fun `connexion - seul le mot de passe vide est refusé`() {
        assertNotNull(CredentialsValidator.validateLoginPassword(""))
        assertNull(CredentialsValidator.validateLoginPassword("abc"))
    }

    @Test
    fun `confirmation du mot de passe`() {
        assertNull(CredentialsValidator.validateConfirmation("abcdefg1", "abcdefg1"))
        assertNotNull(CredentialsValidator.validateConfirmation("abcdefg1", "abcdefg2"))
    }

    @Test
    fun `nom complet`() {
        assertNull(CredentialsValidator.validateFullName("Salma Ben Ali"))
        assertNotNull(CredentialsValidator.validateFullName(""))
        assertNotNull(CredentialsValidator.validateFullName("S"))
        assertNotNull(CredentialsValidator.validateFullName("a".repeat(101)))
    }
}
