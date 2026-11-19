package isimm.ing1x.projetsem.feature.faceshape.ui.ml

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.catalog.domain.CatalogRepository
import isimm.ing1x.projetsem.feature.catalog.domain.FavoritesRepository
import isimm.ing1x.projetsem.feature.catalog.domain.model.CatalogFilters
import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameCard
import isimm.ing1x.projetsem.feature.faceshape.data.ml.FaceShapeAnalyzer
import isimm.ing1x.projetsem.feature.faceshape.data.ml.FaceShapeOutcome
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceIssue
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceProfileRepository
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceShapeAnalysis
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceShapeRecommender
import isimm.ing1x.projetsem.feature.faceshape.domain.RankedItem
import isimm.ing1x.projetsem.feature.faceshape.domain.model.ModelFaceShape
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FaceShapeStep { CAPTURE, ANALYZING, RESULT }

data class FaceShapeUiState(
    val step: FaceShapeStep = FaceShapeStep.CAPTURE,
    /** Cadrage en direct (null = un visage bien placé : capture possible). */
    val liveIssue: FaceIssue? = FaceIssue.NO_FACE,
    /** Erreur de la dernière photo (aucun visage, plusieurs…), à corriger avant de réessayer. */
    val captureError: String? = null,
    val analysis: FaceShapeAnalysis? = null,
    /** Les 5 probabilités, de la plus forte à la plus faible. */
    val probabilities: List<Pair<ModelFaceShape, Double>> = emptyList(),
    /** Toutes les montures notées (déconseillées comprises), meilleures d'abord. */
    val rankedFrames: List<RankedItem<FrameCard>> = emptyList(),
    val framesLoading: Boolean = false,
    val framesError: String? = null,
    val showDiscouraged: Boolean = false,
    val message: String? = null,
) {
    val visibleFrames: List<RankedItem<FrameCard>>
        get() = if (showDiscouraged) rankedFrames else rankedFrames.filter { it.score >= 0.0 }

    val hiddenCount: Int get() = rankedFrames.count { it.score < 0.0 }
}

/**
 * « Trouver mes lunettes idéales » : selfie -> forme du visage (modèle sur
 * l'appareil) -> montures du catalogue triées selon les règles. Le résultat
 * (forme, confiance, probabilités ; jamais la photo) est enregistré dans le
 * profil pour le tri « Recommandé pour vous » du catalogue.
 */
class FaceShapeViewModel(
    private val analyzer: FaceShapeAnalyzer,
    private val recommender: FaceShapeRecommender,
    private val faceProfileRepository: FaceProfileRepository,
    private val catalogRepository: CatalogRepository,
    private val favoritesRepository: FavoritesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FaceShapeUiState())
    val uiState: StateFlow<FaceShapeUiState> = _uiState.asStateFlow()

    val favoriteIds: StateFlow<Set<String>> = favoritesRepository.favoriteIds

    /** Résultat de la détection en direct (aperçu caméra). */
    fun onLiveIssue(issue: FaceIssue?) {
        if (_uiState.value.liveIssue != issue) _uiState.update { it.copy(liveIssue = issue) }
    }

    /** Photo prise ou importée, déjà remise à l'endroit. */
    fun analyze(photo: Bitmap) {
        if (_uiState.value.step == FaceShapeStep.ANALYZING) return
        _uiState.update { it.copy(step = FaceShapeStep.ANALYZING, captureError = null) }
        viewModelScope.launch {
            runCatchingCancellable { analyzer.analyze(photo) }
                .onSuccess { outcome ->
                    when (outcome) {
                        is FaceShapeOutcome.Rejected -> _uiState.update {
                            it.copy(step = FaceShapeStep.CAPTURE, captureError = outcome.issue.message)
                        }
                        is FaceShapeOutcome.Success -> showResult(outcome.probabilities)
                    }
                }
                .onFailure { e ->
                    Log.e(TAG, "Analyse impossible", e)
                    _uiState.update {
                        it.copy(step = FaceShapeStep.CAPTURE, captureError = "Analyse impossible. Réessayez avec une autre photo.")
                    }
                }
            photo.recycle()
        }
    }

    fun onPhotoError(message: String) = _uiState.update { it.copy(step = FaceShapeStep.CAPTURE, captureError = message) }

    private fun showResult(probabilities: Map<String, Double>) {
        val analysis = recommender.analyze(probabilities)
        _uiState.update {
            it.copy(
                step = FaceShapeStep.RESULT,
                analysis = analysis,
                probabilities = probabilities
                    .mapNotNull { (k, v) -> ModelFaceShape.fromKey(k)?.let { shape -> shape to v } }
                    .sortedByDescending { p -> p.second },
                framesLoading = true,
                framesError = null,
            )
        }
        // Enregistrement dans le profil (tri « Recommandé pour vous » du catalogue).
        viewModelScope.launch {
            runCatchingCancellable {
                faceProfileRepository.saveModelResult(analysis.mainShape.faceShape, analysis.confidence, probabilities)
            }.onFailure { e ->
                Log.w(TAG, "Profil non enregistré", e)
                _uiState.update { it.copy(message = "Résultat non enregistré dans votre profil : ${AppError.message(e)}") }
            }
        }
        viewModelScope.launch {
            runCatchingCancellable { catalogRepository.search(CatalogFilters(), limit = CATALOG_LIMIT) }
                .onSuccess { frames ->
                    val ranked = recommender.rank(frames, probabilities, { it.shape }, includeDiscouraged = true)
                    _uiState.update { it.copy(rankedFrames = ranked, framesLoading = false) }
                }
                .onFailure { e -> _uiState.update { it.copy(framesLoading = false, framesError = AppError.message(e)) } }
        }
    }

    fun toggleDiscouraged() = _uiState.update { it.copy(showDiscouraged = !it.showDiscouraged) }

    /** Nouvelle analyse : retour à la caméra. */
    fun restart() = _uiState.update { FaceShapeUiState() }

    fun toggleFavorite(frameId: String) {
        viewModelScope.launch {
            runCatchingCancellable { favoritesRepository.toggle(frameId) }
                .onFailure { e -> _uiState.update { it.copy(message = AppError.message(e)) } }
        }
    }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    companion object {
        private const val TAG = "FaceShape"
        private const val CATALOG_LIMIT = 200

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                FaceShapeViewModel(
                    c.faceShapeAnalyzer, c.faceShapeRecommender, c.faceProfileRepository,
                    c.catalogRepository, c.favoritesRepository,
                )
            }
        }
    }
}
