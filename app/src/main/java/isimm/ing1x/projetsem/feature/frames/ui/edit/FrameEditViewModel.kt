package isimm.ing1x.projetsem.feature.frames.ui.edit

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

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
    /**
     * Photo détourée par le scanner alors que l'article n'existe pas encore :
     * affichée en aperçu, envoyée juste après sa création.
     */
    val pendingPhotoPath: String? = null,
    /**
     * Photo scannée publiée : l'écran ouvre la génération automatique du
     * modèle 3D d'essayage à partir de cette photo (événement à consommer).
     */
    val autoModelRequest: AutoModelRequest? = null,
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

/** Génération automatique du modèle 3D d'essayage à partir d'une photo scannée. */
data class AutoModelRequest(val frameId: String, val photoUrl: String)

/** Création / modification d'un article, de ses photos et de son modèle 3D. */
class FrameEditViewModel(
    private val initialFrameId: String?,
    private val authRepository: AuthRepository,
    private val shopRepository: ShopRepository,
    private val frameRepository: FrameRepository,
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
                // Article tout juste créé avec une photo scannée en attente : envoi.
                val pending = _uiState.value.pendingPhotoPath
                var photoError: String? = null
                val upload = if (state.isNew && pending != null) {
                    runCatchingCancellable { uploadScannedPhoto(saved, pending) }
                        .getOrElse { e ->
                            photoError = AppError.message(e)
                            null
                        }
                } else {
                    null
                }
                val frame = upload?.frame ?: saved
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        frame = frame,
                        form = FrameValidator.toForm(frame),
                        pendingPhotoPath = null,
                        autoModelRequest = upload?.let { u -> autoModelFor(u) },
                        message = when {
                            !state.isNew -> "Modifications enregistrées."
                            photoError != null -> "Article créé, mais la photo n'a pas pu être envoyée : $photoError"
                            upload != null -> "Article créé avec sa photo. " + autoModelMessage(upload)
                            else -> "Article créé. Ajoutez maintenant ses photos et son modèle 3D."
                        },
                    )
                }
            }.onFailure { e ->
                _uiState.update { it.copy(isSaving = false, message = AppError.message(e)) }
            }
        }
    }

    /**
     * PNG transparent produit par le scanner de lunettes ([path] dans le
     * cache) : envoyé tout de suite si l'article existe, sinon gardé en
     * aperçu jusqu'à sa création.
     */
    fun onScannedPhoto(path: String) {
        val frame = _uiState.value.frame
        if (frame == null) {
            _uiState.value.pendingPhotoPath?.let { old -> if (old != path) File(old).delete() }
            _uiState.update {
                it.copy(pendingPhotoPath = path, message = "Photo prête : elle sera publiée à la création de l'article.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingPhoto = true) }
            runCatchingCancellable { uploadScannedPhoto(frame, path) }
                .onSuccess { upload ->
                    _uiState.update {
                        it.copy(
                            isUploadingPhoto = false,
                            frame = upload.frame,
                            autoModelRequest = autoModelFor(upload),
                            message = "Photo détourée ajoutée. " + autoModelMessage(upload),
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isUploadingPhoto = false, message = AppError.message(e)) }
                }
        }
    }

    /** Retire la photo scannée en attente (article pas encore créé). */
    fun discardPendingPhoto() {
        _uiState.value.pendingPhotoPath?.let { File(it).delete() }
        _uiState.update { it.copy(pendingPhotoPath = null) }
    }

    /** Photo scannée publiée : article à jour + URL publique de la photo. */
    private class ScannedUpload(val frame: Frame, val photoUrl: String)

    /** Envoie le PNG puis supprime le fichier temporaire, même en cas d'échec. */
    private suspend fun uploadScannedPhoto(frame: Frame, path: String): ScannedUpload {
        val file = File(path)
        try {
            val png = withContext(Dispatchers.IO) { file.readBytes() }
            val photo = frameRepository.addPngPhoto(frame, png)
            return ScannedUpload(frameRepository.getFrame(frame.id), photo.url)
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { file.delete() }
        }
    }

    /**
     * Le modèle 3D d'essayage est créé automatiquement depuis la photo
     * scannée si l'article n'a pas encore de monture numérisée et si ses
     * trois mesures sont connues (elles donnent l'échelle réelle). Un modèle
     * de la bibliothèque est remplacé : la vraie monture est plus fidèle.
     */
    private fun autoModelFor(upload: ScannedUpload): AutoModelRequest? {
        val f = upload.frame
        val hasMeasures = f.lensWidthMm != null && f.bridgeWidthMm != null && f.templeLengthMm != null
        return if (f.modelPath == null && hasMeasures) AutoModelRequest(f.id, upload.photoUrl) else null
    }

    private fun autoModelMessage(upload: ScannedUpload): String {
        val f = upload.frame
        return when {
            f.modelPath != null -> "L'essayage garde la monture déjà numérisée."
            autoModelFor(upload) != null -> "Création du modèle 3D d'essayage…"
            else -> "Renseignez les 3 mesures (verre, pont, branche), enregistrez puis scannez à nouveau pour créer l'essayage."
        }
    }

    fun autoModelHandled() = _uiState.update { it.copy(autoModelRequest = null) }

    override fun onCleared() {
        // Photo scannée jamais publiée (écran quitté sans créer l'article).
        _uiState.value.pendingPhotoPath?.let { File(it).delete() }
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
                FrameEditViewModel(route.frameId, c.authRepository, c.shopRepository, c.frameRepository)
            }
        }
    }
}
