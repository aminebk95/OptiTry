package isimm.ing1x.projetsem.feature.account.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.auth.domain.PhoneValidator
import isimm.ing1x.projetsem.feature.auth.domain.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Fenêtre de saisie du téléphone (null = fermée). */
data class PhoneEditState(
    val value: String = "",
    val error: String? = null,
    val isSaving: Boolean = false,
)

/** Modification du téléphone depuis le profil (indispensable avec un compte Google). */
class AccountViewModel(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
) : ViewModel() {

    private val _phoneEdit = MutableStateFlow<PhoneEditState?>(null)
    val phoneEdit: StateFlow<PhoneEditState?> = _phoneEdit.asStateFlow()

    fun startPhoneEdit(current: String?) {
        _phoneEdit.value = PhoneEditState(value = current.orEmpty())
    }

    fun onPhoneChange(value: String) = _phoneEdit.update { it?.copy(value = value, error = null) }

    fun cancelPhoneEdit() {
        _phoneEdit.value = null
    }

    /** Enregistre puis appelle [onSaved] (rechargement de la session pour afficher le nouveau numéro). */
    fun savePhone(onSaved: () -> Unit) {
        val edit = _phoneEdit.value ?: return
        PhoneValidator.error(edit.value)?.let { err ->
            _phoneEdit.update { it?.copy(error = err) }
            return
        }
        _phoneEdit.update { it?.copy(isSaving = true) }
        viewModelScope.launch {
            runCatchingCancellable {
                val userId = authRepository.currentUserId() ?: error("Session expirée")
                profileRepository.updatePhone(userId, edit.value.trim().replace(Regex("""\s+"""), " "))
            }.onSuccess {
                _phoneEdit.value = null
                onSaved()
            }.onFailure { e ->
                _phoneEdit.update { it?.copy(isSaving = false, error = AppError.message(e)) }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                AccountViewModel(c.authRepository, c.profileRepository)
            }
        }
    }
}
