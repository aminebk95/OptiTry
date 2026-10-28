package isimm.ing1x.projetsem.feature.frames.domain

import isimm.ing1x.projetsem.core.util.parseDecimal
import isimm.ing1x.projetsem.feature.frames.domain.model.Frame
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameForm
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameFormErrors
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameInput

sealed interface FrameValidation {
    data class Valid(val input: FrameInput) : FrameValidation
    data class Invalid(val errors: FrameFormErrors) : FrameValidation
}

/**
 * Validation d'un article (logique pure, cf. FrameValidatorTest). Les bornes
 * des mesures reprennent les CHECK de la table frames.
 */
object FrameValidator {

    val LENS_RANGE = 30..80
    val BRIDGE_RANGE = 10..30
    val TEMPLE_RANGE = 100..170
    const val MAX_PRICE = 9_999_999.0

    private val hexRegex = Regex("^#?[0-9A-Fa-f]{6}$")
    // « 52□18 140 », « 52-18-140 », « 52 18 140 », « 52/18/140 »
    private val markingRegex = Regex("""^\s*(\d{2})\s*[□xX\-/ ]\s*(\d{2})\s*[\-/ ]\s*(\d{3})\s*$""")

    fun validate(form: FrameForm): FrameValidation {
        val price = parseDecimal(form.price)
        val stock = form.stock.trim().toIntOrNull()
        val lens = parseOptionalInt(form.lensWidth)
        val bridge = parseOptionalInt(form.bridgeWidth)
        val temple = parseOptionalInt(form.templeLength)

        val errors = FrameFormErrors(
            brand = requiredText(form.brand, "la marque", 60),
            model = requiredText(form.model, "le modèle", 80),
            description = if (form.description.length > 2000) "2000 caractères maximum." else null,
            price = when {
                form.price.isBlank() -> "Saisissez le prix."
                price == null -> "Prix invalide."
                price <= 0 -> "Le prix doit être positif."
                price > MAX_PRICE -> "Prix trop élevé."
                else -> null
            },
            stock = when {
                stock == null -> "Nombre entier attendu."
                stock < 0 -> "Le stock ne peut pas être négatif."
                else -> null
            },
            shape = if (form.shape == null) "Choisissez une forme." else null,
            colorHex = if (form.colorHex.isNotBlank() && !hexRegex.matches(form.colorHex.trim())) {
                "Format #RRGGBB (ex : #1A1A1A)."
            } else {
                null
            },
            lensWidth = rangeError(form.lensWidth, lens, LENS_RANGE),
            bridgeWidth = rangeError(form.bridgeWidth, bridge, BRIDGE_RANGE),
            templeLength = rangeError(form.templeLength, temple, TEMPLE_RANGE),
        )
        if (errors.hasErrors) return FrameValidation.Invalid(errors)

        return FrameValidation.Valid(
            FrameInput(
                brand = form.brand.trim(),
                model = form.model.trim(),
                description = form.description.trim().ifEmpty { null },
                price = price!!,
                stock = stock!!,
                shape = form.shape!!,
                gender = form.gender,
                material = form.material.trim(),
                color = form.color.trim(),
                colorHex = normalizeHex(form.colorHex),
                lensWidthMm = lens,
                bridgeWidthMm = bridge,
                templeLengthMm = temple,
                isActive = form.isActive,
            )
        )
    }

    /** Marquage de branche « 52□18 140 » -> (verre, pont, branche), ou null. */
    fun parseMarking(text: String): Triple<Int, Int, Int>? {
        val m = markingRegex.matchEntire(text) ?: return null
        return Triple(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
    }

    fun toForm(frame: Frame) = FrameForm(
        brand = frame.brand,
        model = frame.model,
        description = frame.description.orEmpty(),
        price = frame.price.toBigDecimal().stripTrailingZeros().toPlainString(),
        stock = frame.stock.toString(),
        shape = frame.shape,
        gender = frame.gender,
        material = frame.material,
        color = frame.color,
        colorHex = frame.colorHex.orEmpty(),
        lensWidth = frame.lensWidthMm?.toString().orEmpty(),
        bridgeWidth = frame.bridgeWidthMm?.toString().orEmpty(),
        templeLength = frame.templeLengthMm?.toString().orEmpty(),
        isActive = frame.isActive,
    )

    private fun requiredText(value: String, what: String, max: Int): String? = when {
        value.isBlank() -> "Saisissez $what."
        value.trim().length > max -> "$max caractères maximum."
        else -> null
    }

    /** Champ vide = non renseigné (autorisé) ; sinon entier dans l'intervalle. */
    private fun parseOptionalInt(text: String): Int? = text.trim().toIntOrNull()

    private fun rangeError(text: String, value: Int?, range: IntRange): String? = when {
        text.isBlank() -> null
        value == null -> "Nombre entier attendu."
        value !in range -> "Entre ${range.first} et ${range.last} mm."
        else -> null
    }

    private fun normalizeHex(text: String): String? {
        val t = text.trim()
        if (t.isEmpty()) return null
        return (if (t.startsWith("#")) t else "#$t").uppercase()
    }
}
