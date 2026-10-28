package isimm.ing1x.projetsem.feature.shop.domain.model

/** Boutique d'un opticien. */
data class Shop(
    val id: String,
    val ownerId: String,
    val name: String,
    val description: String?,
    val address: String,
    val city: String,
    val phone: String,
    val openingHours: String,
    val lat: Double?,
    val lng: Double?,
    val logoPath: String?,
    val logoUrl: String?,
) {
    val hasCoordinates: Boolean get() = lat != null && lng != null
}

/** Données validées, prêtes à être enregistrées. */
data class ShopInput(
    val name: String,
    val description: String?,
    val address: String,
    val city: String,
    val phone: String,
    val openingHours: String,
    val lat: Double?,
    val lng: Double?,
)

/** Saisie brute du formulaire (texte tel que tapé). */
data class ShopForm(
    val name: String = "",
    val description: String = "",
    val address: String = "",
    val city: String = "",
    val phone: String = "",
    val openingHours: String = "",
    /** « 35.7770, 10.8262 » : format copié depuis Google Maps. */
    val coordinates: String = "",
)

data class ShopFormErrors(
    val name: String? = null,
    val description: String? = null,
    val address: String? = null,
    val city: String? = null,
    val phone: String? = null,
    val coordinates: String? = null,
) {
    val hasErrors: Boolean
        get() = listOf(name, description, address, city, phone, coordinates).any { it != null }
}
