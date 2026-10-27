package isimm.ing1x.projetsem.feature.auth.domain

/**
 * Validation des formulaires de connexion / inscription (logique pure,
 * testée dans CredentialsValidatorTest). Chaque fonction renvoie le message
 * d'erreur à afficher, ou null si la saisie est valide.
 */
object CredentialsValidator {

    const val MIN_PASSWORD_LENGTH = 8

    private val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun validateEmail(email: String): String? = when {
        email.isBlank() -> "Saisissez votre email."
        !emailRegex.matches(email.trim()) -> "Adresse email invalide."
        else -> null
    }

    /** Connexion : on vérifie seulement la présence (les règles ont pu changer). */
    fun validateLoginPassword(password: String): String? =
        if (password.isEmpty()) "Saisissez votre mot de passe." else null

    /** Inscription : au moins 8 caractères, dont une lettre et un chiffre. */
    fun validateNewPassword(password: String): String? = when {
        password.length < MIN_PASSWORD_LENGTH ->
            "Au moins $MIN_PASSWORD_LENGTH caractères."
        password.none { it.isLetter() } || password.none { it.isDigit() } ->
            "Utilisez au moins une lettre et un chiffre."
        else -> null
    }

    fun validateConfirmation(password: String, confirmation: String): String? =
        if (password != confirmation) "Les mots de passe ne correspondent pas." else null

    fun validateFullName(name: String): String? = when {
        name.isBlank() -> "Saisissez votre nom."
        name.trim().length < 2 -> "Nom trop court."
        name.length > 100 -> "Nom trop long (100 caractères maximum)."
        else -> null
    }
}
