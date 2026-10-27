package isimm.ing1x.projetsem.feature.auth.ui.login

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.auth.data.GoogleSignInCancelledException
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.auth.domain.CredentialsValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val emailError: String? = null,
    val passwordError: String? = null,
    val isLoading: Boolean = false,
    val isGoogleLoading: Boolean = false,
    val errorMessage: String? = null,
) {
    val isBusy: Boolean get() = isLoading || isGoogleLoading
}

/**
 * Connexion. En cas de succès, rien à faire ici : la session change et
 * SessionViewModel redirige automatiquement vers le bon espace.
 */
class LoginViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) =
        _uiState.update { it.copy(email = value, emailError = null, errorMessage = null) }

    fun onPasswordChange(value: String) =
        _uiState.update { it.copy(password = value, passwordError = null, errorMessage = null) }

    fun dismissError() = _uiState.update { it.copy(errorMessage = null) }

    fun signIn() {
        val state = _uiState.value
        if (state.isBusy) return
        val emailError = CredentialsValidator.validateEmail(state.email)
        val passwordError = CredentialsValidator.validateLoginPassword(state.password)
        if (emailError != null || passwordError != null) {
            _uiState.update { it.copy(emailError = emailError, passwordError = passwordError) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatchingCancellable { authRepository.signInWithEmail(state.email, state.password) }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = AppError.message(e)) } }
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    /** [activityContext] : utilisé le temps de l'appel (sélecteur de compte Google), pas conservé. */
    fun signInWithGoogle(activityContext: Context) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isGoogleLoading = true, errorMessage = null) }
            runCatchingCancellable { authRepository.signInWithGoogle(activityContext) }
                .onFailure { e ->
                    if (e !is GoogleSignInCancelledException) {
                        _uiState.update { it.copy(errorMessage = AppError.message(e)) }
                    }
                }
            _uiState.update { it.copy(isGoogleLoading = false) }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { LoginViewModel(appContainer().authRepository) }
        }
    }
}
