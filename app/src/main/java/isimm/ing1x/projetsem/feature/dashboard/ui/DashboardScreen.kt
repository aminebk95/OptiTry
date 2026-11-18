package isimm.ing1x.projetsem.feature.dashboard.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.EmptyView
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.core.ui.components.RoundIconButton
import isimm.ing1x.projetsem.core.ui.components.UserAvatar
import isimm.ing1x.projetsem.core.ui.components.animateFromZero
import isimm.ing1x.projetsem.core.ui.components.formatRating
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import isimm.ing1x.projetsem.core.util.formatPrice
import isimm.ing1x.projetsem.feature.catalog.ui.components.SectionHeader
import isimm.ing1x.projetsem.feature.dashboard.domain.RankedFrame
import isimm.ing1x.projetsem.feature.dashboard.domain.ShopStats
import isimm.ing1x.projetsem.feature.reviews.ui.RatingBreakdownView
import isimm.ing1x.projetsem.feature.reviews.ui.ReviewItem

/** Nombre d'avis affichés avant « Voir tout ». */
private const val REVIEWS_PREVIEW = 3

/** Marine du logo : la carte du chiffre d'affaires garde la couleur de marque, même en mode sombre. */
private val BrandNavy = Color(0xFF021769)
private val BrandNavyLight = Color(0xFF2A44B8)

/** Diamètre des actions rapides, à moitié posées sur la carte du chiffre d'affaires. */
private val ActionSize = 56.dp

/**
 * Accueil de l'opticien : salutation, chiffre d'affaires et actions rapides,
 * aperçu des commandes, articles les plus vendus / vus, avis reçus.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    userName: String,
    userPhotoUrl: String?,
    onOpenOrders: () -> Unit,
    onOpenFrame: (String) -> Unit,
    onOpenFrames: () -> Unit,
    onAddFrame: () -> Unit,
    onGoToShop: () -> Unit,
    onOpenProfile: () -> Unit,
    viewModel: DashboardViewModel = viewModel(factory = DashboardViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAllReviews by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.load() }

    Scaffold { padding ->
        val modifier = Modifier.padding(padding)
        val stats = state.stats
        when {
            state.isLoading -> LoadingView(modifier)
            state.error != null && stats == null -> ErrorView(state.error!!, modifier, onRetry = { viewModel.load() })
            state.noShop -> Column(modifier) {
                // L'en-tête reste visible : l'avatar mène au profil (déconnexion).
                Greeting(userName, userPhotoUrl, subtitle = "Espace opticien", onOpenProfile, onGoToShop)
                EmptyView(
                    title = "Bienvenue sur OptiTry",
                    message = "Créez votre boutique pour publier vos montures et recevoir des commandes.",
                    icon = Icons.Outlined.Storefront,
                    actionLabel = "Créer ma boutique",
                    onAction = onGoToShop,
                )
            }
            stats != null -> PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.load(isRefresh = true) },
                modifier = modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item {
                        Greeting(
                            userName,
                            userPhotoUrl,
                            subtitle = state.shopName.ifBlank { "Espace opticien" },
                            onOpenProfile = onOpenProfile,
                            onGoToShop = onGoToShop,
                        )
                    }
                    item {
                        RevenueCard(
                            stats = stats,
                            actions = listOf(
                                QuickAction("Ajouter", Icons.Filled.Add, onAddFrame),
                                QuickAction("Commandes", Icons.AutoMirrored.Outlined.ReceiptLong, onOpenOrders, badge = stats.ordersPending),
                                QuickAction("Articles", Icons.Outlined.Inventory2, onOpenFrames),
                                QuickAction("Boutique", Icons.Outlined.Storefront, onGoToShop),
                            ),
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    item { Overview(stats, onOpenOrders, Modifier.padding(horizontal = 16.dp)) }
                    item {
                        RankingCard(
                            title = "Les plus vendus",
                            icon = Icons.Outlined.TrendingUp,
                            items = stats.topSold,
                            unit = "vendu",
                            barColor = MaterialTheme.colorScheme.primary,
                            onOpenFrame = onOpenFrame,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    item {
                        RankingCard(
                            title = "Les plus vus",
                            icon = Icons.Outlined.Visibility,
                            items = stats.topViewed,
                            unit = "vue",
                            barColor = MaterialTheme.colorScheme.tertiary,
                            onOpenFrame = onOpenFrame,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    item {
                        SectionHeader(
                            "Avis reçus",
                            subtitle = if (stats.reviewsCount == 0) null else "${stats.reviewsCount} avis de vos clients",
                            actionLabel = when {
                                state.reviews.size <= REVIEWS_PREVIEW -> null
                                showAllReviews -> "Moins"
                                else -> "Voir tout"
                            },
                            onAction = { showAllReviews = !showAllReviews },
                            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
                        )
                    }
                    if (state.reviews.isEmpty()) {
                        item {
                            WhiteCard(Modifier.padding(horizontal = 16.dp)) {
                                Text(
                                    "Aucun avis pour l'instant : les clients peuvent noter vos montures après les avoir reçues.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        item { WhiteCard(Modifier.padding(horizontal = 16.dp)) { RatingBreakdownView(state.breakdown) } }
                        val shown = if (showAllReviews) state.reviews else state.reviews.take(REVIEWS_PREVIEW)
                        items(shown, key = { it.review.id }) { item ->
                            WhiteCard(Modifier.padding(horizontal = 16.dp)) { ReviewItem(item.review, subtitle = item.frameName) }
                        }
                    }
                }
            }
        }
    }
}

/** « Bonjour, X ! » avec la photo du compte (ouvre le profil) et un raccourci vers la boutique. */
@Composable
private fun Greeting(
    userName: String,
    userPhotoUrl: String?,
    subtitle: String,
    onOpenProfile: () -> Unit,
    onGoToShop: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
    ) {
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RoundIconButton(Icons.Outlined.Storefront, "Ma boutique", onGoToShop)
    }
}

private data class QuickAction(val label: String, val icon: ImageVector, val onClick: () -> Unit, val badge: Int = 0)

/**
 * Carte marine du chiffre d'affaires (le chiffre le plus important de
 * l'écran), avec une courbe décorative ; les actions rapides chevauchent
 * son bord inférieur.
 */
@Composable
private fun RevenueCard(stats: ShopStats, actions: List<QuickAction>, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(28.dp)
    // Hauteur des actions sous la carte : moitié du rond + espace + libellé.
    val actionsOverflow = ActionSize / 2 + 28.dp
    Box(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .padding(bottom = actionsOverflow)
                .fillMaxWidth()
                .shadow(20.dp, shape, ambientColor = BrandNavy.copy(alpha = 0.35f), spotColor = BrandNavy.copy(alpha = 0.35f))
                .background(Brush.linearGradient(listOf(BrandNavy, BrandNavyLight)), shape),
        ) {
            RevenueWave(Modifier.matchParentSize().clip(shape))
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 24.dp + ActionSize / 2)) {
                Text("Chiffre d'affaires", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
                Spacer(Modifier.height(4.dp))
                Text(formatPrice(stats.revenue), style = MaterialTheme.typography.displaySmall, color = Color.White)
                Spacer(Modifier.height(12.dp))
                Text(
                    "${stats.itemsSold} article(s) vendu(s) · commandes livrées",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.15f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            actions.forEach { QuickActionButton(it) }
        }
    }
}

/** Courbe montante discrète, comme un graphique de ventes stylisé. */
@Composable
private fun RevenueWave(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.35f, h * 0.70f)
            cubicTo(w * 0.50f, h * 0.70f, w * 0.55f, h * 0.45f, w * 0.68f, h * 0.48f)
            cubicTo(w * 0.80f, h * 0.51f, w * 0.85f, h * 0.22f, w * 1.02f, h * 0.18f)
        }
        drawPath(path, Color.White.copy(alpha = 0.22f), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(Color.White.copy(alpha = 0.5f), radius = 4.dp.toPx(), center = Offset(w * 0.68f, h * 0.48f))
    }
}

@Composable
private fun QuickActionButton(action: QuickAction) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(80.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = action.onClick)
            .clearAndSetSemantics {
                contentDescription = if (action.badge > 0) "${action.label}, ${action.badge} à traiter" else action.label
            },
    ) {
        Box {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(ActionSize)
                    .shadow(8.dp, CircleShape, ambientColor = BrandNavy.copy(alpha = 0.25f), spotColor = BrandNavy.copy(alpha = 0.25f))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape),
            ) {
                Icon(action.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            if (action.badge > 0) {
                Text(
                    "${action.badge}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.extraColors.onWarningContainer,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-2).dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.extraColors.warningContainer)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(action.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
    }
}

/** « Aperçu » : trois tuiles blanches, chacune avec son icône dans un rond coloré. */
@Composable
private fun Overview(stats: ShopStats, onOpenOrders: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.extraColors
    Column(modifier) {
        SectionHeader("Aperçu", subtitle = "Commandes en cours et satisfaction")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                label = "À traiter",
                value = "${stats.ordersPending}",
                icon = Icons.Outlined.HourglassTop,
                iconColors = x.warningContainer to x.onWarningContainer,
                // Des commandes attendent l'opticien : liseré ambre.
                highlighted = stats.ordersPending > 0,
                onClick = onOpenOrders,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "En cours",
                value = "${stats.ordersInProgress}",
                icon = Icons.Outlined.LocalShipping,
                iconColors = c.primaryContainer to c.onPrimaryContainer,
                onClick = onOpenOrders,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Note",
                value = if (stats.reviewsCount == 0) "—" else formatRating(stats.ratingAvg),
                icon = Icons.Outlined.Star,
                iconColors = c.tertiaryContainer to c.onTertiaryContainer,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    icon: ImageVector,
    iconColors: Pair<Color, Color>,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
    val border = if (highlighted) BorderStroke(1.5.dp, MaterialTheme.extraColors.warning) else null
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(16.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(36.dp).background(iconColors.first, CircleShape),
            ) {
                Icon(icon, contentDescription = null, tint = iconColors.second, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (onClick != null) Card(onClick = onClick, colors = colors, border = border, modifier = modifier) { content() }
    else Card(colors = colors, border = border, modifier = modifier) { content() }
}

/**
 * Classement des articles : rang dans un rond, nom, et une barre
 * proportionnelle au meilleur score (comparaison d'un coup d'œil).
 */
@Composable
private fun RankingCard(
    title: String,
    icon: ImageVector,
    items: List<RankedFrame>,
    unit: String,
    barColor: Color,
    onOpenFrame: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    WhiteCard(modifier, padding = 0.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)) {
            Icon(icon, contentDescription = null, tint = barColor, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        if (items.isEmpty()) {
            Text(
                "Pas encore de données.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            )
            return@WhiteCard
        }
        val max = items.maxOf { it.value }.coerceAtLeast(1)
        items.forEachIndexed { index, item ->
            val progress by animateFromZero(item.value.toFloat() / max, delayMillis = index * 80)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = "Modifier l'article") { onOpenFrame(item.frameId) }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .background(barColor.copy(alpha = 0.12f), CircleShape),
                ) {
                    Text("${index + 1}", style = MaterialTheme.typography.labelLarge, color = barColor)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            item.name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("${item.value} $unit${if (item.value > 1) "s" else ""}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        strokeCap = StrokeCap.Round,
                        drawStopIndicator = {},
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

/** Carte blanche aux coins arrondis, sans bordure (style des cartes de l'accueil). */
@Composable
private fun WhiteCard(
    modifier: Modifier = Modifier,
    padding: androidx.compose.ui.unit.Dp = 20.dp,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        shape = RoundedCornerShape(24.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(padding), content = content)
    }
}
