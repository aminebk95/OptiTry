package isimm.ing1x.projetsem.feature.frames.ui.edit

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.navigation.FrameEditRoute
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.ImageCompressor
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.frames.domain.FrameRepository
import isimm.ing1x.projetsem.feature.frames.domain.FrameValidation
import isimm.ing1x.projetsem.feature.frames.domain.FrameValidator
import isimm.ing1x.projetsem.feature.frames.domain.model.Frame
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameForm
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameFormErrors
import isimm.ing1x.projetsem.feature.frames.domain.model.FramePhoto
import isimm.ing1x.projetsem.feature.shop.domain.ShopRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FrameEditUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    /** L'opticien n'a pas de boutique : publication impossible. */
    val noShop: Boolean = false,
    val shopId: String? = null,
    /** null tant que l'article n'a pas été enregistré une 1re fois. */
    val frame: Frame? = null,
    val form: FrameForm = FrameForm(),
    val errors: FrameFormErrors = FrameFormErrors(),
    val isSaving: Boolean = false,
    val isUploadingPhoto: Boolean = false,
    val deletingPhotoId: String? = null,
    val isUpdatingModel: Boolean = false,
    val showLibraryDialog: Boolean = false,
    val showDeleteDialog: Boolean = false,
    /** Suppression refusée car déjà vendue : on propose de désactiver. */
    val showDeactivateInstead: Boolean = false,
    val message: String? = null,
    /** Article supprimé : l'écran se ferme. */
    val isClosed: Boolean = false,
) {
    val isNew: Boolean get() = frame == null
    val isBusy: Boolean get() = isSaving || isUploadingPhoto || deletingPhotoId != null || isUpdatingModel
}

/** Création / modification d'un article, de ses photos et de son modèle 3D. */
class FrameEditViewModel(
    private val initialFrameId: String?,
    private val authRepository: AuthRepository,
    private val shopRepository: ShopRepository,
    private val frameRepository: FrameRepository,
    private val imageCompressor: ImageCompressor,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FrameEditUiState())
    val uiState: StateFlow<FrameEditUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadError = null) }
            runCatchingCancellable {
                val userId = authRepository.currentUserId() ?: error("Session expirée")
                val shop = shopRepository.getShopByOwner(userId)
                val frame = initialFrameId?.let { frameRepository.getFrame(it) }
                shop to frame
            }.onSuccess { (shop, frame) ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        noShop = shop == null,
                        shopId = shop?.id,
                        frame = frame,
                        form = frame?.let(FrameValidator::toForm) ?: FrameForm(),
                    )
                }
            }.onFailure { e ->
                _uiState.update { it.copy(isLoading = false, loadError = AppError.message(e)) }
            }
        }
    }

    fun onFormChange(form: FrameForm) = _uiState.update { it.copy(form = form, errors = FrameFormErrors()) }

    /** Saisie du marquage « 52□18 140 » : remplit les trois mesures. */
    fun onMarkingEntered(text: String) {
        val (lens, bridge, temple) = FrameValidator.parseMarking(text) ?: return
        val form = _uiState.value.form
        onFormChange(form.copy(lensWidth = "$lens", bridgeWidth = "$bridge", templeLength = "$temple"))
    }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    fun save() {
        val state = _uiState.value
        if (state.isBusy) return
        val input = when (val v = FrameValidator.validate(state.form)) {
            is FrameValidation.Invalid -> {
                _uiState.update { it.copy(errors = v.errors, message = "Vérifiez les champs signalés.") }
                return
            }
            is FrameValidation.Valid -> v.input
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            runCatchingCancellable {
                val existing = state.frame
                if (existing == null) {
                    frameRepository.createFrame(state.shopId ?: error("Boutique introuvable"), input)
                } else {
                    frameRepository.updateFrame(existing.id, input)
                }
            }.onSuccess { saved ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        frame = saved,
                        form = FrameValidator.toForm(saved),
                        message = if (state.isNew) {
                            "Article créé. Ajoutez maintenant ses photos et son modèle 3D."
                        } else {
                            "Modifications enregistrées."
                        },
                    )
                }
            }.onFailure { e ->
                _uiState.update { it.copy(isSaving = false, message = AppError.message(e)) }
            }
        }
    }

    fun onPhotoPicked(uri: Uri) {
        val frame = _uiState.value.frame ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingPhoto = true) }
            runCatchingCancellable {
                frameRepository.addPhoto(frame, imageCompressor.compressToJpeg(uri))
                frameRepository.getFrame(frame.id)
            }.onSuccess { updated ->
                _uiState.update { it.copy(isUploadingPhoto = false, frame = updated) }
            }.onFailure { e ->
                _uiState.update { it.copy(isUploadingPhoto = false, message = AppError.message(e)) }
            }
        }
    }

    fun deletePhoto(photo: FramePhoto) {
        val frame = _uiState.value.frame ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(deletingPhotoId = photo.id) }
            runCatchingCancellable {
                frameRepository.deletePhoto(frame, photo)
                frameRepository.getFrame(frame.id)
            }.onSuccess { updated ->
                _uiState.update { it.copy(deletingPhotoId = null, frame = updated) }
            }.onFailure { e ->
                _uiState.update { it.copy(deletingPhotoId = null, message = AppError.message(e)) }
            }
        }
    }

    fun showLibraryDialog(visible: Boolean) = _uiState.update { it.copy(showLibraryDialog = visible) }

    /** [libraryModelId] null : retire le modèle 3D de l'article. */
    fun chooseLibraryModel(libraryModelId: String?) {
        val frame = _uiState.value.frame ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(showLibraryDialog = false, isUpdatingModel = true) }
            runCatchingCancellable {
                frameRepository.setLibraryModel(frame.id, libraryModelId)
                frameRepository.getFrame(frame.id)
            }.onSuccess { updated ->
                _uiState.update {
                    it.copy(
                        isUpdatingModel = false,
                        frame = updated,
                        message = if (libraryModelId == null) "Modèle 3D retiré." else "Modèle 3D associé.",
                    )
                }
            }.onFailure { e ->
                _uiState.update { it.copy(isUpdatingModel = false, message = AppError.message(e)) }
            }
        }
    }

    /** Recharge l'article (ex. retour de la numérisation) sans toucher au formulaire en cours. */
    fun refreshFrame(message: String? = null) {
        val frame = _uiState.value.frame ?: return
        viewModelScope.launch {
            runCatchingCancellable { frameRepository.getFrame(frame.id) }
                .onSuccess { updated -> _uiState.update { it.copy(frame = updated, message = message) } }
                .onFailure { e -> _uiState.update { it.copy(message = AppError.message(e)) } }
        }
    }

    fun showDeleteDialog(visible: Boolean) = _uiState.update { it.copy(showDeleteDialog = visible) }

    fun dismissDeactivateInstead() = _uiState.update { it.copy(showDeactivateInstead = false) }

    fun delete() {
        val frame = _uiState.value.frame ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(showDeleteDialog = false, isSaving = true) }
            runCatchingCancellable { frameRepository.deleteFrame(frame) }
                .onSuccess { _uiState.update { it.copy(isSaving = false, isClosed = true) } }
                .onFailure { e ->
                    _uiState.update {
                        if (AppError.isForeignKeyViolation(e)) {
                            it.copy(isSaving = false, showDeactivateInstead = true)
                        } else {
                            it.copy(isSaving = false, message = AppError.message(e))
                        }
                    }
                }
        }
    }

    /** Retire l'article du catalogue sans le supprimer (historique des commandes conservé). */
    fun deactivate() {
        val frame = _uiState.value.frame ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(showDeactivateInstead = false, isSaving = true) }
            runCatchingCancellable {
                frameRepository.setActive(frame.id, false)
                frameRepository.getFrame(frame.id)
            }.onSuccess { updated ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        frame = updated,
                        form = FrameValidator.toForm(updated),
                        message = "Article retiré du catalogue.",
                    )
                }
            }.onFailure { e ->
                _uiState.update { it.copy(isSaving = false, message = AppError.message(e)) }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val route = createSavedStateHandle().toRoute<FrameEditRoute>()
                val c = appContainer()
                FrameEditViewModel(route.frameId, c.authRepository, c.shopRepository, c.frameRepository, c.imageCompressor)
            }
        }
    }
}
