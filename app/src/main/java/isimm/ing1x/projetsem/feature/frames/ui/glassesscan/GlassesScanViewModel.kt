package isimm.ing1x.projetsem.feature.frames.ui.glassesscan

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.camera.core.ImageProxy
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.frames.data.ml.GlassesScanner
import isimm.ing1x.projetsem.feature.frames.data.ml.SegmentationModuleUnavailableException
import isimm.ing1x.projetsem.feature.frames.domain.BoxHandle
import isimm.ing1x.projetsem.feature.frames.domain.CropBox
import isimm.ing1x.projetsem.feature.frames.domain.CropBoxGeometry
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class GlassesScanStep {
    /** Aperçu de la caméra arrière, prêt à photographier. */
    CAMERA,

    /** Photo prise : redressement, réduction et détourage en cours. */
    PROCESSING,

    /** Éditeur du cadre (poignées). */
    EDITOR,

    /** Recadrage + export PNG en cours après « Valider ». */
    EXPORTING,
}

data class GlassesScanUiState(
    val step: GlassesScanStep = GlassesScanStep.CAMERA,
    /** Message affiché sur l'écran caméra (lunette non détectée, photo ratée…). */
    val error: String? = null,
    /** Photo d'origine (droite, ≤ 1600 px), affichée dans l'éditeur. */
    val photo: Bitmap? = null,
    /** Même photo, fond rendu transparent. */
    val cutout: Bitmap? = null,
    /** Cadre proposé par la détection (« Réinitialiser » y revient). */
    val autoBox: CropBox? = null,
    val box: CropBox? = null,
    /** Aperçu sans fond (damier) ouvert. */
    val preview: Bitmap? = null,
    /** PNG final écrit : l'écran le renvoie à la fiche de l'article. */
    val resultPath: String? = null,
    /** Google Play services télécharge le module de détourage (1re utilisation). */
    val isModuleDownloading: Boolean = false,
    /** Avancement de ce téléchargement en %, null si inconnu. */
    val moduleProgress: Int? = null,
) {
    val isBusy: Boolean get() = step == GlassesScanStep.PROCESSING || step == GlassesScanStep.EXPORTING
}

/**
 * Scanner de lunettes « façon CamScanner » : photo -> détection et détourage
 * de la monture (ML Kit, sur l'appareil) -> cadre ajustable -> PNG
 * transparent recadré, qui devient la photo de l'article.
 */
class GlassesScanViewModel(private val scanner: GlassesScanner) : ViewModel() {

    private val _uiState = MutableStateFlow(GlassesScanUiState())
    val uiState: StateFlow<GlassesScanUiState> = _uiState.asStateFlow()

    /** Installation du module lancée dès l'ouverture, pendant que l'opticien cadre. */
    private var moduleReady: Deferred<Boolean> = prepareModule()

    private fun prepareModule(): Deferred<Boolean> = viewModelScope.async {
        val ok = runCatchingCancellable { scanner.ensureModule(::onModuleProgress) }.getOrDefault(false)
        _uiState.update { it.copy(isModuleDownloading = false, moduleProgress = null) }
        ok
    }

    private fun onModuleProgress(percent: Int?) =
        _uiState.update { it.copy(isModuleDownloading = true, moduleProgress = percent ?: it.moduleProgress) }

    /** Déclencheur pressé : l'indicateur s'affiche avant même la fin de la capture. */
    fun onCaptureStarted() = _uiState.update { it.copy(step = GlassesScanStep.PROCESSING, error = null) }

    fun onCaptured(image: ImageProxy) = process { scanner.fromCapture(image) }

    fun onGalleryPicked(uri: Uri) = process { scanner.fromGallery(uri) }

    /** Capture CameraX échouée. */
    fun onCaptureError(message: String) =
        _uiState.update { it.copy(step = GlassesScanStep.CAMERA, error = message) }

    private fun process(load: suspend () -> Bitmap) {
        _uiState.update { it.copy(step = GlassesScanStep.PROCESSING, error = null) }
        viewModelScope.launch {
            runCatchingCancellable {
                val photo = load()
                // Module encore en cours d'installation : on attend (la progression s'affiche).
                if (!moduleReady.await()) {
                    moduleReady = prepareModule()
                    if (!moduleReady.await()) throw SegmentationModuleUnavailableException()
                }
                val detection = scanner.detect(photo, ::onModuleProgress)
                _uiState.update { it.copy(isModuleDownloading = false, moduleProgress = null) }
                photo to detection
            }.onSuccess { (photo, detection) ->
                _uiState.update {
                    if (detection == null) {
                        it.copy(step = GlassesScanStep.CAMERA, error = NOT_DETECTED)
                    } else {
                        it.copy(
                            step = GlassesScanStep.EDITOR,
                            photo = photo,
                            cutout = detection.cutout,
                            autoBox = detection.autoBox,
                            box = detection.autoBox,
                        )
                    }
                }
            }.onFailure { e ->
                Log.e(TAG, "Détection impossible", e)
                val message = when (e) {
                    is SegmentationModuleUnavailableException ->
                        "Le module de détection n'a pas pu être téléchargé par Google Play services. " +
                            "Vérifiez votre connexion Internet et réessayez."
                    else -> "Photo inutilisable. Réessayez."
                }
                _uiState.update {
                    it.copy(step = GlassesScanStep.CAMERA, error = message, isModuleDownloading = false, moduleProgress = null)
                }
            }
        }
    }

    /** Glissement d'une poignée (ou du cadre entier), en pixels de la photo. */
    fun dragBox(handle: BoxHandle, dx: Float, dy: Float) {
        val state = _uiState.value
        val photo = state.photo ?: return
        val box = state.box ?: return
        val w = photo.width.toFloat()
        val h = photo.height.toFloat()
        val minSize = maxOf(MIN_BOX_PX, maxOf(w, h) * MIN_BOX_RATIO)
        _uiState.update { it.copy(box = CropBoxGeometry.drag(box, handle, dx, dy, w, h, minSize)) }
    }

    /** « Réinitialiser » : retour au cadre détecté automatiquement. */
    fun resetBox() = _uiState.update { it.copy(box = it.autoBox) }

    /** « Reprendre » : nouvelle photo. */
    fun retake() = _uiState.update { GlassesScanUiState() }

    /** « Aperçu sans fond » : la monture recadrée sur un damier. */
    fun showPreview() {
        val state = _uiState.value
        val cutout = state.cutout ?: return
        val box = state.box ?: return
        viewModelScope.launch {
            val preview = scanner.crop(cutout, box)
            _uiState.update { it.copy(preview = preview) }
        }
    }

    fun dismissPreview() = _uiState.update { it.copy(preview = null) }

    /** « Valider » : recadrage de la photo détourée et export PNG transparent. */
    fun validate() {
        val state = _uiState.value
        if (state.isBusy) return
        val cutout = state.cutout ?: return
        val box = state.box ?: return
        _uiState.update { it.copy(step = GlassesScanStep.EXPORTING, preview = null) }
        viewModelScope.launch {
            runCatchingCancellable { scanner.export(cutout, box) }
                .onSuccess { file -> _uiState.update { it.copy(resultPath = file.absolutePath) } }
                .onFailure { e ->
                    Log.e(TAG, "Export impossible", e)
                    _uiState.update { it.copy(step = GlassesScanStep.EDITOR, error = "Enregistrement de l'image impossible. Réessayez.") }
                }
        }
    }

    fun errorShown() = _uiState.update { it.copy(error = null) }

    companion object {
        private const val TAG = "GlassesScan"
        const val NOT_DETECTED = "Lunette non détectée. Posez-la sur un fond uni et réessayez."

        /** Côté minimal du cadre : 24 px, ou 5 % du plus grand côté de la photo. */
        private const val MIN_BOX_PX = 24f
        private const val MIN_BOX_RATIO = 0.05f

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { GlassesScanViewModel(appContainer().glassesScanner) }
        }
    }
}
