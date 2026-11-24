package isimm.ing1x.projetsem.feature.catalog.ui.detail

import isimm.ing1x.projetsem.core.ui.theme.spacing
import isimm.ing1x.projetsem.core.ui.theme.ProductNameLargeStyle
import isimm.ing1x.projetsem.core.ui.theme.ImageShape
import isimm.ing1x.projetsem.core.ui.components.sharedFrameImage
import isimm.ing1x.projetsem.core.ui.components.pressScale
import isimm.ing1x.projetsem.core.ui.components.lensHalo
import isimm.ing1x.projetsem.core.ui.components.StarColor
import isimm.ing1x.projetsem.core.ui.components.SkeletonBlock
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RemoveShoppingCart
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.graphics.vector.ImageVector
import isimm.ing1x.projetsem.core.ui.components.BrandCard
import isimm.ing1x.projetsem.core.ui.components.SectionCard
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

/**
 * Fiche d'un article côté client, avec le bouton « Essayer ».
 * [frameId] ne sert qu'à l'animation : la photo héros reprend la clé de la
 * carte touchée (transition partagée) avant même que la fiche soit chargée.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FrameDetailScreen(
    frameId: String,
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
                        modifier = Modifier
                            .padding(start = MaterialTheme.spacing.xs)
                            .size(MaterialTheme.spacing.touch)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                    ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour") }
                },
                actions = {
                    if (detail != null) {
                        FavoriteButton(
                            isFavorite = detail.frame.id in favorites,
                            onToggle = { viewModel.toggleFavorite() },
                            size = MaterialTheme.spacing.touch,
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
            state.error != null && detail == null -> ErrorView(state.error!!, modifier, onRetry = viewModel::load)
            // Chargement : la photo héros (partagée avec la carte) est déjà en place, en shimmer.
            detail == null -> Column(modifier.fillMaxSize()) {
                HeroFrame(frameId) { SkeletonBlock(Modifier.fillMaxSize(), shape = ImageShape) }
                DetailSkeleton()
            }
            else -> Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                HeroFrame(frameId) { PhotoPager(detail.frame) }
                Column(
                    Modifier.padding(MaterialTheme.spacing.md),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.md),
                ) {
                    Header(detail)
                    SpecsCard(detail.frame)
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
                    Spacer(Modifier.height(8.dp))
                    SectionHeader("Dans le même style", modifier = Modifier.padding(horizontal = 16.dp))
                    Spacer(Modifier.height(12.dp))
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

/**
 * Emplacement héros de la photo : grand cadre arrondi sur halo « verre »,
 * marqué pour la transition partagée avec la carte du catalogue.
 */
@Composable
private fun HeroFrame(frameId: String, content: @Composable () -> Unit) {
    val shape = MaterialTheme.shapes.large
    Box(
        Modifier
            .padding(horizontal = MaterialTheme.spacing.md)
            .fillMaxWidth()
            .aspectRatio(1f)
            .sharedFrameImage(frameId, shape)
            .clip(shape)
            .lensHalo(),
    ) { content() }
}

/** Photos en grand, points de pagination posés sur la photo. */
@Composable
private fun PhotoPager(frame: Frame) {
    val photos = frame.photos
    if (photos.isEmpty()) {
        FrameThumbnail(null, frame.shape, frame.displayName, Modifier.fillMaxSize(), background = Color.Transparent)
        return
    }
    val pager = rememberPagerState { photos.size }
    Box(Modifier.fillMaxSize()) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            FrameThumbnail(
                photos[page].url,
                frame.shape,
                "Photo ${page + 1} sur ${photos.size}",
                Modifier.fillMaxSize(),
                background = Color.Transparent,
            )
        }
        if (photos.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = MaterialTheme.spacing.md)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                repeat(photos.size) { i ->
                    val active = i == pager.currentPage
                    val width by animateDpAsState(if (active) 20.dp else 6.dp, label = "dot")
                    Box(
                        Modifier
                            .height(6.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    )
                }
            }
        }
    }
}

/** Squelette du texte de la fiche (sous la photo héros) pendant le chargement. */
@Composable
private fun DetailSkeleton() {
    val spacing = MaterialTheme.spacing
    Column(Modifier.padding(spacing.md), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        SkeletonBlock(Modifier.fillMaxWidth(0.3f).height(12.dp), shape = CircleShape)
        SkeletonBlock(Modifier.fillMaxWidth(0.6f).height(28.dp), shape = CircleShape)
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
            repeat(3) { SkeletonBlock(Modifier.width(96.dp).height(32.dp), shape = CircleShape) }
        }
        SkeletonBlock(Modifier.fillMaxWidth().height(160.dp), shape = MaterialTheme.shapes.medium)
    }
}

/**
 * Marque (contexte) puis modèle (ce qu'on achète) en titre ; note, stock et
 * essayage 3D en pastilles colorées, lisibles d'un coup d'œil.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Header(detail: FrameDetail) {
    val frame = detail.frame
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.extraColors
    Column {
        Text(frame.brand.uppercase(), style = MaterialTheme.typography.labelMedium, color = x.accent)
        Text(frame.model, style = ProductNameLargeStyle)
        Text(
            "${frame.shape.label} · ${frame.gender.label}",
            style = MaterialTheme.typography.bodyMedium,
            color = c.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (frame.ratingCount > 0) {
                InfoPill(
                    "${formatRating(frame.ratingAvg)} · ${frame.ratingCount} avis",
                    Icons.Filled.Star,
                    container = c.surfaceContainerLowest,
                    content = c.onSurface,
                    iconTint = StarColor,
                )
            } else {
                // Pas d'étoiles vides : elles se lisent comme une mauvaise note.
                InfoPill("Pas encore d'avis", Icons.Outlined.StarOutline, c.surfaceContainerLowest, c.onSurfaceVariant)
            }
            when {
                frame.stock == 0 -> InfoPill("Rupture de stock", Icons.Outlined.RemoveShoppingCart, c.errorContainer, c.onErrorContainer)
                frame.stock <= 3 -> InfoPill("Plus que ${frame.stock} en stock", Icons.Outlined.HourglassTop, x.warningContainer, x.onWarningContainer)
                else -> InfoPill("En stock", Icons.Outlined.CheckCircle, c.tertiaryContainer, c.onTertiaryContainer)
            }
            if (frame.has3dModel) InfoPill("Essayage 3D", Icons.Outlined.ViewInAr, c.primaryContainer, c.onPrimaryContainer)
        }
    }
}

@Composable
private fun InfoPill(text: String, icon: ImageVector, container: Color, content: Color, iconTint: Color = content) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(container)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (container == MaterialTheme.colorScheme.surfaceContainerLowest) 1f else 0f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = content)
    }
}

/** Caractéristiques en tuiles grises (2 par ligne), puis la description. */
@Composable
private fun SpecsCard(frame: Frame) {
    val specs = buildList {
        add("Forme" to frame.shape.label)
        add("Pour" to frame.gender.label)
        if (frame.material.isNotBlank()) add("Matériau" to frame.material)
        if (frame.color.isNotBlank()) add("Couleur" to frame.color)
        frame.sizeLabel?.let { add("Taille (mm)" to it) }
        add("Essayage virtuel" to if (frame.has3dModel) "Disponible" else "Non disponible")
    }
    SectionCard("Caractéristiques", Icons.Outlined.Info, modifier = Modifier.fillMaxWidth()) {
        specs.chunked(2).forEachIndexed { index, row ->
            if (index > 0) Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, value) -> SpecTile(label, value, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        frame.description?.let {
            Spacer(Modifier.height(16.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SpecTile(label: String, value: String, modifier: Modifier) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun ShopCard(shop: Shop) {
    val context = LocalContext.current
    SectionCard("Vendu par", Icons.Outlined.Storefront, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShopLogo(shop.logoUrl, shop.name, Modifier.size(52.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(shop.name, style = MaterialTheme.typography.titleMedium)
                Text("${shop.address}, ${shop.city}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (shop.openingHours.isNotBlank()) {
                    Text(shop.openingHours, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${shop.phone}"))) } },
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Appeler")
            }
            FilledTonalButton(
                onClick = { MapsLauncher.openDirections(context, shop.lat, shop.lng, "${shop.address}, ${shop.city}") },
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(Icons.Outlined.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Itinéraire")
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
    SectionCard("Avis clients (${detail.frame.ratingCount})", Icons.Outlined.RateReview, modifier = Modifier.fillMaxWidth()) {
        if (detail.reviews.isNotEmpty()) {
            RatingBreakdownView(RatingBreakdown.of(detail.reviews.map { it.rating }))
            Spacer(Modifier.height(16.dp))
        }
        // Proposé seulement au client qui a reçu l'article (règle imposée par la base).
        if (canReview) {
            FilledTonalButton(onClick = onWriteReview, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Outlined.RateReview, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (hasMyReview) "Modifier mon avis" else "Noter cette monture")
            }
            Spacer(Modifier.height(16.dp))
        }
        if (detail.reviews.isEmpty()) {
            Text(
                "Pas encore d'avis. Les clients qui ont reçu cette monture peuvent la noter.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            detail.reviews.forEachIndexed { index, review ->
                if (index > 0) HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh)
                ReviewItem(review, isMine = review.userId == currentUserId)
            }
        }
    }
}

/**
 * Barre d'achat : carte marine flottante avec le prix, « Essayer en 3D »
 * (contour champagne : l'action signature) et « Panier » (bouton blanc plein).
 */
@Composable
private fun BuyBar(frame: Frame, isAdding: Boolean, onTryOn: () -> Unit, onAddToCart: () -> Unit) {
    val extra = MaterialTheme.extraColors
    val spacing = MaterialTheme.spacing
    BrandCard(
        modifier = Modifier.navigationBarsPadding().padding(start = spacing.md, end = spacing.md, top = spacing.xs, bottom = spacing.sm),
        contentPadding = spacing.md,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Column(Modifier.weight(1f).padding(start = spacing.xxs)) {
                Text("Prix", style = MaterialTheme.typography.labelMedium, color = extra.onBrandMuted)
                Text(formatPrice(frame.price), style = MaterialTheme.typography.titleLarge, color = extra.onBrand)
            }
            if (frame.has3dModel) {
                val tryInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = onTryOn,
                    interactionSource = tryInteraction,
                    border = BorderStroke(1.dp, extra.brandGold),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = extra.brandGold),
                    modifier = Modifier.height(52.dp).pressScale(tryInteraction),
                ) {
                    Icon(Icons.Outlined.ViewInAr, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Essayer")
                }
            }
            val cartInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = onAddToCart,
                enabled = frame.stock > 0 && !isAdding,
                interactionSource = cartInteraction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = extra.onBrand,
                    contentColor = extra.brand,
                    disabledContainerColor = extra.brandGlass,
                    disabledContentColor = extra.onBrandMuted,
                ),
                modifier = Modifier.height(52.dp).pressScale(cartInteraction),
            ) {
                Icon(Icons.Outlined.AddShoppingCart, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (frame.stock > 0) "Panier" else "Rupture")
            }
        }
    }
}
