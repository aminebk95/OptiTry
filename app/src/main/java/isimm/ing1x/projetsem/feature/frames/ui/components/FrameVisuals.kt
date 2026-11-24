package isimm.ing1x.projetsem.feature.frames.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import androidx.compose.ui.layout.ContentScale
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape

/**
 * Dessin schématique d'une monture selon sa forme : sert de visuel quand
 * l'article n'a pas encore de photo (et pendant le chargement).
 */
@Composable
fun FrameShapeIllustration(
    shape: FrameShape,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Canvas(modifier) {
        val stroke = Stroke(width = size.minDimension * 0.045f, cap = StrokeCap.Round)
        // Deux verres côte à côte, centrés, avec un pont entre eux.
        val lensW = size.width * 0.36f
        val lensH = when (shape) {
            FrameShape.RECTANGULAIRE -> lensW * 0.55f
            FrameShape.CARREE -> lensW * 0.85f
            FrameShape.RONDE -> lensW
            FrameShape.OVALE -> lensW * 0.7f
            FrameShape.AVIATEUR -> lensW * 0.85f
            FrameShape.PAPILLON -> lensW * 0.7f
            FrameShape.WAYFARER -> lensW * 0.7f
            FrameShape.BROWLINE -> lensW * 0.7f
            FrameShape.GEOMETRIQUE -> lensW * 0.8f
            FrameShape.OVERSIZE -> lensW * 0.95f
            FrameShape.SANS_MONTURE -> lensW * 0.65f
        }
        val gap = size.width * 0.1f
        val top = (size.height - lensH) / 2f
        val leftX = (size.width - 2 * lensW - gap) / 2f
        val rightX = leftX + lensW + gap

        for ((x, mirrored) in listOf(leftX to false, rightX to true)) {
            drawLens(shape, Rect(Offset(x, top), Size(lensW, lensH)), mirrored, color, stroke)
        }
        // Pont
        val bridgeY = top + lensH * if (shape == FrameShape.AVIATEUR) 0.2f else 0.3f
        drawLine(color, Offset(leftX + lensW, bridgeY), Offset(rightX, bridgeY), stroke.width, StrokeCap.Round)
        // Départ des branches
        drawLine(color, Offset(leftX, top + lensH * 0.2f), Offset(leftX - lensW * 0.15f, top + lensH * 0.15f), stroke.width, StrokeCap.Round)
        drawLine(color, Offset(rightX + lensW, top + lensH * 0.2f), Offset(rightX + lensW * 1.15f, top + lensH * 0.15f), stroke.width, StrokeCap.Round)
    }
}

private fun DrawScope.drawLens(shape: FrameShape, r: Rect, mirrored: Boolean, color: Color, stroke: Stroke) {
    when (shape) {
        FrameShape.RONDE, FrameShape.OVALE -> drawOval(color, r.topLeft, r.size, style = stroke)
        FrameShape.RECTANGULAIRE, FrameShape.CARREE ->
            drawRoundRect(color, r.topLeft, r.size, CornerRadius(r.width * 0.12f), style = stroke)
        FrameShape.WAYFARER -> drawPath(trapezoid(r, topWider = true), color, style = stroke)
        FrameShape.AVIATEUR -> drawPath(teardrop(r, mirrored), color, style = stroke)
        FrameShape.PAPILLON -> drawPath(catEye(r, mirrored), color, style = stroke)
        FrameShape.OVERSIZE ->
            drawRoundRect(color, r.topLeft, r.size, CornerRadius(r.width * 0.3f), style = stroke)
        // Browline : sourcil épais en haut, cercle fin dessous.
        FrameShape.BROWLINE -> {
            drawOval(color.copy(alpha = 0.5f), r.topLeft, r.size, style = Stroke(stroke.width * 0.5f))
            drawLine(color, r.topLeft, Offset(r.right, r.top), stroke.width * 1.8f, StrokeCap.Round)
        }
        FrameShape.GEOMETRIQUE -> drawPath(hexagon(r), color, style = stroke)
        // Sans monture : verre seul, trait fin et léger.
        FrameShape.SANS_MONTURE ->
            drawRoundRect(color.copy(alpha = 0.45f), r.topLeft, r.size, CornerRadius(r.width * 0.25f), style = Stroke(stroke.width * 0.5f))
    }
}

/** Hexagone (monture géométrique). */
private fun hexagon(r: Rect): Path = Path().apply {
    val q = r.width * 0.25f
    moveTo(r.left + q, r.top)
    lineTo(r.right - q, r.top)
    lineTo(r.right, r.center.y)
    lineTo(r.right - q, r.bottom)
    lineTo(r.left + q, r.bottom)
    lineTo(r.left, r.center.y)
    close()
}

/** Haut plus large que le bas, coins arrondis (wayfarer). */
private fun trapezoid(r: Rect, topWider: Boolean): Path = Path().apply {
    val inset = r.width * 0.1f
    val (topIn, bottomIn) = if (topWider) 0f to inset else inset to 0f
    moveTo(r.left + topIn, r.top)
    lineTo(r.right - topIn, r.top)
    quadraticTo(r.right, r.top, r.right - bottomIn * 0.3f, r.top + r.height * 0.4f)
    lineTo(r.right - bottomIn, r.bottom - r.height * 0.15f)
    quadraticTo(r.right - bottomIn, r.bottom, r.right - bottomIn - r.width * 0.15f, r.bottom)
    lineTo(r.left + bottomIn + r.width * 0.15f, r.bottom)
    quadraticTo(r.left + bottomIn, r.bottom, r.left + bottomIn, r.bottom - r.height * 0.15f)
    lineTo(r.left + bottomIn * 0.3f, r.top + r.height * 0.4f)
    quadraticTo(r.left, r.top, r.left + topIn, r.top)
    close()
}

/** Goutte d'eau, pointe vers l'extérieur et le bas (aviateur). */
private fun teardrop(r: Rect, mirrored: Boolean): Path = Path().apply {
    val inner = if (mirrored) r.left else r.right
    val outer = if (mirrored) r.right else r.left
    moveTo(inner, r.top + r.height * 0.1f)
    cubicTo(inner, r.bottom * 0.98f, outer + (inner - outer) * 0.4f, r.bottom, outer + (inner - outer) * 0.25f, r.bottom - r.height * 0.05f)
    cubicTo(outer, r.bottom - r.height * 0.2f, outer, r.top, outer + (inner - outer) * 0.3f, r.top)
    lineTo(inner, r.top + r.height * 0.1f)
    close()
}

/** Coin extérieur supérieur relevé (papillon / cat-eye). */
private fun catEye(r: Rect, mirrored: Boolean): Path = Path().apply {
    val inner = if (mirrored) r.left else r.right
    val outer = if (mirrored) r.right else r.left
    val dir = if (mirrored) 1f else -1f
    moveTo(inner, r.top + r.height * 0.25f)
    cubicTo(inner, r.bottom, outer - dir * r.width * 0.05f, r.bottom, outer, r.top + r.height * 0.35f)
    lineTo(outer + dir * r.width * 0.08f, r.top - r.height * 0.12f)
    cubicTo(outer - dir * r.width * 0.3f, r.top, inner, r.top, inner, r.top + r.height * 0.25f)
    close()
}

/**
 * Vignette d'un article : la photo si elle existe, sinon (ou pendant le
 * chargement / en cas d'erreur) l'illustration de sa forme.
 */
@Composable
fun FrameThumbnail(
    imageUrl: String?,
    shape: FrameShape,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    /** Fond derrière la photo ; transparent pour laisser voir un halo posé dessous. */
    background: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.background(background),
    ) {
        val placeholder: @Composable () -> Unit = {
            FrameShapeIllustration(shape, Modifier.fillMaxSize().padding(8.dp))
        }
        if (imageUrl == null) {
            placeholder()
        } else {
            SubcomposeAsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                loading = { placeholder() },
                error = { placeholder() },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
