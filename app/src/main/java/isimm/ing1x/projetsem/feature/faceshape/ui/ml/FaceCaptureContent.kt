package isimm.ing1x.projetsem.feature.faceshape.ui.ml

import isimm.ing1x.projetsem.core.ui.theme.extraColors
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import isimm.ing1x.projetsem.core.ui.components.BrandNavy
import isimm.ing1x.projetsem.core.ui.components.CameraPermissionState
import isimm.ing1x.projetsem.core.ui.components.CameraPermissionView
import isimm.ing1x.projetsem.core.util.UprightPhotos
import isimm.ing1x.projetsem.feature.faceshape.data.ml.LiveFaceChecker
import isimm.ing1x.projetsem.feature.faceshape.domain.FaceIssue
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

private const val TAG = "FaceCapture"

/** Proportions de l'ovale-guide (part de la largeur de l'écran, hauteur / largeur). */
private const val OVAL_WIDTH = 0.68f
private const val OVAL_RATIO = 1.32f

/**
 * Capture du selfie : aperçu de la caméra frontale avec un ovale-guide, état
 * du cadrage en direct, capture (active seulement si un visage est bien
 * cadré) ou import depuis la galerie.
 */
@Composable
fun FaceCaptureContent(
    state: FaceShapeUiState,
    camera: CameraPermissionState,
    onBack: () -> Unit,
    onLiveIssue: (FaceIssue?) -> Unit,
    onPhoto: (android.graphics.Bitmap) -> Unit,
    onPhotoError: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val analyzing = state.step == FaceShapeStep.ANALYZING
    val imageCapture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            runCatching { UprightPhotos.fromGallery(context, uri) }
                .onSuccess(onPhoto)
                .onFailure { onPhotoError("Image illisible. Choisissez une autre photo.") }
        }
    }
    val openGallery = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    Box(Modifier.fillMaxSize().background(MaterialTheme.extraColors.media)) {
        if (camera.granted) {
            CameraPreview(imageCapture, onLiveIssue, Modifier.fillMaxSize())
            OvalGuide(ok = state.liveIssue == null, modifier = Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                CameraPermissionView(
                    camera,
                    reason = "La caméra frontale sert à photographier votre visage pour estimer sa forme. " +
                        "Vous pouvez aussi importer une photo depuis la galerie.",
                    modifier = Modifier.padding(bottom = 160.dp),
                )
            }
        }

        // Retour
        FilledIconButton(
            onClick = onBack,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.extraColors.onMedia, contentColor = BrandNavy),
            modifier = Modifier.statusBarsPadding().padding(16.dp).size(48.dp),
        ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour") }

        // Panneau du bas : état, consignes, actions
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLowest, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
        ) {
            StatusLine(state, cameraOn = camera.granted)
            Spacer(Modifier.height(8.dp))
            Text(
                "De face · bonne lumière · cheveux dégagés · sans lunettes",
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
                RoundAction(Icons.Outlined.PhotoLibrary, "Importer depuis la galerie", enabled = !analyzing, onClick = openGallery)
                ShutterButton(
                    enabled = camera.granted && state.liveIssue == null && !analyzing,
                    busy = analyzing,
                    onClick = {
                        imageCapture.takePicture(
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    scope.launch {
                                        runCatching { UprightPhotos.fromCapture(image) }
                                            .onSuccess(onPhoto)
                                            .onFailure { onPhotoError("Photo inutilisable. Réessayez.") }
                                    }
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    Log.e(TAG, "Capture impossible", exception)
                                    onPhotoError("La photo n'a pas pu être prise. Réessayez.")
                                }
                            },
                        )
                    },
                )
                // Équilibre visuel du rang (même largeur que le bouton galerie).
                Spacer(Modifier.size(52.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Estimation indicative basée sur l'IA · la photo reste sur votre téléphone",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun StatusLine(state: FaceShapeUiState, cameraOn: Boolean) {
    val (text, ok) = when {
        state.step == FaceShapeStep.ANALYZING -> "Analyse de votre visage…" to true
        state.captureError != null -> state.captureError to false
        !cameraOn -> "Importez une photo de face depuis la galerie." to true
        state.liveIssue == null -> "Parfait, ne bougez plus !" to true
        else -> state.liveIssue.message to false
    }
    val color = if (ok) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun RoundAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier.size(52.dp),
    ) { Icon(icon, contentDescription = label) }
}

/**
 * Déclencheur rond : marine cerclé de champagne (lisible sur la vidéo) quand
 * un visage est bien cadré, grisé sinon.
 */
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
            .semantics { contentDescription = if (enabled) "Prendre la photo" else "Prendre la photo (placez votre visage dans l'ovale)" },
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(28.dp), color = MaterialTheme.extraColors.onBrand, strokeWidth = 3.dp)
    }
}

/** Voile sombre percé d'un ovale ; contour vert quand le cadrage est bon. */
@Composable
private fun OvalGuide(ok: Boolean, modifier: Modifier = Modifier) {
    val extra = MaterialTheme.extraColors
    val okColor = extra.mediaOk
    val idleColor = extra.onMedia
    val veil = extra.mediaVeil
    Canvas(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val w = size.width * OVAL_WIDTH
        val h = w * OVAL_RATIO
        // Ovale centré dans la partie visible (au-dessus du panneau du bas).
        val topLeft = Offset((size.width - w) / 2, size.height * 0.36f - h / 2)
        drawRect(veil)
        drawOval(Color.Transparent, topLeft, Size(w, h), blendMode = BlendMode.Clear)
        drawOval(if (ok) okColor else idleColor, topLeft, Size(w, h), style = Stroke(4.dp.toPx()))
    }
}

/**
 * Aperçu CameraX (caméra frontale) + analyse en direct + capture, liés au
 * cycle de vie de l'écran.
 */
@Composable
private fun CameraPreview(imageCapture: ImageCapture, onLiveIssue: (FaceIssue?) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    DisposableEffect(lifecycleOwner) {
        val executor = Executors.newSingleThreadExecutor()
        val checker = LiveFaceChecker(onLiveIssue)
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        providerFuture.addListener({
            runCatching {
                val p = providerFuture.get().also { provider = it }
                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(executor, checker) }
                p.unbindAll()
                p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis, imageCapture)
            }.onFailure { Log.e(TAG, "Caméra indisponible", it) }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            provider?.unbindAll()
            checker.close()
            executor.shutdown()
        }
    }
    AndroidView(factory = { previewView }, modifier = modifier)
}
