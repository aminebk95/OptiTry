package isimm.ing1x.projetsem.feature.auth.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * En-tête des écrans d'authentification. Hiérarchie : le titre de l'écran est
 * l'élément principal (22 sp) ; la marque, plus discrète, l'introduit.
 */
@Composable
fun AuthHeader(title: String, subtitle: String, showBrand: Boolean = true) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        if (showBrand) {
            BrandMark()
            Spacer(Modifier.height(8.dp))
            Text(
                "OptiTry",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(24.dp))
        }
        Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Logo : une paire de lunettes dessinée, dans un carré arrondi aux couleurs de la marque. */
@Composable
fun BrandMark(size: Dp = 72.dp) {
    val ink = MaterialTheme.colorScheme.primary
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(size * 0.3f)),
    ) {
        Canvas(Modifier.size(size * 0.66f)) {
            val s = this.size.width
            val stroke = Stroke(width = s * 0.075f, cap = StrokeCap.Round)
            val lensW = s * 0.38f
            val lensH = s * 0.3f
            val top = s * 0.38f
            val radius = CornerRadius(s * 0.12f)
            // Verres
            drawRoundRect(ink, Offset(s * 0.05f, top), Size(lensW, lensH), radius, style = stroke)
            drawRoundRect(ink, Offset(s * 0.57f, top), Size(lensW, lensH), radius, style = stroke)
            // Pont
            drawArc(
                ink, startAngle = 200f, sweepAngle = 140f, useCenter = false,
                topLeft = Offset(s * 0.41f, top - s * 0.02f), size = Size(s * 0.18f, s * 0.14f), style = stroke,
            )
            // Départ des branches
            drawLine(ink, Offset(s * 0.06f, top + s * 0.03f), Offset(0f, top - s * 0.06f), stroke.width, StrokeCap.Round)
            drawLine(ink, Offset(s * 0.94f, top + s * 0.03f), Offset(s, top - s * 0.06f), stroke.width, StrokeCap.Round)
        }
    }
}

/** Trois atouts de l'application, pour l'écran de connexion. */
@Composable
fun AuthHighlights(modifier: Modifier = Modifier) {
    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = modifier.fillMaxWidth()) {
        Highlight(Icons.Outlined.ViewInAr, "Essayage 3D")
        Highlight(Icons.Outlined.Face, "Forme du visage")
        Highlight(Icons.Outlined.Storefront, "Opticiens locaux")
    }
}

@Composable
private fun Highlight(icon: ImageVector, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(12.dp)),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Bandeau d'erreur dans un formulaire. */
@Composable
fun ErrorBanner(message: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Séparateur « ou » (texte personnalisable : « ou avec votre e-mail »…). */
@Composable
fun OrDivider(text: String = "ou") {
    val line = MaterialTheme.colorScheme.outlineVariant
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(Modifier.weight(1f), color = line)
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        HorizontalDivider(Modifier.weight(1f), color = line)
    }
}

/** Bouton « Continuer avec Google » : fond neutre et logo « G » officiel (charte Google). */
@Composable
fun GoogleButton(onClick: () -> Unit, isLoading: Boolean, enabled: Boolean) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !isLoading,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        if (isLoading) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                GoogleLogo(Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text("Continuer avec Google", style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

private val GoogleBlue = Color(0xFF4285F4)
private val GoogleGreen = Color(0xFF34A853)
private val GoogleYellow = Color(0xFFFBBC05)
private val GoogleRed = Color(0xFFEA4335)

/** Logo « G » de Google dessiné (quatre arcs + barre), sans image à embarquer. */
@Composable
private fun GoogleLogo(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val d = size.minDimension
        val w = d * 0.2f
        val arcTopLeft = Offset(w / 2, w / 2)
        val arcSize = Size(d - w, d - w)
        fun arc(color: Color, start: Float, sweep: Float) =
            drawArc(color, start, sweep, useCenter = false, topLeft = arcTopLeft, size = arcSize, style = Stroke(w))
        arc(GoogleRed, -140f, 100f)     // haut
        arc(GoogleYellow, 140f, 80f)    // gauche
        arc(GoogleGreen, 40f, 100f)     // bas
        arc(GoogleBlue, 0f, 40f)        // bas droite
        // Barre horizontale du G
        drawRect(GoogleBlue, topLeft = Offset(d / 2, d / 2 - w / 2), size = Size(d / 2 - w / 4, w))
    }
}
