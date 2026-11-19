package isimm.ing1x.projetsem.feature.auth.ui.components

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import isimm.ing1x.projetsem.R

/** Bleu marine du logo : fond du bandeau, identique en mode clair et sombre. */
private val BrandNavy = Color(0xFF021769)
private val OnBrand = Color.White
private val OnBrandSoft = Color.White.copy(alpha = 0.8f)

/**
 * Mise en page des écrans d'authentification : un bandeau bleu marine (le fond
 * du logo) qui porte la marque et le titre, puis une carte blanche qui le
 * chevauche et contient le formulaire.
 */
@Composable
fun AuthLayout(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)? = null,
    showBrand: Boolean = true,
    bandExtra: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    LightStatusBarIcons()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        // --- Bandeau ---
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .background(BrandNavy, RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                .statusBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 72.dp),
        ) {
            if (onBack != null) {
                Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour", tint = OnBrand)
                    }
                }
            } else {
                Spacer(Modifier.height(32.dp))
            }
            if (showBrand) {
                Image(
                    painterResource(R.drawable.optitry_glyph),
                    contentDescription = "OptiTry",
                    modifier = Modifier.size(88.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text("OptiTry", style = MaterialTheme.typography.titleMedium, color = OnBrand)
                Spacer(Modifier.height(24.dp))
            }
            Text(title, style = MaterialTheme.typography.headlineMedium, color = OnBrand, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = OnBrandSoft, textAlign = TextAlign.Center)
            bandExtra()
        }

        // --- Carte du formulaire, qui remonte sur le bandeau ---
        val cardShape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .offset(y = (-48).dp)
                .padding(horizontal = 16.dp)
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                // Ombre douce teintée de marine (jamais de gris pur).
                .shadow(24.dp, cardShape, ambientColor = BrandNavy.copy(alpha = 0.2f), spotColor = BrandNavy.copy(alpha = 0.2f))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest, cardShape)
                .padding(24.dp),
            content = content,
        )
        Spacer(Modifier.navigationBarsPadding())
    }
}

/** Icônes de la barre d'état en blanc, sur le bandeau marine. */
@Composable
private fun LightStatusBarIcons() = StatusBarIcons(darkIcons = false)

/**
 * Couleur des icônes de la barre d'état. Pas de restauration à la sortie de
 * l'écran : entre deux écrans, l'ancien se retirerait APRÈS l'arrivée du
 * nouveau et écraserait son réglage. Chaque écran fixe donc le sien
 * (RootScreen le remet pour les espaces client / opticien).
 */
@Composable
fun StatusBarIcons(darkIcons: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = darkIcons
    }
}

/**
 * Icônes de la barre d'état pour un écran plein écran (caméra, en-tête
 * coloré) : [darkIcons] tant que l'écran est affiché, puis retour aux
 * icônes du thème en le quittant (les écrans suivants ne les fixent pas).
 */
@Composable
fun ScreenStatusBarIcons(darkIcons: Boolean) {
    StatusBarIcons(darkIcons)
    val view = LocalView.current
    val themeDark = !androidx.compose.foundation.isSystemInDarkTheme()
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            if (!view.isInEditMode) {
                (view.context as? Activity)?.window?.let {
                    WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = themeDark
                }
            }
        }
    }
}

/** Trois atouts de l'application, affichés dans le bandeau de connexion. */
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
                .background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
        ) {
            Icon(icon, contentDescription = null, tint = OnBrand, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = OnBrandSoft)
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
