package isimm.ing1x.projetsem.feature.tryon

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Face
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.CameraPermissionView
import isimm.ing1x.projetsem.core.ui.components.rememberCameraPermission
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.core.web.TryonWebView

/**
 * Essayage virtuel en plein écran. La permission CAMERA est demandée ici,
 * avant d'ouvrir la page : la WebView ne l'accorde à getUserMedia que si
 * l'application l'a déjà (cf. TryonWebView.onPermissionRequest).
 */
@Composable
fun TryOnScreen(
    onBack: () -> Unit,
    viewModel: TryOnViewModel = viewModel(factory = TryOnViewModel.Factory),
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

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
    isimm.ing1x.projetsem.feature.auth.ui.components.ScreenStatusBarIcons(darkIcons = false)
    Scaffold(
        containerColor = Color.Black,
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = 120.dp)) },
    ) { _ ->
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            when {
                state.isLoading -> LoadingView(message = "Préparation de l'essayage…")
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
                    // Aide tant que le visage n'est pas détecté.
                    if (state.isReady && !state.faceVisible) {
                        HintPill(
                            "Placez votre visage face à la caméra, front dégagé",
                            Modifier.align(Alignment.Center),
                        )
                    }
                    if (state.isSaving) {
                        CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
                    }
                }
            }
            // Barre du haut : retour + nom de la monture, par-dessus la vidéo.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.statusBarsPadding().padding(8.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.45f), contentColor = Color.White),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                }
                state.frame?.let {
                    Spacer(Modifier.width(8.dp))
                    HintPill(it.displayName)
                }
            }
        }
    }
}

@Composable
private fun HintPill(text: String, modifier: Modifier = Modifier) {
    Surface(color = Color.Black.copy(alpha = 0.55f), contentColor = Color.White, shape = CircleShape, modifier = modifier) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (text.startsWith("Placez")) {
                Icon(Icons.Outlined.Face, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

