package isimm.ing1x.projetsem.core.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import kotlin.math.min

/*
 * Signature visuelle « OptiTry Maison » : halo de verre derrière les montures,
 * motif « double cercle » (des lunettes stylisées), ombres douces teintées,
 * squelettes lumineux (shimmer) pendant les chargements.
 * Tout passe par le thème : aucune couleur ni taille de marque en dur ici.
 */

/**
 * Ombre douce teintée (marine en clair, noir en sombre), réservée aux
 * éléments héros : carte marine, panneau flottant, barre d'onglets.
 */
fun Modifier.softShadow(shape: Shape, elevation: Dp = 16.dp, alpha: Float = 0.18f): Modifier = composed {
    val tint = MaterialTheme.extraColors.shadow.copy(alpha = alpha)
    shadow(elevation, shape, clip = false, ambientColor = tint, spotColor = tint)
}

/**
 * Halo de verre : un dégradé radial doux, rond comme un verre de lunettes,
 * derrière une photo de monture (présentation « vitrine »).
 */
fun Modifier.lensHalo(): Modifier = composed {
    val halo = MaterialTheme.extraColors.halo
    val base = MaterialTheme.colorScheme.surfaceContainerLowest
    drawBehind {
        drawRect(base)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(halo, halo.copy(alpha = 0.55f), base.copy(alpha = 0f)),
                center = center,
                radius = size.maxDimension * 0.62f,
            ),
            radius = size.maxDimension * 0.62f,
            center = center,
        )
    }
}

/**
 * Motif lunettes : deux verres ronds reliés par un pont. Sert de signature
 * dans les états vides, les erreurs et le chargement. [progress] (0..1)
 * permet de tracer les verres progressivement (chargement).
 */
@Composable
fun GlassesMark(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    lensFill: Color = MaterialTheme.extraColors.accentContainer,
    progress: Float = 1f,
) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.06f
        val r = min(size.width / 4.6f, size.height / 2.4f)
        val cy = size.height / 2f
        val left = Offset(size.width / 2f - r * 1.25f, cy)
        val right = Offset(size.width / 2f + r * 1.25f, cy)
        // Verres teintés (champagne), puis montures.
        drawCircle(lensFill, r, left)
        drawCircle(lensFill, r, right)
        val sweep = 360f * progress.coerceIn(0f, 1f)
        val style = Stroke(stroke, cap = StrokeCap.Round)
        listOf(left, right).forEachIndexed { i, c ->
            drawArc(
                color = color,
                startAngle = if (i == 0) 200f else -20f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(c.x - r, c.y - r),
                size = Size(r * 2, r * 2),
                style = style,
            )
        }
        // Pont et branches.
        if (progress >= 1f) {
            drawArc(
                color = color,
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(size.width / 2f - r * 0.32f, cy - r * 0.3f),
                size = Size(r * 0.64f, r * 0.64f),
                style = style,
            )
            drawLine(color, Offset(left.x - r, cy - r * 0.2f), Offset(left.x - r * 1.35f, cy - r * 0.45f), stroke, StrokeCap.Round)
            drawLine(color, Offset(right.x + r, cy - r * 0.2f), Offset(right.x + r * 1.35f, cy - r * 0.45f), stroke, StrokeCap.Round)
        }
    }
}

/**
 * Médaillon rond avec halo : le motif lunettes (ou un contenu) au centre d'un
 * disque champagne. Utilisé en tête des états vides / erreurs.
 */
@Composable
fun LensMedallion(
    modifier: Modifier = Modifier,
    size: Dp = 120.dp,
    container: Color = MaterialTheme.extraColors.accentContainer,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .drawBehind {
                // Deux anneaux concentriques très légers autour du disque : effet « verre ».
                drawCircle(container.copy(alpha = 0.35f), radius = this.size.minDimension / 2f)
                drawCircle(container, radius = this.size.minDimension / 2f * 0.78f)
            },
        content = content,
    )
}

/**
 * Reflet lumineux qui balaie un squelette (chargement). À poser sur une forme
 * déjà découpée (clip) : Modifier.clip(shape).shimmer().
 */
fun Modifier.shimmer(): Modifier = composed {
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainerLowest
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerX",
    )
    drawBehind {
        drawRect(base)
        val w = size.width
        drawRect(
            Brush.linearGradient(
                colors = listOf(base, highlight.copy(alpha = 0.9f), base),
                start = Offset(w * x - w * 0.5f, 0f),
                end = Offset(w * x, size.height),
            ),
        )
    }
}

/** Bloc de squelette : rectangle arrondi lumineux. */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, shape: Shape = MaterialTheme.shapes.small) {
    Box(modifier.graphicsLayer { this.shape = shape; clip = true }.shimmer())
}
