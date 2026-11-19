package isimm.ing1x.projetsem.core.util

import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import isimm.ing1x.projetsem.feature.auth.data.GoogleSignInException
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Traduit toute exception (Supabase, réseau, Google) en message français
 * affichable. Les fonctions SQL lèvent des erreurs préfixées par un code
 * (ex. « STOCK_INSUFFISANT: ... », cf. supabase/README.md).
 */
object AppError {

    private const val NETWORK = "Connexion impossible. Vérifiez votre accès à Internet."
    private const val UNKNOWN = "Une erreur inattendue est survenue. Réessayez."

    /** Codes métier levés par les fonctions Postgres -> message utilisateur. */
    private val businessCodes = mapOf(
        "NON_AUTHENTIFIE" to "Votre session a expiré. Reconnectez-vous.",
        "ROLE_INVALIDE" to "Ce rôle ne peut pas être choisi.",
        "ROLE_DEJA_DEFINI" to "Votre rôle est déjà défini et ne peut plus être modifié.",
        "ROLE_CLIENT_REQUIS" to "Seul un compte client peut passer commande.",
        "ROLE_OPTICIEN_REQUIS" to "Seul un compte opticien peut créer une boutique.",
        "PANIER_VIDE" to "Votre panier est vide.",
        "ADRESSE_REQUISE" to "Indiquez une adresse de livraison.",
        "TELEPHONE_REQUIS" to "Ajoutez votre numéro de téléphone : l'opticien en a besoin pour vous joindre.",
        "ARTICLE_INDISPONIBLE" to "Un article n'est plus en vente.",
        "STOCK_INSUFFISANT" to "Stock insuffisant pour un article.",
        "COMMANDE_INTROUVABLE" to "Commande introuvable.",
        "ACCES_REFUSE" to "Action non autorisée.",
        "TRANSITION_INTERDITE" to "Ce changement de statut n'est pas autorisé.",
    )

    /** Suppression refusée car la ligne est référencée (ex. monture déjà vendue). */
    fun isForeignKeyViolation(error: Throwable): Boolean {
        val rest = error as? RestException ?: return false
        val text = listOfNotNull(rest.error, rest.description).joinToString(" ").lowercase()
        return "foreign key" in text || "23503" in text
    }

    fun message(error: Throwable): String = when (error) {
        is GoogleSignInException -> error.message ?: UNKNOWN
        is RestException -> restMessage(error)
        is HttpRequestException, is IOException -> NETWORK
        else -> if (error.cause is IOException) NETWORK else UNKNOWN
    }

    private fun restMessage(error: RestException): String {
        val text = listOfNotNull(error.error, error.description).joinToString(" ")
        val lower = text.lowercase()

        // Erreur métier d'une fonction SQL : « CODE: détail »
        businessCodes.entries.firstOrNull { text.contains(it.key) }?.let { (code, label) ->
            val detail = text.substringAfter("$code:", "").substringBefore('\n').trim()
            return if (detail.isNotEmpty() && code in setOf("STOCK_INSUFFISANT", "ARTICLE_INDISPONIBLE")) {
                "$label ($detail)"
            } else {
                label
            }
        }

        return when {
            "invalid_credentials" in lower || "invalid login credentials" in lower ->
                "Email ou mot de passe incorrect."
            "user_already_exists" in lower || "email_exists" in lower || "already registered" in lower ->
                "Un compte existe déjà avec cet email."
            "weak_password" in lower || "password should" in lower ->
                "Mot de passe trop faible."
            "email_not_confirmed" in lower || "email not confirmed" in lower ->
                "Email non confirmé : cliquez sur le lien reçu par email."
            "otp_expired" in lower || "token has expired or is invalid" in lower ->
                "Code incorrect ou expiré. Vérifiez-le ou demandez-en un nouveau."
            "same_password" in lower || "different from the old password" in lower ->
                "Choisissez un mot de passe différent de l'ancien."
            "rate limit" in lower || "over_email_send_rate_limit" in lower ->
                "Trop de tentatives. Réessayez dans quelques minutes."
            "provider is not enabled" in lower || "provider_disabled" in lower ->
                "La connexion Google n'est pas activée dans Supabase."
            "nonce" in lower ->
                "Échec de la vérification du compte Google. Réessayez."
            "foreign key" in lower || "23503" in lower ->
                "Impossible : cet élément est utilisé ailleurs (par exemple dans une commande)."
            "row-level security" in lower || "permission denied" in lower ->
                "Action non autorisée."
            "jwt" in lower && "expired" in lower ->
                "Votre session a expiré. Reconnectez-vous."
            else -> error.description ?: UNKNOWN
        }
    }
}

/**
 * Comme runCatching, mais laisse passer l'annulation des coroutines
 * (sinon un écran quitté pendant un chargement afficherait une erreur).
 */
inline fun <T> runCatchingCancellable(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }
