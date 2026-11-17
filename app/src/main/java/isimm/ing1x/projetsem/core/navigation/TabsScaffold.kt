package isimm.ing1x.projetsem.core.navigation

import isimm.ing1x.projetsem.core.ui.components.bounceOnIncrease
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

/** Onglet de la barre de navigation du bas. */
data class TopLevelTab(
    val route: Any,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

/**
 * Squelette commun aux espaces client et opticien : barre d'onglets en bas
 * + NavHost. Chaque onglet conserve son état quand on change d'onglet.
 */
@Composable
fun TabsScaffold(
    tabs: List<TopLevelTab>,
    startDestination: Any,
    navController: NavHostController = rememberNavController(),
    /** Pastille numérique par onglet (clé = route), ex. nombre d'articles du panier. */
    badges: Map<Any, Int> = emptyMap(),
    builder: NavGraphBuilder.(NavHostController) -> Unit,
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    // Barre visible seulement sur les écrans principaux (onglets) : les écrans
    // secondaires (détail, édition, essayage plein écran) ont toute la hauteur.
    val onTabScreen = currentDestination == null ||
        tabs.any { tab -> currentDestination.hierarchy.any { it.hasRoute(tab.route::class) } }

    Scaffold(
        bottomBar = {
            if (onTabScreen) NavigationBar {
                tabs.forEach { tab ->
                    val selected = currentDestination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            val count = badges[tab.route] ?: 0
                            BadgedBox(
                                badge = { if (count > 0) Badge { Text("$count") } },
                                modifier = Modifier.bounceOnIncrease(count),
                            ) {
                                Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null)
                            }
                        },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        // consumeWindowInsets : les écrans avec leur propre Scaffold / TopAppBar
        // n'ajoutent pas une 2e fois la marge de la barre d'état.
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            builder(navController)
        }
    }
}
