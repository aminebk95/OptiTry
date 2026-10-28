package isimm.ing1x.projetsem.feature.shop.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.ImageCompressor
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.shop.domain.ShopRepository
import isimm.ing1x.projetsem.feature.shop.domain.ShopValidation
import isimm.ing1x.projetsem.feature.shop.domain.ShopValidator
import isimm.ing1x.projetsem.feature.shop.domain.model.Shop
import isimm.ing1x.projetsem.feature.shop.domain.model.ShopForm
import isimm.ing1x.projetsem.feature.shop.domain.model.ShopFormErrors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShopEditUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    /** null : la boutique n'existe pas encore (création). */
    val shop: Shop? = null,
    val form: ShopForm = ShopForm(),
    val errors: ShopFormErrors = ShopFormErrors(),
    val isSaving: Boolean = false,
    val isUploadingLogo: Boolean = false,
    /** Message ponctuel (snackbar), consommé par l'écran. */
    val message: String? = null,
) {
    val isCreation: Boolean get() = shop == null
}

class ShopEditViewModel(
    private val authRepository: AuthRepository,
    private val shopRepository: ShopRepository,
    private val imageCompressor: ImageCompressor,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ShopEditUiState())
    val uiState: StateFlow<ShopEditUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadError = null) }
            runCatchingCancellable {
                val userId = authRepository.currentUserId() ?: error("Session expirée")
                shopRepository.getShopByOwner(userId)
            }.onSuccess { shop ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        shop = shop,
                        form = shop?.let(ShopValidator::toForm) ?: ShopForm(),
                    )
                }
            }.onFailure { e ->
                _uiState.update { it.copy(isLoading = false, loadError = AppError.message(e)) }
            }
        }
    }

    fun onFormChange(form: ShopForm) = _uiState.update { it.copy(form = form, errors = ShopFormErrors()) }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    /** @param onCreated appelé après la première création (rechargement de la session). */
    fun save(onCreated: () -> Unit) {
        val state = _uiState.value
        if (state.isSaving) return
        val input = when (val validation = ShopValidator.validate(state.form)) {
            is ShopValidation.Invalid -> {
                _uiState.update { it.copy(errors = validation.errors) }
                return
            }
            is ShopValidation.Valid -> validation.input
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            runCatchingCancellable {
                val existing = state.shop
                if (existing == null) {
                    val userId = authRepository.currentUserId() ?: error("Session expirée")
                    shopRepository.createShop(userId, input)
                } else {
                    shopRepository.updateShop(existing.id, input)
                }
            }.onSuccess { saved ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        shop = saved,
                        form = ShopValidator.toForm(saved),
                        message = if (state.isCreation) {
                            "Boutique créée ! Vous pouvez maintenant ajouter vos montures."
                        } else {
                            "Modifications enregistrées."
                        },
                    )
                }
                if (state.isCreation) onCreated()
            }.onFailure { e ->
                _uiState.update { it.copy(isSaving = false, message = AppError.message(e)) }
            }
        }
    }

    fun onLogoPicked(uri: Uri) {
        val shop = _uiState.value.shop ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingLogo = true) }
            runCatchingCancellable {
                shopRepository.updateLogo(shop, imageCompressor.compressToJpeg(uri, maxSize = 512))
            }.onSuccess { updated ->
                _uiState.update { it.copy(isUploadingLogo = false, shop = updated, message = "Logo mis à jour.") }
            }.onFailure { e ->
                _uiState.update { it.copy(isUploadingLogo = false, message = AppError.message(e)) }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                ShopEditViewModel(c.authRepository, c.shopRepository, c.imageCompressor)
            }
        }
    }
}
