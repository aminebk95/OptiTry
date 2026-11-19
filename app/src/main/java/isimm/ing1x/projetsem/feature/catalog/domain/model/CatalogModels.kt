package isimm.ing1x.projetsem.feature.catalog.domain.model

import isimm.ing1x.projetsem.feature.frames.domain.model.Frame
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameGender
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import isimm.ing1x.projetsem.feature.reviews.domain.model.Review
import isimm.ing1x.projetsem.feature.shop.domain.model.Shop

/** Article tel qu'affiché dans les listes du client (vignette). */
data class FrameCard(
    val id: String,
    val shopId: String,
    val brand: String,
    val model: String,
    val price: Double,
    val shape: FrameShape,
    val thumbnailUrl: String?,
    val ratingAvg: Double,
    val ratingCount: Int,
    val stock: Int? = null,
    val shopName: String? = null,
    val shopCity: String? = null,
    /** null : information non fournie (ex. résultats de recommandation). */
    val has3dModel: Boolean? = null,
) {
    val displayName: String get() = "$brand $model"
    val isOutOfStock: Boolean get() = stock == 0
}

/** Recommandation calculée côté serveur (RPC recommend_frames), avec ses raisons. */
data class RecommendedFrame(
    val card: FrameCard,
    val score: Double,
    val reasons: List<String>,
)

/** Fiche complète d'un article (écran détail). */
data class FrameDetail(
    val frame: Frame,
    val shop: Shop,
    val reviews: List<Review>,
)

enum class SortOption(val label: String) {
    NEWEST("Nouveautés"),
    PRICE_ASC("Prix croissant"),
    PRICE_DESC("Prix décroissant"),
    RATING("Mieux notés"),
    POPULAR("Plus vendus"),
    /** Selon la forme du visage enregistrée (FaceShapeRecommender) ; demande une analyse. */
    RECOMMENDED("Recommandé pour vous"),
}

/** Critères de recherche du catalogue. */
data class CatalogFilters(
    val query: String = "",
    val shapes: Set<FrameShape> = emptySet(),
    val genders: Set<FrameGender> = emptySet(),
    val brands: Set<String> = emptySet(),
    val colors: Set<String> = emptySet(),
    val shopId: String? = null,
    val minPrice: Double? = null,
    val maxPrice: Double? = null,
    /** Seulement les formes adaptées à la forme du visage du client. */
    val faceMatchOnly: Boolean = false,
    val sort: SortOption = SortOption.NEWEST,
) {
    /** Nombre de filtres actifs (badge du bouton « Filtres » ; recherche et tri exclus). */
    val activeCount: Int
        get() = listOf(
            shapes.isNotEmpty(), genders.isNotEmpty(), brands.isNotEmpty(), colors.isNotEmpty(),
            shopId != null, minPrice != null || maxPrice != null, faceMatchOnly,
        ).count { it }

    /** Remet les filtres à zéro en gardant la recherche et le tri. */
    fun cleared() = CatalogFilters(query = query, sort = sort)

    /**
     * Formes réellement demandées au serveur : intersection entre les formes
     * choisies et celles adaptées au visage (si ce filtre est actif).
     * Ensemble vide = aucune restriction ; null = aucun résultat possible.
     */
    fun effectiveShapes(faceShapes: Set<FrameShape>?): Set<FrameShape>? {
        if (!faceMatchOnly || faceShapes == null) return shapes
        if (shapes.isEmpty()) return faceShapes
        return (shapes intersect faceShapes).ifEmpty { null }
    }
}

/** Valeurs proposées dans le panneau de filtres (extraites du catalogue). */
data class FilterOptions(
    val brands: List<String> = emptyList(),
    val colors: List<String> = emptyList(),
    val shops: List<Shop> = emptyList(),
    val maxPrice: Double = 0.0,
)
