package isimm.ing1x.projetsem.core.di

import android.content.Context
import isimm.ing1x.projetsem.BuildConfig
import isimm.ing1x.projetsem.core.supabase.SupabaseProvider
import isimm.ing1x.projetsem.core.util.ImageCompressor
import isimm.ing1x.projetsem.feature.auth.data.GoogleSignInHelper
import isimm.ing1x.projetsem.feature.auth.data.SupabaseAuthRepository
import isimm.ing1x.projetsem.feature.auth.data.SupabaseProfileRepository
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.auth.domain.ProfileRepository
import isimm.ing1x.projetsem.feature.frames.data.SupabaseFrameRepository
import isimm.ing1x.projetsem.feature.frames.domain.FrameRepository
import isimm.ing1x.projetsem.feature.shop.data.SupabaseShopRepository
import isimm.ing1x.projetsem.feature.shop.domain.ShopRepository

/**
 * Injection de dépendances MANUELLE (cf. docs/decisions.md, D3) : un seul
 * conteneur, créé par OptiTryApp, qui instancie le client Supabase et les
 * repositories. Les ViewModels les reçoivent via leur Factory.
 *
 * Tout est `lazy` : rien n'est créé si les clés Supabase sont absentes
 * (l'application affiche alors l'écran « configuration manquante »).
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val isSupabaseConfigured: Boolean = SupabaseProvider.isConfigured

    private val supabase by lazy { SupabaseProvider.create() }

    val authRepository: AuthRepository by lazy {
        SupabaseAuthRepository(supabase, googleSignInHelper)
    }

    val profileRepository: ProfileRepository by lazy { SupabaseProfileRepository(supabase) }

    val shopRepository: ShopRepository by lazy { SupabaseShopRepository(supabase) }

    val frameRepository: FrameRepository by lazy { SupabaseFrameRepository(supabase) }

    val googleSignInHelper: GoogleSignInHelper by lazy {
        GoogleSignInHelper(BuildConfig.GOOGLE_WEB_CLIENT_ID)
    }

    val imageCompressor: ImageCompressor by lazy { ImageCompressor(appContext) }
}
