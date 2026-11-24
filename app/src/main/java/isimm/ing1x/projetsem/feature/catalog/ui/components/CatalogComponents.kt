package isimm.ing1x.projetsem.feature.catalog.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import isimm.ing1x.projetsem.core.ui.components.StarColor
import isimm.ing1x.projetsem.core.ui.components.bounceWhenActivated
import isimm.ing1x.projetsem.core.ui.components.formatRating
import isimm.ing1x.projetsem.core.ui.components.lensHalo
import isimm.ing1x.projetsem.core.ui.components.pressScale
import isimm.ing1x.projetsem.core.ui.components.sharedFrameImage
import isimm.ing1x.projetsem.core.ui.theme.ImageShape
import isimm.ing1x.projetsem.core.ui.theme.ProductNameStyle
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import isimm.ing1x.projetsem.core.ui.theme.spacing
import isimm.ing1x.projetsem.core.util.formatPrice
import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameCard
import isimm.ing1x.projetsem.feature.frames.ui.components.FrameThumbnail

/**
 * Carte d'une monture, façon vitrine : photo posée sur un halo « verre »,
 * marque en petites capitales laiton, nom du modèle en Fraunces, prix,
 * puces (forme de la monture, raison d'une recommandation).
 *
 * [sharedImage] : la photo « vole » vers la fiche à l'ouverture ; à désactiver
 * quand la même monture est déjà affichée ailleurs sur l'écran.
 */
@Composable
fun FrameCardView(
    card: FrameCard,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    reason: String? = null,
    sharedImage: Boolean = true,
) {
    val spacing = MaterialTheme.spacing
    val interaction = remember { MutableInteractionSource() }
    Card(
        onClick = onClick,
        interactionSource = interaction,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = modifier.pressScale(interaction),
    ) {
        Box(Modifier.padding(spacing.xs)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(5f / 4f)
                    .sharedFrameImage(card.id, ImageShape, enabled = sharedImage)
                    .clip(ImageShape)
                    .lensHalo(),
            ) {
                FrameThumbnail(
                    imageUrl = card.thumbnailUrl,
                    shape = card.shape,
                    contentDescription = card.displayName,
                    background = Color.Transparent,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            FavoriteButton(
                isFavorite = isFavorite,
                onToggle = onToggleFavorite,
                modifier = Modifier.align(Alignment.TopEnd).padding(spacing.xxs),
            )
            if (card.has3dModel == true) {
                ImageBadge(
                    text = "Essai 3D",
                    icon = Icons.Outlined.ViewInAr,
                    container = MaterialTheme.extraColors.brand,
                    content = MaterialTheme.extraColors.onBrand,
                    modifier = Modifier.align(Alignment.BottomStart).padding(spacing.xs),
                )
            }
            if (card.isOutOfStock) {
                ImageBadge(
                    text = "Rupture",
                    container = MaterialTheme.colorScheme.errorContainer,
                    content = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(spacing.xs),
                )
            }
        }
        Column(Modifier.padding(start = spacing.sm, end = spacing.sm, bottom = spacing.sm, top = spacing.xxs)) {
            // Hiérarchie : la maison (marque), puis le modèle, puis le contexte.
            Text(
                card.brand.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.extraColors.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(card.model, style = ProductNameStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            card.shopName?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(spacing.xs))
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
            Spacer(Modifier.height(spacing.xs))
            if (reason != null) ReasonChip(reason) else ShapeTag(card.shape.label)
        }
    }
}

/** Puce discrète « forme de la monture » (Aviateur, Ronde…). */
@Composable
fun ShapeTag(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = modifier
            .clip(CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Cœur dans une pastille blanche ronde, posé sur une photo. */
@Composable
fun FavoriteButton(isFavorite: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val surface = MaterialTheme.colorScheme.surfaceContainerLowest
    FilledIconToggleButton(
        checked = isFavorite,
        onCheckedChange = { onToggle() },
        colors = IconButtonDefaults.filledIconToggleButtonColors(
            containerColor = surface.copy(alpha = 0.92f),
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            checkedContainerColor = surface.copy(alpha = 0.92f),
            checkedContentColor = FavoriteRed,
        ),
        modifier = modifier.size(size),
    ) {
        Icon(
            if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = if (isFavorite) "Retirer des favoris" else "Ajouter aux favoris",
            modifier = Modifier.size(size * 0.5f).bounceWhenActivated(isFavorite),
        )
    }
}

/** Rouge des favoris (cœur), commun à toute l'application. */
val FavoriteRed: Color
    @Composable @ReadOnlyComposable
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

/** Note compacte en pastille champagne : « ★ 4,6 ». */
@Composable
fun RatingPill(ratingAvg: Double, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.extraColors.accentContainer, shape = CircleShape, modifier = modifier) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Star, contentDescription = null, tint = StarColor, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(2.dp))
            Text(
                formatRating(ratingAvg),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.extraColors.onAccentContainer,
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
        shape = CircleShape,
        modifier = modifier,
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.extraColors.accent,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.size(4.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Titre de section en Fraunces, avec un court filet laiton dessous et une
 * action facultative à droite (« Tout voir »).
 */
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
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .width(28.dp)
                    .height(2.dp)
                    .background(MaterialTheme.extraColors.accent, CircleShape),
            )
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

/** Petite vignette (logo) avec repli sur l'initiale en Fraunces. */
@Composable
fun ShopLogo(logoUrl: String?, name: String, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.extraColors.accentContainer),
    ) {
        Text(
            name.take(1).uppercase(),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.extraColors.onAccentContainer,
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
