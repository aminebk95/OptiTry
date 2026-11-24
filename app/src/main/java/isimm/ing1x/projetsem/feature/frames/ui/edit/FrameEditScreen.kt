package isimm.ing1x.projetsem.feature.frames.ui.edit

import isimm.ing1x.projetsem.core.ui.theme.extraColors
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import isimm.ing1x.projetsem.core.ui.components.DropdownField
import isimm.ing1x.projetsem.core.ui.components.EmptyView
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.ui.components.LoadingButton
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.feature.frames.domain.FrameValidator
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameGender
import isimm.ing1x.projetsem.feature.frames.domain.model.FramePhoto
import isimm.ing1x.projetsem.feature.frames.domain.model.FrameShape
import isimm.ing1x.projetsem.feature.frames.domain.model.ModelLibrary
import isimm.ing1x.projetsem.feature.frames.ui.components.FrameShapeIllustration
import isimm.ing1x.projetsem.feature.frames.ui.components.FrameThumbnail
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FrameEditScreen(
    onBack: () -> Unit,
    onScan: (frameId: String, autoPhotoUrl: String?) -> Unit,
    onScanGlasses: () -> Unit,
    modelUpdated: Boolean,
    onModelUpdateHandled: () -> Unit,
    scannedPhotoPath: String?,
    onScannedPhotoHandled: () -> Unit,
    viewModel: FrameEditViewModel = viewModel(factory = FrameEditViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    // Retour de la numérisation : le modèle 3D (et peut-être la vignette) a changé.
    LaunchedEffect(modelUpdated) {
        if (modelUpdated) {
            viewModel.refreshFrame("Modèle 3D numérisé enregistré.")
            onModelUpdateHandled()
        }
    }

    // Retour du scanner de lunettes : PNG détouré à publier comme photo.
    LaunchedEffect(scannedPhotoPath) {
        if (scannedPhotoPath != null) {
            viewModel.onScannedPhoto(scannedPhotoPath)
            onScannedPhotoHandled()
        }
    }

    // Photo scannée publiée : génération automatique du modèle 3D d'essayage.
    LaunchedEffect(state.autoModelRequest) {
        state.autoModelRequest?.let {
            viewModel.autoModelHandled()
            onScan(it.frameId, it.photoUrl)
        }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }
    LaunchedEffect(state.isClosed) { if (state.isClosed) onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isNew) "Nouvel article" else "Modifier l'article") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour") }
                },
                actions = {
                    if (!state.isNew) {
                        IconButton(onClick = { viewModel.showDeleteDialog(true) }, enabled = !state.isBusy) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Supprimer l'article")
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when {
            state.isLoading -> LoadingView(modifier)
            state.loadError != null -> ErrorView(state.loadError!!, modifier, onRetry = viewModel::load)
            state.noShop -> EmptyView(
                title = "Boutique requise",
                message = "Créez votre boutique (onglet Boutique) avant de publier des montures.",
                modifier = modifier,
            )
            else -> Column(
                modifier = modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PhotosSection(
                    state = state,
                    onScan = onScanGlasses,
                    onDelete = viewModel::deletePhoto,
                    onDiscardPending = viewModel::discardPendingPhoto,
                )
                InfoSection(state, viewModel)
                MeasuresSection(state, viewModel)
                ModelSection(
                    state,
                    onChooseLibrary = { viewModel.showLibraryDialog(true) },
                    onScan = { state.frame?.let { onScan(it.id, null) } },
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Visible dans le catalogue", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Désactivez pour retirer l'article de la vente sans le supprimer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.form.isActive,
                        onCheckedChange = { viewModel.onFormChange(state.form.copy(isActive = it)) },
                    )
                }

                LoadingButton(
                    text = if (state.isNew) "Créer l'article" else "Enregistrer",
                    onClick = viewModel::save,
                    isLoading = state.isSaving,
                    enabled = !state.isBusy,
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (state.showLibraryDialog) {
        LibraryDialog(
            currentId = state.frame?.libraryModelId,
            suggestedId = ModelLibrary.suggestedFor(state.form.shape)?.id,
            onDismiss = { viewModel.showLibraryDialog(false) },
            onConfirm = viewModel::chooseLibraryModel,
        )
    }
    if (state.showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.showDeleteDialog(false) },
            title = { Text("Supprimer cet article ?") },
            text = { Text("L'article, ses photos et son modèle 3D seront supprimés définitivement.") },
            confirmButton = { TextButton(onClick = viewModel::delete) { Text("Supprimer") } },
            dismissButton = { TextButton(onClick = { viewModel.showDeleteDialog(false) }) { Text("Annuler") } },
        )
    }
    if (state.showDeactivateInstead) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeactivateInstead,
            title = { Text("Article déjà vendu") },
            text = {
                Text(
                    "Cet article figure dans des commandes : il ne peut pas être supprimé. " +
                        "Vous pouvez le retirer du catalogue à la place."
                )
            },
            confirmButton = { TextButton(onClick = viewModel::deactivate) { Text("Retirer du catalogue") } },
            dismissButton = { TextButton(onClick = viewModel::dismissDeactivateInstead) { Text("Annuler") } },
        )
    }
}

// ---------------------------------------------------------------------------
// Sections
// ---------------------------------------------------------------------------

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun PhotosSection(
    state: FrameEditUiState,
    onScan: () -> Unit,
    onDelete: (FramePhoto) -> Unit,
    onDiscardPending: () -> Unit,
) {
    SectionCard("Photos") {
        val frame = state.frame
        FilledTonalButton(onClick = onScan, enabled = !state.isBusy, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.DocumentScanner, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Scanner la lunette")
        }
        Spacer(Modifier.height(4.dp))
        HintText("Photo détourée automatiquement : la monture sur fond transparent.")
        Spacer(Modifier.height(12.dp))

        if (frame == null) {
            // Article pas encore créé : la photo scannée attend la création.
            val pending = state.pendingPhotoPath
            if (pending == null) {
                HintText("La photo sera publiée à la création de l'article.")
            } else {
                Box {
                    ScannedPhotoPreview(pending, Modifier.size(110.dp))
                    PhotoCornerButton(
                        label = "Retirer la photo",
                        enabled = !state.isBusy,
                        onClick = onDiscardPending,
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                    PhotoBadge("Vignette", Modifier.align(Alignment.BottomStart))
                }
                Spacer(Modifier.height(8.dp))
                HintText("Publiée quand vous appuierez sur « Créer l'article ».")
            }
            return@SectionCard
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(frame.photos, key = { it.id }) { photo ->
                Box {
                    FrameThumbnail(
                        imageUrl = photo.url,
                        shape = frame.shape,
                        contentDescription = "Photo ${photo.position + 1}",
                        modifier = Modifier.size(110.dp).clip(MaterialTheme.shapes.small),
                    )
                    if (state.deletingPhotoId == photo.id) {
                        CircularProgressIndicator(Modifier.align(Alignment.Center))
                    } else {
                        PhotoCornerButton(
                            label = "Supprimer la photo",
                            enabled = !state.isBusy,
                            onClick = { onDelete(photo) },
                            modifier = Modifier.align(Alignment.TopEnd),
                        )
                    }
                    if (photo.position == frame.photos.first().position) {
                        PhotoBadge("Vignette", Modifier.align(Alignment.BottomStart))
                    }
                }
            }
            item {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(110.dp)
                        .clip(MaterialTheme.shapes.small)
                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
                        .clickable(enabled = !state.isBusy, onClick = onScan),
                ) {
                    if (state.isUploadingPhoto) {
                        CircularProgressIndicator()
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Outlined.AddAPhoto, contentDescription = null)
                            Text("Scanner", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        if (frame.photos.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            HintText("La première photo sert de vignette dans le catalogue.")
        }
    }
}

/** PNG détouré pas encore publié, sur damier pour voir la transparence. */
@Composable
private fun ScannedPhotoPreview(path: String, modifier: Modifier = Modifier) {
    val checker = MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surface)
            .drawBehind {
                val cell = 8.dp.toPx()
                var y = 0f
                var row = 0
                while (y < size.height) {
                    var x = if (row % 2 == 0) 0f else cell
                    while (x < size.width) {
                        drawRect(checker, Offset(x, y), Size(cell, cell))
                        x += 2 * cell
                    }
                    y += cell
                    row++
                }
            }
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small),
    ) {
        AsyncImage(
            model = File(path),
            contentDescription = "Photo scannée de la lunette",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(6.dp),
        )
    }
}

@Composable
private fun PhotoCornerButton(label: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.extraColors.mediaGlass,
        contentColor = MaterialTheme.extraColors.onMedia,
        shape = CircleShape,
        modifier = modifier
            .padding(4.dp)
            .size(28.dp)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Icon(Icons.Outlined.Close, contentDescription = label, modifier = Modifier.padding(4.dp))
    }
}

@Composable
private fun PhotoBadge(text: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.primary,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.padding(4.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
    }
}

@Composable
private fun InfoSection(state: FrameEditUiState, viewModel: FrameEditViewModel) {
    val form = state.form
    val errors = state.errors
    val update = viewModel::onFormChange
    SectionCard("Informations") {
        Field(form.brand, { update(form.copy(brand = it)) }, "Marque *", errors.brand)
        Field(form.model, { update(form.copy(model = it)) }, "Modèle *", errors.model)
        OutlinedTextField(
            value = form.description,
            onValueChange = { update(form.copy(description = it)) },
            label = { Text("Description") },
            isError = errors.description != null,
            supportingText = errors.description?.let { { Text(it) } },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Field(form.price, { update(form.copy(price = it)) }, "Prix (DT) *", errors.price,
                KeyboardType.Decimal, Modifier.weight(1f))
            Field(form.stock, { update(form.copy(stock = it)) }, "Stock *", errors.stock,
                KeyboardType.Number, Modifier.weight(1f))
        }
        DropdownField(
            label = "Forme *",
            options = FrameShape.entries,
            selected = form.shape,
            optionLabel = { it.label },
            onSelect = { update(form.copy(shape = it)) },
            error = errors.shape,
        )
        DropdownField(
            label = "Pour",
            options = FrameGender.entries,
            selected = form.gender,
            optionLabel = { it.label },
            onSelect = { update(form.copy(gender = it)) },
        )
        Field(form.material, { update(form.copy(material = it)) }, "Matériau (acétate, métal, titane…)", null)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Field(form.color, { update(form.copy(color = it)) }, "Couleur", null, modifier = Modifier.weight(1f))
            Field(form.colorHex, { update(form.copy(colorHex = it)) }, "Code (#RRGGBB)", errors.colorHex,
                modifier = Modifier.weight(1f))
            ColorSwatch(form.colorHex)
        }
    }
}

@Composable
private fun MeasuresSection(state: FrameEditUiState, viewModel: FrameEditViewModel) {
    val form = state.form
    val errors = state.errors
    val update = viewModel::onFormChange
    var marking by rememberSaveable { mutableStateOf("") }
    SectionCard("Mesures (mm)") {
        OutlinedTextField(
            value = marking,
            onValueChange = {
                marking = it
                viewModel.onMarkingEntered(it)
            },
            label = { Text("Marquage de la branche") },
            placeholder = { Text("52-18-140") },
            supportingText = { Text("Remplit automatiquement les trois mesures ci-dessous.") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(form.lensWidth, { update(form.copy(lensWidth = it)) }, "Verre", errors.lensWidth,
                KeyboardType.Number, Modifier.weight(1f))
            Field(form.bridgeWidth, { update(form.copy(bridgeWidth = it)) }, "Pont", errors.bridgeWidth,
                KeyboardType.Number, Modifier.weight(1f))
            Field(form.templeLength, { update(form.copy(templeLength = it)) }, "Branche", errors.templeLength,
                KeyboardType.Number, Modifier.weight(1f))
        }
        HintText(
            "Verre ${FrameValidator.LENS_RANGE.first}–${FrameValidator.LENS_RANGE.last}, " +
                "pont ${FrameValidator.BRIDGE_RANGE.first}–${FrameValidator.BRIDGE_RANGE.last}, " +
                "branche ${FrameValidator.TEMPLE_RANGE.first}–${FrameValidator.TEMPLE_RANGE.last}. " +
                "Utilisées pour l'essayage à la bonne taille."
        )
    }
}

@Composable
private fun ModelSection(state: FrameEditUiState, onChooseLibrary: () -> Unit, onScan: () -> Unit) {
    SectionCard("Modèle 3D (essayage virtuel)") {
        val frame = state.frame
        if (frame == null) {
            HintText("Créez l'article pour lui associer un modèle 3D.")
            return@SectionCard
        }
        val library = ModelLibrary.find(frame.libraryModelId)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
            ) {
                when {
                    state.isUpdatingModel -> CircularProgressIndicator(Modifier.size(24.dp))
                    library != null -> FrameShapeIllustration(library.shape, Modifier.size(44.dp), MaterialTheme.colorScheme.onTertiaryContainer)
                    else -> Icon(Icons.Outlined.ViewInAr, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        frame.modelPath != null -> "Monture numérisée"
                        library != null -> library.label
                        else -> "Aucun modèle"
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    when {
                        frame.modelPath != null -> "Créé à partir d'une photo de la vraie monture."
                        library != null -> "Bibliothèque OptiTry" + if (library.isGlb) " · 3D réaliste" else " · recolorable"
                        else -> "Sans modèle, le bouton « Essayer » n'est pas proposé au client."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onChooseLibrary, enabled = !state.isBusy, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.ViewInAr, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Choisir dans la bibliothèque")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onScan, enabled = !state.isBusy, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.CameraAlt, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (frame.modelPath != null) "Numériser à nouveau" else "Numériser la vraie monture")
        }
        HintText("Photo de face de la monture + mesures imprimées sur la branche → modèle 3D sur mesure.")
    }
}

@Composable
private fun LibraryDialog(
    currentId: String?,
    suggestedId: String?,
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf(currentId ?: suggestedId) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bibliothèque 3D") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ModelLibrary.models.forEach { model ->
                    LibraryOption(
                        selected = selected == model.id,
                        title = model.label + if (model.id == suggestedId) " (conseillé)" else "",
                        subtitle = model.shape.label + if (model.isGlb) " · 3D réaliste" else " · recolorable",
                        onClick = { selected = model.id },
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                LibraryOption(selected = selected == null, title = "Aucun modèle 3D", subtitle = null) { selected = null }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(selected) }) { Text("Valider") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun LibraryOption(selected: Boolean, title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 6.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Petits composants
// ---------------------------------------------------------------------------

@Composable
private fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier,
    )
}

@Composable
private fun ColorSwatch(hex: String) {
    val color = runCatching {
        Color(android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex"))
    }.getOrNull()
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(color ?: MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
    )
}

@Composable
private fun HintText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
