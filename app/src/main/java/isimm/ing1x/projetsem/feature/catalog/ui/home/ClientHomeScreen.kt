package isimm.ing1x.projetsem.feature.catalog.ui.home

import isimm.ing1x.projetsem.core.ui.components.lensHalo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import isimm.ing1x.projetsem.core.ui.theme.spacing
import isimm.ing1x.projetsem.core.ui.components.rememberEntranceTracker
import isimm.ing1x.projetsem.core.ui.components.listEntrance
import isimm.ing1x.projetsem.core.ui.components.SkeletonBlock
import isimm.ing1x.projetsem.core.ui.components.FrameCardSkeleton
import androidx.compose.foundation.lazy.itemsIndexed
import isimm.ing1x.projetsem.core.ui.components.UserAvatar
import isimm.ing1x.projetsem.core.ui.components.RoundIconButton
import isimm.ing1x.projetsem.core.ui.components.BrandCard
import isimm.ing1x.projetsem.core.ui.components.CardShape
import isimm.ing1x.projetsem.core.ui.components.IconCircle
import isimm.ing1x.projetsem.core.ui.components.SectionCard
import isimm.ing1x.projetsem.core.ui.components.WhiteButton
import isimm.ing1x.projetsem.core.ui.components.WhitePill
import isimm.ing1x.projetsem.R
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.feature.catalog.ui.components.FrameCardView
import isimm.ing1x.projetsem.feature.catalog.ui.components.SectionHeader
import isimm.ing1x.projetsem.feature.catalog.ui.components.ShopLogo
import isimm.ing1x.projetsem.feature.faceshape.domain.model.FaceShape
import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameCard
import isimm.ing1x.projetsem.feature.catalog.domain.RecommendationScore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import isimm.ing1x.projetsem.feature.frames.ui.components.FrameThumbnail
import isimm.ing1x.projetsem.feature.reviews.ui.ReviewEditorSheet
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.ui.graphics.vector.ImageVector
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import isimm.ing1x.projetsem.feature.frames.ui.components.FrameShapeIllustration

/** Accueil client : recommandations expliquées, nouveautés, boutiques. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientHomeScreen(
    userName: String,
    userPhotoUrl: String?,
    onOpenFrame: (String) -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenShop: (String) -> Unit,
    onAnalyzeFace: () -> Unit,
    onOpenShape: (FrameShape) -> Unit,
    onOpenOrders: () -> Unit,
    onOpenProfile: () -> Unit,
    viewModel: ClientHomeViewModel = viewModel(factory = ClientHomeViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val entrance = rememberEntranceTracker()

    LaunchedEffect(Unit) { viewModel.onShown() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }

    // Article dont l'avis est en cours de saisie (feuille ouverte).
    var reviewing by remember { mutableStateOf<FrameCard?>(null) }
    var showRecoInfo by remember { mutableStateOf(false) }
    if (showRecoInfo) RecommendationInfoDialog(onDismiss = { showRecoInfo = false })
    reviewing?.let { card ->
        ReviewEditorSheet(
            frameId = card.id,
            frameName = card.displayName,
            onDismiss = { reviewing = null },
            onDone = { message ->
                reviewing = null
                viewModel.onReviewChanged(message)
            },
        )
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        val modifier = Modifier.padding(padding)
        when {
            state.isLoading -> HomeSkeleton(modifier)
            state.error != null -> ErrorView(state.error!!, modifier, onRetry = { viewModel.load() })
            else -> PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.load(isRefresh = true) },
                modifier = modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(vertical = MaterialTheme.spacing.md),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.lg),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item {
                        // Photo du compte (Google) à côté du « Bonjour », initiales sinon.
                        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            // L'avatar ouvre le profil (il n'y a pas d'onglet « Profil »).
                            UserAvatar(
                                userName,
                                userPhotoUrl,
                                size = 52.dp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClickLabel = "Ouvrir mon profil", onClick = onOpenProfile),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "OPTITRY · MAISON D'OPTIQUE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.extraColors.accent,
                                )
                                Text(
                                    "Bonjour${userName.substringBefore(' ').takeIf { it.isNotBlank() }?.let { ", $it" }.orEmpty()} !",
                                    style = MaterialTheme.typography.headlineMedium,
                                )
                                Text(
                                    "Bienvenue chez vos opticiens",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            RoundIconButton(Icons.AutoMirrored.Outlined.ReceiptLong, "Mes commandes", onOpenOrders)
                        }
                    }
                    item { SearchShortcut(onOpenCatalog, Modifier.padding(horizontal = 16.dp)) }
                    item { FaceShapeCard(state.faceShape, onAnalyzeFace, Modifier.padding(horizontal = 16.dp)) }
                    item {
                        Column {
                            SectionHeader("Explorer par forme", modifier = Modifier.padding(horizontal = 16.dp))
                            Spacer(Modifier.height(12.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(FrameShape.entries) { shape -> ShapeChip(shape) { onOpenShape(shape) } }
                            }
                        }
                    }
                    if (state.toReview.isNotEmpty()) {
                        item {
                            ToReviewCard(
                                frames = state.toReview,
                                onReview = { reviewing = it },
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }

                    if (state.recommendations.isNotEmpty()) {
                        item {
                            SectionHeader(
                                "Recommandé pour vous",
                                subtitle = if (state.faceShape != null) "Selon votre visage et vos goûts" else "Les mieux notées et les plus populaires",
                                actionLabel = "Pourquoi ?",
                                onAction = { showRecoInfo = true },
                                modifier = Modifier.padding(start = 16.dp, end = 4.dp),
                            )
                        }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(state.recommendations, key = { _, reco -> reco.card.id }) { index, reco ->
                                    FrameCardView(
                                        card = reco.card,
                                        isFavorite = reco.card.id in favorites,
                                        onClick = { onOpenFrame(reco.card.id) },
                                        onToggleFavorite = { viewModel.toggleFavorite(reco.card.id) },
                                        reason = reco.reasons.firstOrNull(),
                                        modifier = Modifier.width(180.dp).listEntrance(entrance, "reco-" + reco.card.id, index),
                                    )
                                }
                            }
                        }
                    }

                    if (state.newest.isNotEmpty()) {
                        item {
                            SectionHeader("Nouveautés", actionLabel = "Tout voir", onAction = onOpenCatalog,
                                modifier = Modifier.padding(start = 16.dp, end = 4.dp))
                        }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(state.newest, key = { _, card -> card.id }) { index, card ->
                                    FrameCardView(
                                        card = card,
                                        isFavorite = card.id in favorites,
                                        onClick = { onOpenFrame(card.id) },
                                        onToggleFavorite = { viewModel.toggleFavorite(card.id) },
                                        // Déjà en « Recommandé » : une seule photo doit voler vers la fiche.
                                        sharedImage = state.recommendations.none { it.card.id == card.id },
                                        modifier = Modifier.width(180.dp).listEntrance(entrance, "new-" + card.id, index),
                                    )
                                }
                            }
                        }
                    }

                    if (state.shops.isNotEmpty()) {
                        item { SectionHeader("Nos opticiens", modifier = Modifier.padding(horizontal = 16.dp)) }
                        items(state.shops, key = { it.id }) { shop ->
                            Card(
                                onClick = { onOpenShop(shop.id) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                shape = CardShape,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            ) {
                                ListItem(
                                    leadingContent = { ShopLogo(shop.logoUrl, shop.name, Modifier.size(48.dp)) },
                                    headlineContent = { Text(shop.name, style = MaterialTheme.typography.titleSmall) },
                                    supportingContent = { Text("${shop.city} · ${shop.openingHours.ifBlank { shop.address }}") },
                                    trailingContent = {
                                        IconCircle(
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            container = MaterialTheme.colorScheme.background,
                                            content = MaterialTheme.colorScheme.onSurface,
                                        )
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Explication des recommandations : poids réels de la formule (les mêmes que
 * la fonction SQL recommend_frames, cf. RecommendationScore).
 */
@Composable
private fun RecommendationInfoDialog(onDismiss: () -> Unit) {
    fun pct(w: Double) = "${(w * 100).toInt()} %"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Comment sont choisies vos recommandations ?") },
        text = {
            Text(
                "Chaque monture reçoit un score calculé sur le serveur :\n\n" +
                    "• ${pct(RecommendationScore.WEIGHT_FACE)} : adaptée à la forme de votre visage (si vous l'avez analysée)\n" +
                    "• ${pct(RecommendationScore.WEIGHT_PREFERENCES)} : proche de vos favoris et achats (marque, couleur, prix)\n" +
                    "• ${pct(RecommendationScore.WEIGHT_QUALITY)} : qualité, d'après les avis (moyenne pondérée : un seul avis " +
                    "ne suffit pas à être en tête) et la popularité\n\n" +
                    "Sans analyse ni historique, ce sont les montures les mieux notées et les plus populaires. " +
                    "Les articles déjà achetés et en rupture de stock sont exclus.",
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Compris") } },
    )
}

/** Invitation à noter les articles reçus (après livraison). */
@Composable
private fun ToReviewCard(frames: List<FrameCard>, onReview: (FrameCard) -> Unit, modifier: Modifier = Modifier) {
    SectionCard(
        title = if (frames.size == 1) "Votre avis compte !" else "Notez vos ${frames.size} derniers achats",
        icon = Icons.Outlined.RateReview,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            "Vous avez reçu ces montures : aidez les autres clients en les notant.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        frames.forEach { card ->
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FrameThumbnail(
                    card.thumbnailUrl,
                    card.shape,
                    card.displayName,
                    Modifier.size(56.dp).clip(MaterialTheme.shapes.small).lensHalo(),
                )
                Spacer(Modifier.width(12.dp))
                Text(card.displayName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = { onReview(card) }) { Text("Noter") }
            }
        }
    }
}

/** Recherche en pilule blanche ; ouvre le catalogue. */
@Composable
private fun SearchShortcut(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().height(56.dp),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Search, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Text(
                "Rechercher une marque, un modèle…",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Pastille « forme de monture » : dessin de la forme dans un rond + nom. */
@Composable
private fun ShapeChip(shape: FrameShape, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.extraColors.accentContainer),
            ) {
                FrameShapeIllustration(shape, Modifier.size(32.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(shape.label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * Carte marine de l'analyse du visage (fonction phare) : invitation à
 * analyser, ou rappel de la forme trouvée avec la possibilité de refaire.
 */
@Composable
private fun FaceShapeCard(faceShape: FaceShape?, onAnalyze: () -> Unit, modifier: Modifier = Modifier) {
    BrandCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "ANALYSE DU VISAGE · IA",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.extraColors.brandGold,
                )
                Spacer(Modifier.height(MaterialTheme.spacing.xxs))
                Text(
                    if (faceShape == null) "Quelles montures vous vont ?" else "Visage ${faceShape.adjective}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.extraColors.onBrand,
                )
            }
            Spacer(Modifier.width(12.dp))
            Image(painterResource(R.drawable.optitry_glyph), contentDescription = null, modifier = Modifier.size(56.dp))
        }
        Spacer(Modifier.height(12.dp))
        WhitePill(if (faceShape == null) "Un selfie suffit · estimation par IA" else "Mémorisée · plus besoin de refaire l'analyse")
        Spacer(Modifier.height(20.dp))
        // Forme mémorisée : on va droit aux recommandations (sans caméra) ;
        // « Refaire l'analyse » est proposé sur l'écran de résultat.
        WhiteButton(
            if (faceShape == null) "Trouver mes lunettes idéales" else "Voir mes lunettes idéales",
            onClick = onAnalyze,
        )
    }
}

/** Squelette de l'accueil pendant le premier chargement. */
@Composable
private fun HomeSkeleton(modifier: Modifier = Modifier) {
    val spacing = MaterialTheme.spacing
    Column(
        modifier
            .fillMaxSize()
            .padding(spacing.md)
            .semantics { contentDescription = "Chargement de l'accueil" },
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SkeletonBlock(Modifier.size(52.dp), shape = CircleShape)
            Spacer(Modifier.width(spacing.sm))
            Column(Modifier.weight(1f)) {
                SkeletonBlock(Modifier.fillMaxWidth(0.4f).height(10.dp), shape = CircleShape)
                Spacer(Modifier.height(spacing.xs))
                SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(22.dp), shape = CircleShape)
            }
        }
        SkeletonBlock(Modifier.fillMaxWidth().height(56.dp), shape = CircleShape)
        SkeletonBlock(Modifier.fillMaxWidth().height(200.dp), shape = MaterialTheme.shapes.large)
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            FrameCardSkeleton(Modifier.weight(1f))
            FrameCardSkeleton(Modifier.weight(1f))
        }
    }
}
