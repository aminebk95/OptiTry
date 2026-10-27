package isimm.ing1x.projetsem.feature.auth.domain

import isimm.ing1x.projetsem.feature.auth.domain.model.Profile
import isimm.ing1x.projetsem.feature.auth.domain.model.UserRole

interface ProfileRepository {
    /** Profil de l'utilisateur connecté (créé par trigger à l'inscription). */
    suspend fun getMyProfile(userId: String, email: String?): Profile

    /** Choix définitif du rôle (RPC choose_role, refusé si déjà défini). */
    suspend fun chooseRole(role: UserRole)

    /** L'opticien a-t-il déjà créé sa boutique ? */
    suspend fun hasShop(userId: String): Boolean
}
