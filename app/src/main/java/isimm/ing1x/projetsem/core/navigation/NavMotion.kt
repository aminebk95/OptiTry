package isimm.ing1x.projetsem.core.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import isimm.ing1x.projetsem.core.ui.components.EmphasizedAccelerate
import isimm.ing1x.projetsem.core.ui.components.EmphasizedDecelerate

/*
 * Transitions d'écran (Material 3) :
 *  - d'un écran à l'écran suivant : « axe partagé » horizontal — le nouvel
 *    écran glisse d'un dixième de largeur en apparaissant, l'ancien recule
 *    légèrement en s'effaçant (et l'inverse au retour) ;
 *  - entre deux onglets : simple fondu enchaîné (« fade through »), car les
 *    onglets sont des frères, pas une progression.
 * Si les animations sont désactivées dans Android, tout est instantané.
 */

private const val ENTER_MS = 400
private const val EXIT_MS = 200

private typealias Scope = AnimatedContentTransitionScope<NavBackStackEntry>

/** Vrai si l'on passe d'un onglet principal à un autre. */
private fun Scope.isTabSwitch(tabRoutes: List<Any>): Boolean {
    fun NavBackStackEntry.isTab() = tabRoutes.any { route -> destination.hierarchy.any { it.hasRoute(route::class) } }
    return initialState.isTab() && targetState.isTab()
}

fun Scope.screenEnter(tabRoutes: List<Any> = emptyList()): EnterTransition =
    if (isTabSwitch(tabRoutes)) {
        fadeIn(tween(220, delayMillis = 90)) + scaleIn(tween(220, delayMillis = 90), initialScale = 0.98f)
    } else {
        slideInHorizontally(tween(ENTER_MS, easing = EmphasizedDecelerate)) { it / 10 } +
            fadeIn(tween(ENTER_MS, easing = EmphasizedDecelerate))
    }

fun Scope.screenExit(tabRoutes: List<Any> = emptyList()): ExitTransition =
    if (isTabSwitch(tabRoutes)) {
        fadeOut(tween(90))
    } else {
        slideOutHorizontally(tween(EXIT_MS, easing = EmphasizedAccelerate)) { -it / 20 } + fadeOut(tween(EXIT_MS))
    }

fun Scope.screenPopEnter(tabRoutes: List<Any> = emptyList()): EnterTransition =
    if (isTabSwitch(tabRoutes)) {
        fadeIn(tween(220, delayMillis = 90))
    } else {
        slideInHorizontally(tween(ENTER_MS, easing = EmphasizedDecelerate)) { -it / 20 } +
            fadeIn(tween(ENTER_MS, easing = EmphasizedDecelerate))
    }

fun Scope.screenPopExit(tabRoutes: List<Any> = emptyList()): ExitTransition =
    if (isTabSwitch(tabRoutes)) {
        fadeOut(tween(90))
    } else {
        slideOutHorizontally(tween(EXIT_MS, easing = EmphasizedAccelerate)) { it / 10 } + fadeOut(tween(EXIT_MS))
    }
