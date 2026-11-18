package isimm.ing1x.projetsem.feature.auth.ui.reset

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.auth.domain.CredentialsValidator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ResetPasswordUiState(
    val email: String = "",
    /** Faux : saisie de l'email. Vrai : code reçu + nouveau mot de passe. */
    val codeSent: Boolean = false,
    val code: String = "",
    val password: String = "",
    val confirmation: String = "",
    val emailError: String? = null,
    val codeError: String? = null,
    val passwordError: String? = null,
    val confirmationError: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    /** Secondes avant de pouvoir redemander un code (limite d'envoi de Supabase). */
    val resendIn: Int = 0,
)

/**
 * Mot de passe oublié, sans page web : Supabase envoie un code à usage unique
 * par email ; le code et le nouveau mot de passe sont saisis dans l'application.
 * En cas de succès, la session s'ouvre et SessionViewModel redirige l'utilisateur.
 */
class ResetPasswordViewModel(
    initialEmail: String,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ResetPasswordUiState(email = initialEmail))
    val uiState: StateFlow<ResetPasswordUiState> = _uiState.asStateFlow()
    private var countdown: Job? = null

    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value, emailError = null, errorMessage = null) }

    // Chiffres uniquement : le code est numérique (6 chiffres par défaut sur Supabase).
    fun onCodeChange(value: String) =
        _uiState.update { it.copy(code = value.filter(Char::isDigit).take(MAX_CODE_LENGTH), codeError = null, errorMessage = null) }

    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, passwordError = null, errorMessage = null) }

    fun onConfirmationChange(value: String) =
        _uiState.update { it.copy(confirmation = value, confirmationError = null, errorMessage = null) }

    /** Retour à la saisie de l'email (adresse mal tapée). */
    fun editEmail() = _uiState.update { it.copy(codeSent = false, code = "", errorMessage = null) }

    fun sendCode() {
        val state = _uiState.value
        if (state.isLoading || state.resendIn > 0) return
        val emailError = CredentialsValidator.validateEmail(state.email)
        if (emailError != null) {
            _uiState.update { it.copy(emailError = emailError) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatchingCancellable { authRepository.sendPasswordResetCode(state.email) }
                .onSuccess {
                    _uiState.update { it.copy(codeSent = true) }
                    startCountdown()
                }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = AppError.message(e)) } }
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun resetPassword() {
        val state = _uiState.value
        if (state.isLoading) return
        val codeError = if (state.code.length < MIN_CODE_LENGTH) "Saisissez le code reçu par email." else null
        val passwordError = CredentialsValidator.validateNewPassword(state.password)
        val confirmationError = CredentialsValidator.validateConfirmation(state.password, state.confirmation)
        if (codeError != null || passwordError != null || confirmationError != null) {
            _uiState.update { it.copy(codeError = codeError, passwordError = passwordError, confirmationError = confirmationError) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatchingCancellable { authRepository.resetPassword(state.email, state.code, state.password) }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = AppError.message(e)) } }
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    private fun startCountdown() {
        countdown?.cancel()
        countdown = viewModelScope.launch {
            for (s in RESEND_DELAY_S downTo 0) {
                _uiState.update { it.copy(resendIn = s) }
                if (s > 0) delay(1_000)
            }
        }
    }

    companion object {
        const val MIN_CODE_LENGTH = 6
        const val MAX_CODE_LENGTH = 10
        const val RESEND_DELAY_S = 60

        fun factory(initialEmail: String): ViewModelProvider.Factory = viewModelFactory {
            initializer { ResetPasswordViewModel(initialEmail, appContainer().authRepository) }
        }
    }
}
