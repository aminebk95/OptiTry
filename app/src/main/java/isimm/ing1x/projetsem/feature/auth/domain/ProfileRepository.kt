package isimm.ing1x.projetsem.feature.auth.domain

import isimm.ing1x.projetsem.feature.auth.domain.model.Profile
import isimm.ing1x.projetsem.feature.auth.domain.model.UserRole

interface ProfileRepository {
    /** Profil de l'utilisateur connecté (créé par trigger à l'inscription). */
    suspend fun getMyProfile(userId: String, email: String?): Profile

    /** Choix définitif du rôle (RPC choose_role, refusé si déjà défini). */
    suspend fun chooseRole(role: UserRole)

    /**
     * Numéro de téléphone du profil (RLS : uniquement le sien). L'opticien
     * le voit sur les commandes du client, même celles déjà passées.
     */
    suspend fun updatePhone(userId: String, phone: String)

    /** L'opticien a-t-il déjà créé sa boutique ? */
    suspend fun hasShop(userId: String): Boolean
}
