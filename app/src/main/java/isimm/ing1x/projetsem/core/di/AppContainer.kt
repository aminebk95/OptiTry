package isimm.ing1x.projetsem.core.di

import android.content.Context
import isimm.ing1x.projetsem.BuildConfig
import isimm.ing1x.projetsem.core.supabase.SupabaseProvider
import isimm.ing1x.projetsem.core.util.GallerySaver
import isimm.ing1x.projetsem.core.util.ImageCompressor
import isimm.ing1x.projetsem.feature.auth.data.GoogleSignInHelper
import isimm.ing1x.projetsem.feature.auth.data.SupabaseAuthRepository
import isimm.ing1x.projetsem.feature.auth.data.SupabaseProfileRepository
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.auth.domain.ProfileRepository
import isimm.ing1x.projetsem.feature.cart.data.SupabaseCartRepository
import isimm.ing1x.projetsem.feature.cart.domain.CartRepository
import isimm.ing1x.projetsem.feature.orders.data.SupabaseOrderRepository
import isimm.ing1x.projetsem.feature.orders.data.payment.CashOnDeliveryProvider
import isimm.ing1x.projetsem.feature.orders.data.payment.SimulatedCardProvider
import isimm.ing1x.projetsem.feature.orders.domain.OrderRepository
import isimm.ing1x.projetsem.feature.orders.domain.model.PaymentMethod
import isimm.ing1x.projetsem.feature.orders.domain.payment.PaymentProvider
import isimm.ing1x.projetsem.feature.dashboard.data.SupabaseDashboardRepository
import isimm.ing1x.projetsem.feature.dashboard.domain.DashboardRepository
import isimm.ing1x.projetsem.feature.reviews.data.SupabaseReviewRepository
import isimm.ing1x.projetsem.feature.reviews.domain.ReviewRepository
import isimm.ing1x.projetsem.feature.catalog.data.SupabaseCatalogRepository
import isimm.ing1x.projetsem.feature.catalog.data.SupabaseFavoritesRepository
import isimm.ing1x.projetsem.feature.catalog.domain.CatalogRepository
import isimm.ing1x.projetsem.feature.catalog.domain.FavoritesRepository
import isimm.ing1x.projetsem.feature.faceshape.data.SupabaseFaceProfileRepository
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceProfileRepository
import isimm.ing1x.projetsem.feature.faceshape.data.ml.FaceShapeAnalyzer
import isimm.ing1x.projetsem.feature.faceshape.data.ml.FaceShapeClassifier
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceShapeRecommender
import isimm.ing1x.projetsem.feature.faceshape.domain.model.FaceShapeRules
import isimm.ing1x.projetsem.feature.frames.data.SupabaseFrameRepository
import isimm.ing1x.projetsem.feature.frames.data.ml.GlassesScanner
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

    val catalogRepository: CatalogRepository by lazy {
        SupabaseCatalogRepository(supabase, frameRepository, shopRepository)
    }

    /** Unique : l'état des favoris est partagé par tous les écrans. */
    val favoritesRepository: FavoritesRepository by lazy { SupabaseFavoritesRepository(supabase) }

    val faceProfileRepository: FaceProfileRepository by lazy { SupabaseFaceProfileRepository(supabase) }

    /** Règles forme du visage -> monture (assets ml/face_shape_rules.json). */
    val faceShapeRecommender: FaceShapeRecommender by lazy {
        val text = appContext.assets.open("ml/face_shape_rules.json").bufferedReader().use { it.readText() }
        FaceShapeRecommender(FaceShapeRules.parse(text))
    }

    /** Modèle TFLite chargé une seule fois pour toute l'application. */
    val faceShapeAnalyzer: FaceShapeAnalyzer by lazy { FaceShapeAnalyzer(FaceShapeClassifier(appContext)) }

    /** Unique : le badge du panier est partagé par tous les écrans. */
    val cartRepository: CartRepository by lazy { SupabaseCartRepository(supabase) }

    val orderRepository: OrderRepository by lazy { SupabaseOrderRepository(supabase) }

    val reviewRepository: ReviewRepository by lazy { SupabaseReviewRepository(supabase) }

    val dashboardRepository: DashboardRepository by lazy { SupabaseDashboardRepository(supabase) }

    /** Moyens de paiement disponibles (point d'extension : ajouter Konnect, Flouci…). */
    val paymentProviders: Map<PaymentMethod, PaymentProvider> by lazy {
        listOf(CashOnDeliveryProvider(), SimulatedCardProvider(orderRepository)).associateBy { it.method }
    }

    val googleSignInHelper: GoogleSignInHelper by lazy {
        GoogleSignInHelper(BuildConfig.GOOGLE_WEB_CLIENT_ID)
    }

    val imageCompressor: ImageCompressor by lazy { ImageCompressor(appContext) }

    /** Scanner de lunettes (détourage ML Kit sur l'appareil + export PNG). */
    val glassesScanner: GlassesScanner by lazy { GlassesScanner(appContext) }

    val gallerySaver: GallerySaver by lazy { GallerySaver(appContext) }
}
