package isimm.ing1x.projetsem.feature.orders.domain.payment

import java.time.YearMonth

/** Erreurs de saisie d'une carte (null = champ valide). */
data class CardErrors(
    val number: String? = null,
    val expiry: String? = null,
    val cvv: String? = null,
    val holder: String? = null,
) {
    val hasErrors: Boolean get() = listOf(number, expiry, cvv, holder).any { it != null }
}

/**
 * Contrôles de saisie d'une carte bancaire (logique pure, cf. CardValidatorTest).
 * Démonstration uniquement : aucune donnée de carte n'est envoyée ni stockée.
 */
object CardValidator {

    /** Carte de test toujours refusée (pour montrer le cas d'échec en démo). */
    const val DECLINED_TEST_CARD = "4000000000000002"

    fun digitsOnly(text: String): String = text.filter(Char::isDigit)

    /** « 4242424242424242 » -> « 4242 4242 4242 4242 » */
    fun formatNumber(text: String): String = digitsOnly(text).take(19).chunked(4).joinToString(" ")

    /** Algorithme de Luhn : détecte les fautes de frappe dans un numéro de carte. */
    fun luhnValid(number: String): Boolean {
        val digits = digitsOnly(number)
        if (digits.length !in 13..19) return false
        var sum = 0
        digits.reversed().forEachIndexed { index, c ->
            var d = c - '0'
            if (index % 2 == 1) {
                d *= 2
                if (d > 9) d -= 9
            }
            sum += d
        }
        return sum % 10 == 0
    }

    /** « MM/AA » ou « MMAA » (saisie sans séparateur) -> mois d'expiration, ou null si mal formé. */
    fun parseExpiry(text: String): YearMonth? {
        val m = Regex("""^\s*(\d{2})\s*/?\s*(\d{2})\s*$""").matchEntire(text) ?: return null
        val month = m.groupValues[1].toInt()
        if (month !in 1..12) return null
        return YearMonth.of(2000 + m.groupValues[2].toInt(), month)
    }

    fun validate(card: CardDetails, today: YearMonth = YearMonth.now()): CardErrors {
        val expiry = parseExpiry(card.expiry)
        return CardErrors(
            number = when {
                digitsOnly(card.number).isEmpty() -> "Saisissez le numéro de carte."
                !luhnValid(card.number) -> "Numéro de carte invalide."
                else -> null
            },
            expiry = when {
                expiry == null -> "Format MM/AA."
                expiry.isBefore(today) -> "Carte expirée."
                else -> null
            },
            cvv = if (!Regex("^\\d{3}$").matches(card.cvv.trim())) "3 chiffres au dos de la carte." else null,
            holder = if (card.holder.trim().length < 2) "Nom du titulaire requis." else null,
        )
    }
}
