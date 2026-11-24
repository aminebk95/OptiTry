package isimm.ing1x.projetsem.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import isimm.ing1x.projetsem.core.ui.theme.spacing

/*
 * Briques du style « boutique » partagées par le tableau de bord, le panier,
 * la validation et le détail de commande : carte marine pour le chiffre clé,
 * cartes blanches titrées d'une icône ronde, pastilles.
 */

/** Marine du logo (identique en clair et en sombre) — lu dans le thème. */
val BrandNavy: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.extraColors.brand

/** Variante claire du marine (fin du dégradé des bandeaux). */
val BrandNavyLight: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.extraColors.brandBright

/** Coins des grandes cartes (forme « medium » du thème). */
val CardShape: Shape
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.shapes.medium

/** Dégradé marine des bandeaux (chiffre clé, profil, connexion). */
@Composable
@ReadOnlyComposable
fun brandGradient(): Brush =
    Brush.linearGradient(listOf(MaterialTheme.extraColors.brand, MaterialTheme.extraColors.brandBright))

/**
 * Carte marine en dégradé, ombre douce teintée, avec deux anneaux champagne
 * très discrets en filigrane (rappel des verres) : le montant le plus
 * important de l'écran. Le contenu est en blanc.
 */
@Composable
fun BrandCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = MaterialTheme.spacing.lg,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val gold = MaterialTheme.extraColors.brandGold
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.extraColors.onBrand) {
        Column(
            modifier
                .fillMaxWidth()
                .softShadow(shape, elevation = 20.dp, alpha = 0.3f)
                .background(brandGradient(), shape)
                .drawBehind {
                    // Filigrane « lunettes » en haut à droite.
                    val r = size.height * 0.42f
                    val stroke = Stroke(1.dp.toPx())
                    val c = Offset(size.width - r * 0.6f, r * 0.35f)
                    drawCircle(gold.copy(alpha = 0.18f), r, c, style = stroke)
                    drawCircle(gold.copy(alpha = 0.12f), r, Offset(c.x - r * 2.25f, c.y), style = stroke)
                }
                .padding(contentPadding),
            content = content,
        )
    }
}

/** Pastille translucide sur une carte marine : « 2 articles », « Payée »… */
@Composable
fun WhitePill(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.extraColors.onBrand,
        maxLines = 1,
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.extraColors.brandGlass)
            .padding(horizontal = MaterialTheme.spacing.sm, vertical = 6.dp),
    )
}

/** Icône dans un rond coloré (bleuté par défaut). */
@Composable
fun IconCircle(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(size).background(container, CircleShape)) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(size * 0.55f))
    }
}

/** Carte blanche titrée : icône ronde + titre, puis le contenu. */
@Composable
fun SectionCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = CardShape, modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconCircle(icon)
                Spacer(Modifier.width(MaterialTheme.spacing.sm))
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                trailing?.invoke()
            }
            Spacer(Modifier.height(MaterialTheme.spacing.md))
            content()
        }
    }
}

/** Bouton blanc sur une carte marine (texte marine), avec indicateur de chargement. */
@Composable
fun WhiteButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
) {
    val extra = MaterialTheme.extraColors
    val interaction = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        interactionSource = interaction,
        colors = ButtonDefaults.buttonColors(
            containerColor = extra.onBrand,
            contentColor = extra.brand,
            disabledContainerColor = extra.brandGlass,
            disabledContentColor = extra.onBrandMuted,
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp).pressScale(interaction),
    ) {
        if (isLoading) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = extra.brand)
        } else {
            Text(text, style = MaterialTheme.typography.titleSmall)
        }
    }
}
