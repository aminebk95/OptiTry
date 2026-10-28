package isimm.ing1x.projetsem.feature.reviews.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.RatingStars
import isimm.ing1x.projetsem.core.ui.components.StarColor
import isimm.ing1x.projetsem.core.ui.components.formatRating
import isimm.ing1x.projetsem.feature.auth.ui.components.ErrorBanner
import isimm.ing1x.projetsem.feature.reviews.domain.ReviewValidator
import isimm.ing1x.projetsem.core.util.formatDate
import isimm.ing1x.projetsem.feature.reviews.domain.model.RatingBreakdown
import isimm.ing1x.projetsem.feature.reviews.domain.model.Review

/** Sélecteur de note : 5 étoiles touchables (accessibles comme des boutons radio). */
@Composable
fun StarPicker(rating: Int, onRatingChange: (Int) -> Unit, enabled: Boolean = true) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.Center) {
            for (star in 1..5) {
                Icon(
                    if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = "$star étoile${if (star > 1) "s" else ""}",
                    tint = StarColor,
                    modifier = Modifier
                        .size(48.dp)
                        .selectable(selected = star == rating, enabled = enabled, role = Role.RadioButton) { onRatingChange(star) }
                        .padding(4.dp),
                )
            }
        }
        Text(ReviewValidator.ratingLabel(rating), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Feuille « Votre avis » : autonome (son propre ViewModel, une instance par
 * article). [onDone] reçoit le message de fin pour que l'écran hôte se recharge.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewEditorSheet(
    frameId: String,
    frameName: String,
    onDismiss: () -> Unit,
    onDone: (message: String) -> Unit,
) {
    val viewModel: ReviewEditorViewModel = viewModel(key = "review-$frameId", factory = ReviewEditorViewModel.factory(frameId))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.load() }
    LaunchedEffect(state.doneMessage) { state.doneMessage?.let(onDone) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.padding(horizontal = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (state.existing == null) "Votre avis" else "Modifier votre avis", style = MaterialTheme.typography.titleLarge)
            Text(frameName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(24.dp))
                state.loadError != null -> ErrorBanner(state.loadError!!)
                !state.canReview -> Text(
                    "Vous pourrez noter cette monture une fois votre commande livrée. " +
                        "Seuls les clients qui l'ont reçue peuvent laisser un avis.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                else -> {
                    StarPicker(state.rating, viewModel::setRating, enabled = !state.isSaving)
                    state.ratingError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    OutlinedTextField(
                        value = state.comment,
                        onValueChange = viewModel::setComment,
                        label = { Text("Commentaire (facultatif)") },
                        placeholder = { Text("Confort, qualité, rendu de l'essayage virtuel…") },
                        isError = state.commentError != null,
                        supportingText = {
                            Text(state.commentError ?: "${state.comment.trim().length} / ${ReviewValidator.MAX_COMMENT}")
                        },
                        minLines = 3,
                        enabled = !state.isSaving,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    state.error?.let { ErrorBanner(it) }
                    Button(
                        onClick = viewModel::save,
                        enabled = !state.isSaving,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) { Text(if (state.isSaving) "Enregistrement…" else if (state.existing == null) "Publier mon avis" else "Enregistrer") }
                    if (state.existing != null) {
                        TextButton(
                            onClick = viewModel::delete,
                            enabled = !state.isSaving,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) { Text("Supprimer mon avis", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** Un avis : étoiles, auteur, date, commentaire ; [subtitle] = article (vue opticien). */
@Composable
fun ReviewItem(review: Review, isMine: Boolean = false, subtitle: String? = null) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RatingStars(review.rating.toDouble(), starSize = 14.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                if (isMine) "Vous" else review.authorName,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
            )
            Text(
                formatDate(review.createdAt) + if (review.isEdited) " · modifié" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        subtitle?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        review.comment?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Note moyenne + barres de répartition par nombre d'étoiles. */
@Composable
fun RatingBreakdownView(breakdown: RatingBreakdown, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(96.dp)) {
            Text(formatRating(breakdown.average), style = MaterialTheme.typography.displaySmall)
            RatingStars(breakdown.average, starSize = 14.dp)
            Text("${breakdown.count} avis", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (star in 5 downTo 1) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$star", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(12.dp))
                    LinearProgressIndicator(
                        progress = { breakdown.share(star) },
                        color = StarColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        drawStopIndicator = {},
                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp).height(6.dp),
                    )
                    Text("${breakdown.countsByStar[star - 1]}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(20.dp))
                }
            }
        }
    }
}
