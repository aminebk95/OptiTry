package isimm.ing1x.projetsem.core.di

import android.content.Context
import isimm.ing1x.projetsem.BuildConfig
import isimm.ing1x.projetsem.core.supabase.SupabaseProvider
import isimm.ing1x.projetsem.feature.auth.data.GoogleSignInHelper
import isimm.ing1x.projetsem.feature.auth.data.SupabaseAuthRepository
import isimm.ing1x.projetsem.feature.auth.data.SupabaseProfileRepository
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.auth.domain.ProfileRepository

/**
 * Injection de dépendances MANUELLE (cf. docs/decisions.md, D3) : un seul
 * conteneur, créé par OptiTryApp, qui instancie le client Supabase et les
 * repositories. Les ViewModels les reçoivent via leur Factory.
 *
 * Tout est `lazy` : rien n'est créé si les clés Supabase sont absentes
 * (l'application affiche alors l'écran « configuration manquante »).
 */
class AppContainer(context: Context) {

    val isSupabaseConfigured: Boolean = SupabaseProvider.isConfigured

    private val supabase by lazy { SupabaseProvider.create() }

    val authRepository: AuthRepository by lazy {
        SupabaseAuthRepository(supabase, googleSignInHelper)
    }

    val profileRepository: ProfileRepository by lazy { SupabaseProfileRepository(supabase) }

    val googleSignInHelper: GoogleSignInHelper by lazy {
        GoogleSignInHelper(BuildConfig.GOOGLE_WEB_CLIENT_ID)
    }
}
