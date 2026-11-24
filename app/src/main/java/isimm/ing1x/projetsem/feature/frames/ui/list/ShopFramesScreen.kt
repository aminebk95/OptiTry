package isimm.ing1x.projetsem.feature.frames.ui.list

import isimm.ing1x.projetsem.core.ui.components.ListSkeleton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RemoveShoppingCart
import androidx.compose.ui.graphics.vector.ImageVector
import isimm.ing1x.projetsem.core.ui.components.PageHeader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.EmptyView
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.util.formatPrice
import isimm.ing1x.projetsem.feature.frames.domain.model.Frame
import isimm.ing1x.projetsem.feature.frames.ui.components.FrameThumbnail

/** Onglet « Articles » de l'opticien : liste de ses montures. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopFramesScreen(
    onAddFrame: () -> Unit,
    onOpenFrame: (String) -> Unit,
    onGoToShop: () -> Unit,
    viewModel: ShopFramesViewModel = viewModel(factory = ShopFramesViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Rechargé à chaque affichage (ex. retour après création d'un article).
    LaunchedEffect(Unit) { viewModel.load() }

    // Pas de bouton flottant « Ajouter » : c'est le « + » central de la barre du bas.
    Scaffold(
        topBar = {
            val content = state as? ShopFramesUiState.Content
            PageHeader(
                title = "Mes articles",
                subtitle = content?.frames?.takeIf { it.isNotEmpty() }?.let { frames ->
                    "${frames.size} article(s) · ${frames.count { it.isActive }} en vente"
                },
                modifier = Modifier.statusBarsPadding(),
            )
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (val s = state) {
            ShopFramesUiState.Loading -> ListSkeleton(modifier)
            is ShopFramesUiState.Error -> ErrorView(s.message, modifier, onRetry = viewModel::load)
            ShopFramesUiState.NoShop -> EmptyView(
                title = "Créez d'abord votre boutique",
                message = "Vos montures seront rattachées à votre boutique.",
                icon = Icons.Outlined.Storefront,
                actionLabel = "Créer ma boutique",
                onAction = onGoToShop,
                modifier = modifier,
            )
            is ShopFramesUiState.Content -> if (s.frames.isEmpty()) {
                EmptyView(
                    title = "Votre vitrine est vide",
                    message = "Ajoutez votre première monture : photos, prix, mesures et modèle 3D pour l'essayage.",
                    icon = Icons.Outlined.Inventory2,
                    actionLabel = "Ajouter une monture",
                    onAction = onAddFrame,
                    modifier = modifier,
                )
            } else {
                Column(modifier) {
                    if (s.isRefreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item { StockOverview(s.frames) }
                        items(s.frames, key = { it.id }) { frame ->
                            FrameRow(frame, onClick = { onOpenFrame(frame.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FrameRow(frame: Frame, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            FrameThumbnail(
                imageUrl = frame.thumbnailUrl,
                shape = frame.shape,
                contentDescription = frame.displayName,
                modifier = Modifier.size(84.dp).clip(MaterialTheme.shapes.small),
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(frame.brand, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(frame.model, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(formatPrice(frame.price), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (frame.stock == 0) {
                        Badge("Rupture", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                    } else {
                        Badge("Stock : ${frame.stock}", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                    if (!frame.isActive) {
                        Badge("Masqué", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (frame.has3dModel) {
                        Icon(
                            Icons.Outlined.ViewInAr,
                            contentDescription = "Modèle 3D disponible",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Badge(text: String, container: Color, content: Color) {
    Surface(color = container, contentColor = content, shape = CircleShape) {
        Text(text, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
    }
}

/** Aperçu du stock : en vente, en rupture, avec essayage 3D (tuiles blanches). */
@Composable
private fun StockOverview(frames: List<Frame>) {
    val c = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 4.dp)) {
        MiniTile(
            "En vente", frames.count { it.isActive }, Icons.Outlined.CheckCircle,
            c.tertiaryContainer to c.onTertiaryContainer, Modifier.weight(1f),
        )
        MiniTile(
            "Rupture", frames.count { it.stock == 0 }, Icons.Outlined.RemoveShoppingCart,
            c.errorContainer to c.onErrorContainer, Modifier.weight(1f),
        )
        MiniTile(
            "Essayage 3D", frames.count { it.has3dModel }, Icons.Outlined.ViewInAr,
            c.primaryContainer to c.onPrimaryContainer, Modifier.weight(1f),
        )
    }
}

@Composable
private fun MiniTile(label: String, value: Int, icon: ImageVector, iconColors: Pair<Color, Color>, modifier: Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier,
    ) {
        Column(Modifier.padding(16.dp)) {
            androidx.compose.foundation.layout.Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(32.dp).background(iconColors.first, CircleShape),
            ) {
                Icon(icon, contentDescription = null, tint = iconColors.second, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text("$value", style = MaterialTheme.typography.titleLarge)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
