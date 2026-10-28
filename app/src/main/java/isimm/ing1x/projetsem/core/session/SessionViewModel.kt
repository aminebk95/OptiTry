package isimm.ing1x.projetsem.core.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.auth.domain.AuthState
import isimm.ing1x.projetsem.feature.auth.domain.ProfileRepository
import isimm.ing1x.projetsem.feature.auth.domain.model.Profile
import isimm.ing1x.projetsem.feature.auth.domain.model.UserRole
import isimm.ing1x.projetsem.feature.cart.domain.CartRepository
import isimm.ing1x.projetsem.feature.catalog.domain.FavoritesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

/** Où doit aller l'utilisateur au démarrage (et après chaque changement de session). */
sealed interface SessionState {
    data object Loading : SessionState
    data object SignedOut : SessionState
    /** Première connexion : le rôle n'a pas encore été choisi. */
    data class NeedsRole(val profile: Profile) : SessionState
    data class Client(val profile: Profile) : SessionState
    data class Opticien(val profile: Profile, val hasShop: Boolean) : SessionState
    data class Admin(val profile: Profile) : SessionState
    data class Error(val message: String) : SessionState
}

/**
 * Aiguillage global : observe la session Supabase (restaurée automatiquement
 * depuis l'appareil), charge le profil et en déduit l'espace à afficher.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModel(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val favoritesRepository: FavoritesRepository,
    private val cartRepository: CartRepository,
) : ViewModel() {

    // Incrémenté pour forcer un rechargement du profil (rôle choisi, boutique créée…)
    private val reloadTrigger = MutableStateFlow(0)

    // Utilisateur dont l'espace est déjà affiché : un simple rechargement ne
    // repasse pas par l'écran « Chargement… » (qui détruirait la navigation).
    private var displayedUserId: String? = null

    val state: StateFlow<SessionState> =
        combine(authRepository.authState, reloadTrigger) { auth, _ -> auth }
            .transformLatest { auth ->
                if (auth !is AuthState.SignedIn) displayedUserId = null
                when (auth) {
                    AuthState.Loading -> emit(SessionState.Loading)
                    AuthState.SignedOut -> emit(SessionState.SignedOut)
                    is AuthState.RefreshFailed -> emit(
                        SessionState.Error("Connexion au serveur impossible. Vérifiez votre accès à Internet.")
                    )
                    is AuthState.SignedIn -> {
                        if (displayedUserId != auth.userId) emit(SessionState.Loading)
                        val resolved = resolve(auth.userId, auth.email)
                        displayedUserId = if (resolved is SessionState.Error) null else auth.userId
                        emit(resolved)
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, SessionState.Loading)

    private suspend fun resolve(userId: String, email: String?): SessionState =
        runCatchingCancellable {
            val profile = profileRepository.getMyProfile(userId, email)
            when (profile.role) {
                null -> SessionState.NeedsRole(profile)
                UserRole.CLIENT -> SessionState.Client(profile)
                UserRole.OPTICIEN -> SessionState.Opticien(profile, profileRepository.hasShop(userId))
                UserRole.ADMIN -> SessionState.Admin(profile)
            }
        }.getOrElse { SessionState.Error(AppError.message(it)) }

    /** Recharge le profil (après choix du rôle, création de la boutique, erreur réseau). */
    fun reload() {
        reloadTrigger.value++
    }

    fun signOut() {
        favoritesRepository.clear()
        cartRepository.clear()
        viewModelScope.launch {
            // Même en cas d'échec réseau, supabase-kt efface la session locale.
            runCatchingCancellable { authRepository.signOut() }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                SessionViewModel(
                    container.authRepository,
                    container.profileRepository,
                    container.favoritesRepository,
                    container.cartRepository,
                )
            }
        }
    }
}
