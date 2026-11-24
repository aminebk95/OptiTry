package isimm.ing1x.projetsem.feature.frames.ui.glassesscan

import isimm.ing1x.projetsem.core.ui.theme.extraColors
import androidx.compose.runtime.ReadOnlyComposable
import android.util.Log
import android.util.Size as CameraSize
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.BrandNavy
import isimm.ing1x.projetsem.core.ui.components.CameraPermissionView
import isimm.ing1x.projetsem.core.ui.components.rememberCameraPermission
import isimm.ing1x.projetsem.feature.frames.domain.BoxHandle
import isimm.ing1x.projetsem.feature.frames.domain.CropBox
import isimm.ing1x.projetsem.feature.frames.domain.CropBoxGeometry
import kotlin.math.roundToInt

private const val TAG = "GlassesScanScreen"

/** Cyan du cadre de détection (comme le cadre de page de CamScanner), lu dans le thème. */
private val ScanCyan: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.extraColors.scanAccent

/** Rayon dessiné et rayon de prise des poignées. */
private val HANDLE_RADIUS = 9.dp
private val HANDLE_TOUCH_RADIUS = 28.dp

/** Marge autour de la photo dans l'éditeur : les poignées au bord restent attrapables. */
private val EDITOR_INSET = 24.dp

/**
 * Scanner de lunettes : caméra arrière -> détection / détourage -> éditeur du
 * cadre à 8 poignées. [onScanned] reçoit le chemin du PNG transparent final.
 */
@Composable
fun GlassesScanScreen(
    onBack: () -> Unit,
    onScanned: (pngPath: String) -> Unit,
    viewModel: GlassesScanViewModel = viewModel(factory = GlassesScanViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.resultPath) { state.resultPath?.let(onScanned) }

    val inEditor = state.photo != null && state.box != null &&
        (state.step == GlassesScanStep.EDITOR || state.step == GlassesScanStep.EXPORTING)
    // Retour système dans l'éditeur = reprendre la photo, pas quitter le scanner.
    BackHandler(enabled = inEditor && !state.isBusy) { viewModel.retake() }

    if (inEditor) {
        EditorContent(state, viewModel)
    } else {
        CameraContent(state, viewModel, onBack)
    }

    state.preview?.let { preview ->
        PreviewDialog(
            preview = preview,
            onDismiss = viewModel::dismissPreview,
            onValidate = viewModel::validate,
        )
    }
}

// ---------------------------------------------------------------------------
// Étape 1 : caméra
// ---------------------------------------------------------------------------

@Composable
private fun CameraContent(state: GlassesScanUiState, viewModel: GlassesScanViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val camera = rememberCameraPermission()
    val processing = state.step == GlassesScanStep.PROCESSING
    // Assez pour une monture nette après réduction à 1600 px, sans saturer la
    // mémoire des petits téléphones (photo 13 Mpx entière inutile).
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(CameraSize(2048, 1536), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                    )
                    .build(),
            )
            .build()
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(viewModel::onGalleryPicked)
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.extraColors.media)) {
        if (camera.granted) {
            BackCameraPreview(imageCapture, Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                CameraPermissionView(
                    camera,
                    reason = "La caméra arrière sert à photographier la monture pour la détourer. " +
                        "Vous pouvez aussi importer une photo depuis la galerie.",
                    privacyNote = "Le détourage se fait sur votre téléphone ; seule l'image finale est publiée avec l'article.",
                    modifier = Modifier.padding(bottom = 180.dp),
                )
            }
        }

        FilledIconButton(
            onClick = onBack,
            enabled = !processing,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.extraColors.onMedia, contentColor = BrandNavy),
            modifier = Modifier.statusBarsPadding().padding(16.dp).size(48.dp),
        ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour") }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLowest, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
        ) {
            CameraStatusLine(state, cameraOn = camera.granted)
            Spacer(Modifier.height(8.dp))
            Text(
                "Lunette ouverte, posée à plat · fond uni et clair · bonne lumière, sans reflet",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth(),
            ) {
                FilledIconButton(
                    onClick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !processing,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier.size(52.dp),
                ) { Icon(Icons.Outlined.PhotoLibrary, contentDescription = "Importer depuis la galerie") }
                ShutterButton(
                    enabled = camera.granted && !processing,
                    busy = processing,
                    onClick = {
                        viewModel.onCaptureStarted()
                        imageCapture.takePicture(
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) = viewModel.onCaptured(image)

                                override fun onError(exception: ImageCaptureException) {
                                    Log.e(TAG, "Capture impossible", exception)
                                    viewModel.onCaptureError("La photo n'a pas pu être prise. Réessayez.")
                                }
                            },
                        )
                    },
                )
                Spacer(Modifier.size(52.dp))
            }
        }

        if (processing) {
            BusyOverlay(
                if (state.isModuleDownloading) moduleMessage(state.moduleProgress) else "Détection de la lunette…",
                detail = if (state.isModuleDownloading) "Première utilisation : téléchargement unique par Google Play services." else null,
            )
        }
    }
}

@Composable
private fun CameraStatusLine(state: GlassesScanUiState, cameraOn: Boolean) {
    val error = state.error
    val text = when {
        error != null -> error
        state.isModuleDownloading -> moduleMessage(state.moduleProgress)
        !cameraOn -> "Importez une photo de la monture depuis la galerie."
        else -> "Cadrez toute la lunette, puis appuyez sur le déclencheur."
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (error != null) Icons.Outlined.WarningAmber else Icons.Outlined.Info,
            contentDescription = null,
            tint = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ShutterButton(enabled: Boolean, busy: Boolean, onClick: () -> Unit) {
    val ring = if (enabled) MaterialTheme.extraColors.brandGold else MaterialTheme.colorScheme.outlineVariant
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(76.dp)
            .border(BorderStroke(4.dp, ring), CircleShape)
            .padding(8.dp)
            .clip(CircleShape)
            .background(if (enabled) BrandNavy else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Photographier la lunette" },
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(28.dp), color = MaterialTheme.extraColors.onBrand, strokeWidth = 3.dp)
    }
}

/** Aperçu CameraX de la caméra arrière + capture, liés au cycle de vie de l'écran. */
@Composable
private fun BackCameraPreview(imageCapture: ImageCapture, modifier: Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            // Toute l'image capturée est visible (pas de recadrage surprise).
            scaleType = PreviewView.ScaleType.FIT_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        providerFuture.addListener({
            runCatching {
                val p = providerFuture.get().also { provider = it }
                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                p.unbindAll()
                p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
            }.onFailure { Log.e(TAG, "Caméra indisponible", it) }
        }, ContextCompat.getMainExecutor(context))
        onDispose { provider?.unbindAll() }
    }
    AndroidView(factory = { previewView }, modifier = modifier)
}

// ---------------------------------------------------------------------------
// Étape 2 : éditeur du cadre
// ---------------------------------------------------------------------------

@Composable
private fun EditorContent(state: GlassesScanUiState, viewModel: GlassesScanViewModel) {
    val photo = state.photo ?: return
    val box = state.box ?: return
    val image = remember(photo) { photo.asImageBitmap() }
    val exporting = state.step == GlassesScanStep.EXPORTING
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.error) {
        state.error?.let {
            snackbar.showSnackbar(it)
            viewModel.errorShown()
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.extraColors.media)) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Ajustez le cadre", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.extraColors.onMedia)
                Text(
                    "Tirez les poignées pour redimensionner, glissez à l'intérieur pour déplacer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.extraColors.onMediaMuted,
                )
            }
            BoxEditor(
                image = image,
                box = box,
                enabled = !exporting,
                onDrag = viewModel::dragBox,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.extraColors.mediaGlass)
                    .navigationBarsPadding()
                    .padding(vertical = 10.dp),
            ) {
                BarAction(Icons.Outlined.Replay, "Reprendre", enabled = !exporting, onClick = viewModel::retake)
                BarAction(
                    Icons.Outlined.RestartAlt,
                    "Réinitialiser",
                    enabled = !exporting && state.box != state.autoBox,
                    onClick = viewModel::resetBox,
                )
                BarAction(Icons.Outlined.Layers, "Aperçu sans fond", enabled = !exporting, onClick = viewModel::showPreview)
                BarAction(Icons.Outlined.Check, "Valider", enabled = !exporting, highlighted = true, onClick = viewModel::validate)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp))
        if (exporting) BusyOverlay("Préparation de l'image…")
    }
}

/** Placement de la photo dans le canevas (ajustée, centrée, avec une marge). */
private class Fit(val scale: Float, val offsetX: Float, val offsetY: Float) {
    fun toScreen(x: Float, y: Float) = Offset(offsetX + x * scale, offsetY + y * scale)
    fun toImageX(x: Float) = (x - offsetX) / scale
    fun toImageY(y: Float) = (y - offsetY) / scale
    fun toScreen(box: CropBox) = Rect(toScreen(box.left, box.top), toScreen(box.right, box.bottom))
}

private fun fitOf(canvasWidth: Float, canvasHeight: Float, inset: Float, imageWidth: Int, imageHeight: Int): Fit {
    val availW = (canvasWidth - 2 * inset).coerceAtLeast(1f)
    val availH = (canvasHeight - 2 * inset).coerceAtLeast(1f)
    val scale = minOf(availW / imageWidth, availH / imageHeight)
    return Fit(scale, (canvasWidth - imageWidth * scale) / 2, (canvasHeight - imageHeight * scale) / 2)
}

/**
 * Photo + cadre cyan à 8 poignées rondes ; l'extérieur du cadre est assombri.
 * Le cadre est en pixels de la photo : les glissements sont convertis avec
 * l'échelle d'affichage.
 */
@Composable
private fun BoxEditor(
    image: ImageBitmap,
    box: CropBox,
    enabled: Boolean,
    onDrag: (BoxHandle, Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentBox by rememberUpdatedState(box)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentEnabled by rememberUpdatedState(enabled)
    val accent = ScanCyan
    val handleFill = MaterialTheme.extraColors.onMedia
    val veil = MaterialTheme.extraColors.mediaVeil

    Canvas(
        modifier
            .semantics { contentDescription = "Photo de la lunette avec le cadre de recadrage" }
            .pointerInput(image) {
                var target: BoxHandle? = null
                var fit: Fit? = null
                detectDragGestures(
                    onDragStart = { pos ->
                        val f = fitOf(size.width.toFloat(), size.height.toFloat(), EDITOR_INSET.toPx(), image.width, image.height)
                        fit = f
                        target = if (currentEnabled) {
                            CropBoxGeometry.hitTest(
                                currentBox,
                                f.toImageX(pos.x),
                                f.toImageY(pos.y),
                                HANDLE_TOUCH_RADIUS.toPx() / f.scale,
                            )
                        } else {
                            null
                        }
                    },
                    onDragEnd = { target = null },
                    onDragCancel = { target = null },
                    onDrag = { change, amount ->
                        val t = target
                        val f = fit
                        if (t != null && f != null) {
                            change.consume()
                            currentOnDrag(t, amount.x / f.scale, amount.y / f.scale)
                        }
                    },
                )
            },
    ) {
        val fit = fitOf(size.width, size.height, EDITOR_INSET.toPx(), image.width, image.height)
        val imageRect = Rect(fit.toScreen(0f, 0f), fit.toScreen(image.width.toFloat(), image.height.toFloat()))
        drawImage(
            image = image,
            dstOffset = IntOffset(imageRect.left.roundToInt(), imageRect.top.roundToInt()),
            dstSize = IntSize(imageRect.width.roundToInt(), imageRect.height.roundToInt()),
        )
        val r = fit.toScreen(box)
        dimOutside(imageRect, r, veil)
        drawRect(accent, topLeft = r.topLeft, size = r.size, style = Stroke(2.dp.toPx()))
        BoxHandle.entries.forEach { handle ->
            val (hx, hy) = CropBoxGeometry.handlePosition(box, handle) ?: return@forEach
            val center = fit.toScreen(hx, hy)
            drawCircle(handleFill, radius = HANDLE_RADIUS.toPx(), center = center)
            drawCircle(accent, radius = HANDLE_RADIUS.toPx() - 2.5.dp.toPx(), center = center)
        }
    }
}

/** Voile sombre sur la photo, sauf dans le cadre (4 bandes autour). */
private fun DrawScope.dimOutside(image: Rect, box: Rect, veil: Color) {
    drawRect(veil, Offset(image.left, image.top), Size(image.width, box.top - image.top))
    drawRect(veil, Offset(image.left, box.bottom), Size(image.width, image.bottom - box.bottom))
    drawRect(veil, Offset(image.left, box.top), Size(box.left - image.left, box.height))
    drawRect(veil, Offset(box.right, box.top), Size(image.right - box.right, box.height))
}

@Composable
private fun BarAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    highlighted: Boolean = false,
) {
    val tint = when {
        !enabled -> MaterialTheme.extraColors.onMedia.copy(alpha = 0.35f)
        highlighted -> ScanCyan
        else -> MaterialTheme.extraColors.onMedia
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .width(76.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, textAlign = TextAlign.Center)
    }
}

// ---------------------------------------------------------------------------
// Aperçu sans fond + indicateur
// ---------------------------------------------------------------------------

@Composable
private fun PreviewDialog(preview: android.graphics.Bitmap, onDismiss: () -> Unit, onValidate: () -> Unit) {
    val image = remember(preview) { preview.asImageBitmap() }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
            Column(Modifier.padding(20.dp)) {
                Text("Aperçu sans fond", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Le damier montre les zones transparentes de l'image publiée.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Checkerboard(
                    image,
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .aspectRatio((image.width.toFloat() / image.height).coerceIn(0.5f, 3f))
                        .clip(MaterialTheme.shapes.small),
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss) { Text("Ajuster encore") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onValidate,
                        colors = ButtonDefaults.buttonColors(containerColor = BrandNavy, contentColor = MaterialTheme.extraColors.onBrand),
                    ) { Text("Valider") }
                }
            }
        }
    }
}

/** Image centrée sur un damier gris / blanc (transparence visible). */
@Composable
private fun Checkerboard(image: ImageBitmap, modifier: Modifier = Modifier) {
    val light = MaterialTheme.colorScheme.surfaceContainerLowest
    val dark = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier.semantics { contentDescription = "Aperçu de la lunette sans fond" }) {
        val cell = 10.dp.toPx()
        drawRect(light)
        var row = 0
        var y = 0f
        while (y < size.height) {
            var x = if (row % 2 == 0) 0f else cell
            while (x < size.width) {
                drawRect(dark, Offset(x, y), Size(cell, cell))
                x += 2 * cell
            }
            y += cell
            row++
        }
        val fit = fitOf(size.width, size.height, 0f, image.width, image.height)
        drawImage(
            image = image,
            dstOffset = IntOffset(fit.offsetX.roundToInt(), fit.offsetY.roundToInt()),
            dstSize = IntSize((image.width * fit.scale).roundToInt(), (image.height * fit.scale).roundToInt()),
        )
    }
}

private fun moduleMessage(progress: Int?): String =
    "Préparation de la détection…" + (progress?.let { " $it %" } ?: "")

@Composable
private fun BusyOverlay(message: String, detail: String? = null) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.extraColors.mediaVeil)
            // Bloque les touches pendant le traitement.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = ScanCyan)
            Spacer(Modifier.height(16.dp))
            Text(message, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.extraColors.onMedia)
            if (detail != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.extraColors.onMediaMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp),
                )
            }
        }
    }
}
