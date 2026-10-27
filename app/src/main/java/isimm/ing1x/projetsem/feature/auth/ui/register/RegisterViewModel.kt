package isimm.ing1x.projetsem.feature.auth.ui.register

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
import isimm.ing1x.projetsem.feature.auth.domain.SignUpResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RegisterUiState(
    val fullName: String = "",
    val email: String = "",
    val password: String = "",
    val confirmation: String = "",
    val fullNameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmationError: String? = null,
    val isLoading: Boolean = false,
    val isGoogleLoading: Boolean = false,
    val errorMessage: String? = null,
    /** Compte créé mais email à confirmer (si activé dans Supabase). */
    val confirmationSentTo: String? = null,
) {
    val isBusy: Boolean get() = isLoading || isGoogleLoading
}

class RegisterViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onFullNameChange(value: String) =
        _uiState.update { it.copy(fullName = value, fullNameError = null, errorMessage = null) }

    fun onEmailChange(value: String) =
        _uiState.update { it.copy(email = value, emailError = null, errorMessage = null) }

    fun onPasswordChange(value: String) =
        _uiState.update { it.copy(password = value, passwordError = null, errorMessage = null) }

    fun onConfirmationChange(value: String) =
        _uiState.update { it.copy(confirmation = value, confirmationError = null, errorMessage = null) }

    fun signUp() {
        val s = _uiState.value
        if (s.isBusy) return
        val errors = s.copy(
            fullNameError = CredentialsValidator.validateFullName(s.fullName),
            emailError = CredentialsValidator.validateEmail(s.email),
            passwordError = CredentialsValidator.validateNewPassword(s.password),
            confirmationError = CredentialsValidator.validateConfirmation(s.password, s.confirmation),
        )
        if (listOf(errors.fullNameError, errors.emailError, errors.passwordError, errors.confirmationError)
                .any { it != null }
        ) {
            _uiState.value = errors
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatchingCancellable { authRepository.signUpWithEmail(s.fullName, s.email, s.password) }
                .onSuccess { result ->
                    // SIGNED_IN : la session change, la redirection est automatique.
                    if (result == SignUpResult.CONFIRMATION_REQUIRED) {
                        _uiState.update { it.copy(confirmationSentTo = s.email.trim()) }
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = AppError.message(e)) } }
            _uiState.update { it.copy(isLoading = false) }
        }
    }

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
            initializer { RegisterViewModel(appContainer().authRepository) }
        }
    }
}
