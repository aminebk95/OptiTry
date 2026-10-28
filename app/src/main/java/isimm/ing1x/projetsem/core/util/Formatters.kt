package isimm.ing1x.projetsem.core.util

import java.math.BigDecimal
import java.math.RoundingMode

/** Prix en dinars tunisiens : « 289 DT », « 12,500 DT » (millimes si besoin). */
fun formatPrice(amount: Double): String {
    val value = BigDecimal.valueOf(amount).setScale(3, RoundingMode.HALF_UP)
    val text = if (value.stripTrailingZeros().scale() <= 0) {
        value.setScale(0).toPlainString()
    } else {
        value.toPlainString().replace('.', ',')
    }
    return "$text DT"
}

/** Saisie utilisateur « 12,5 » ou « 12.5 » -> 12.5 (null si invalide). */
fun parseDecimal(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()
