package isimm.ing1x.projetsem.feature.catalog.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import isimm.ing1x.projetsem.feature.catalog.domain.FavoritesRepository
import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private data class FavoriteIdDto(@SerialName("frame_id") val frameId: String)

/** user_id est rempli par la base (DEFAULT auth.uid()) et vérifié par la RLS. */
@Serializable
private data class FavoriteInsertDto(@SerialName("frame_id") val frameId: String)

@Serializable
private data class FavoriteRowDto(val frames: FrameCardDto? = null)

class SupabaseFavoritesRepository(private val supabase: SupabaseClient) : FavoritesRepository {

    private val _favoriteIds = MutableStateFlow<Set<String>>(emptySet())
    override val favoriteIds: StateFlow<Set<String>> = _favoriteIds.asStateFlow()

    override suspend fun refresh() {
        _favoriteIds.value = supabase.from(TABLE)
            .select(Columns.list("frame_id"))
            .decodeList<FavoriteIdDto>()
            .map { it.frameId }
            .toSet()
    }

    override suspend fun toggle(frameId: String) {
        val wasFavorite = frameId in _favoriteIds.value
        // Affichage immédiat (optimiste)…
        _favoriteIds.update { if (wasFavorite) it - frameId else it + frameId }
        try {
            if (wasFavorite) {
                supabase.from(TABLE).delete { filter { eq("frame_id", frameId) } }
            } else {
                supabase.from(TABLE).insert(FavoriteInsertDto(frameId))
            }
        } catch (e: Exception) {
            // …annulé si la base refuse.
            _favoriteIds.update { if (wasFavorite) it + frameId else it - frameId }
            throw e
        }
    }

    override suspend fun favorites(): List<FrameCard> =
        supabase.from(TABLE)
            .select(Columns.raw("created_at, frames($CARD_COLUMNS)")) {
                order("created_at", Order.DESCENDING)
            }
            .decodeList<FavoriteRowDto>()
            // Monture retirée du catalogue : invisible (RLS) -> ignorée.
            .mapNotNull { it.frames?.toCard(supabase) }

    override fun clear() {
        _favoriteIds.value = emptySet()
    }

    private companion object {
        const val TABLE = "favorites"
    }
}
