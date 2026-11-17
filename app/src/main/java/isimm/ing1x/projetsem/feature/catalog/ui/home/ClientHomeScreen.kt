package isimm.ing1x.projetsem.feature.catalog.ui.home

import isimm.ing1x.projetsem.core.ui.components.UserAvatar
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
            state.isLoading -> LoadingView(modifier)
            state.error != null -> ErrorView(state.error!!, modifier, onRetry = { viewModel.load() })
            else -> PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.load(isRefresh = true) },
                modifier = modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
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
                    item { FaceShapeCard(state.faceShape, onAnalyzeFace, Modifier.padding(horizontal = 16.dp)) }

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
                                items(state.recommendations, key = { it.card.id }) { reco ->
                                    FrameCardView(
                                        card = reco.card,
                                        isFavorite = reco.card.id in favorites,
                                        onClick = { onOpenFrame(reco.card.id) },
                                        onToggleFavorite = { viewModel.toggleFavorite(reco.card.id) },
                                        reason = reco.reasons.firstOrNull(),
                                        modifier = Modifier.width(180.dp),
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
                                items(state.newest, key = { it.id }) { card ->
                                    FrameCardView(
                                        card = card,
                                        isFavorite = card.id in favorites,
                                        onClick = { onOpenFrame(card.id) },
                                        onToggleFavorite = { viewModel.toggleFavorite(card.id) },
                                        modifier = Modifier.width(180.dp),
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
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            ) {
                                ListItem(
                                    leadingContent = { ShopLogo(shop.logoUrl, shop.name, Modifier.size(48.dp)) },
                                    headlineContent = { Text(shop.name) },
                                    supportingContent = { Text("${shop.city} · ${shop.openingHours.ifBlank { shop.address }}") },
                                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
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
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.extraColors.accentContainer,
            contentColor = MaterialTheme.extraColors.onAccentContainer,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.RateReview, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text(
                    if (frames.size == 1) "Votre avis compte !" else "Notez vos ${frames.size} derniers achats",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Text(
                "Vous avez reçu ces montures : aidez les autres clients en les notant.",
                style = MaterialTheme.typography.bodySmall,
            )
            frames.forEach { card ->
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FrameThumbnail(card.thumbnailUrl, card.shape, card.displayName, Modifier.size(48.dp).clip(MaterialTheme.shapes.small))
                    Spacer(Modifier.width(12.dp))
                    Text(card.displayName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Button(onClick = { onReview(card) }) { Text("Noter") }
                }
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
        modifier = modifier.fillMaxWidth().height(56.dp),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Search, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Text("Rechercher une marque, un modèle…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Bouton rond blanc (en-tête de l'accueil). */
@Composable
private fun RoundIconButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = Modifier.size(48.dp),
    ) {
        Icon(icon, contentDescription = label)
    }
}

/** Pastille « forme de monture » : dessin de la forme dans un rond + nom. */
@Composable
private fun ShapeChip(shape: FrameShape, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        shape = CircleShape,
    ) {
        Row(Modifier.padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
            ) {
                FrameShapeIllustration(shape, Modifier.size(32.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(shape.label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun FaceShapeCard(faceShape: FaceShape?, onAnalyze: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Face, contentDescription = null, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                if (faceShape == null) {
                    Text("Quelles montures vous vont ?", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Analysez la forme de votre visage pour des recommandations sur mesure.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    Text("Visage ${faceShape.adjective}", style = MaterialTheme.typography.titleMedium)
                    Text("Vos recommandations en tiennent compte.", style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.width(8.dp))
            // Sans analyse : action principale. Avec : action secondaire, plus discrète.
            if (faceShape == null) {
                Button(onClick = onAnalyze) { Text("Analyser") }
            } else {
                OutlinedButton(onClick = onAnalyze) { Text("Refaire") }
            }
        }
    }
}
