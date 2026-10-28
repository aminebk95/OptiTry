package isimm.ing1x.projetsem.feature.catalog.domain

import isimm.ing1x.projetsem.feature.catalog.domain.model.CatalogFilters
import isimm.ing1x.projetsem.feature.catalog.domain.model.FilterOptions
import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameCard
import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameDetail
import isimm.ing1x.projetsem.feature.catalog.domain.model.RecommendedFrame
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import isimm.ing1x.projetsem.feature.shop.domain.model.Shop

/** Lecture du catalogue côté client (montures actives uniquement, cf. RLS). */
interface CatalogRepository {
    /**
     * Recherche filtrée et triée.
     * @param faceShapes formes adaptées au visage du client (filtre « adapté à mon visage »).
     */
    suspend fun search(filters: CatalogFilters, faceShapes: Set<FrameShape>? = null, limit: Int = 100): List<FrameCard>

    suspend fun filterOptions(): FilterOptions

    /** RPC recommend_frames : score explicable calculé côté serveur. */
    suspend fun recommendations(userId: String, limit: Int = 10): List<RecommendedFrame>

    /** RPC similar_frames : « Dans le même style ». */
    suspend fun similar(frameId: String, limit: Int = 8): List<RecommendedFrame>

    suspend fun shops(): List<Shop>

    suspend fun detail(frameId: String): FrameDetail

    /** Compteur de vues (popularité, tableau de bord opticien). */
    suspend fun recordView(frameId: String)
}
