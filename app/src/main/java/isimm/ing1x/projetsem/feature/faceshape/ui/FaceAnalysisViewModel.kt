package isimm.ing1x.projetsem.feature.faceshape.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceProfileRepository
import isimm.ing1x.projetsem.feature.faceshape.domain.model.FaceShape
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Résultat envoyé par la page web (événement onFaceShape, cf. tryon/src/face-shape). */
@Serializable
private data class FaceShapeEvent(
    val shape: FaceShape,
    val confidence: Double,
    val measures: JsonObject,
)

/** Résultat affiché après enregistrement. */
data class FaceAnalysisResult(
    val shape: FaceShape,
    val confidence: Double,
    val measures: JsonObject,
    /** Formes de monture idéales pour ce visage (face_frame_match, poids 1). */
    val idealFrameShapes: Set<FrameShape>,
)

data class FaceAnalysisUiState(
    /** Caméra et détection prêtes (événement onReady). */
    val isReady: Boolean = false,
    val isSaving: Boolean = false,
    val result: FaceAnalysisResult? = null,
    val message: String? = null,
)

/**
 * Analyse de la forme du visage : la page web (mode analyze) mesure le visage
 * sur ~30 images ; ce ViewModel enregistre le résultat dans face_profiles,
 * où recommend_frames l'utilise ensuite pour les recommandations.
 */
class FaceAnalysisViewModel(private val faceProfileRepository: FaceProfileRepository) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }

    private val _uiState = MutableStateFlow(FaceAnalysisUiState())
    val uiState: StateFlow<FaceAnalysisUiState> = _uiState.asStateFlow()

    /** Scripts à exécuter dans la WebView (relance de l'analyse). */
    private val _scripts = Channel<String>(Channel.BUFFERED)
    val scripts: Flow<String> = _scripts.receiveAsFlow()

    fun onWebMessage(event: String, payloadJson: String) {
        when (event) {
            "onReady" -> _uiState.update { it.copy(isReady = true) }
            "onFaceShape" -> runCatching { json.decodeFromString<FaceShapeEvent>(payloadJson) }
                .onSuccess(::save)
                .onFailure { Log.e(TAG, "Résultat illisible : $payloadJson", it) }
            "onError" -> {
                val message = runCatching { Json.parseToJsonElement(payloadJson).jsonPrimitive.content }.getOrDefault(payloadJson)
                Log.w(TAG, "analyse : $message")
                _uiState.update { it.copy(message = message) }
            }
        }
    }

    private fun save(event: FaceShapeEvent) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            runCatchingCancellable {
                faceProfileRepository.save(event.shape, event.confidence, event.measures)
                faceProfileRepository.idealFrameShapes(event.shape)
            }.onSuccess { ideal ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        result = FaceAnalysisResult(event.shape, event.confidence, event.measures, ideal),
                    )
                }
            }.onFailure { e ->
                _uiState.update { it.copy(isSaving = false, message = "Enregistrement impossible : ${AppError.message(e)}") }
                restart()
            }
        }
    }

    /** Nouvelle analyse (bouton « Recommencer »). */
    fun restart() {
        _uiState.update { it.copy(result = null) }
        viewModelScope.launch { _scripts.send("window.restartAnalysis && window.restartAnalysis();") }
    }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    companion object {
        private const val TAG = "FaceAnalysis"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { FaceAnalysisViewModel(appContainer().faceProfileRepository) }
        }
    }
}
