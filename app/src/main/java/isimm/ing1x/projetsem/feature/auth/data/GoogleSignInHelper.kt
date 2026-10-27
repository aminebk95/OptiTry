package isimm.ing1x.projetsem.feature.auth.data

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest
import java.util.UUID

/** Erreur Google déjà traduite en français (affichée telle quelle). */
class GoogleSignInException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** L'utilisateur a fermé le sélecteur de compte : ce n'est pas une erreur. */
class GoogleSignInCancelledException : Exception("Connexion Google annulée")

/** ID token Google + nonce en clair à transmettre à Supabase. */
data class GoogleIdToken(val idToken: String, val rawNonce: String)

/**
 * Obtient un ID token Google via Credential Manager.
 *
 * Nonce (protection contre le rejeu) : Google reçoit le HASH SHA-256 du
 * nonce et l'inscrit dans le token ; Supabase reçoit le nonce EN CLAIR, le
 * hache à son tour et vérifie la correspondance.
 *
 * [webClientId] : client OAuth de type « Application Web » (le même que dans
 * Supabase), et non le client « Android ».
 */
class GoogleSignInHelper(private val webClientId: String) {

    val isConfigured: Boolean get() = webClientId.isNotBlank()

    suspend fun requestIdToken(activityContext: Context): GoogleIdToken {
        if (!isConfigured) {
            throw GoogleSignInException(
                "Connexion Google non configurée (GOOGLE_WEB_CLIENT_ID manquant dans local.properties)."
            )
        }
        val rawNonce = UUID.randomUUID().toString()
        val option = GetSignInWithGoogleOption.Builder(serverClientId = webClientId)
            .setNonce(sha256(rawNonce))
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()

        val credential = try {
            CredentialManager.create(activityContext).getCredential(activityContext, request).credential
        } catch (e: GetCredentialCancellationException) {
            throw GoogleSignInCancelledException()
        } catch (e: NoCredentialException) {
            throw GoogleSignInException("Aucun compte Google disponible sur cet appareil.", e)
        } catch (e: GetCredentialException) {
            throw GoogleSignInException("Connexion Google impossible : ${e.type}", e)
        }

        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            throw GoogleSignInException("Réponse inattendue de Google.")
        }
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        return GoogleIdToken(idToken = idToken, rawNonce = rawNonce)
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
