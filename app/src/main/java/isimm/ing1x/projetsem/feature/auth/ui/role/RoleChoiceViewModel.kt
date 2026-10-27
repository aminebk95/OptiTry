package isimm.ing1x.projetsem.feature.auth.ui.role

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.auth.domain.ProfileRepository
import isimm.ing1x.projetsem.feature.auth.domain.model.UserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RoleChoiceUiState(
    val selected: UserRole? = null,
    val isConfirmDialogVisible: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    /** Rôle enregistré : l'écran demande le rechargement de la session. */
    val isDone: Boolean = false,
)

class RoleChoiceViewModel(private val profileRepository: ProfileRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(RoleChoiceUiState())
    val uiState: StateFlow<RoleChoiceUiState> = _uiState.asStateFlow()

    fun select(role: UserRole) = _uiState.update { it.copy(selected = role, errorMessage = null) }

    fun askConfirmation() {
        if (_uiState.value.selected != null) _uiState.update { it.copy(isConfirmDialogVisible = true) }
    }

    fun dismissConfirmation() = _uiState.update { it.copy(isConfirmDialogVisible = false) }

    fun confirm() {
        val role = _uiState.value.selected ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isConfirmDialogVisible = false, isSaving = true, errorMessage = null) }
            runCatchingCancellable { profileRepository.chooseRole(role) }
                .onSuccess { _uiState.update { it.copy(isSaving = false, isDone = true) } }
                .onFailure { e ->
                    _uiState.update { it.copy(isSaving = false, errorMessage = AppError.message(e)) }
                }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { RoleChoiceViewModel(appContainer().profileRepository) }
        }
    }
}
