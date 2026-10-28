package isimm.ing1x.projetsem.core.navigation

import kotlinx.serialization.Serializable

// Routes typées (Navigation Compose 2.8+ : objets sérialisables).

// --- Authentification
@Serializable object LoginRoute
@Serializable object RegisterRoute

// --- Espace client
@Serializable object ClientHomeRoute
@Serializable object CatalogRoute
@Serializable object FavoritesRoute
@Serializable object CartRoute

// --- Espace opticien
@Serializable object DashboardRoute
@Serializable object ShopFramesRoute
@Serializable object ShopOrdersRoute
@Serializable object ShopProfileRoute
/** Création (frameId null) ou modification d'un article. */
@Serializable data class FrameEditRoute(val frameId: String? = null)

// --- Commun
@Serializable object AccountRoute
