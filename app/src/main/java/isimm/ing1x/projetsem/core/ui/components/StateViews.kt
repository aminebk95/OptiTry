package isimm.ing1x.projetsem.core.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import isimm.ing1x.projetsem.core.ui.theme.ImageShape
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import isimm.ing1x.projetsem.core.ui.theme.spacing

// États génériques réutilisés par tous les écrans : chargement, erreur, vide.
// Signature commune : le motif « lunettes » dans un médaillon champagne,
// un titre en serif, un message court et bienveillant.

/**
 * Chargement : les deux verres se tracent en boucle.
 * [onMedia] = posé sur un écran caméra (fond noir) : motif et texte clairs.
 */
@Composable
fun LoadingView(modifier: Modifier = Modifier, message: String? = null, onMedia: Boolean = false) {
    val transition = rememberInfiniteTransition(label = "loading")
    val progress by transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = Emphasized), RepeatMode.Reverse),
        label = "lenses",
    )
    val label = message ?: "Chargement…"
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(MaterialTheme.spacing.xl)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                liveRegion = LiveRegionMode.Polite
            },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val extra = MaterialTheme.extraColors
        GlassesMark(
            Modifier.size(width = 88.dp, height = 40.dp),
            color = if (onMedia) extra.brandGold else MaterialTheme.colorScheme.primary,
            lensFill = if (onMedia) extra.mediaGlass else extra.accentContainer,
            progress = progress,
        )
        if (message != null) {
            Spacer(Modifier.height(MaterialTheme.spacing.md))
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = if (onMedia) extra.onMediaMuted else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun ErrorView(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    MessageView(
        icon = Icons.Outlined.CloudOff,
        title = "Oups, petit contretemps",
        message = message,
        modifier = modifier,
        actionLabel = if (onRetry != null) "Réessayer" else null,
        onAction = onRetry,
        isError = true,
    )
}

/** État vide. Sans [icon], le médaillon affiche le motif lunettes de la marque. */
@Composable
fun EmptyView(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    MessageView(icon, title, message, modifier, actionLabel, onAction, isError = false)
}

@Composable
private fun MessageView(
    icon: ImageVector?,
    title: String,
    message: String,
    modifier: Modifier,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    isError: Boolean,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(MaterialTheme.spacing.xl),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        StateMedallion(icon, isError, Modifier.popIn())
        Spacer(Modifier.height(MaterialTheme.spacing.lg))
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fadeInUp(120),
        )
        Spacer(Modifier.height(MaterialTheme.spacing.xs))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fadeInUp(180),
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(MaterialTheme.spacing.lg))
            val interaction = remember { MutableInteractionSource() }
            Button(
                onClick = onAction,
                interactionSource = interaction,
                modifier = Modifier
                    .heightIn(min = MaterialTheme.spacing.touch)
                    .fadeInUp(240)
                    .pressScale(interaction),
            ) { Text(actionLabel) }
        }
    }
}

/** Médaillon : motif lunettes (par défaut) ou icône dédiée ; rouge doux pour une erreur. */
@Composable
private fun StateMedallion(icon: ImageVector?, isError: Boolean, modifier: Modifier) {
    val container = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.extraColors.accentContainer
    val tint = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.primary
    LensMedallion(modifier, container = container) {
        if (icon == null) {
            GlassesMark(
                Modifier.size(width = 64.dp, height = 30.dp),
                color = tint,
                lensFill = MaterialTheme.colorScheme.surfaceContainerLowest,
            )
        } else {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(44.dp))
        }
    }
}

// ── Squelettes (shimmer) ───────────────────────────────────────────────────

/** Squelette d'une carte monture (photo + 2 lignes + prix). */
@Composable
fun FrameCardSkeleton(modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.medium, modifier = modifier) {
        Column(Modifier.padding(MaterialTheme.spacing.xs)) {
            SkeletonBlock(Modifier.fillMaxWidth().aspectRatio(5f / 4f), shape = ImageShape)
            Column(Modifier.padding(MaterialTheme.spacing.xs)) {
                SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(14.dp), shape = CircleShape)
                Spacer(Modifier.height(MaterialTheme.spacing.xs))
                SkeletonBlock(Modifier.fillMaxWidth(0.45f).height(10.dp), shape = CircleShape)
                Spacer(Modifier.height(MaterialTheme.spacing.sm))
                SkeletonBlock(Modifier.width(64.dp).height(18.dp), shape = CircleShape)
            }
        }
    }
}

/** Grille de squelettes de cartes (2 colonnes) : catalogue, favoris, accueil. */
@Composable
fun FrameGridSkeleton(modifier: Modifier = Modifier, rows: Int = 3) {
    val spacing = MaterialTheme.spacing
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = spacing.md, vertical = spacing.xs)
            .semantics { contentDescription = "Chargement des montures" },
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        repeat(rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                FrameCardSkeleton(Modifier.weight(1f))
                FrameCardSkeleton(Modifier.weight(1f))
            }
        }
    }
}

/** Squelette d'une liste de lignes (commandes, articles du panier…). */
@Composable
fun ListSkeleton(modifier: Modifier = Modifier, rows: Int = 5) {
    val spacing = MaterialTheme.spacing
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = spacing.md, vertical = spacing.xs)
            .semantics { contentDescription = "Chargement" },
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        repeat(rows) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.medium) {
                Row(Modifier.fillMaxWidth().padding(spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    SkeletonBlock(Modifier.size(56.dp), shape = MaterialTheme.shapes.small)
                    Spacer(Modifier.width(spacing.md))
                    Column(Modifier.weight(1f)) {
                        SkeletonBlock(Modifier.fillMaxWidth(0.6f).height(14.dp), shape = CircleShape)
                        Spacer(Modifier.height(spacing.xs))
                        SkeletonBlock(Modifier.fillMaxWidth(0.35f).height(10.dp), shape = CircleShape)
                    }
                }
            }
        }
    }
}
