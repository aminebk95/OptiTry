package isimm.ing1x.projetsem.core.navigation

import androidx.compose.foundation.layout.fillMaxSize
import isimm.ing1x.projetsem.core.ui.components.SharedTransitionHost
import isimm.ing1x.projetsem.core.ui.components.softShadow
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import androidx.compose.foundation.border
import androidx.compose.runtime.remember
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import isimm.ing1x.projetsem.R
import isimm.ing1x.projetsem.core.ui.components.bounceOnIncrease

/** Onglet de la barre de navigation du bas. */
data class TopLevelTab(
    val route: Any,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

/**
 * Bouton central de la barre : logo OptiTry (client, « Analyser mon visage »)
 * ou une icône ([icon], ex. « + » pour l'opticien).
 */
data class CenterAction(
    val label: String,
    val icon: ImageVector? = null,
    val onClick: (NavHostController) -> Unit,
)

/**
 * Squelette commun aux espaces client et opticien : barre d'onglets flottante
 * en bas + NavHost. Chaque onglet conserve son état quand on change d'onglet.
 */
@Composable
fun TabsScaffold(
    tabs: List<TopLevelTab>,
    startDestination: Any,
    navController: NavHostController = rememberNavController(),
    /** Pastille numérique par onglet (clé = route), ex. nombre d'articles du panier. */
    badges: Map<Any, Int> = emptyMap(),
    centerAction: CenterAction? = null,
    builder: NavGraphBuilder.(NavHostController) -> Unit,
) {
    val tabRoutes = remember(tabs) { tabs.map { it.route } }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    // Barre visible seulement sur les écrans principaux (onglets) : les écrans
    // secondaires (détail, édition, essayage plein écran) ont toute la hauteur.
    val onTabScreen = currentDestination == null ||
        tabs.any { tab -> currentDestination.hierarchy.any { it.hasRoute(tab.route::class) } }

    // Pas de marge système ici : chaque écran gère le haut lui-même (son
    // Scaffold, ou statusBarsPadding), ce qui permet à un en-tête coloré
    // (profil) ou à la caméra de passer sous la barre d'état.
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (onTabScreen) {
                FloatingTabBar(
                    tabs = tabs,
                    currentDestination = currentDestination,
                    badges = badges,
                    onSelect = { tab ->
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    centerAction = centerAction,
                    onCenterClick = { centerAction?.onClick?.invoke(navController) },
                )
            }
        },
    ) { padding ->
        // consumeWindowInsets : les écrans avec leur propre Scaffold / TopAppBar
        // n'ajoutent pas une 2e fois la marge de la barre d'état.
        // SharedTransitionHost : la photo d'une carte peut « voler » vers la fiche.
        SharedTransitionHost(Modifier.padding(padding).consumeWindowInsets(padding)) {
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { screenEnter(tabRoutes) },
            exitTransition = { screenExit(tabRoutes) },
            popEnterTransition = { screenPopEnter(tabRoutes) },
            popExitTransition = { screenPopExit(tabRoutes) },
        ) {
            builder(navController)
        }
        }
    }
}

/**
 * Barre en pilule blanche qui flotte au-dessus du fond : icônes seules (le nom
 * de l'onglet est lu par TalkBack), onglet actif dans une pastille bleutée,
 * bouton central plein aux couleurs de la marque.
 */
@Composable
private fun FloatingTabBar(
    tabs: List<TopLevelTab>,
    currentDestination: NavDestination?,
    badges: Map<Any, Int>,
    onSelect: (TopLevelTab) -> Unit,
    centerAction: CenterAction?,
    onCenterClick: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .softShadow(CircleShape, elevation = 20.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape)
                .padding(horizontal = 8.dp),
        ) {
            val middle = tabs.size / 2
            tabs.forEachIndexed { index, tab ->
                if (centerAction != null && index == middle) CenterButton(centerAction.label, centerAction.icon, onCenterClick)
                val selected = currentDestination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
                TabButton(tab, selected, badges[tab.route] ?: 0) { onSelect(tab) }
            }
        }
    }
}

@Composable
private fun TabButton(tab: TopLevelTab, selected: Boolean, count: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (selected) colors.secondaryContainer else colors.surfaceContainerLowest)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .semantics { contentDescription = tab.label },
    ) {
        BadgedBox(
            badge = { if (count > 0) Badge { Text("$count") } },
            modifier = Modifier.bounceOnIncrease(count),
        ) {
            Icon(
                if (selected) tab.selectedIcon else tab.icon,
                contentDescription = null,
                tint = if (selected) colors.primary else colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CenterButton(label: String, icon: ImageVector?, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            // Marine de la marque dans les deux thèmes (le « primary » du thème
            // sombre est un bleu clair : logo blanc illisible dessus).
            .background(MaterialTheme.extraColors.brand)
            // Filet champagne : le bouton central est le « bijou » de la barre.
            .border(2.dp, MaterialTheme.extraColors.brandGold.copy(alpha = 0.7f), CircleShape)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.extraColors.onBrand, modifier = Modifier.size(28.dp))
        } else {
            Image(painterResource(R.drawable.optitry_glyph), contentDescription = null, modifier = Modifier.size(30.dp))
        }
    }
}
