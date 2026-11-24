package isimm.ing1x.projetsem.feature.tryon

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.CameraPermissionView
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.core.ui.components.lensHalo
import isimm.ing1x.projetsem.core.ui.components.pressScale
import isimm.ing1x.projetsem.core.ui.components.rememberCameraPermission
import isimm.ing1x.projetsem.core.ui.theme.ProductNameStyle
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import isimm.ing1x.projetsem.core.ui.theme.spacing
import isimm.ing1x.projetsem.core.util.formatPrice
import isimm.ing1x.projetsem.core.web.TryonWebView
import isimm.ing1x.projetsem.feature.auth.ui.components.ScreenStatusBarIcons
import isimm.ing1x.projetsem.feature.frames.domain.model.Frame
import isimm.ing1x.projetsem.feature.frames.ui.components.FrameThumbnail

/**
 * Essayage virtuel en plein écran, façon « miroir magique » : la vidéo occupe
 * tout l'écran, un léger vignettage concentre le regard sur le visage, et les
 * commandes de l'application se limitent à un panneau de verre fumé en haut
 * (la page web garde ses commandes en bas : couleurs, taille, photo).
 *
 * La permission CAMERA est demandée ici, avant d'ouvrir la page : la WebView
 * ne l'accorde à getUserMedia que si l'application l'a déjà
 * (cf. TryonWebView.onPermissionRequest).
 */
@Composable
fun TryOnScreen(
    onBack: () -> Unit,
    onChangeFrame: () -> Unit,
    viewModel: TryOnViewModel = viewModel(factory = TryOnViewModel.Factory),
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val extra = MaterialTheme.extraColors

    val camera = rememberCameraPermission()

    val storageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.onStoragePermissionResult(granted)
    }
    LaunchedEffect(state.pendingCapture) {
        if (state.pendingCapture != null) storageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }

    // Messages ; après une capture : action « Partager ».
    // (messageShown() APRÈS l'affichage : le changement de clé annulerait sinon cet effet)
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        val canShare = state.lastCaptureUri != null && message.startsWith("Photo enregistrée")
        val result = snackbar.showSnackbar(
            message = message,
            actionLabel = if (canShare) "Partager" else null,
            duration = if (canShare) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.shareIntent()?.let(context::startActivity)
        viewModel.messageShown()
    }

    // Vidéo plein écran sous la barre d'état : icônes blanches.
    ScreenStatusBarIcons(darkIcons = false)
    Scaffold(
        containerColor = extra.media,
        // Au-dessus des commandes de la page web (couleurs, photo).
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = 140.dp)) },
    ) { _ ->
        Box(Modifier.fillMaxSize().background(extra.media)) {
            when {
                state.isLoading -> LoadingView(message = "Préparation du miroir…", onMedia = true)
                state.error != null -> Surface { ErrorView(state.error!!, onRetry = viewModel::load) }
                !camera.granted -> Surface {
                    CameraPermissionView(
                        camera,
                        reason = "L'essayage virtuel utilise la caméra frontale pour placer la monture sur votre visage.",
                    )
                }
                state.pageUrl != null -> {
                    TryonWebView(
                        url = state.pageUrl!!,
                        onMessage = viewModel::onWebMessage,
                        onExit = onBack,
                        allowCamera = true,
                        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                    )
                    // Vignettage + voile en haut (lisibilité du panneau). Dessin seul :
                    // les touchers passent à la page (pas de pointerInput ici).
                    MirrorVignette(Modifier.fillMaxSize())
                    // Aide tant que le visage n'est pas détecté.
                    AnimatedVisibility(
                        visible = state.isReady && !state.faceVisible,
                        enter = fadeIn() + scaleIn(initialScale = 0.9f),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.Center),
                    ) {
                        FaceHint("Placez votre visage face à la caméra, front dégagé")
                    }
                    if (state.isSaving) {
                        CircularProgressIndicator(Modifier.align(Alignment.Center), color = extra.onMedia)
                    }
                }
            }
            // En haut : retour + panneau de la monture essayée, en verre fumé.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = MaterialTheme.spacing.sm, vertical = MaterialTheme.spacing.xs),
            ) {
                IconButton(
                    onClick = onBack,
                    colors = IconButtonDefaults.iconButtonColors(containerColor = extra.mediaGlass, contentColor = extra.onMedia),
                    modifier = Modifier
                        .size(MaterialTheme.spacing.touch)
                        .border(1.dp, extra.onMedia.copy(alpha = 0.2f), CircleShape),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                }
                Spacer(Modifier.width(MaterialTheme.spacing.xs))
                val frame = state.frame
                AnimatedVisibility(
                    visible = frame != null && !state.isLoading,
                    enter = fadeIn(tween(400)) + slideInVertically(tween(400)) { -it / 2 },
                    modifier = Modifier.weight(1f),
                ) {
                    if (frame != null) MirrorFramePanel(frame, onChangeFrame)
                }
            }
        }
    }
}

/**
 * Panneau de la monture essayée : vignette sur halo, maison, modèle (Fraunces),
 * prix et « Changer » (retour au catalogue pour en essayer une autre).
 */
@Composable
private fun MirrorFramePanel(frame: Frame, onChangeFrame: () -> Unit) {
    val extra = MaterialTheme.extraColors
    val spacing = MaterialTheme.spacing
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(extra.mediaGlass)
            .border(1.dp, extra.onMedia.copy(alpha = 0.16f), MaterialTheme.shapes.large)
            .padding(spacing.xs),
    ) {
        FrameThumbnail(
            imageUrl = frame.thumbnailUrl,
            shape = frame.shape,
            contentDescription = null,
            background = Color.Transparent,
            modifier = Modifier.size(52.dp).clip(MaterialTheme.shapes.medium).lensHalo(),
        )
        Spacer(Modifier.width(spacing.sm))
        Column(Modifier.weight(1f)) {
            Text(
                frame.brand.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = extra.brandGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                frame.model,
                style = ProductNameStyle,
                color = extra.onMedia,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(formatPrice(frame.price), style = MaterialTheme.typography.labelLarge, color = extra.onMediaMuted)
        }
        val interaction = remember { MutableInteractionSource() }
        TextButton(
            onClick = onChangeFrame,
            interactionSource = interaction,
            modifier = Modifier.heightIn(min = spacing.touch).pressScale(interaction),
        ) {
            Icon(Icons.Outlined.GridView, contentDescription = null, tint = extra.brandGold, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Changer", color = extra.brandGold)
        }
    }
}

/** Vignettage doux du miroir : bords assombris, voile en haut pour le panneau. */
@Composable
private fun MirrorVignette(modifier: Modifier) {
    val veil = MaterialTheme.extraColors.mediaVeil
    Canvas(modifier) {
        drawRect(
            Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Transparent, veil.copy(alpha = 0.45f)),
                center = center,
                radius = size.maxDimension * 0.75f,
            ),
        )
        drawRect(
            Brush.verticalGradient(
                colors = listOf(veil.copy(alpha = 0.55f), Color.Transparent),
                endY = size.height * 0.22f,
            ),
        )
    }
}

/** Aide « placez votre visage » qui respire doucement tant que le visage n'est pas vu. */
@Composable
private fun FaceHint(text: String) {
    val extra = MaterialTheme.extraColors
    val breathing = rememberInfiniteTransition(label = "hint")
    val scale by breathing.animateFloat(
        initialValue = 1f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Reverse),
        label = "hintScale",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(horizontal = MaterialTheme.spacing.lg)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(extra.mediaGlass)
            .border(1.dp, extra.brandGold.copy(alpha = 0.5f), CircleShape)
            .padding(horizontal = MaterialTheme.spacing.md, vertical = 10.dp),
    ) {
        Icon(Icons.Outlined.Face, contentDescription = null, tint = extra.brandGold, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(MaterialTheme.spacing.xs))
        Text(text, style = MaterialTheme.typography.labelLarge, color = extra.onMedia)
    }
}
