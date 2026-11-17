package isimm.ing1x.projetsem.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Palette OptiTry : bleu marine du logo (#021769). Pas de couleurs dynamiques
// (Material You) pour garder une identité visuelle constante.
//
// Une couleur = un rôle (docs/decisions.md, D25) :
//  - primary / primaryContainer : actions et éléments de marque (= couleur du logo) ;
//  - secondary / secondaryContainer : SÉLECTION (onglet actif, puces, filtres) —
//    c'est ce rôle que Material 3 donne à secondaryContainer ;
//  - tertiary (vert) : succès (livrée, en stock, payé) ;
//  - error : erreurs et actions destructives ;
//  - accent (corail, OptiTryExtraColors) : mise en avant (recommandations) ;
//  - warning (ambre, OptiTryExtraColors) : à surveiller (en attente, stock faible).
private val LightColors = lightColorScheme(
    primary = Color(0xFF021769),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDE1FF),
    onPrimaryContainer = Color(0xFF00105A),
    secondary = Color(0xFF585E72),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDE1F9),
    onSecondaryContainer = Color(0xFF151B2C),
    tertiary = Color(0xFF2F6B52),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFB2F0D2),
    onTertiaryContainer = Color(0xFF002114),
    // Fond gris clair + cartes blanches (surfaceContainerLow/Lowest) : les cartes
    // se détachent du fond sans bordure ni ombre marquée.
    background = Color(0xFFF1F2F6),
    onBackground = Color(0xFF191C20),
    surface = Color(0xFFF1F2F6),
    onSurface = Color(0xFF191C20),
    surfaceVariant = Color(0xFFDFE2EB),
    onSurfaceVariant = Color(0xFF43474E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFECEEF2),
    surfaceContainerHigh = Color(0xFFE6E8EC),
    surfaceContainerHighest = Color(0xFFE1E2E6),
    outline = Color(0xFF73777F),
    outlineVariant = Color(0xFFC3C6CF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB9C3FF),
    onPrimary = Color(0xFF0B2181),
    primaryContainer = Color(0xFF283B99),
    onPrimaryContainer = Color(0xFFDDE1FF),
    secondary = Color(0xFFC1C5DD),
    onSecondary = Color(0xFF2A3042),
    secondaryContainer = Color(0xFF414659),
    onSecondaryContainer = Color(0xFFDDE1F9),
    tertiary = Color(0xFF96D4B6),
    onTertiary = Color(0xFF003826),
    tertiaryContainer = Color(0xFF14513B),
    onTertiaryContainer = Color(0xFFB2F0D2),
    background = Color(0xFF111418),
    onBackground = Color(0xFFE1E2E8),
    surface = Color(0xFF111418),
    onSurface = Color(0xFFE1E2E8),
    surfaceVariant = Color(0xFF43474E),
    onSurfaceVariant = Color(0xFFC3C6CF),
    surfaceContainerLowest = Color(0xFF0C0E12),
    surfaceContainerLow = Color(0xFF191C20),
    surfaceContainer = Color(0xFF1D2024),
    surfaceContainerHigh = Color(0xFF272A2F),
    surfaceContainerHighest = Color(0xFF32353A),
    outline = Color(0xFF8D9199),
    outlineVariant = Color(0xFF43474E),
)

/** Couleurs hors schéma Material 3 (voir les rôles en tête de fichier). */
@Immutable
data class OptiTryExtraColors(
    val accent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

private val LightExtraColors = OptiTryExtraColors(
    accent = Color(0xFFB4533A),
    accentContainer = Color(0xFFFFDAD1),
    onAccentContainer = Color(0xFF3A0B02),
    warning = Color(0xFF855300),
    warningContainer = Color(0xFFFFDDB4),
    onWarningContainer = Color(0xFF2A1800),
)

private val DarkExtraColors = OptiTryExtraColors(
    accent = Color(0xFFFFB4A1),
    accentContainer = Color(0xFF733424),
    onAccentContainer = Color(0xFFFFDAD1),
    warning = Color(0xFFFFB95A),
    warningContainer = Color(0xFF653E00),
    onWarningContainer = Color(0xFFFFDDB4),
)

private val LocalExtraColors = staticCompositionLocalOf { LightExtraColors }

/** Accès : MaterialTheme.extraColors.accentContainer… */
val MaterialTheme.extraColors: OptiTryExtraColors
    @Composable @ReadOnlyComposable
    get() = LocalExtraColors.current

private val BaseTypography = Typography()

private fun TextStyle.scaled(size: Int, lineHeight: Int, weight: FontWeight) =
    copy(fontSize = size.sp, lineHeight = lineHeight.sp, fontWeight = weight)

// Échelle réduite (docs/decisions.md, D25) : 4 tailles de texte et 2 graisses.
//   22 SemiBold : titre d'écran et titre de section
//   16          : titre de carte (SemiBold), texte principal (Regular)
//   14          : texte courant (Regular), libellés et boutons (SemiBold)
//   12          : légendes (Regular), badges (SemiBold)
// + 32 SemiBold réservé aux chiffres héros (note moyenne, forme du visage).
// Les 15 styles Material restent utilisables mais retombent sur ces tailles.
private val OptiTryTypography = Typography(
    displayLarge = BaseTypography.displayLarge.scaled(32, 40, FontWeight.SemiBold),
    displayMedium = BaseTypography.displayMedium.scaled(32, 40, FontWeight.SemiBold),
    displaySmall = BaseTypography.displaySmall.scaled(32, 40, FontWeight.SemiBold),
    headlineLarge = BaseTypography.headlineLarge.scaled(22, 28, FontWeight.SemiBold),
    headlineMedium = BaseTypography.headlineMedium.scaled(22, 28, FontWeight.SemiBold),
    headlineSmall = BaseTypography.headlineSmall.scaled(22, 28, FontWeight.SemiBold),
    titleLarge = BaseTypography.titleLarge.scaled(22, 28, FontWeight.SemiBold),
    titleMedium = BaseTypography.titleMedium.scaled(16, 24, FontWeight.SemiBold),
    titleSmall = BaseTypography.titleSmall.scaled(14, 20, FontWeight.SemiBold),
    bodyLarge = BaseTypography.bodyLarge.scaled(16, 24, FontWeight.Normal),
    bodyMedium = BaseTypography.bodyMedium.scaled(14, 20, FontWeight.Normal),
    bodySmall = BaseTypography.bodySmall.scaled(12, 16, FontWeight.Normal),
    labelLarge = BaseTypography.labelLarge.scaled(14, 20, FontWeight.SemiBold),
    labelMedium = BaseTypography.labelMedium.scaled(12, 16, FontWeight.SemiBold),
    labelSmall = BaseTypography.labelSmall.scaled(12, 16, FontWeight.SemiBold),
)

private val OptiTryShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(20.dp), // cartes (Card utilise « medium »)
    large = RoundedCornerShape(24.dp),
)

@Composable
fun OptiTryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalExtraColors provides if (darkTheme) DarkExtraColors else LightExtraColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = OptiTryTypography,
            shapes = OptiTryShapes,
            content = content,
        )
    }
}
