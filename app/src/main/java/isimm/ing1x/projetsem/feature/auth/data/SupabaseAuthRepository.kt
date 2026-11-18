package isimm.ing1x.projetsem.feature.auth.data

import android.content.Context
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.status.SessionStatus
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.auth.domain.AuthState
import isimm.ing1x.projetsem.feature.auth.domain.SignUpResult
import io.github.jan.supabase.auth.OtpType
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseAuthRepository(
    private val supabase: SupabaseClient,
    private val google: GoogleSignInHelper,
) : AuthRepository {

    // distinctUntilChanged : un simple rafraîchissement du jeton (même
    // utilisateur) ne doit pas relancer la navigation.
    override val authState: Flow<AuthState> = supabase.auth.sessionStatus
        .map { status ->
            when (status) {
                is SessionStatus.Initializing -> AuthState.Loading
                is SessionStatus.NotAuthenticated -> AuthState.SignedOut
                is SessionStatus.RefreshFailure -> AuthState.RefreshFailed(null)
                is SessionStatus.Authenticated -> {
                    val user = status.session.user
                    if (user == null) AuthState.Loading
                    else AuthState.SignedIn(userId = user.id, email = user.email)
                }
            }
        }
        .distinctUntilChanged()

    override fun currentUserId(): String? = supabase.auth.currentUserOrNull()?.id

    override suspend fun signInWithEmail(email: String, password: String) {
        supabase.auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    override suspend fun signUpWithEmail(fullName: String, email: String, password: String): SignUpResult {
        supabase.auth.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
            // Lu par le trigger handle_new_user pour remplir profiles.full_name
            data = buildJsonObject { put("full_name", fullName.trim()) }
        }
        // Si la confirmation d'email est activée dans Supabase, aucune session n'est ouverte.
        return if (supabase.auth.currentSessionOrNull() != null) {
            SignUpResult.SIGNED_IN
        } else {
            SignUpResult.CONFIRMATION_REQUIRED
        }
    }

    override suspend fun signInWithGoogle(activityContext: Context) {
        val token = google.requestIdToken(activityContext)
        supabase.auth.signInWith(IDToken) {
            idToken = token.idToken
            provider = Google
            nonce = token.rawNonce
        }
    }

    override suspend fun sendPasswordResetCode(email: String) {
        supabase.auth.resetPasswordForEmail(email.trim())
    }

    override suspend fun resetPassword(email: String, code: String, newPassword: String) {
        // NonCancellable : la vérification du code ouvre une session, ce qui
        // fait quitter les écrans de connexion (et annulerait leur ViewModel)
        // avant l'enregistrement du nouveau mot de passe.
        withContext(NonCancellable) {
            supabase.auth.verifyEmailOtp(type = OtpType.Email.RECOVERY, email = email.trim(), token = code.trim())
            supabase.auth.updateUser { password = newPassword }
        }
    }

    override suspend fun signOut() {
        supabase.auth.signOut()
    }
}
