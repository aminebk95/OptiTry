package isimm.ing1x.projetsem.feature.catalog.ui.list

import isimm.ing1x.projetsem.core.ui.theme.spacing
import isimm.ing1x.projetsem.core.ui.components.rememberEntranceTracker
import isimm.ing1x.projetsem.core.ui.components.pressScale
import isimm.ing1x.projetsem.core.ui.components.listEntrance
import isimm.ing1x.projetsem.core.ui.components.FrameGridSkeleton
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledIconButton
import isimm.ing1x.projetsem.core.ui.components.PageHeader
import isimm.ing1x.projetsem.core.ui.components.RoundIconButton
import isimm.ing1x.projetsem.core.ui.components.SelectablePill
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.EmptyView
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.util.formatPrice
import isimm.ing1x.projetsem.feature.catalog.domain.model.CatalogFilters
import isimm.ing1x.projetsem.feature.catalog.domain.model.FilterOptions
import isimm.ing1x.projetsem.feature.catalog.domain.model.SortOption
import isimm.ing1x.projetsem.feature.catalog.ui.components.FrameCardView
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameGender
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import kotlin.math.ceil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    onOpenFrame: (String) -> Unit,
    viewModel: CatalogViewModel = viewModel(factory = CatalogViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val entrance = rememberEntranceTracker()
    var showFilters by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }

    Scaffold(
        topBar = {
            PageHeader(
                title = "Nos montures",
                subtitle = if (state.isLoading) "Recherche…"
                else "${state.results.size} monture${if (state.results.size > 1) "s" else ""}",
                action = { SortButton(state.filters.sort, viewModel::onSortChange) },
                modifier = Modifier.statusBarsPadding(),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.md, vertical = MaterialTheme.spacing.xs),
            ) {
                // Recherche en pilule blanche, sans bordure (même style que l'accueil).
                TextField(
                    value = state.filters.query,
                    onValueChange = viewModel::onQueryChange,
                    placeholder = { Text("Marque, modèle…") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.filters.query.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onQueryChange("") }) {
                                Icon(Icons.Outlined.Clear, contentDescription = "Effacer la recherche")
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                )
                Spacer(Modifier.width(MaterialTheme.spacing.sm))
                FiltersButton(state.filters.activeCount) { showFilters = true }
            }
            QuickFilters(
                filters = state.filters,
                onToggleFaceMatch = viewModel::toggleFaceMatch,
                onToggleShape = { shape -> viewModel.setFilters(state.filters.copy(shapes = state.filters.shapes.toggle(shape))) },
            )
            // Premier chargement : squelettes ; nouvelle recherche : fin filet de progression.
            if (state.isLoading && state.results.isNotEmpty()) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.md))
            } else {
                Spacer(Modifier.height(MaterialTheme.spacing.xxs))
            }

            Box(Modifier.weight(1f)) {
                when {
                    state.error != null -> ErrorView(state.error!!, onRetry = viewModel::retry)
                    state.isLoading && state.results.isEmpty() -> FrameGridSkeleton()
                    !state.isLoading && state.results.isEmpty() -> EmptyView(
                        title = "Rien en vitrine… pour l'instant",
                        message = "Aucune monture ne correspond. Essayez d'autres mots-clés ou retirez des filtres.",
                        icon = Icons.Outlined.SearchOff,
                        actionLabel = if (state.filters.activeCount > 0) "Retirer les filtres" else null,
                        onAction = { viewModel.setFilters(state.filters.cleared()) },
                    )
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(160.dp),
                        contentPadding = PaddingValues(MaterialTheme.spacing.md),
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.md),
                    ) {
                        itemsIndexed(state.results, key = { _, card -> card.id }) { index, card ->
                            FrameCardView(
                                card = card,
                                isFavorite = card.id in favorites,
                                onClick = { onOpenFrame(card.id) },
                                onToggleFavorite = { viewModel.toggleFavorite(card.id) },
                                modifier = Modifier.listEntrance(entrance, card.id, index),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFilters) {
        FiltersSheet(
            initial = state.filters,
            options = state.options,
            onDismiss = { showFilters = false },
            onApply = {
                viewModel.setFilters(it)
                showFilters = false
            },
        )
    }
}

/** Bouton rond marine « Filtres » à côté de la recherche, avec le nombre de filtres actifs. */
@Composable
private fun FiltersButton(activeCount: Int, onClick: () -> Unit) {
    BadgedBox(badge = { if (activeCount > 0) Badge { Text("$activeCount") } }) {
        FilledIconButton(onClick = onClick, modifier = Modifier.size(56.dp)) {
            Icon(
                Icons.Outlined.Tune,
                contentDescription = if (activeCount > 0) "Filtres, $activeCount actif(s)" else "Filtres",
            )
        }
    }
}

/** Tri : bouton rond blanc de l'en-tête, menu des options. */
@Composable
private fun SortButton(sort: SortOption, onSort: (SortOption) -> Unit) {
    var sortMenu by remember { mutableStateOf(false) }
    Box {
        RoundIconButton(Icons.AutoMirrored.Filled.Sort, "Trier : ${sort.label}", { sortMenu = true })
        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
            SortOption.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label + if (option == sort) "  ✓" else "") },
                    onClick = {
                        onSort(option)
                        sortMenu = false
                    },
                )
            }
        }
    }
}

/**
 * Filtres en un geste : « Mon visage » puis les formes de monture, en
 * pilules qui défilent. Le reste (prix, marque…) est dans le panneau.
 */
@Composable
private fun QuickFilters(
    filters: CatalogFilters,
    onToggleFaceMatch: () -> Unit,
    onToggleShape: (FrameShape) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        SelectablePill(
            text = "Mon visage",
            selected = filters.faceMatchOnly,
            onClick = onToggleFaceMatch,
            icon = Icons.Outlined.Face,
        )
        FrameShape.entries.forEach { shape ->
            SelectablePill(shape.label, selected = shape in filters.shapes, onClick = { onToggleShape(shape) })
        }
    }
}

/** Panneau de filtres : brouillon modifié localement, appliqué d'un coup. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FiltersSheet(
    initial: CatalogFilters,
    options: FilterOptions,
    onDismiss: () -> Unit,
    onApply: (CatalogFilters) -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Borne haute du curseur de prix, arrondie à la cinquantaine supérieure.
    val priceCeiling = (ceil(options.maxPrice.coerceAtLeast(100.0) / 50.0) * 50.0).toFloat()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Filtres", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { draft = draft.cleared() }) { Text("Réinitialiser") }
            }

            FilterSection("Forme") {
                FrameShape.entries.forEach { shape ->
                    FilterChip(
                        selected = shape in draft.shapes,
                        onClick = { draft = draft.copy(shapes = draft.shapes.toggle(shape)) },
                        shape = CircleShape,
                        colors = pillChipColors(),
                        label = { Text(shape.label) },
                    )
                }
            }

            Text("Prix", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp))
            val min = draft.minPrice?.toFloat() ?: 0f
            val max = draft.maxPrice?.toFloat() ?: priceCeiling
            RangeSlider(
                value = min..max,
                onValueChange = { range ->
                    draft = draft.copy(
                        minPrice = range.start.toDouble().takeIf { it > 0.0 },
                        maxPrice = range.endInclusive.toDouble().takeIf { it < priceCeiling },
                    )
                },
                valueRange = 0f..priceCeiling,
                steps = (priceCeiling / 50f).toInt() - 1,
            )
            Text(
                "${formatPrice(min.toDouble())} – ${formatPrice(max.toDouble())}${if (draft.maxPrice == null) " et plus" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FilterSection("Pour") {
                FrameGender.entries.forEach { gender ->
                    FilterChip(
                        selected = gender in draft.genders,
                        onClick = { draft = draft.copy(genders = draft.genders.toggle(gender)) },
                        shape = CircleShape,
                        colors = pillChipColors(),
                        label = { Text(gender.label) },
                    )
                }
            }
            if (options.brands.isNotEmpty()) {
                FilterSection("Marque") {
                    options.brands.forEach { brand ->
                        FilterChip(
                            selected = brand in draft.brands,
                            onClick = { draft = draft.copy(brands = draft.brands.toggle(brand)) },
                            shape = CircleShape,
                        colors = pillChipColors(),
                        label = { Text(brand) },
                        )
                    }
                }
            }
            if (options.colors.isNotEmpty()) {
                FilterSection("Couleur") {
                    options.colors.forEach { color ->
                        FilterChip(
                            selected = color in draft.colors,
                            onClick = { draft = draft.copy(colors = draft.colors.toggle(color)) },
                            shape = CircleShape,
                        colors = pillChipColors(),
                        label = { Text(color) },
                        )
                    }
                }
            }
            if (options.shops.isNotEmpty()) {
                FilterSection("Boutique") {
                    options.shops.forEach { shop ->
                        FilterChip(
                            selected = draft.shopId == shop.id,
                            onClick = { draft = draft.copy(shopId = if (draft.shopId == shop.id) null else shop.id) },
                            shape = CircleShape,
                        colors = pillChipColors(),
                        label = { Text("${shop.name} (${shop.city})") },
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 16.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Adaptées à mon visage", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Selon la forme de visage enregistrée.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = draft.faceMatchOnly, onCheckedChange = { draft = draft.copy(faceMatchOnly = it) })
            }

            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            val applyInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = { onApply(draft) },
                interactionSource = applyInteraction,
                modifier = Modifier.fillMaxWidth().height(52.dp).pressScale(applyInteraction),
            ) {
                Text("Afficher les résultats")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSection(title: String, content: @Composable () -> Unit) {
    Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

/** Puce choisie en marine plein, comme les pilules de l'écran. */
@Composable
private fun pillChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primary,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
)

private fun <T> Set<T>.toggle(value: T): Set<T> = if (value in this) this - value else this + value
