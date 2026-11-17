package isimm.ing1x.projetsem.feature.frames.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Forme de monture (enum Postgres frame_shape). */
@Serializable
enum class FrameShape(val label: String) {
    @SerialName("rectangulaire") RECTANGULAIRE("Rectangulaire"),
    @SerialName("carree") CARREE("Carrée"),
    @SerialName("ronde") RONDE("Ronde"),
    @SerialName("ovale") OVALE("Ovale"),
    @SerialName("aviateur") AVIATEUR("Aviateur"),
    @SerialName("papillon") PAPILLON("Papillon (cat-eye)"),
    @SerialName("wayfarer") WAYFARER("Wayfarer"),
}

/** Valeur de l'enum côté base (« carree », « wayfarer »…). */
val FrameShape.apiValue: String get() = name.lowercase()

/**
 * Forme procédurale du module web tryon (wayfarer / round / aviator) la plus
 * proche : utilisée si le .glb ne se charge pas.
 */
val FrameShape.tryonShape: String
    get() = when (this) {
        FrameShape.RONDE, FrameShape.OVALE -> "round"
        FrameShape.AVIATEUR -> "aviator"
        else -> "wayfarer"
    }

/** Public visé (enum Postgres frame_gender). */
@Serializable
enum class FrameGender(val label: String) {
    @SerialName("homme") HOMME("Homme"),
    @SerialName("femme") FEMME("Femme"),
    @SerialName("unisexe") UNISEXE("Unisexe"),
    @SerialName("enfant") ENFANT("Enfant"),
}

val FrameGender.apiValue: String get() = name.lowercase()

data class FramePhoto(
    val id: String,
    val path: String,
    val url: String,
    val position: Int,
)

/** Monture (article) d'une boutique. */
data class Frame(
    val id: String,
    val shopId: String,
    val brand: String,
    val model: String,
    val description: String?,
    val price: Double,
    val stock: Int,
    val shape: FrameShape,
    val gender: FrameGender,
    val material: String,
    val color: String,
    val colorHex: String?,
    val lensWidthMm: Int?,
    val bridgeWidthMm: Int?,
    val templeLengthMm: Int?,
    /** .glb numérisé (bucket frame-models), ou null. */
    val modelPath: String?,
    /** Modèle de la bibliothèque du module tryon (id de catalog.json), ou null. */
    val libraryModelId: String?,
    val thumbnailUrl: String?,
    val isActive: Boolean,
    val ratingAvg: Double,
    val ratingCount: Int,
    val salesCount: Int,
    val viewCount: Int,
    val photos: List<FramePhoto> = emptyList(),
    /** URL publique du .glb numérisé (si modelPath). */
    val modelUrl: String? = null,
) {
    val displayName: String get() = "$brand $model"
    val has3dModel: Boolean get() = modelPath != null || libraryModelId != null

    /**
     * « Verre 52 · Pont 18 · Branche 140 » (en mm). Le marquage normalisé (52□18 140)
     * n'est pas affiché tel quel : son symbole □ ressemble à un caractère manquant.
     */
    val sizeLabel: String?
        get() = if (lensWidthMm != null && bridgeWidthMm != null && templeLengthMm != null) {
            "Verre $lensWidthMm · Pont $bridgeWidthMm · Branche $templeLengthMm"
        } else {
            null
        }
}

/** Données validées d'un article, prêtes à être enregistrées. */
data class FrameInput(
    val brand: String,
    val model: String,
    val description: String?,
    val price: Double,
    val stock: Int,
    val shape: FrameShape,
    val gender: FrameGender,
    val material: String,
    val color: String,
    val colorHex: String?,
    val lensWidthMm: Int?,
    val bridgeWidthMm: Int?,
    val templeLengthMm: Int?,
    val isActive: Boolean,
)

/** Saisie brute du formulaire article. */
data class FrameForm(
    val brand: String = "",
    val model: String = "",
    val description: String = "",
    val price: String = "",
    val stock: String = "1",
    val shape: FrameShape? = null,
    val gender: FrameGender = FrameGender.UNISEXE,
    val material: String = "",
    val color: String = "",
    val colorHex: String = "",
    val lensWidth: String = "",
    val bridgeWidth: String = "",
    val templeLength: String = "",
    val isActive: Boolean = true,
)

data class FrameFormErrors(
    val brand: String? = null,
    val model: String? = null,
    val description: String? = null,
    val price: String? = null,
    val stock: String? = null,
    val shape: String? = null,
    val colorHex: String? = null,
    val lensWidth: String? = null,
    val bridgeWidth: String? = null,
    val templeLength: String? = null,
) {
    val hasErrors: Boolean
        get() = listOf(brand, model, description, price, stock, shape, colorHex, lensWidth, bridgeWidth, templeLength)
            .any { it != null }
}
