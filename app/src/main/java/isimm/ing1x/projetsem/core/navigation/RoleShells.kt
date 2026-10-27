package isimm.ing1x.projetsem.core.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.runtime.Composable
import androidx.navigation.compose.composable
import isimm.ing1x.projetsem.core.ui.components.ComingSoonScreen
import isimm.ing1x.projetsem.feature.account.ui.AccountScreen
import isimm.ing1x.projetsem.feature.auth.domain.model.Profile

private val clientTabs = listOf(
    TopLevelTab(ClientHomeRoute, "Accueil", Icons.Outlined.Home, Icons.Filled.Home),
    TopLevelTab(CatalogRoute, "Catalogue", Icons.Outlined.Search, Icons.Filled.Search),
    TopLevelTab(FavoritesRoute, "Favoris", Icons.Outlined.FavoriteBorder, Icons.Filled.Favorite),
    TopLevelTab(CartRoute, "Panier", Icons.Outlined.ShoppingCart, Icons.Filled.ShoppingCart),
    TopLevelTab(AccountRoute, "Profil", Icons.Outlined.Person, Icons.Filled.Person),
)

private val opticienTabs = listOf(
    TopLevelTab(DashboardRoute, "Accueil", Icons.Outlined.Dashboard, Icons.Filled.Dashboard),
    TopLevelTab(ShopFramesRoute, "Articles", Icons.Outlined.Inventory2, Icons.Filled.Inventory2),
    TopLevelTab(ShopOrdersRoute, "Commandes", Icons.Outlined.ReceiptLong, Icons.Filled.ReceiptLong),
    TopLevelTab(ShopProfileRoute, "Boutique", Icons.Outlined.Storefront, Icons.Filled.Storefront),
    TopLevelTab(AccountRoute, "Profil", Icons.Outlined.Person, Icons.Filled.Person),
)

/** Espace client. Les écrans « bientôt disponibles » sont remplis aux phases 4 à 7. */
@Composable
fun ClientShell(profile: Profile, onSignOut: () -> Unit) {
    TabsScaffold(tabs = clientTabs, startDestination = ClientHomeRoute) {
        composable<ClientHomeRoute> {
            ComingSoonScreen("Accueil", "Recommandations personnalisées, nouveautés et boutiques.", Icons.Outlined.Home)
        }
        composable<CatalogRoute> {
            ComingSoonScreen("Catalogue", "Recherche et filtres des montures.", Icons.Outlined.Search)
        }
        composable<FavoritesRoute> {
            ComingSoonScreen("Favoris", "Les montures que vous avez aimées.", Icons.Outlined.FavoriteBorder)
        }
        composable<CartRoute> {
            ComingSoonScreen("Panier", "Vos articles et la validation de commande.", Icons.Outlined.ShoppingCart)
        }
        composable<AccountRoute> { AccountScreen(profile = profile, onSignOut = onSignOut) }
    }
}

/**
 * Espace opticien. Sans boutique, il démarre sur l'onglet « Boutique » :
 * la publication d'articles est de toute façon refusée côté base tant que
 * la boutique n'existe pas (politique RLS sur frames).
 */
@Composable
fun OpticienShell(profile: Profile, hasShop: Boolean, onSignOut: () -> Unit) {
    TabsScaffold(
        tabs = opticienTabs,
        startDestination = if (hasShop) DashboardRoute else ShopProfileRoute,
    ) {
        composable<DashboardRoute> {
            ComingSoonScreen("Tableau de bord", "Ventes, chiffre d'affaires et avis.", Icons.Outlined.Dashboard)
        }
        composable<ShopFramesRoute> {
            ComingSoonScreen("Mes articles", "Ajout, modification et modèles 3D de vos montures.", Icons.Outlined.Inventory2)
        }
        composable<ShopOrdersRoute> {
            ComingSoonScreen("Commandes", "Les commandes reçues et leur suivi.", Icons.Outlined.ReceiptLong)
        }
        composable<ShopProfileRoute> {
            ComingSoonScreen(
                "Ma boutique",
                if (hasShop) "Modification du profil de votre boutique."
                else "Complétez le profil de votre boutique pour pouvoir publier vos montures.",
                Icons.Outlined.Storefront,
            )
        }
        composable<AccountRoute> { AccountScreen(profile = profile, onSignOut = onSignOut) }
    }
}
