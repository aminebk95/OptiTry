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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import isimm.ing1x.projetsem.R

// Identité « OptiTry Maison » : une boutique d'opticien haut de gamme.
// Marine du logo (#021769) + champagne / laiton (la couleur des montures
// métal) sur un fond ivoire « porcelaine ». Pas de couleurs dynamiques
// (Material You) : l'identité reste la même sur tous les téléphones.
//
// Une couleur = un rôle (docs/decisions.md, D25, revu pour la refonte) :
//  - primary / primaryContainer : actions et éléments de marque ;
//  - secondary / secondaryContainer : SÉLECTION (onglet actif, puces, filtres) ;
//  - tertiary (vert sauge) : succès (livrée, en stock, payé) ;
//  - error : erreurs et actions destructives ;
//  - accent (laiton / champagne, OptiTryExtraColors) : mise en avant
//    (recommandations, résultat de forme du visage, miroir magique) ;
//  - warning (ambre) : à surveiller (en attente, stock faible) ;
//  - brand / media : bandeaux marine et écrans caméra, identiques dans les deux thèmes.
//
// Contrastes vérifiés (WCAG AA ≥ 4,5:1 pour le texte) : marine/ivoire ≈ 15:1,
// laiton/ivoire ≈ 5,9:1, marine/champagne ≈ 7:1, onSurfaceVariant/ivoire ≈ 8:1.
private val LightColors = lightColorScheme(
    primary = Color(0xFF021769),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDEE1FF),
    onPrimaryContainer = Color(0xFF00105A),
    inversePrimary = Color(0xFFBAC4FF),
    secondary = Color(0xFF5B5E72),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3E2F6),
    onSecondaryContainer = Color(0xFF181A2C),
    tertiary = Color(0xFF2F6B52),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFB9EFD3),
    onTertiaryContainer = Color(0xFF002114),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    // Fond ivoire + cartes blanches : les cartes se détachent sans bordure.
    background = Color(0xFFFAF7F2),
    onBackground = Color(0xFF1B1B22),
    surface = Color(0xFFFAF7F2),
    onSurface = Color(0xFF1B1B22),
    surfaceVariant = Color(0xFFE8E3DA),
    onSurfaceVariant = Color(0xFF4A4752),
    surfaceTint = Color(0xFF021769),
    inverseSurface = Color(0xFF2F2F38),
    inverseOnSurface = Color(0xFFF4F0EA),
    surfaceBright = Color(0xFFFFFDF9),
    surfaceDim = Color(0xFFE2DCD2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF3EEE6),
    surfaceContainerHigh = Color(0xFFEDE7DD),
    surfaceContainerHighest = Color(0xFFE6DFD4),
    outline = Color(0xFF7A7682),
    outlineVariant = Color(0xFFD6D0C6),
    scrim = Color(0xFF000000),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFBAC4FF),
    onPrimary = Color(0xFF0B2181),
    primaryContainer = Color(0xFF283B99),
    onPrimaryContainer = Color(0xFFDEE1FF),
    inversePrimary = Color(0xFF021769),
    secondary = Color(0xFFC4C5DD),
    onSecondary = Color(0xFF2D2F42),
    secondaryContainer = Color(0xFF3B3E57),
    onSecondaryContainer = Color(0xFFE3E2F6),
    tertiary = Color(0xFF9DD5B9),
    onTertiary = Color(0xFF003826),
    tertiaryContainer = Color(0xFF14513B),
    onTertiaryContainer = Color(0xFFB9EFD3),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    // « Encre de nuit » bleutée plutôt qu'un gris neutre : le marine reste présent.
    background = Color(0xFF0E1020),
    onBackground = Color(0xFFE4E2EA),
    surface = Color(0xFF0E1020),
    onSurface = Color(0xFFE4E2EA),
    surfaceVariant = Color(0xFF45475A),
    onSurfaceVariant = Color(0xFFC5C5D3),
    surfaceTint = Color(0xFFBAC4FF),
    inverseSurface = Color(0xFFE4E2EA),
    inverseOnSurface = Color(0xFF2F3040),
    surfaceBright = Color(0xFF34374B),
    surfaceDim = Color(0xFF0E1020),
    surfaceContainerLowest = Color(0xFF0A0C18),
    surfaceContainerLow = Color(0xFF171A2B),
    surfaceContainer = Color(0xFF1B1E30),
    surfaceContainerHigh = Color(0xFF25283B),
    surfaceContainerHighest = Color(0xFF303347),
    outline = Color(0xFF8F909E),
    outlineVariant = Color(0xFF45475A),
    scrim = Color(0xFF000000),
)

/** Couleurs hors schéma Material 3 (voir les rôles en tête de fichier). */
@Immutable
data class OptiTryExtraColors(
    // Mise en avant : laiton (texte, icônes) et champagne (fonds).
    val accent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    // À surveiller.
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    // Bandeaux marine (chiffre clé, profil, connexion) : mêmes valeurs en clair et en sombre.
    val brand: Color,
    val brandBright: Color,
    val onBrand: Color,
    val onBrandMuted: Color,
    /** Pastilles et boutons translucides posés sur un bandeau marine. */
    val brandGlass: Color,
    /** Doré champagne lisible sur le marine (détails, filets). */
    val brandGold: Color,
    // Écrans caméra / vidéo (essayage, analyse, scanner) : toujours sombres.
    val media: Color,
    val onMedia: Color,
    val onMediaMuted: Color,
    /** Verre fumé des commandes posées sur la vidéo. */
    val mediaGlass: Color,
    /** Voile sombre autour d'un cadre de visée. */
    val mediaVeil: Color,
    /** Cadre de visée validé (visage bien placé). */
    val mediaOk: Color,
    /** Poignées du recadrage du scanner de lunettes. */
    val scanAccent: Color,
    // Décor.
    val star: Color,
    val favorite: Color,
    /** Centre du halo « verre » derrière les photos de monture. */
    val halo: Color,
    /** Teinte des ombres douces (marine en clair, noir en sombre). */
    val shadow: Color,
)

private val LightExtraColors = OptiTryExtraColors(
    accent = Color(0xFF7A5A1E),
    accentContainer = Color(0xFFF1E3C4),
    onAccentContainer = Color(0xFF2B1E05),
    warning = Color(0xFF855300),
    warningContainer = Color(0xFFFFDDB4),
    onWarningContainer = Color(0xFF2A1800),
    brand = Color(0xFF021769),
    brandBright = Color(0xFF2A44B8),
    onBrand = Color(0xFFFFFFFF),
    onBrandMuted = Color(0xCCFFFFFF),
    brandGlass = Color(0x26FFFFFF),
    brandGold = Color(0xFFE9D6AE),
    media = Color(0xFF000000),
    onMedia = Color(0xFFFFFFFF),
    onMediaMuted = Color(0xBFFFFFFF),
    mediaGlass = Color(0x8C0E1020),
    mediaVeil = Color(0x99000000),
    mediaOk = Color(0xFF4ADE80),
    scanAccent = Color(0xFF00E5FF),
    star = Color(0xFFB8862B),
    favorite = Color(0xFFC4314B),
    halo = Color(0xFFF3EADA),
    shadow = Color(0xFF021769),
)

private val DarkExtraColors = LightExtraColors.copy(
    accent = Color(0xFFE2C185),
    accentContainer = Color(0xFF5A4418),
    onAccentContainer = Color(0xFFF6E7C8),
    warning = Color(0xFFFFB95A),
    warningContainer = Color(0xFF653E00),
    onWarningContainer = Color(0xFFFFDDB4),
    star = Color(0xFFF2C45C),
    favorite = Color(0xFFFF8FA3),
    halo = Color(0xFF262A42),
    shadow = Color(0xFF000000),
)

private val LocalExtraColors = staticCompositionLocalOf { LightExtraColors }

/** Accès : MaterialTheme.extraColors.accentContainer… */
val MaterialTheme.extraColors: OptiTryExtraColors
    @Composable @ReadOnlyComposable
    get() = LocalExtraColors.current

/**
 * Espacements sur une grille de 4 dp (Material 3 : 8 dp de base).
 * Accès : MaterialTheme.spacing.md…
 */
@Immutable
data class OptiTrySpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val xxl: Dp = 48.dp,
    /** Marge latérale des écrans. */
    val screen: Dp = 20.dp,
    /** Taille minimale d'une zone tactile (accessibilité). */
    val touch: Dp = 48.dp,
)

private val LocalSpacing = staticCompositionLocalOf { OptiTrySpacing() }

val MaterialTheme.spacing: OptiTrySpacing
    @Composable @ReadOnlyComposable
    get() = LocalSpacing.current

// ── Typographie ────────────────────────────────────────────────────────────
// Fraunces (serif éditorial et chaleureux, esprit magazine de mode) pour
// les titres, les chiffres héros et les noms de monture ; Inter (très
// lisible sur les petits écrans) pour le texte, les prix et les boutons.
// Polices libres (SIL OFL) intégrées dans res/font : aucun téléchargement.
val Fraunces = FontFamily(
    Font(R.font.fraunces_semibold, FontWeight.SemiBold),
    Font(R.font.fraunces_bold, FontWeight.Bold),
)

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

private fun style(family: FontFamily, weight: FontWeight, size: Int, lineHeight: Int, tracking: Double = 0.0) =
    TextStyle(
        fontFamily = family,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        letterSpacing = tracking.sp,
    )

private val OptiTryTypography = Typography(
    // Chiffres et mots héros (forme du visage, total, chiffre d'affaires).
    displayLarge = style(Fraunces, FontWeight.SemiBold, 44, 52, -0.5),
    displayMedium = style(Fraunces, FontWeight.SemiBold, 38, 46, -0.4),
    displaySmall = style(Fraunces, FontWeight.SemiBold, 32, 40, -0.3),
    // Titres d'écran et de section.
    headlineLarge = style(Fraunces, FontWeight.SemiBold, 30, 38, -0.3),
    headlineMedium = style(Fraunces, FontWeight.SemiBold, 26, 34, -0.2),
    headlineSmall = style(Fraunces, FontWeight.SemiBold, 24, 32, -0.2),
    titleLarge = style(Fraunces, FontWeight.SemiBold, 22, 28, -0.1),
    // Titres de carte, libellés, texte, prix : Inter.
    titleMedium = style(Inter, FontWeight.Bold, 16, 24, 0.1),
    titleSmall = style(Inter, FontWeight.Bold, 14, 20, 0.1),
    bodyLarge = style(Inter, FontWeight.Normal, 16, 24, 0.15),
    bodyMedium = style(Inter, FontWeight.Normal, 14, 20, 0.2),
    bodySmall = style(Inter, FontWeight.Medium, 12, 16, 0.3),
    labelLarge = style(Inter, FontWeight.SemiBold, 14, 20, 0.2),
    labelMedium = style(Inter, FontWeight.SemiBold, 12, 16, 0.4),
    labelSmall = style(Inter, FontWeight.SemiBold, 11, 16, 0.6),
)

/** Nom d'une monture (« Horizon ») sur les cartes : Fraunces, comme une étiquette de vitrine. */
val ProductNameStyle: TextStyle = style(Fraunces, FontWeight.SemiBold, 18, 24, 0.0)

/** Nom d'une monture en grand (fiche produit, panneau d'essayage). */
val ProductNameLargeStyle: TextStyle = style(Fraunces, FontWeight.SemiBold, 28, 36, -0.2)

// ── Formes ─────────────────────────────────────────────────────────────────
// Langage « verre » : coins généreux, pilules pour tout ce qui se touche.
//   extraSmall 8 (petites étiquettes) · small 12 (champs, menus)
//   medium 24 (cartes) · large 32 (feuilles, panneaux flottants, bandeaux)
private val OptiTryShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Photo produit en retrait dans une carte. */
val ImageShape = RoundedCornerShape(18.dp)

@Composable
fun OptiTryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalExtraColors provides if (darkTheme) DarkExtraColors else LightExtraColors,
        LocalSpacing provides OptiTrySpacing(),
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = OptiTryTypography,
            shapes = OptiTryShapes,
            content = content,
        )
    }
}
