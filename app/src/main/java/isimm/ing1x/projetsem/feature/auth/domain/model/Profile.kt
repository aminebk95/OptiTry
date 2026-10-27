package isimm.ing1x.projetsem.feature.auth.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Rôle de l'utilisateur (enum Postgres user_role). */
@Serializable
enum class UserRole(val label: String) {
    @SerialName("client") CLIENT("Client"),
    @SerialName("opticien") OPTICIEN("Opticien"),
    @SerialName("admin") ADMIN("Administrateur"),
}

/** Profil de l'utilisateur connecté. `role` est null tant qu'il n'a pas été choisi. */
data class Profile(
    val id: String,
    val email: String?,
    val fullName: String,
    val role: UserRole?,
    val phone: String?,
    val avatarUrl: String?,
)
