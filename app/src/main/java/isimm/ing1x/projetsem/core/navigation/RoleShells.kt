package isimm.ing1x.projetsem.core.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.compose.composable
import isimm.ing1x.projetsem.core.ui.components.ComingSoonScreen
import isimm.ing1x.projetsem.feature.account.ui.AccountScreen
import isimm.ing1x.projetsem.feature.auth.domain.model.Profile
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import isimm.ing1x.projetsem.feature.frames.ui.edit.FrameEditScreen
import isimm.ing1x.projetsem.feature.frames.ui.scan.FrameScanScreen
import isimm.ing1x.projetsem.feature.frames.ui.list.ShopFramesScreen
import isimm.ing1x.projetsem.feature.shop.ui.ShopEditScreen
import androidx.compose.material.icons.outlined.Face
import androidx.navigation.NavGraph.Companion.findStartDestination
import isimm.ing1x.projetsem.feature.catalog.ui.detail.FrameDetailScreen
import isimm.ing1x.projetsem.feature.catalog.ui.favorites.FavoritesScreen
import isimm.ing1x.projetsem.feature.catalog.ui.home.ClientHomeScreen
import isimm.ing1x.projetsem.feature.catalog.ui.list.CatalogScreen
import isimm.ing1x.projetsem.feature.tryon.TryOnScreen

private val clientTabs = listOf(
    TopLevelTab(ClientHomeRoute, "Accueil", Icons.Outlined.Home, Icons.Filled.Home),
    TopLevelTab(CatalogRoute(), "Catalogue", Icons.Outlined.Search, Icons.Filled.Search),
    TopLevelTab(FavoritesRoute, "Favoris", Icons.Outlined.FavoriteBorder, Icons.Filled.Favorite),
    TopLevelTab(CartRoute, "Panier", Icons.Outlined.ShoppingCart, Icons.Filled.ShoppingCart),
    TopLevelTab(AccountRoute, "Profil", Icons.Outlined.Person, Icons.Filled.Person),
)

private val opticienTabs = listOf(
    TopLevelTab(DashboardRoute, "Accueil", Icons.Outlined.Dashboard, Icons.Filled.Dashboard),
    TopLevelTab(ShopFramesRoute, "Articles", Icons.Outlined.Inventory2, Icons.Filled.Inventory2),
    TopLevelTab(ShopOrdersRoute, "Commandes", Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
    TopLevelTab(ShopProfileRoute, "Boutique", Icons.Outlined.Storefront, Icons.Filled.Storefront),
    TopLevelTab(AccountRoute, "Profil", Icons.Outlined.Person, Icons.Filled.Person),
)

/** Espace client (le panier arrive en Phase 5, l'analyse du visage en Phase 7). */
@Composable
fun ClientShell(profile: Profile, onSignOut: () -> Unit) {
    TabsScaffold(tabs = clientTabs, startDestination = ClientHomeRoute) { navController ->
        val openFrame: (String) -> Unit = { id -> navController.navigate(FrameDetailRoute(id)) }
        val openCatalog: () -> Unit = {
            navController.navigate(CatalogRoute()) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
        composable<ClientHomeRoute> {
            ClientHomeScreen(
                userName = profile.fullName,
                onOpenFrame = openFrame,
                onOpenCatalog = openCatalog,
                onOpenShop = { shopId -> navController.navigate(CatalogRoute(shopId)) },
                onAnalyzeFace = { navController.navigate(FaceAnalysisRoute) },
            )
        }
        composable<CatalogRoute> { CatalogScreen(onOpenFrame = openFrame) }
        composable<FavoritesRoute> { FavoritesScreen(onOpenFrame = openFrame, onBrowse = openCatalog) }
        composable<CartRoute> {
            ComingSoonScreen("Panier", "Vos articles et la validation de commande.", Icons.Outlined.ShoppingCart)
        }
        composable<AccountRoute> { AccountScreen(profile = profile, onSignOut = onSignOut) }
        composable<FrameDetailRoute> {
            FrameDetailScreen(
                onBack = { navController.popBackStack() },
                onTryOn = { id -> navController.navigate(TryOnRoute(id)) },
                onOpenFrame = openFrame,
            )
        }
        composable<TryOnRoute> { TryOnScreen(onBack = { navController.popBackStack() }) }
        composable<FaceAnalysisRoute> {
            ComingSoonScreen("Forme du visage", "Analyse de votre visage par la caméra.", Icons.Outlined.Face)
        }
    }
}

/**
 * Espace opticien. Sans boutique, il démarre sur l'onglet « Boutique » :
 * la publication d'articles est de toute façon refusée côté base tant que
 * la boutique n'existe pas (politique RLS sur frames).
 *
 * [onShopCreated] : recharge la session (hasShop devient vrai).
 */
@Composable
fun OpticienShell(profile: Profile, hasShop: Boolean, onShopCreated: () -> Unit, onSignOut: () -> Unit) {
    // Destination de départ figée à l'ouverture : la changer après la création
    // de la boutique réinitialiserait la navigation.
    val startDestination = remember { if (hasShop) DashboardRoute else ShopProfileRoute }
    TabsScaffold(tabs = opticienTabs, startDestination = startDestination) { navController ->
        composable<DashboardRoute> {
            ComingSoonScreen("Tableau de bord", "Ventes, chiffre d'affaires et avis.", Icons.Outlined.Dashboard)
        }
        composable<ShopFramesRoute> {
            ShopFramesScreen(
                onAddFrame = { navController.navigate(FrameEditRoute()) },
                onOpenFrame = { id -> navController.navigate(FrameEditRoute(id)) },
                onGoToShop = { navController.navigate(ShopProfileRoute) { launchSingleTop = true } },
            )
        }
        composable<FrameEditRoute> { entry ->
            // Résultat renvoyé par l'écran de numérisation (cf. FrameScanRoute).
            val modelUpdated by entry.savedStateHandle
                .getStateFlow(RESULT_MODEL_UPDATED, false)
                .collectAsStateWithLifecycle()
            FrameEditScreen(
                onBack = { navController.popBackStack() },
                onScan = { id -> navController.navigate(FrameScanRoute(id)) },
                modelUpdated = modelUpdated,
                onModelUpdateHandled = { entry.savedStateHandle[RESULT_MODEL_UPDATED] = false },
            )
        }
        composable<FrameScanRoute> {
            FrameScanScreen(
                onBack = { navController.popBackStack() },
                onModelSaved = {
                    navController.previousBackStackEntry?.savedStateHandle?.set(RESULT_MODEL_UPDATED, true)
                    navController.popBackStack()
                },
            )
        }
        composable<ShopOrdersRoute> {
            ComingSoonScreen("Commandes", "Les commandes reçues et leur suivi.", Icons.AutoMirrored.Outlined.ReceiptLong)
        }
        composable<ShopProfileRoute> {
            ShopEditScreen(onShopCreated = onShopCreated)
        }
        composable<AccountRoute> { AccountScreen(profile = profile, onSignOut = onSignOut) }
    }
}
