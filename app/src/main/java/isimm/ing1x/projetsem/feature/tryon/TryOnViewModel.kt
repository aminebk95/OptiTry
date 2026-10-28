package isimm.ing1x.projetsem.feature.tryon

import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.navigation.TryOnRoute
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.GallerySaver
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.core.web.TryonPages
import isimm.ing1x.projetsem.feature.frames.domain.FrameRepository
import isimm.ing1x.projetsem.feature.frames.domain.model.Frame
import isimm.ing1x.projetsem.feature.frames.domain.model.tryonShape
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TryOnUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val frame: Frame? = null,
    val pageUrl: String? = null,
    /** Caméra et modèle de détection prêts (événement onReady). */
    val isReady: Boolean = false,
    /** Visage visible à l'image (événement onFaceDetected). */
    val faceVisible: Boolean = false,
    val isSaving: Boolean = false,
    /** Dernière photo enregistrée dans la galerie (pour « Partager »). */
    val lastCaptureUri: Uri? = null,
    /** Photo en attente de la permission de stockage (Android 8-9). */
    val pendingCapture: ByteArray? = null,
    val message: String? = null,
)

/**
 * Essayage virtuel : la page web index.html du module tryon fait le suivi du
 * visage (MediaPipe) et le rendu 3D (Three.js) ; ce ViewModel prépare l'URL
 * de l'article et traite les événements du pont (capture -> galerie).
 */
class TryOnViewModel(
    private val frameId: String,
    private val frameRepository: FrameRepository,
    private val gallerySaver: GallerySaver,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TryOnUiState())
    val uiState: StateFlow<TryOnUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatchingCancellable { frameRepository.getFrame(frameId) }
                .onSuccess { frame ->
                    if (!frame.has3dModel) {
                        _uiState.update { it.copy(isLoading = false, error = "Cette monture n'a pas encore de modèle 3D.") }
                    } else {
                        _uiState.update { it.copy(isLoading = false, frame = frame, pageUrl = pageUrlFor(frame)) }
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, error = AppError.message(e)) } }
        }
    }

    /** Événement reçu de la page web (cf. tryon/src/bridge.ts). */
    fun onWebMessage(event: String, payloadJson: String) {
        when (event) {
            "onReady" -> _uiState.update { it.copy(isReady = true) }
            "onFaceDetected" -> {
                val visible = parse(payloadJson)?.booleanOrNull ?: false
                _uiState.update { it.copy(faceVisible = visible) }
            }
            "onCapture" -> parse(payloadJson)?.content?.let { base64 ->
                saveCapture(Base64.decode(base64, Base64.DEFAULT))
            }
            "onError" -> {
                val message = parse(payloadJson)?.content.orEmpty()
                Log.w(TAG, "tryon : $message")
                _uiState.update { it.copy(message = friendlyError(message)) }
            }
        }
    }

    /** Enregistre la photo dans la galerie (ou attend la permission sur Android 8-9). */
    fun saveCapture(png: ByteArray) {
        if (gallerySaver.needsStoragePermission) {
            _uiState.update { it.copy(pendingCapture = png) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, pendingCapture = null) }
            val name = "OptiTry_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".png"
            runCatchingCancellable { gallerySaver.savePng(png, name) }
                .onSuccess { uri ->
                    _uiState.update { it.copy(isSaving = false, lastCaptureUri = uri, message = "Photo enregistrée dans la galerie") }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isSaving = false, message = "Enregistrement impossible : ${e.message}") }
                }
        }
    }

    /** Réponse à la demande de permission de stockage (Android 8-9). */
    fun onStoragePermissionResult(granted: Boolean) {
        val pending = _uiState.value.pendingCapture ?: return
        if (granted) {
            saveCapture(pending)
        } else {
            _uiState.update { it.copy(pendingCapture = null, message = "Autorisez le stockage pour enregistrer vos photos.") }
        }
    }

    fun shareIntent() = _uiState.value.lastCaptureUri?.let { uri ->
        gallerySaver.shareIntent(uri, "Mon essayage de la monture ${_uiState.value.frame?.displayName.orEmpty()} sur OptiTry")
    }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    private fun parse(json: String): JsonPrimitive? =
        runCatching { Json.parseToJsonElement(json).jsonPrimitive }.getOrNull()

    private fun friendlyError(message: String): String = when {
        "caméra" in message.lowercase() || "camera" in message.lowercase() -> message
        "MediaPipe" in message || "initFaceLandmarker" in message -> "Le module de détection du visage n'a pas pu démarrer."
        else -> "Essayage : $message"
    }

    private fun pageUrlFor(frame: Frame) = TryonPages.tryOn(
        modelId = frame.libraryModelId,
        modelUrl = frame.modelUrl,
        shape = frame.shape.tryonShape,
        label = frame.displayName,
        // Couleur appliquée aux montures de la bibliothèque (recolorables).
        color = frame.colorHex?.takeIf { frame.libraryModelId != null },
    )

    companion object {
        private const val TAG = "TryOn"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val route = createSavedStateHandle().toRoute<TryOnRoute>()
                val c = appContainer()
                TryOnViewModel(route.frameId, c.frameRepository, c.gallerySaver)
            }
        }
    }
}
