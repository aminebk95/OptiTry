package isimm.ing1x.projetsem.feature.catalog.ui.list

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
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
    var showFilters by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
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
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            ToolbarRow(
                filters = state.filters,
                onOpenFilters = { showFilters = true },
                onSort = viewModel::onSortChange,
                onToggleFaceMatch = viewModel::toggleFaceMatch,
            )
            if (state.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth()) else Spacer(Modifier.height(4.dp))

            Box(Modifier.weight(1f)) {
                when {
                    state.error != null -> ErrorView(state.error!!, onRetry = viewModel::retry)
                    !state.isLoading && state.results.isEmpty() -> EmptyView(
                        title = "Aucune monture trouvée",
                        message = "Essayez d'autres mots-clés ou retirez des filtres.",
                        icon = Icons.Outlined.SearchOff,
                        actionLabel = if (state.filters.activeCount > 0) "Retirer les filtres" else null,
                        onAction = { viewModel.setFilters(state.filters.cleared()) },
                    )
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(160.dp),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.results, key = { it.id }) { card ->
                            FrameCardView(
                                card = card,
                                isFavorite = card.id in favorites,
                                onClick = { onOpenFrame(card.id) },
                                onToggleFavorite = { viewModel.toggleFavorite(card.id) },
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

@Composable
private fun ToolbarRow(
    filters: CatalogFilters,
    onOpenFilters: () -> Unit,
    onSort: (SortOption) -> Unit,
    onToggleFaceMatch: () -> Unit,
) {
    var sortMenu by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        BadgedBox(badge = { if (filters.activeCount > 0) Badge { Text("${filters.activeCount}") } }) {
            OutlinedButton(onClick = onOpenFilters) {
                Icon(Icons.Outlined.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Filtres")
            }
        }
        FilterChip(
            selected = filters.faceMatchOnly,
            onClick = onToggleFaceMatch,
            label = { Text("Mon visage", maxLines = 1, softWrap = false) },
            leadingIcon = { Icon(Icons.Outlined.Face, contentDescription = "Montures adaptées à mon visage", modifier = Modifier.size(18.dp)) },
        )
        Spacer(Modifier.weight(1f))
        Box {
            IconButton(onClick = { sortMenu = true }) {
                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Trier : ${filters.sort.label}")
            }
            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                SortOption.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label + if (option == filters.sort) "  ✓" else "") },
                        onClick = {
                            onSort(option)
                            sortMenu = false
                        },
                    )
                }
            }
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

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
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
            Button(onClick = { onApply(draft) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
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

private fun <T> Set<T>.toggle(value: T): Set<T> = if (value in this) this - value else this + value
