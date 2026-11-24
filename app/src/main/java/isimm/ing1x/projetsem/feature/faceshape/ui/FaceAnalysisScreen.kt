package isimm.ing1x.projetsem.feature.faceshape.ui

import isimm.ing1x.projetsem.core.ui.theme.extraColors
import isimm.ing1x.projetsem.core.ui.components.animateFromZero
import isimm.ing1x.projetsem.core.ui.components.fadeInUp
import isimm.ing1x.projetsem.core.ui.components.popIn
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.CameraPermissionView
import isimm.ing1x.projetsem.core.ui.components.rememberCameraPermission
import isimm.ing1x.projetsem.core.web.TryonPages
import isimm.ing1x.projetsem.core.web.TryonWebView
import isimm.ing1x.projetsem.feature.faceshape.domain.model.FaceShapeAdvice
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Analyse de la forme du visage (plein écran) : page web du module tryon en
 * mode analyse, puis résultat enregistré et expliqué.
 *
 * @param onShowSuitableFrames ouvre le catalogue filtré « adapté à mon visage ».
 */
@Composable
fun FaceAnalysisScreen(
    onBack: () -> Unit,
    onShowSuitableFrames: () -> Unit,
    viewModel: FaceAnalysisViewModel = viewModel(factory = FaceAnalysisViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val camera = rememberCameraPermission()
    val snackbar = remember { SnackbarHostState() }
    var webView by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(webView) {
        val view = webView ?: return@LaunchedEffect
        viewModel.scripts.collect { script -> view.evaluateJavascript(script, null) }
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }

    Scaffold(containerColor = MaterialTheme.extraColors.media, snackbarHost = { SnackbarHost(snackbar) }) { _ ->
        Box(Modifier.fillMaxSize().background(MaterialTheme.extraColors.media)) {
            if (!camera.granted) {
                Surface {
                    CameraPermissionView(
                        camera,
                        reason = "L'analyse mesure les proportions de votre visage avec la caméra frontale.",
                    )
                }
            } else {
                // La page reste chargée sous le résultat, pour pouvoir recommencer aussitôt.
                TryonWebView(
                    url = TryonPages.analyzeFace(),
                    onMessage = viewModel::onWebMessage,
                    onExit = onBack,
                    allowCamera = true,
                    onWebViewCreated = { webView = it },
                    modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                )
                if (state.isSaving) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center), color = MaterialTheme.extraColors.onMedia)
                }
                state.result?.let { result ->
                    ResultView(
                        result = result,
                        onShowSuitableFrames = onShowSuitableFrames,
                        onRestart = viewModel::restart,
                        onDone = onBack,
                    )
                }
            }
            if (state.result == null) {
                IconButton(
                    onClick = onBack,
                    colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.extraColors.mediaGlass, contentColor = MaterialTheme.extraColors.onMedia),
                    modifier = Modifier.statusBarsPadding().padding(8.dp),
                ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultView(
    result: FaceAnalysisResult,
    onShowSuitableFrames: () -> Unit,
    onRestart: () -> Unit,
    onDone: () -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        ) {
            Spacer(Modifier.height(16.dp))
            // Moment fort de l'analyse : le résultat apparaît en cascade.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .popIn()
                    .size(96.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.extraLarge),
            ) {
                Icon(Icons.Outlined.Face, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Text("Votre visage est", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fadeInUp(150))
            Text(result.shape.adjective.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.displaySmall, modifier = Modifier.popIn(250))

            // Indice de confiance : part des images qui donnent la même forme.
            // La jauge se remplit et le pourcentage défile jusqu'à la valeur.
            val shownConfidence by animateFromZero(result.confidence.toFloat(), delayMillis = 450)
            val percent = (shownConfidence * 100).toInt()
            Column(Modifier.fillMaxWidth().fadeInUp(400)) {
                Row {
                    Text("Confiance de l'analyse", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    Text("$percent %", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { shownConfidence },
                    drawStopIndicator = {},
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                )
                if (result.confidence < 0.6) {
                    Text(
                        "Résultat incertain (visage proche de deux formes) : recommencez face à la lumière.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Text(FaceShapeAdvice.of(result.shape), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.fadeInUp(550))

            if (result.idealFrameShapes.isNotEmpty()) {
                Text("Montures conseillées", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    result.idealFrameShapes.forEach { shape ->
                        AssistChip(onClick = onShowSuitableFrames, label = { Text(shape.label) })
                    }
                }
            }

            Text(
                measuresText(result.measures),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Text(
                "Analyse indicative : la forme est estimée à partir des proportions du visage (méthode par règles), " +
                    "elle ne remplace pas le conseil de votre opticien.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(8.dp))
            Button(onClick = onShowSuitableFrames, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Voir les montures adaptées")
            }
            OutlinedButton(onClick = onRestart, modifier = Modifier.fillMaxWidth()) { Text("Recommencer l'analyse") }
            TextButton(onClick = onDone) { Text("Terminé") }
        }
    }
}

/** « longueur 1,18 · front 0,86 · mâchoire 0,83 · angle 134° » */
private fun measuresText(m: JsonObject): String {
    fun v(key: String) = m[key]?.jsonPrimitive?.doubleOrNull
    fun f(x: Double?) = x?.let { String.format(java.util.Locale.FRANCE, "%.2f", it) } ?: "–"
    return "Mesures (rapportées à la largeur des pommettes) : longueur ${f(v("faceLength"))} · front ${f(v("foreheadWidth"))} · " +
        "mâchoire ${f(v("jawWidth"))} · angle ${v("jawAngleDeg")?.toInt() ?: "–"}°"
}
