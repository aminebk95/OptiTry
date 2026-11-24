package isimm.ing1x.projetsem.core.navigation

import androidx.navigation.toRoute
import isimm.ing1x.projetsem.core.ui.components.SharedScreen
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.compose.composable
import isimm.ing1x.projetsem.feature.account.ui.AccountScreen
import isimm.ing1x.projetsem.feature.auth.domain.model.Profile
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import isimm.ing1x.projetsem.feature.frames.ui.edit.FrameEditScreen
import isimm.ing1x.projetsem.feature.frames.ui.glassesscan.GlassesScanScreen
import isimm.ing1x.projetsem.feature.frames.ui.scan.FrameScanScreen
import isimm.ing1x.projetsem.feature.frames.ui.list.ShopFramesScreen
import isimm.ing1x.projetsem.feature.shop.ui.ShopEditScreen
import androidx.navigation.NavGraph.Companion.findStartDestination
import isimm.ing1x.projetsem.feature.catalog.ui.detail.FrameDetailScreen
import isimm.ing1x.projetsem.feature.catalog.ui.favorites.FavoritesScreen
import isimm.ing1x.projetsem.feature.catalog.ui.home.ClientHomeScreen
import isimm.ing1x.projetsem.feature.catalog.ui.list.CatalogScreen
import isimm.ing1x.projetsem.feature.tryon.TryOnScreen
import isimm.ing1x.projetsem.feature.faceshape.ui.FaceAnalysisScreen
import isimm.ing1x.projetsem.feature.faceshape.ui.ml.FaceShapeScreen
import isimm.ing1x.projetsem.feature.catalog.domain.model.SortOption
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import isimm.ing1x.projetsem.OptiTryApp
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.cart.ui.CartScreen
import isimm.ing1x.projetsem.feature.dashboard.ui.DashboardScreen
import isimm.ing1x.projetsem.feature.orders.ui.checkout.CheckoutScreen
import isimm.ing1x.projetsem.feature.orders.ui.detail.OrderDetailScreen
import isimm.ing1x.projetsem.feature.orders.ui.list.OrdersListScreen

private val clientTabs = listOf(
    TopLevelTab(ClientHomeRoute, "Accueil", Icons.Outlined.Home, Icons.Filled.Home),
    TopLevelTab(CatalogRoute(), "Catalogue", Icons.Outlined.Search, Icons.Filled.Search),
    TopLevelTab(FavoritesRoute, "Favoris", Icons.Outlined.FavoriteBorder, Icons.Filled.Favorite),
    TopLevelTab(CartRoute, "Panier", Icons.Outlined.ShoppingCart, Icons.Filled.ShoppingCart),
    // Pas d'onglet « Profil » : on l'ouvre en touchant l'avatar de l'accueil, ce
    // qui laisse 2 onglets de chaque côté du bouton central (logo).
)

private val opticienTabs = listOf(
    TopLevelTab(DashboardRoute, "Accueil", Icons.Outlined.Dashboard, Icons.Filled.Dashboard),
    TopLevelTab(ShopFramesRoute, "Articles", Icons.Outlined.Inventory2, Icons.Filled.Inventory2),
    TopLevelTab(ShopOrdersRoute, "Commandes", Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
    TopLevelTab(ShopProfileRoute, "Boutique", Icons.Outlined.Storefront, Icons.Filled.Storefront),
    // Profil : via l'avatar de l'accueil (comme côté client), ce qui laisse la
    // place au « + » central (ajouter une monture).
)

/** Espace client (l'analyse du visage arrive en Phase 7). */
@Composable
fun ClientShell(profile: Profile, onSignOut: () -> Unit, onProfileChanged: () -> Unit) {
    // Badge de l'onglet Panier : compteur partagé par le dépôt du panier.
    val cartRepository = (LocalContext.current.applicationContext as OptiTryApp).container.cartRepository
    val cartCount by cartRepository.itemCount.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { runCatchingCancellable { cartRepository.refreshCount() } }

    TabsScaffold(
        tabs = clientTabs,
        startDestination = ClientHomeRoute,
        badges = mapOf(CartRoute to cartCount),
        // Bouton central (logo) : l'analyse du visage, fonction phare de l'application.
        centerAction = CenterAction("Trouver mes lunettes idéales") { it.navigate(FaceShapeRoute) },
    ) { navController ->
        val openFrame: (String) -> Unit = { id -> navController.navigate(FrameDetailRoute(id)) }
        // Ouvre un onglet comme un clic dans la barre (état de chaque onglet conservé).
        val openTab: (Any) -> Unit = { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
        val openCatalog: () -> Unit = { openTab(CatalogRoute()) }
        val openOrder: (String) -> Unit = { id -> navController.navigate(OrderDetailRoute(id, asShop = false)) }
        composable<ClientHomeRoute> {
            SharedScreen { ClientHomeScreen(
                userName = profile.fullName,
                userPhotoUrl = profile.avatarUrl,
                onOpenFrame = openFrame,
                onOpenCatalog = openCatalog,
                onOpenShop = { shopId -> navController.navigate(CatalogRoute(shopId)) },
                onAnalyzeFace = { navController.navigate(FaceShapeRoute) },
                onOpenShape = { shape -> navController.navigate(CatalogRoute(shape = shape.name)) },
                onOpenOrders = { navController.navigate(MyOrdersRoute) },
                onOpenProfile = { navController.navigate(AccountRoute) },
            ) }
        }
        composable<CatalogRoute> { SharedScreen { CatalogScreen(onOpenFrame = openFrame) } }
        composable<FavoritesRoute> { SharedScreen { FavoritesScreen(onOpenFrame = openFrame, onBrowse = openCatalog) } }
        composable<CartRoute> {
            CartScreen(
                onCheckout = { navController.navigate(CheckoutRoute) },
                onOpenFrame = openFrame,
                onBrowse = openCatalog,
            )
        }
        composable<CheckoutRoute> {
            CheckoutScreen(
                onBack = { navController.popBackStack() },
                onOpenOrders = {
                    navController.navigate(MyOrdersRoute) { popUpTo<CheckoutRoute> { inclusive = true } }
                },
                onContinueShopping = { openTab(ClientHomeRoute) },
                onOpenFrame = openFrame,
            )
        }
        composable<MyOrdersRoute> {
            OrdersListScreen(asShop = false, onOpenOrder = openOrder, onBack = { navController.popBackStack() })
        }
        composable<OrderDetailRoute> { OrderDetailScreen(onBack = { navController.popBackStack() }) }
        composable<AccountRoute> {
            AccountScreen(
                profile = profile,
                onSignOut = onSignOut,
                onOpenOrders = { navController.navigate(MyOrdersRoute) },
                onBack = { navController.popBackStack() },
                onProfileChanged = onProfileChanged,
                onOpenFavorites = { openTab(FavoritesRoute) },
                onOpenCart = { openTab(CartRoute) },
                onAnalyzeFace = { navController.navigate(FaceShapeRoute) },
            )
        }
        composable<FrameDetailRoute> { entry ->
            SharedScreen {
                FrameDetailScreen(
                    frameId = entry.toRoute<FrameDetailRoute>().frameId,
                    onBack = { navController.popBackStack() },
                    onTryOn = { id -> navController.navigate(TryOnRoute(id)) },
                    onOpenFrame = openFrame,
                    onOpenCart = { openTab(CartRoute) },
                )
            }
        }
        composable<TryOnRoute> {
            // « Changer » : retour au catalogue pour essayer une autre monture.
            TryOnScreen(onBack = { navController.popBackStack() }, onChangeFrame = openCatalog)
        }
        composable<FaceShapeRoute> {
            FaceShapeScreen(
                onBack = { navController.popBackStack() },
                onOpenFrame = openFrame,
                onTryOn = { id -> navController.navigate(TryOnRoute(id)) },
                onOpenRecommendedCatalog = { navController.navigate(CatalogRoute(sort = SortOption.RECOMMENDED.name)) },
            )
        }
        // Ancienne analyse heuristique (WebView) : plus aucun point d'entrée,
        // gardée en repli (il suffit de naviguer vers FaceAnalysisRoute).
        composable<FaceAnalysisRoute> {
            FaceAnalysisScreen(
                onBack = { navController.popBackStack() },
                // Catalogue filtré « adapté à mon visage » (l'analyse quitte la pile).
                onShowSuitableFrames = {
                    navController.navigate(CatalogRoute(faceMatch = true)) {
                        popUpTo<FaceAnalysisRoute> { inclusive = true }
                    }
                },
            )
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
    TabsScaffold(
        tabs = opticienTabs,
        startDestination = startDestination,
        // Sans boutique, un article ne peut pas être publié (RLS) : on y mène d'abord.
        centerAction = CenterAction("Ajouter une monture", Icons.Filled.Add) {
            it.navigate(if (hasShop) FrameEditRoute() else ShopProfileRoute) { launchSingleTop = true }
        },
    ) { navController ->
        val openTab: (Any) -> Unit = { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
        composable<DashboardRoute> {
            DashboardScreen(
                userName = profile.fullName,
                userPhotoUrl = profile.avatarUrl,
                onOpenOrders = { openTab(ShopOrdersRoute) },
                onOpenFrame = { id -> navController.navigate(FrameEditRoute(id)) },
                onOpenFrames = { openTab(ShopFramesRoute) },
                onAddFrame = { navController.navigate(FrameEditRoute()) },
                onGoToShop = { openTab(ShopProfileRoute) },
                onOpenProfile = { navController.navigate(AccountRoute) },
            )
        }
        composable<ShopFramesRoute> {
            ShopFramesScreen(
                onAddFrame = { navController.navigate(FrameEditRoute()) },
                onOpenFrame = { id -> navController.navigate(FrameEditRoute(id)) },
                onGoToShop = { openTab(ShopProfileRoute) },
            )
        }
        composable<FrameEditRoute> { entry ->
            // Résultat renvoyé par l'écran de numérisation (cf. FrameScanRoute).
            val modelUpdated by entry.savedStateHandle
                .getStateFlow(RESULT_MODEL_UPDATED, false)
                .collectAsStateWithLifecycle()
            // Résultat du scanner de lunettes (cf. GlassesScanRoute).
            val scannedPhoto by entry.savedStateHandle
                .getStateFlow<String?>(RESULT_SCANNED_PHOTO, null)
                .collectAsStateWithLifecycle()
            FrameEditScreen(
                onBack = { navController.popBackStack() },
                onScan = { id, photoUrl -> navController.navigate(FrameScanRoute(id, photoUrl)) { launchSingleTop = true } },
                onScanGlasses = { navController.navigate(GlassesScanRoute) { launchSingleTop = true } },
                modelUpdated = modelUpdated,
                onModelUpdateHandled = { entry.savedStateHandle[RESULT_MODEL_UPDATED] = false },
                scannedPhotoPath = scannedPhoto,
                onScannedPhotoHandled = { entry.savedStateHandle[RESULT_SCANNED_PHOTO] = null },
            )
        }
        composable<GlassesScanRoute> {
            GlassesScanScreen(
                onBack = { navController.popBackStack() },
                onScanned = { path ->
                    navController.previousBackStackEntry?.savedStateHandle?.set(RESULT_SCANNED_PHOTO, path)
                    navController.popBackStack()
                },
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
            OrdersListScreen(
                asShop = true,
                onOpenOrder = { id -> navController.navigate(OrderDetailRoute(id, asShop = true)) },
            )
        }
        composable<OrderDetailRoute> { OrderDetailScreen(onBack = { navController.popBackStack() }) }
        composable<ShopProfileRoute> {
            ShopEditScreen(onShopCreated = onShopCreated)
        }
        composable<AccountRoute> {
            AccountScreen(
                profile = profile,
                onSignOut = onSignOut,
                onBack = { navController.popBackStack() },
                onProfileChanged = onShopCreated,
                onOpenOrders = { openTab(ShopOrdersRoute) },
                onOpenShop = { openTab(ShopProfileRoute) },
            )
        }
    }
}
