package isimm.ing1x.projetsem.feature.shop.domain

import isimm.ing1x.projetsem.feature.shop.domain.model.Shop
import isimm.ing1x.projetsem.feature.shop.domain.model.ShopForm
import isimm.ing1x.projetsem.feature.shop.domain.model.ShopFormErrors
import isimm.ing1x.projetsem.feature.shop.domain.model.ShopInput

sealed interface ShopValidation {
    data class Valid(val input: ShopInput) : ShopValidation
    data class Invalid(val errors: ShopFormErrors) : ShopValidation
}

/**
 * Validation du profil boutique (logique pure, cf. ShopValidatorTest).
 * Les règles reprennent les contraintes CHECK de la table shops : la base
 * refuserait de toute façon une saisie invalide, mais on l'explique ici.
 */
object ShopValidator {

    // « 35.7770, 10.8262 », « 35.7770,10.8262 » ou « 35,7770 ; 10,8262 »
    private val coordinatesRegex =
        Regex("""^\s*(-?\d{1,3}(?:[.,]\d+)?)\s*[,;\s]\s*(-?\d{1,3}(?:[.,]\d+)?)\s*$""")

    fun validate(form: ShopForm): ShopValidation {
        val coordinates = parseCoordinates(form.coordinates)
        val errors = ShopFormErrors(
            name = when (form.name.trim().length) {
                0 -> "Saisissez le nom de la boutique."
                1 -> "Nom trop court."
                in 2..80 -> null
                else -> "80 caractères maximum."
            },
            description = if (form.description.length > 1000) "1000 caractères maximum." else null,
            address = if (form.address.trim().length < 3) "Saisissez l'adresse." else null,
            city = if (form.city.trim().length < 2) "Saisissez la ville." else null,
            phone = if (form.phone.count { it.isDigit() } < 6) "Numéro de téléphone invalide." else null,
            coordinates = if (form.coordinates.isNotBlank() && coordinates == null) {
                "Format attendu : 35.7770, 10.8262"
            } else {
                null
            },
        )
        if (errors.hasErrors) return ShopValidation.Invalid(errors)

        return ShopValidation.Valid(
            ShopInput(
                name = form.name.trim(),
                description = form.description.trim().ifEmpty { null },
                address = form.address.trim(),
                city = form.city.trim(),
                phone = form.phone.trim(),
                openingHours = form.openingHours.trim(),
                lat = coordinates?.first,
                lng = coordinates?.second,
            )
        )
    }

    /** « lat, lng » -> paire, ou null si absent, mal formé ou hors limites. */
    fun parseCoordinates(text: String): Pair<Double, Double>? {
        val match = coordinatesRegex.matchEntire(text) ?: return null
        // Si la virgule est le séparateur décimal, le séparateur lat/lng est « ; » ou un espace.
        val lat = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val lng = match.groupValues[2].replace(',', '.').toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
        return lat to lng
    }

    fun formatCoordinates(lat: Double?, lng: Double?): String =
        if (lat != null && lng != null) "$lat, $lng" else ""

    /** Pré-remplit le formulaire avec une boutique existante. */
    fun toForm(shop: Shop) = ShopForm(
        name = shop.name,
        description = shop.description.orEmpty(),
        address = shop.address,
        city = shop.city,
        phone = shop.phone,
        openingHours = shop.openingHours,
        coordinates = formatCoordinates(shop.lat, shop.lng),
    )
}
