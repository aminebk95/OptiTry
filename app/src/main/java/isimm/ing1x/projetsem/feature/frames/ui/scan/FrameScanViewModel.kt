package isimm.ing1x.projetsem.feature.frames.ui.scan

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
import isimm.ing1x.projetsem.core.navigation.FrameScanRoute
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.core.web.TryonPages
import isimm.ing1x.projetsem.feature.frames.domain.FrameRepository
import isimm.ing1x.projetsem.feature.frames.domain.model.Frame
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Demande d'envoi émise par la page add-frame (cf. tryon/src/bridge.ts). */
@Serializable
private data class FrameUploadRequest(
    val requestId: String,
    val label: String = "",
    val glbBase64: String,
    val thumbnailBase64: String? = null,
)

/** Génération automatique interrompue (cf. emitAutoFailed). */
@Serializable
private data class AutoFailure(val reason: String = "")

/** Réponse renvoyée à la page (window.onFrameUploaded). */
@Serializable
private data class FrameUploadResponse(
    val requestId: String,
    val ok: Boolean,
    val error: String? = null,
)

data class FrameScanUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val frame: Frame? = null,
    /** URL de la page add-frame, pré-remplie avec les infos de l'article. */
    val pageUrl: String? = null,
    val isUploading: Boolean = false,
    /** Modèle enregistré : l'écran propose de revenir à l'article. */
    val isDone: Boolean = false,
    /** Génération automatique (photo du scanner) en cours : voile d'attente. */
    val isAutoRunning: Boolean = false,
    /** Génération automatique interrompue : raison affichée, la page reste en manuel. */
    val autoFailure: String? = null,
)

/**
 * Numérisation d'une vraie monture : la page web add-frame (OpenCV + Three.js)
 * génère le .glb ; ce ViewModel le reçoit par le pont JavaScript, l'envoie
 * dans Supabase Storage avec la session de l'opticien et répond à la page.
 */
class FrameScanViewModel(
    private val frameId: String,
    private val autoPhotoUrl: String?,
    private val frameRepository: FrameRepository,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }

    private val _uiState = MutableStateFlow(FrameScanUiState(isAutoRunning = autoPhotoUrl != null))
    val uiState: StateFlow<FrameScanUiState> = _uiState.asStateFlow()

    /** Scripts à exécuter dans la WebView (réponses Kotlin -> JavaScript). */
    private val _scripts = Channel<String>(Channel.BUFFERED)
    val scripts: Flow<String> = _scripts.receiveAsFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadError = null) }
            runCatchingCancellable { frameRepository.getFrame(frameId) }
                .onSuccess { frame ->
                    _uiState.update {
                        it.copy(isLoading = false, frame = frame, pageUrl = pageUrlFor(frame))
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, loadError = AppError.message(e)) } }
        }
    }

    /** Message reçu de la page web. */
    fun onWebMessage(event: String, payloadJson: String) {
        when (event) {
            "onFrameUpload" -> upload(payloadJson)
            "onAutoFailed" -> {
                val reason = runCatching { json.decodeFromString<AutoFailure>(payloadJson).reason }.getOrDefault("")
                _uiState.update { it.copy(isAutoRunning = false, autoFailure = reason.ifBlank { "raison inconnue." }) }
            }
            "onError" -> Log.w(TAG, "add-frame : $payloadJson")
            else -> Unit // onFrameCreated (essai local), etc. : rien à faire côté app
        }
    }

    private fun upload(payloadJson: String) {
        val frame = _uiState.value.frame ?: return
        val request = runCatching { json.decodeFromString<FrameUploadRequest>(payloadJson) }.getOrElse {
            Log.e(TAG, "Demande d'envoi illisible", it)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isUploading = true) }
            runCatchingCancellable {
                val glb = Base64.decode(request.glbBase64, Base64.DEFAULT)
                val thumbnail = request.thumbnailBase64?.takeIf { it.isNotEmpty() }?.let { Base64.decode(it, Base64.DEFAULT) }
                require(glb.size > 12) { "Fichier .glb vide" }
                frameRepository.setScannedModel(frame, glb, thumbnail)
            }.onSuccess { updated ->
                _uiState.update { it.copy(isUploading = false, frame = updated, isDone = true) }
                respond(FrameUploadResponse(request.requestId, ok = true))
            }.onFailure { e ->
                _uiState.update { it.copy(isUploading = false, isAutoRunning = false) }
                respond(FrameUploadResponse(request.requestId, ok = false, error = AppError.message(e)))
            }
        }
    }

    private suspend fun respond(response: FrameUploadResponse) {
        _scripts.send("window.onFrameUploaded && window.onFrameUploaded(${json.encodeToString(response)});")
    }

    fun dismissDone() = _uiState.update { it.copy(isDone = false) }

    /** Ouvert depuis le scanner de lunettes (génération sans clic). */
    val isAutoMode: Boolean get() = autoPhotoUrl != null

    fun dismissAutoFailure() = _uiState.update { it.copy(autoFailure = null) }

    private fun pageUrlFor(frame: Frame): String {
        val marking = if (frame.lensWidthMm != null && frame.bridgeWidthMm != null && frame.templeLengthMm != null) {
            "${frame.lensWidthMm}-${frame.bridgeWidthMm}-${frame.templeLengthMm}"
        } else {
            null
        }
        val metal = Regex("m[ée]tal|titane|acier", RegexOption.IGNORE_CASE).containsMatchIn(frame.material)
        return TryonPages.addFrame(
            label = frame.displayName,
            marking = marking,
            metal = metal,
            photoUrl = autoPhotoUrl,
            auto = autoPhotoUrl != null,
        )
    }

    companion object {
        private const val TAG = "FrameScan"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val route = createSavedStateHandle().toRoute<FrameScanRoute>()
                FrameScanViewModel(route.frameId, route.autoPhotoUrl, appContainer().frameRepository)
            }
        }
    }
}
