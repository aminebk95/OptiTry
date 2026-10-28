package isimm.ing1x.projetsem.feature.reviews.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.jan.supabase.exceptions.RestException
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.reviews.domain.ReviewRepository
import isimm.ing1x.projetsem.feature.reviews.domain.ReviewValidator
import isimm.ing1x.projetsem.feature.reviews.domain.model.Review
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReviewEditorUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    /** Achat livré : seul cas où la base accepte l'avis. */
    val canReview: Boolean = false,
    val existing: Review? = null,
    val rating: Int = 0,
    val comment: String = "",
    val ratingError: String? = null,
    val commentError: String? = null,
    val isSaving: Boolean = false,
    val error: String? = null,
    /** Message de fin (« Merci pour votre avis »…) : la feuille se ferme. */
    val doneMessage: String? = null,
)

/** Création / modification / suppression de l'avis du client sur un article. */
class ReviewEditorViewModel(
    private val frameId: String,
    private val authRepository: AuthRepository,
    private val reviewRepository: ReviewRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewEditorUiState())
    val uiState: StateFlow<ReviewEditorUiState> = _uiState.asStateFlow()

    /** Appelé à chaque ouverture de la feuille (état remis à jour). */
    fun load() {
        viewModelScope.launch {
            _uiState.value = ReviewEditorUiState(isLoading = true)
            runCatchingCancellable {
                val userId = authRepository.currentUserId() ?: error("Session expirée")
                val can = async { reviewRepository.canReview(frameId) }
                val mine = async { reviewRepository.myReview(userId, frameId) }
                can.await() to mine.await()
            }.onSuccess { (can, mine) ->
                _uiState.value = ReviewEditorUiState(
                    isLoading = false,
                    canReview = can,
                    existing = mine,
                    rating = mine?.rating ?: 0,
                    comment = mine?.comment.orEmpty(),
                )
            }.onFailure { e ->
                _uiState.value = ReviewEditorUiState(isLoading = false, loadError = AppError.message(e))
            }
        }
    }

    fun setRating(value: Int) = _uiState.update { it.copy(rating = value, ratingError = null, error = null) }

    fun setComment(value: String) = _uiState.update { it.copy(comment = value, commentError = null, error = null) }

    fun save() {
        val s = _uiState.value
        if (s.isSaving) return
        val ratingError = ReviewValidator.ratingError(s.rating)
        val commentError = ReviewValidator.commentError(s.comment)
        if (ratingError != null || commentError != null) {
            _uiState.update { it.copy(ratingError = ratingError, commentError = commentError) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            runCatchingCancellable {
                reviewRepository.save(s.existing, frameId, s.rating, ReviewValidator.normalizeComment(s.comment))
            }.onSuccess {
                _uiState.update {
                    it.copy(isSaving = false, doneMessage = if (s.existing == null) "Merci pour votre avis !" else "Avis modifié")
                }
            }.onFailure { e ->
                _uiState.update { it.copy(isSaving = false, error = messageFor(e)) }
            }
        }
    }

    fun delete() {
        val existing = _uiState.value.existing ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            runCatchingCancellable { reviewRepository.delete(existing.id) }
                .onSuccess { _uiState.update { it.copy(isSaving = false, doneMessage = "Avis supprimé") } }
                .onFailure { e -> _uiState.update { it.copy(isSaving = false, error = AppError.message(e)) } }
        }
    }

    /** Refus de la politique RLS = l'article n'a pas (encore) été livré à ce client. */
    private fun messageFor(e: Throwable): String {
        val text = (e as? RestException)?.let { "${it.error} ${it.description}" }.orEmpty()
        return if ("row-level security" in text) {
            "Vous pourrez noter cet article une fois votre commande livrée."
        } else {
            AppError.message(e)
        }
    }

    companion object {
        fun factory(frameId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                ReviewEditorViewModel(frameId, c.authRepository, c.reviewRepository)
            }
        }
    }
}
