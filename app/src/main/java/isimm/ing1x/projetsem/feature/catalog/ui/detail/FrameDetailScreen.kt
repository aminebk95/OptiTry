package isimm.ing1x.projetsem.feature.catalog.ui.detail

import isimm.ing1x.projetsem.core.ui.components.bounceWhenActivated
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.core.ui.components.RatingStars
import isimm.ing1x.projetsem.core.ui.components.formatRating
import isimm.ing1x.projetsem.core.util.MapsLauncher
import isimm.ing1x.projetsem.core.util.formatDate
import isimm.ing1x.projetsem.core.util.formatPrice
import isimm.ing1x.projetsem.feature.catalog.domain.model.FrameDetail
import isimm.ing1x.projetsem.feature.catalog.ui.components.FrameCardView
import isimm.ing1x.projetsem.feature.catalog.ui.components.FavoriteButton
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import isimm.ing1x.projetsem.feature.catalog.ui.components.SectionHeader
import isimm.ing1x.projetsem.feature.catalog.ui.components.ShopLogo
import isimm.ing1x.projetsem.feature.frames.domain.model.Frame
import isimm.ing1x.projetsem.feature.frames.ui.components.FrameThumbnail
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import isimm.ing1x.projetsem.feature.reviews.domain.model.RatingBreakdown
import isimm.ing1x.projetsem.feature.reviews.ui.RatingBreakdownView
import isimm.ing1x.projetsem.feature.reviews.ui.ReviewEditorSheet
import isimm.ing1x.projetsem.feature.reviews.ui.ReviewItem
import isimm.ing1x.projetsem.feature.shop.domain.model.Shop

/** Fiche d'un article côté client, avec le bouton « Essayer ». */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FrameDetailScreen(
    onBack: () -> Unit,
    onTryOn: (String) -> Unit,
    onOpenFrame: (String) -> Unit,
    onOpenCart: () -> Unit,
    viewModel: FrameDetailViewModel = viewModel(factory = FrameDetailViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }
    var showReviewSheet by rememberSaveable { mutableStateOf(false) }
    val reviewed = state.detail
    if (showReviewSheet && reviewed != null) {
        ReviewEditorSheet(
            frameId = reviewed.frame.id,
            frameName = reviewed.frame.displayName,
            onDismiss = { showReviewSheet = false },
            onDone = { message ->
                showReviewSheet = false
                viewModel.onReviewChanged(message)
            },
        )
    }

    LaunchedEffect(state.addedToCart) {
        if (!state.addedToCart) return@LaunchedEffect
        val result = snackbar.showSnackbar("Ajouté au panier", actionLabel = "Voir le panier", duration = SnackbarDuration.Short)
        if (result == SnackbarResult.ActionPerformed) onOpenCart()
        viewModel.addedToCartShown()
    }

    val detail = state.detail
    Scaffold(
        topBar = {
            TopAppBar(
                // Pas de titre : marque et modèle sont dans l'en-tête, sous la photo.
                title = {},
                navigationIcon = {
                    FilledIconButton(
                        onClick = onBack,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier.padding(start = 8.dp).size(44.dp),
                    ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour") }
                },
                actions = {
                    if (detail != null) {
                        FavoriteButton(
                            isFavorite = detail.frame.id in favorites,
                            onToggle = { viewModel.toggleFavorite() },
                            size = 44.dp,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        bottomBar = {
            if (detail != null) {
                BuyBar(
                    frame = detail.frame,
                    isAdding = state.isAddingToCart,
                    onTryOn = { onTryOn(detail.frame.id) },
                    onAddToCart = viewModel::addToCart,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when {
            state.isLoading && detail == null -> LoadingView(modifier)
            state.error != null && detail == null -> ErrorView(state.error!!, modifier, onRetry = viewModel::load)
            detail != null -> Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                PhotoPager(detail.frame)
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Header(detail)
                    SpecsCard(detail.frame)
                    detail.frame.description?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium)
                    }
                    ShopCard(detail.shop)
                    ReviewsSection(
                        detail = detail,
                        canReview = state.canReview,
                        hasMyReview = state.hasMyReview,
                        currentUserId = state.currentUserId,
                        onWriteReview = { showReviewSheet = true },
                    )
                }
                if (state.similar.isNotEmpty()) {
                    SectionHeader("Dans le même style", modifier = Modifier.padding(horizontal = 16.dp))
                    Spacer(Modifier.height(8.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.similar, key = { it.card.id }) { reco ->
                            FrameCardView(
                                card = reco.card,
                                isFavorite = reco.card.id in favorites,
                                onClick = { onOpenFrame(reco.card.id) },
                                onToggleFavorite = { viewModel.toggleFavorite(reco.card.id) },
                                reason = reco.reasons.firstOrNull(),
                                modifier = Modifier.width(170.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

/** Photos dans une grande carte blanche arrondie, points de pagination dessous. */
@Composable
private fun PhotoPager(frame: Frame) {
    val photos = frame.photos
    val frameModifier = Modifier
        .padding(horizontal = 16.dp)
        .fillMaxWidth()
        .aspectRatio(4f / 3f)
        .clip(MaterialTheme.shapes.large)
        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
        .padding(8.dp)
        .clip(RoundedCornerShape(18.dp))
    if (photos.isEmpty()) {
        FrameThumbnail(null, frame.shape, frame.displayName, frameModifier)
        return
    }
    val pager = rememberPagerState { photos.size }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(state = pager, modifier = frameModifier) { page ->
            FrameThumbnail(photos[page].url, frame.shape, "Photo ${page + 1} sur ${photos.size}", Modifier.fillMaxSize())
        }
        if (photos.size > 1) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(photos.size) { i ->
                    val active = i == pager.currentPage
                    Box(
                        Modifier
                            .height(6.dp)
                            .width(if (active) 20.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(detail: FrameDetail) {
    val frame = detail.frame
    Column {
        // Hiérarchie : la marque (contexte) au-dessus, le modèle (ce qu'on achète) en titre.
        Text(frame.brand, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(frame.model, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(4.dp))
        if (frame.ratingCount == 0) {
            // Pas d'étoiles vides : elles se lisent comme une mauvaise note.
            Text("Pas encore d'avis", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RatingStars(frame.ratingAvg)
                Spacer(Modifier.width(8.dp))
                Text(
                    "${formatRating(frame.ratingAvg)} · ${frame.ratingCount} avis",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        val (stockText, stockColor) = when {
            frame.stock == 0 -> "Rupture de stock" to MaterialTheme.colorScheme.error
            frame.stock <= 3 -> "Plus que ${frame.stock} en stock" to MaterialTheme.extraColors.warning
            else -> "En stock" to MaterialTheme.colorScheme.tertiary
        }
        Text(stockText, style = MaterialTheme.typography.labelLarge, color = stockColor)
    }
}

@Composable
private fun SpecsCard(frame: Frame) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Caractéristiques", style = MaterialTheme.typography.titleMedium)
            Spec("Forme", frame.shape.label)
            Spec("Pour", frame.gender.label)
            if (frame.material.isNotBlank()) Spec("Matériau", frame.material)
            if (frame.color.isNotBlank()) Spec("Couleur", frame.color)
            frame.sizeLabel?.let { Spec("Taille (mm)", it) }
            Spec("Essayage virtuel", if (frame.has3dModel) "Disponible" else "Non disponible")
        }
    }
}

@Composable
private fun Spec(label: String, value: String) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(130.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ShopCard(shop: Shop) {
    val context = LocalContext.current
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShopLogo(shop.logoUrl, shop.name, Modifier.size(48.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Vendu par ${shop.name}", style = MaterialTheme.typography.titleSmall)
                    Text("${shop.address}, ${shop.city}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (shop.openingHours.isNotBlank()) {
                        Text(shop.openingHours, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${shop.phone}"))) } },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Appeler")
                }
                OutlinedButton(
                    onClick = { MapsLauncher.openDirections(context, shop.lat, shop.lng, "${shop.address}, ${shop.city}") },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Itinéraire")
                }
            }
        }
    }
}

@Composable
private fun ReviewsSection(
    detail: FrameDetail,
    canReview: Boolean,
    hasMyReview: Boolean,
    currentUserId: String?,
    onWriteReview: () -> Unit,
) {
    Column {
        Text("Avis clients (${detail.frame.ratingCount})", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        if (detail.reviews.isNotEmpty()) {
            RatingBreakdownView(RatingBreakdown.of(detail.reviews.map { it.rating }))
            Spacer(Modifier.height(12.dp))
        }
        // Proposé seulement au client qui a reçu l'article (règle imposée par la base).
        if (canReview) {
            OutlinedButton(onClick = onWriteReview, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.RateReview, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (hasMyReview) "Modifier mon avis" else "Noter cette monture")
            }
            Spacer(Modifier.height(12.dp))
        }
        if (detail.reviews.isEmpty()) {
            Text(
                "Pas encore d'avis. Les clients qui ont reçu cette monture peuvent la noter.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            detail.reviews.forEachIndexed { index, review ->
                if (index > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                ReviewItem(review, isMine = review.userId == currentUserId)
            }
        }
    }
}

/** Barre du bas : prix, « Essayer » et « Ajouter au panier ». */
@Composable
private fun BuyBar(frame: Frame, isAdding: Boolean, onTryOn: () -> Unit, onAddToCart: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        shadowElevation = 12.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Prix", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatPrice(frame.price), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
            if (frame.has3dModel) {
                OutlinedButton(onClick = onTryOn, modifier = Modifier.height(52.dp)) {
                    Icon(Icons.Outlined.ViewInAr, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Essayer")
                }
            }
            Button(
                onClick = onAddToCart,
                enabled = frame.stock > 0 && !isAdding,
                modifier = Modifier.height(52.dp),
            ) {
                Icon(Icons.Outlined.AddShoppingCart, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (frame.stock > 0) "Panier" else "Rupture")
            }
        }
    }
}
