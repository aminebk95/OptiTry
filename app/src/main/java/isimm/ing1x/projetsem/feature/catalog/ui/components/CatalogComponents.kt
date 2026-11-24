package isimm.ing1x.projetsem.feature.catalog.ui.components

import isimm.ing1x.projetsem.core.ui.components.bounceWhenActivated
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import androidx.compose.ui.unit.dp
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import isimm.ing1x.projetsem.core.ui.components.StarColor
import isimm.ing1x.projetsem.core.ui.components.formatRating
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import isimm.ing1x.projetsem.core.util.formatPrice
import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameCard
import isimm.ing1x.projetsem.feature.frames.ui.components.FrameThumbnail

/**
 * Vignette d'un article : image (ou illustration de la forme), cœur favori,
 * marque, modèle, prix, note. [reason] : raison d'une recommandation.
 */
@Composable
fun FrameCardView(
    card: FrameCard,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    reason: String? = null,
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = modifier,
    ) {
        // Photo dans un cadre arrondi, en retrait du bord de la carte.
        Box(Modifier.padding(8.dp)) {
            FrameThumbnail(
                imageUrl = card.thumbnailUrl,
                shape = card.shape,
                contentDescription = card.displayName,
                modifier = Modifier.fillMaxWidth().aspectRatio(5f / 4f).clip(RoundedCornerShape(14.dp)),
            )
            FavoriteButton(
                isFavorite = isFavorite,
                onToggle = onToggleFavorite,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
            )
            if (card.has3dModel == true) {
                ImageBadge(
                    text = "3D",
                    icon = Icons.Outlined.ViewInAr,
                    container = MaterialTheme.colorScheme.primary,
                    content = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                )
            }
            if (card.isOutOfStock) {
                ImageBadge(
                    text = "Rupture",
                    container = MaterialTheme.colorScheme.errorContainer,
                    content = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                )
            }
        }
        Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
            // Hiérarchie : le modèle d'abord, puis le contexte (marque, boutique).
            Text(card.model, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(card.brand, card.shopName).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    formatPrice(card.price),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                // Sans avis : rien (une mention « pas d'avis » encombrait la ligne du prix).
                if (card.ratingCount > 0) RatingPill(card.ratingAvg)
            }
            reason?.let {
                Spacer(Modifier.height(8.dp))
                ReasonChip(it)
            }
        }
    }
}

/** Cœur dans une pastille blanche ronde, posé sur une photo. */
@Composable
fun FavoriteButton(isFavorite: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, size: Dp = 36.dp) {
    FilledIconToggleButton(
        checked = isFavorite,
        onCheckedChange = { onToggle() },
        colors = IconButtonDefaults.filledIconToggleButtonColors(
            containerColor = Color.White,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            checkedContainerColor = Color.White,
            checkedContentColor = FavoriteRed,
        ),
        modifier = modifier.size(size),
    ) {
        Icon(
            if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = if (isFavorite) "Retirer des favoris" else "Ajouter aux favoris",
            modifier = Modifier.size(size * 0.55f).bounceWhenActivated(isFavorite),
        )
    }
}

/** Rouge des favoris (cœur), commun à toute l'application. */
val FavoriteRed: Color
    @Composable @androidx.compose.runtime.ReadOnlyComposable
    get() = MaterialTheme.extraColors.favorite

@Composable
private fun ImageBadge(
    text: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    Surface(color = container, contentColor = content, shape = CircleShape, modifier = modifier) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            icon?.let {
                Icon(it, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(text, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Note compacte en pastille : « ★ 4,6 ». */
@Composable
fun RatingPill(ratingAvg: Double, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.extraColors.warningContainer.copy(alpha = 0.6f), shape = CircleShape, modifier = modifier) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Star, contentDescription = null, tint = StarColor, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(2.dp))
            Text(
                formatRating(ratingAvg),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.extraColors.onWarningContainer,
                modifier = Modifier.semantics { contentDescription = "Note : ${formatRating(ratingAvg)} sur 5" },
            )
        }
    }
}

/** Raison d'une recommandation (« Idéale pour votre visage rond »…). */
@Composable
fun ReasonChip(text: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.extraColors.accentContainer,
        contentColor = MaterialTheme.extraColors.onAccentContainer,
        shape = MaterialTheme.shapes.small,
        modifier = modifier,
    ) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(12.dp))
            Spacer(Modifier.size(4.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Titre de section, avec action facultative à droite (« Tout voir »). */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

/** Petite vignette ronde (logo) avec repli sur l'initiale. */
@Composable
fun ShopLogo(logoUrl: String?, name: String, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.primaryContainer),
    ) {
        Text(
            name.take(1).uppercase(),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        if (logoUrl != null) {
            AsyncImage(
                model = logoUrl,
                contentDescription = "Logo de $name",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}
