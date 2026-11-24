package isimm.ing1x.projetsem.core.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import isimm.ing1x.projetsem.OptiTryApp
import isimm.ing1x.projetsem.core.session.SessionState
import isimm.ing1x.projetsem.core.session.SessionViewModel
import isimm.ing1x.projetsem.core.ui.components.EmptyView
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.feature.auth.ui.login.LoginScreen
import isimm.ing1x.projetsem.feature.auth.ui.register.RegisterScreen
import isimm.ing1x.projetsem.feature.auth.ui.reset.ResetPasswordScreen
import androidx.navigation.toRoute
import androidx.compose.foundation.isSystemInDarkTheme
import isimm.ing1x.projetsem.feature.auth.ui.components.StatusBarIcons
import isimm.ing1x.projetsem.feature.auth.ui.role.RoleChoiceScreen

/**
 * Racine de l'interface : affiche l'espace correspondant à l'état de la
 * session. Chaque espace a son propre NavHost (pile de navigation séparée) :
 * à la déconnexion, toute la pile de l'espace est simplement abandonnée.
 */
@Composable
fun RootScreen() {
    val container = (LocalContext.current.applicationContext as OptiTryApp).container
    if (!container.isSupabaseConfigured) {
        MissingConfigScreen()
        return
    }

    val sessionViewModel: SessionViewModel = viewModel(factory = SessionViewModel.Factory)
    val session by sessionViewModel.state.collectAsStateWithLifecycle()

    // Hors des écrans de connexion (bandeau marine, icônes blanches) : icônes
    // de la barre d'état selon le thème.
    if (session !is SessionState.SignedOut) StatusBarIcons(darkIcons = !isSystemInDarkTheme())

    // contentKey : on n'anime que les changements d'ESPACE, pas les mises à
    // jour internes (ex. Opticien(hasShop=false) -> Opticien(hasShop=true)).
    AnimatedContent(
        targetState = session,
        contentKey = { it::class },
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "session",
    ) { state ->
        when (state) {
            SessionState.Loading -> LoadingView(message = "Chargement…")
            SessionState.SignedOut -> AuthNavHost()
            is SessionState.Error -> ErrorView(state.message, onRetry = sessionViewModel::reload)
            is SessionState.NeedsRole -> RoleChoiceScreen(
                userName = state.profile.fullName,
                onRoleChosen = sessionViewModel::reload,
                onSignOut = sessionViewModel::signOut,
            )
            is SessionState.Client -> ClientShell(
                profile = state.profile,
                onSignOut = sessionViewModel::signOut,
                onProfileChanged = sessionViewModel::reload,
            )
            is SessionState.Opticien -> OpticienShell(
                profile = state.profile,
                hasShop = state.hasShop,
                onShopCreated = sessionViewModel::reload,
                onSignOut = sessionViewModel::signOut,
            )
            is SessionState.Admin -> Scaffold { padding ->
                EmptyView(
                    title = "Compte administrateur",
                    message = "L'administration se fait depuis le tableau de bord Supabase.",
                    icon = Icons.Outlined.AdminPanelSettings,
                    actionLabel = "Se déconnecter",
                    onAction = sessionViewModel::signOut,
                    modifier = Modifier.padding(padding),
                )
            }
        }
    }
}

@Composable
private fun AuthNavHost() {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = LoginRoute,
        enterTransition = { screenEnter() },
        exitTransition = { screenExit() },
        popEnterTransition = { screenPopEnter() },
        popExitTransition = { screenPopExit() },
    ) {
        composable<LoginRoute> {
            LoginScreen(
                onNavigateToRegister = { navController.navigate(RegisterRoute) },
                onForgotPassword = { email -> navController.navigate(ResetPasswordRoute(email)) },
            )
        }
        composable<ResetPasswordRoute> { entry ->
            ResetPasswordScreen(
                initialEmail = entry.toRoute<ResetPasswordRoute>().email,
                onBack = { navController.popBackStack() },
            )
        }
        composable<RegisterRoute> {
            RegisterScreen(onBack = { navController.popBackStack() })
        }
    }
}

/** Clés Supabase absentes de local.properties : message explicite plutôt qu'un crash. */
@Composable
private fun MissingConfigScreen() {
    Scaffold { padding ->
        EmptyView(
            title = "Configuration manquante",
            message = "Ajoutez SUPABASE_URL et SUPABASE_ANON_KEY dans local.properties, " +
                "puis relancez la compilation (voir docs/configuration.md).",
            icon = Icons.Outlined.Settings,
            modifier = Modifier.padding(padding),
        )
    }
}
