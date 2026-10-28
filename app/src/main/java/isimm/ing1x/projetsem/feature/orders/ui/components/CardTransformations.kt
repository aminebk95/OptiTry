package isimm.ing1x.projetsem.feature.orders.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * Le champ stocke UNIQUEMENT les chiffres ; les séparateurs sont ajoutés à
 * l'affichage. (Les insérer dans la valeur elle-même décale le curseur :
 * « 4242424242424242 » devenait « 4242 2424 4242 2424 ».)
 */

/** « 4242424242424242 » affiché « 4242 4242 4242 4242 ». */
object CardNumberTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        val out = digits.chunked(4).joinToString(" ")
        return TransformedText(
            AnnotatedString(out),
            object : OffsetMapping {
                // Un espace est inséré avant chaque groupe de 4 sauf le premier.
                override fun originalToTransformed(offset: Int): Int =
                    (offset + (offset - 1).coerceAtLeast(0) / 4).coerceAtMost(out.length)

                override fun transformedToOriginal(offset: Int): Int =
                    (offset - offset / 5).coerceIn(0, digits.length)
            },
        )
    }
}

/** « 1228 » affiché « 12/28 ». */
object ExpiryTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        val out = if (digits.length > 2) digits.take(2) + "/" + digits.drop(2) else digits
        return TransformedText(
            AnnotatedString(out),
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int): Int =
                    if (offset > 2 && digits.length > 2) offset + 1 else offset

                override fun transformedToOriginal(offset: Int): Int =
                    (if (offset > 2) offset - 1 else offset).coerceIn(0, digits.length)
            },
        )
    }
}
