package isimm.ing1x.projetsem.feature.auth.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import isimm.ing1x.projetsem.feature.auth.domain.ProfileRepository
import isimm.ing1x.projetsem.feature.auth.domain.model.Profile
import isimm.ing1x.projetsem.feature.auth.domain.model.UserRole
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Ligne de la table profiles. */
@Serializable
private data class ProfileDto(
    val id: String,
    val role: UserRole? = null,
    @SerialName("full_name") val fullName: String = "",
    val phone: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
)

@Serializable
private data class IdDto(val id: String)

class SupabaseProfileRepository(private val supabase: SupabaseClient) : ProfileRepository {

    override suspend fun getMyProfile(userId: String, email: String?): Profile {
        val dto = supabase.from("profiles")
            .select { filter { eq("id", userId) } }
            .decodeSingle<ProfileDto>()
        return Profile(
            id = dto.id,
            email = email,
            fullName = dto.fullName,
            role = dto.role,
            phone = dto.phone,
            avatarUrl = dto.avatarUrl,
        )
    }

    override suspend fun chooseRole(role: UserRole) {
        val value = when (role) {
            UserRole.CLIENT -> "client"
            UserRole.OPTICIEN -> "opticien"
            UserRole.ADMIN -> "admin" // refusé côté base
        }
        supabase.postgrest.rpc("choose_role", buildJsonObject { put("p_role", value) })
    }

    override suspend fun updatePhone(userId: String, phone: String) {
        supabase.from("profiles").update(buildJsonObject { put("phone", phone) }) {
            filter { eq("id", userId) }
        }
    }

    override suspend fun hasShop(userId: String): Boolean =
        supabase.from("shops")
            .select(Columns.list("id")) { filter { eq("owner_id", userId) } }
            .decodeList<IdDto>()
            .isNotEmpty()
}
