package isimm.ing1x.projetsem.feature.auth.domain

import android.content.Context
import kotlinx.coroutines.flow.Flow

/** État de l'authentification, indépendant de Supabase. */
sealed interface AuthState {
    /** Session en cours de restauration depuis l'appareil. */
    data object Loading : AuthState
    data object SignedOut : AuthState
    data class SignedIn(val userId: String, val email: String?) : AuthState
    /** Session présente mais impossible à rafraîchir (souvent : hors ligne). */
    data class RefreshFailed(val cause: Throwable?) : AuthState
}

/** Résultat d'une inscription par email. */
enum class SignUpResult {
    /** Compte créé et session ouverte. */
    SIGNED_IN,
    /** Compte créé, mais l'email doit être confirmé avant la connexion. */
    CONFIRMATION_REQUIRED,
}

interface AuthRepository {
    val authState: Flow<AuthState>

    /** Identifiant de l'utilisateur connecté, ou null. */
    fun currentUserId(): String?

    suspend fun signInWithEmail(email: String, password: String)

    suspend fun signUpWithEmail(fullName: String, email: String, password: String): SignUpResult

    /**
     * Connexion Google : Credential Manager fournit un ID token (lié à un
     * nonce), échangé contre une session Supabase.
     * [activityContext] doit être une Activity (affichage du sélecteur de compte).
     */
    suspend fun signInWithGoogle(activityContext: Context)

    /**
     * Mot de passe oublié, étape 1 : Supabase envoie par email un code à
     * usage unique (le modèle d'email « Reset password » doit afficher {{ .Token }}).
     */
    suspend fun sendPasswordResetCode(email: String)

    /**
     * Étape 2 : vérifie le code (ce qui ouvre une session) puis enregistre le
     * nouveau mot de passe. L'utilisateur est ensuite connecté.
     */
    suspend fun resetPassword(email: String, code: String, newPassword: String)

    suspend fun signOut()
}
