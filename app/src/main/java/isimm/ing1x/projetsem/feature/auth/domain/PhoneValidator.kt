package isimm.ing1x.projetsem.feature.auth.domain

/**
 * Numéro de téléphone du client : indispensable pour que l'opticien (ou le
 * livreur) le joigne. Un compte Google n'en fournit pas : il est demandé à
 * la validation de la commande et modifiable dans le profil.
 *
 * Acceptés : 8 chiffres tunisiens (« 20 123 456 ») ou format international
 * (« +216 20 123 456 », « +33 6 12 34 56 78 ») ; espaces, points, tirets et
 * parenthèses sont ignorés.
 */
object PhoneValidator {
    private val SEPARATORS = Regex("""[\s.\-()]""")
    private val FORMAT = Regex("""^\+?[0-9]{8,15}$""")

    /** Numéro sans séparateurs (« +21620123456 »). */
    fun normalize(raw: String): String = raw.trim().replace(SEPARATORS, "")

    /** Message d'erreur, ou null si le numéro est valide. */
    fun error(raw: String): String? {
        val n = normalize(raw)
        return when {
            n.isEmpty() -> "Indiquez votre numéro : l'opticien vous appelle pour le retrait ou la livraison."
            !FORMAT.matches(n) -> "Numéro invalide : 8 chiffres (ex. 20 123 456) ou format international (+216…)."
            n.startsWith("+216") && n.length != 12 -> "Un numéro tunisien compte 8 chiffres après +216."
            !n.startsWith("+") && n.length != 8 -> "Un numéro tunisien compte 8 chiffres (sinon, commencez par +indicatif)."
            else -> null
        }
    }

    fun isValid(raw: String?): Boolean = raw != null && error(raw) == null
}
