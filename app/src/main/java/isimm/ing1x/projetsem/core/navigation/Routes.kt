package isimm.ing1x.projetsem.core.navigation

import kotlinx.serialization.Serializable

// Routes typées (Navigation Compose 2.8+ : objets sérialisables).

// --- Authentification
@Serializable object LoginRoute
@Serializable object RegisterRoute
/** [email] : celui déjà saisi sur l'écran de connexion, pour ne pas le retaper. */
@Serializable data class ResetPasswordRoute(val email: String = "")

// --- Espace client
@Serializable object ClientHomeRoute
/** Catalogue, éventuellement filtré sur une boutique ou « adapté à mon visage » (après l'analyse). */
/** [shape] : nom d'une FrameShape pour ouvrir le catalogue déjà filtré (accueil « Par forme »). */
/** [sort] : nom d'un SortOption (ex. « RECOMMENDED » depuis le résultat de l'analyse). */
@Serializable data class CatalogRoute(
    val shopId: String? = null,
    val faceMatch: Boolean = false,
    val shape: String? = null,
    val sort: String? = null,
)
@Serializable object FavoritesRoute
@Serializable object CartRoute
@Serializable data class FrameDetailRoute(val frameId: String)
/** Essayage virtuel (plein écran, sans barre d'onglets). */
@Serializable data class TryOnRoute(val frameId: String)
/** Analyse de la forme du visage (plein écran). */
/** Ancienne analyse heuristique (module web) : débranchée, gardée en repli. */
@Serializable object FaceAnalysisRoute
/** « Trouver mes lunettes idéales » : selfie + modèle de forme du visage sur l'appareil. */
@Serializable object FaceShapeRoute
/** Validation du panier (réception, paiement, confirmation). */
@Serializable object CheckoutRoute
@Serializable object MyOrdersRoute

// --- Espace opticien
@Serializable object DashboardRoute
@Serializable object ShopFramesRoute
@Serializable object ShopOrdersRoute
@Serializable object ShopProfileRoute
/** Création (frameId null) ou modification d'un article. */
@Serializable data class FrameEditRoute(val frameId: String? = null)
/**
 * Numérisation d'une vraie monture (page web add-frame). [autoPhotoUrl] :
 * photo du scanner de lunettes, modèle 3D généré automatiquement.
 */
@Serializable data class FrameScanRoute(val frameId: String, val autoPhotoUrl: String? = null)

/** Clé de résultat : l'écran de numérisation a modifié le modèle 3D de l'article. */
const val RESULT_MODEL_UPDATED = "model_updated"

/** Scanner de lunettes « façon CamScanner » : photo -> détourage -> recadrage. */
@Serializable object GlassesScanRoute

/** Clé de résultat : chemin du PNG détouré produit par le scanner de lunettes. */
const val RESULT_SCANNED_PHOTO = "scanned_photo"

// --- Commun
/** Détail d'une commande, vue client ou vue opticien ([asShop]). */
@Serializable data class OrderDetailRoute(val orderId: String, val asShop: Boolean)
@Serializable object AccountRoute
