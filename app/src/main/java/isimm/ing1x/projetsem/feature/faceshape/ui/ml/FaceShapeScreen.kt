package isimm.ing1x.projetsem.feature.faceshape.ui.ml

import isimm.ing1x.projetsem.core.ui.theme.spacing
import isimm.ing1x.projetsem.core.ui.components.popIn
import isimm.ing1x.projetsem.core.ui.components.fadeInUp
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.core.ui.components.FrameCardSkeleton
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import android.app.Activity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.BrandCard
import isimm.ing1x.projetsem.core.ui.components.PageHeader
import isimm.ing1x.projetsem.core.ui.components.SectionCard
import isimm.ing1x.projetsem.core.ui.components.SelectablePill
import isimm.ing1x.projetsem.core.ui.components.WhiteButton
import isimm.ing1x.projetsem.core.ui.components.WhitePill
import isimm.ing1x.projetsem.core.ui.components.animateFromZero
import isimm.ing1x.projetsem.core.ui.components.rememberCameraPermission
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import isimm.ing1x.projetsem.feature.auth.ui.components.ScreenStatusBarIcons
import isimm.ing1x.projetsem.feature.catalog.ui.components.FrameCardView
import isimm.ing1x.projetsem.feature.catalog.ui.components.SectionHeader
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceShapeAnalysis
import isimm.ing1x.projetsem.feature.faceshape.domain.MatchLabel
import isimm.ing1x.projetsem.feature.faceshape.domain.model.ModelFaceShape
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import kotlin.math.roundToInt

/**
 * « Trouver mes lunettes idéales » : capture du selfie, puis résultat
 * (forme, probabilités, conseils) et montures du catalogue adaptées.
 */
@Composable
fun FaceShapeScreen(
    onBack: () -> Unit,
    onOpenFrame: (String) -> Unit,
    onTryOn: (String) -> Unit,
    onOpenRecommendedCatalog: () -> Unit,
    viewModel: FaceShapeViewModel = viewModel(factory = FaceShapeViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val darkTheme = isSystemInDarkTheme()

    // Caméra : fond noir, icônes blanches ; résultat : icônes selon le thème.
    // En quittant l'écran, retour aux icônes de l'application.
    val analysis = state.analysis
    val showResult = state.step == FaceShapeStep.RESULT && analysis != null
    val loading = state.step == FaceShapeStep.LOADING
    ScreenStatusBarIcons(darkIcons = (showResult || loading) && !darkTheme)

    if (loading) {
        LoadingView(Modifier.background(MaterialTheme.colorScheme.background), message = "Un instant…")
    } else if (showResult && analysis != null) {
        ResultContent(
            state = state,
            analysis = analysis,
            favorites = favorites,
            onBack = onBack,
            onRestart = viewModel::restart,
            onToggleDiscouraged = viewModel::toggleDiscouraged,
            onOpenFrame = onOpenFrame,
            onTryOn = onTryOn,
            onToggleFavorite = viewModel::toggleFavorite,
            onOpenRecommendedCatalog = onOpenRecommendedCatalog,
            onMessageShown = viewModel::messageShown,
        )
    } else {
        // Permission caméra demandée seulement quand on prend vraiment une photo.
        val camera = rememberCameraPermission()
        FaceCaptureContent(
            state = state,
            camera = camera,
            onBack = onBack,
            onLiveIssue = viewModel::onLiveIssue,
            onPhoto = viewModel::analyze,
            onPhotoError = viewModel::onPhotoError,
        )
    }
}

@Composable
private fun ResultContent(
    state: FaceShapeUiState,
    analysis: FaceShapeAnalysis,
    favorites: Set<String>,
    onBack: () -> Unit,
    onRestart: () -> Unit,
    onToggleDiscouraged: () -> Unit,
    onOpenFrame: (String) -> Unit,
    onTryOn: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenRecommendedCatalog: () -> Unit,
    onMessageShown: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            onMessageShown()
        }
    }
    Scaffold(
        topBar = {
            PageHeader(
                title = "Votre résultat",
                subtitle = "Forme du visage et montures conseillées",
                onBack = onBack,
                modifier = Modifier.statusBarsPadding(),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            full {
                SummaryCard(
                    analysis,
                    fromSavedProfile = state.fromSavedProfile,
                    confidenceOnly = state.savedConfidenceOnly,
                    onRestart = onRestart,
                )
            }
            if (state.savedConfidenceOnly == null) {
                full { ProbabilitiesCard(state.probabilities, analysis) }
            } else {
                full {
                    Text(
                        "Le détail des 5 pourcentages n'a pas été enregistré pour cette analyse. " +
                            "Il le sera après la mise à jour du serveur, à votre prochaine analyse.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            full { AdviceCard(analysis) }
            full { FrameShapesCard(analysis) }
            full {
                SectionHeader(
                    "Ces montures vous vont bien",
                    subtitle = "Triées selon la forme de votre visage",
                    actionLabel = "Tout le catalogue",
                    onAction = onOpenRecommendedCatalog,
                )
            }
            if (state.hiddenCount > 0) {
                full {
                    Row {
                        SelectablePill(
                            text = if (state.showDiscouraged) "Masquer les déconseillées" else "Afficher les déconseillées (${state.hiddenCount})",
                            selected = state.showDiscouraged,
                            onClick = onToggleDiscouraged,
                            icon = Icons.Outlined.Visibility,
                        )
                    }
                }
            }
            when {
                state.framesLoading -> full {
                    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.sm)) {
                        FrameCardSkeleton(Modifier.weight(1f))
                        FrameCardSkeleton(Modifier.weight(1f))
                    }
                }
                state.framesError != null -> full {
                    Text(state.framesError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                state.visibleFrames.isEmpty() -> full {
                    Text(
                        "Aucune monture du catalogue ne correspond pour l'instant.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> items(state.visibleFrames, key = { it.item.id }) { ranked ->
                    Column {
                        FrameCardView(
                            card = ranked.item,
                            isFavorite = ranked.item.id in favorites,
                            onClick = { onOpenFrame(ranked.item.id) },
                            onToggleFavorite = { onToggleFavorite(ranked.item.id) },
                            reason = matchText(ranked.label),
                        )
                        if (ranked.item.has3dModel == true) {
                            Spacer(Modifier.height(8.dp))
                            FilledTonalButton(onClick = { onTryOn(ranked.item.id) }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Outlined.ViewInAr, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Essayer")
                            }
                        }
                    }
                }
            }
            full {
                Text(
                    "Estimation indicative basée sur l'IA. Votre photo n'a pas quitté votre téléphone : " +
                        "seuls la forme et les pourcentages sont enregistrés dans votre profil.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

private fun LazyGridScope.full(content: @Composable () -> Unit) =
    item(span = { GridItemSpan(maxLineSpan) }) { content() }

private fun matchText(label: MatchLabel): String = when (label) {
    MatchLabel.IDEAL -> "★ Idéal pour votre visage"
    MatchLabel.RECOMMENDED -> "Recommandé pour votre visage"
    MatchLabel.POSSIBLE -> "Possible"
    MatchLabel.DISCOURAGED -> "Déconseillé pour votre visage"
}

private fun percent(p: Double) = "${(p * 100).roundToInt()} %"

/**
 * Carte résultat, le moment fort de l'analyse : silhouette de la forme dans un
 * médaillon champagne, « Visage ovale » en grand, puis « ces montures vous
 * vont bien » avec les formes conseillées en puces dorées.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryCard(
    analysis: FaceShapeAnalysis,
    fromSavedProfile: Boolean,
    confidenceOnly: Double?,
    onRestart: () -> Unit,
) {
    val extra = MaterialTheme.extraColors
    val spacing = MaterialTheme.spacing
    BrandCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (fromSavedProfile) "VOTRE FORME DE VISAGE" else "RÉSULTAT DE L'ANALYSE",
                    style = MaterialTheme.typography.labelMedium,
                    color = extra.brandGold,
                )
                Spacer(Modifier.height(spacing.xxs))
                Text(
                    if (analysis.isMixed && analysis.secondaryShape != null) {
                        "Visage ${analysis.mainShape.faceShape.adjective} / ${analysis.secondaryShape.faceShape.adjective}"
                    } else {
                        "Visage ${analysis.mainShape.faceShape.adjective}"
                    },
                    style = MaterialTheme.typography.displaySmall,
                    color = extra.onBrand,
                    modifier = Modifier.fadeInUp(150),
                )
            }
            Spacer(Modifier.width(spacing.sm))
            FaceShapeMedallion(analysis.mainShape, Modifier.popIn(250))
        }
        Spacer(Modifier.height(spacing.md))
        Text(
            "Ces montures vous vont bien :",
            style = MaterialTheme.typography.titleMedium,
            color = extra.onBrand,
        )
        Spacer(Modifier.height(spacing.xs))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            analysis.recommendedShapes.forEachIndexed { i, shape ->
                Text(
                    shape.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = extra.brandGold,
                    modifier = Modifier
                        .fadeInUp(350 + i * 70)
                        .border(1.dp, extra.brandGold.copy(alpha = 0.7f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
        Spacer(Modifier.height(spacing.md))
        Text(
            // Sans les probabilités, la vraie confiance enregistrée (pas un 100 % reconstruit).
            confidenceOnly?.let { "Votre visage est de forme ${analysis.mainShape.adjective} (${percent(it)} de confiance)." }
                ?: analysis.summary,
            style = MaterialTheme.typography.bodyMedium,
            color = extra.onBrandMuted,
        )
        Spacer(Modifier.height(spacing.sm))
        WhitePill(if (fromSavedProfile) "Mémorisée dans votre profil · estimation IA" else "Estimation indicative basée sur l'IA")
        Spacer(Modifier.height(20.dp))
        WhiteButton(if (fromSavedProfile) "Refaire l'analyse (nouveau selfie)" else "Refaire l'analyse", onClick = onRestart)
    }
}

/** Silhouette stylisée de la forme du visage, tracée en champagne dans un médaillon. */
@Composable
private fun FaceShapeMedallion(shape: ModelFaceShape, modifier: Modifier = Modifier) {
    val extra = MaterialTheme.extraColors
    val gold = extra.brandGold
    val glass = extra.brandGlass
    Canvas(modifier.size(84.dp).semantics { contentDescription = "Silhouette : ${shapeName(shape)}" }) {
        drawCircle(glass)
        drawCircle(gold.copy(alpha = 0.35f), style = Stroke(1.dp.toPx()))
        val stroke = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
        val w = size.width
        val h = size.height
        fun box(fw: Float, fh: Float) = Rect(Offset(w * (1 - fw) / 2, h * (1 - fh) / 2), Size(w * fw, h * fh))
        when (shape) {
            ModelFaceShape.OVAL -> drawOval(gold, box(0.46f, 0.64f).topLeft, box(0.46f, 0.64f).size, style = stroke)
            ModelFaceShape.ROUND -> drawCircle(gold, radius = w * 0.27f, style = stroke)
            ModelFaceShape.OBLONG -> box(0.4f, 0.68f).let {
                drawRoundRect(gold, it.topLeft, it.size, CornerRadius(w * 0.18f), style = stroke)
            }
            ModelFaceShape.SQUARE -> box(0.52f, 0.58f).let {
                drawRoundRect(gold, it.topLeft, it.size, CornerRadius(w * 0.1f), style = stroke)
            }
            ModelFaceShape.HEART -> {
                // Front large, pommettes, menton fin.
                val path = Path().apply {
                    moveTo(w * 0.5f, h * 0.82f)
                    cubicTo(w * 0.36f, h * 0.72f, w * 0.24f, h * 0.52f, w * 0.25f, h * 0.36f)
                    cubicTo(w * 0.26f, h * 0.2f, w * 0.4f, h * 0.17f, w * 0.5f, h * 0.17f)
                    cubicTo(w * 0.6f, h * 0.17f, w * 0.74f, h * 0.2f, w * 0.75f, h * 0.36f)
                    cubicTo(w * 0.76f, h * 0.52f, w * 0.64f, h * 0.72f, w * 0.5f, h * 0.82f)
                    close()
                }
                drawPath(path, gold, style = stroke)
            }
        }
    }
}

private fun shapeName(shape: ModelFaceShape) = when (shape) {
    ModelFaceShape.HEART -> "Cœur"
    ModelFaceShape.OBLONG -> "Allongé"
    ModelFaceShape.OVAL -> "Ovale"
    ModelFaceShape.ROUND -> "Rond"
    ModelFaceShape.SQUARE -> "Carré"
}

/** Barres de probabilité des 5 formes (la principale en couleur de marque). */
@Composable
private fun ProbabilitiesCard(probabilities: List<Pair<ModelFaceShape, Double>>, analysis: FaceShapeAnalysis) {
    SectionCard("Probabilités", Icons.Outlined.Insights, modifier = Modifier.fillMaxWidth()) {
        probabilities.forEachIndexed { index, (shape, p) ->
            if (index > 0) Spacer(Modifier.height(12.dp))
            val main = shape == analysis.mainShape
            val progress by animateFromZero(p.toFloat(), delayMillis = index * 80)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    shapeName(shape),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (main) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                )
                Text(percent(p), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = if (main) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                strokeCap = StrokeCap.Round,
                drawStopIndicator = {},
                modifier = Modifier.fillMaxWidth().height(8.dp),
            )
        }
    }
}

/** Description du visage, objectif et conseils (règles du JSON). */
@Composable
private fun AdviceCard(analysis: FaceShapeAnalysis) {
    SectionCard("Votre visage", Icons.Outlined.Face, modifier = Modifier.fillMaxWidth()) {
        Text(analysis.description, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))
        Text("Objectif", style = MaterialTheme.typography.titleSmall)
        Text(analysis.goal, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Text("Conseils", style = MaterialTheme.typography.titleSmall)
        analysis.tips.forEach { tip ->
            Spacer(Modifier.height(6.dp))
            Row {
                Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(tip, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Puces « conseillé » (vert) et « à éviter » (rouge). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FrameShapesCard(analysis: FaceShapeAnalysis) {
    val c = MaterialTheme.colorScheme
    SectionCard("Formes de monture", Icons.Outlined.ThumbUp, modifier = Modifier.fillMaxWidth()) {
        Text("Conseillées", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            analysis.recommendedShapes.forEach { ShapeChip(it, c.tertiaryContainer, c.onTertiaryContainer) }
        }
        if (analysis.avoidShapes.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Block, contentDescription = null, tint = c.error, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("À éviter", style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                analysis.avoidShapes.forEach { ShapeChip(it, c.errorContainer, c.onErrorContainer) }
            }
        }
    }
}

@Composable
private fun ShapeChip(shape: FrameShape, container: Color, content: Color) {
    Text(
        shape.label,
        style = MaterialTheme.typography.labelLarge,
        color = content,
        modifier = Modifier
            .background(container, CircleShape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}
