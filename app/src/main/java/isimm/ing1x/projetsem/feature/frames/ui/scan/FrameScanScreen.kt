package isimm.ing1x.projetsem.feature.frames.ui.scan

import isimm.ing1x.projetsem.core.ui.theme.extraColors
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.core.web.TryonWebView

/**
 * « Numériser la vraie monture » : page web add-frame du module tryon
 * (photo de face + mesures -> détourage OpenCV -> modèle 3D .glb).
 *
 * @param onModelSaved le modèle a été lié à l'article : retour à l'article.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FrameScanScreen(
    onBack: () -> Unit,
    onModelSaved: () -> Unit,
    viewModel: FrameScanViewModel = viewModel(factory = FrameScanViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var webView by remember { mutableStateOf<WebView?>(null) }

    // Réponses Kotlin -> JavaScript (résultat de l'envoi).
    LaunchedEffect(webView) {
        val view = webView ?: return@LaunchedEffect
        viewModel.scripts.collect { script -> view.evaluateJavascript(script, null) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Numériser la monture")
                        state.frame?.let {
                            Text(it.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour") }
                },
            )
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when {
            state.isLoading -> LoadingView(modifier)
            state.loadError != null -> ErrorView(state.loadError!!, modifier, onRetry = viewModel::load)
            state.pageUrl != null -> Box(modifier.fillMaxSize()) {
                TryonWebView(
                    url = state.pageUrl!!,
                    onMessage = viewModel::onWebMessage,
                    onExit = onBack,
                    onWebViewCreated = { webView = it },
                    modifier = Modifier.fillMaxSize(),
                )
                if (state.isUploading || state.isAutoRunning) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.extraColors.mediaVeil.copy(alpha = if (state.isAutoRunning) 0.7f else 0.45f))
                            // Mode automatique : la page travaille seule, pas de touche.
                            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                            CircularProgressIndicator(color = MaterialTheme.extraColors.onMedia)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                if (state.isUploading) "Envoi du modèle 3D…" else "Création du modèle 3D pour l'essayage virtuel…",
                                color = MaterialTheme.extraColors.onMedia,
                                textAlign = TextAlign.Center,
                            )
                            if (state.isAutoRunning && !state.isUploading) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "À partir de la photo scannée et des mesures de l'article.",
                                    color = MaterialTheme.extraColors.onMediaMuted,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Mode automatique réussi : retour direct à l'article, sans dialogue.
    val autoMode = viewModel.isAutoMode
    LaunchedEffect(state.isDone) { if (state.isDone && autoMode) onModelSaved() }

    state.autoFailure?.let { reason ->
        AlertDialog(
            onDismissRequest = viewModel::dismissAutoFailure,
            title = { Text("Modèle 3D à finaliser") },
            text = {
                Text(
                    "La création automatique s'est arrêtée : $reason\n\n" +
                        "Ajustez le détourage sur cette page (seuil, mesures) puis validez, " +
                        "ou revenez à l'article et choisissez un modèle de la bibliothèque."
                )
            },
            confirmButton = { TextButton(onClick = viewModel::dismissAutoFailure) { Text("Ajuster") } },
            dismissButton = { TextButton(onClick = onBack) { Text("Retour à l'article") } },
        )
    }

    if (state.isDone && !autoMode) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDone,
            title = { Text("Modèle 3D enregistré") },
            text = { Text("La monture numérisée est maintenant liée à l'article : les clients pourront l'essayer.") },
            confirmButton = { TextButton(onClick = onModelSaved) { Text("Retour à l'article") } },
            dismissButton = { TextButton(onClick = viewModel::dismissDone) { Text("Rester ici") } },
        )
    }
}
