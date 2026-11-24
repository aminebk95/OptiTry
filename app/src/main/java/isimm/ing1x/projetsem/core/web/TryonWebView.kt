package isimm.ing1x.projetsem.core.web

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.webkit.WebViewAssetLoader
import isimm.ing1x.projetsem.BuildConfig

/**
 * Pages du module web tryon, embarquées dans l'APK (cf. tâche Gradle
 * copyTryonAssets) et servies par WebViewAssetLoader sous un domaine HTTPS
 * fictif : getUserMedia (caméra) exige un « contexte sécurisé ».
 */
object TryonPages {
    private const val BASE = "https://${WebViewAssetLoader.DEFAULT_DOMAIN}/assets/tryon/"

    /**
     * Page add-frame. [photoUrl] : photo chargée d'office (photo détourée du
     * scanner de lunettes) ; avec [auto], le modèle 3D est généré et envoyé
     * sans clic.
     */
    fun addFrame(label: String?, marking: String?, metal: Boolean, photoUrl: String? = null, auto: Boolean = false): String {
        val params = buildList {
            label?.let { add("label=${Uri.encode(it)}") }
            marking?.let { add("marking=${Uri.encode(it)}") }
            if (metal) add("type=metal")
            photoUrl?.let { add("photo=${Uri.encode(it)}") }
            if (photoUrl != null && auto) add("auto=1")
        }
        return BASE + "add-frame.html" + if (params.isEmpty()) "" else "?" + params.joinToString("&")
    }

    /** Analyse de la forme du visage (même page, mode « analyze »). */
    fun analyzeFace(): String = BASE + "index.html?embedded=1&mode=analyze"

    /**
     * Essayage d'un article : [modelUrl] (.glb numérisé) ou [modelId] (bibliothèque),
     * [shape] = forme procédurale de repli, [color] = couleur appliquée si recolorable.
     */
    fun tryOn(modelId: String?, modelUrl: String?, shape: String, label: String, color: String?): String {
        val params = buildList {
            add("embedded=1")
            modelUrl?.let { add("modelUrl=${Uri.encode(it)}") }
            modelId?.let { add("modelId=${Uri.encode(it)}") }
            add("shape=$shape")
            add("label=${Uri.encode(label)}")
            color?.let { add("color=${Uri.encode(it)}") }
        }
        return BASE + "index.html?" + params.joinToString("&")
    }
}

/**
 * Pont web -> Kotlin, injecté sous le nom `OptiTryAndroid` (cf. tryon/src/bridge.ts).
 * Les appels JavaScript arrivent sur un thread de la WebView : on les
 * renvoie sur le thread principal.
 */
class TryonJsBridge(private val onMessage: (event: String, payloadJson: String) -> Unit) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun postMessage(event: String, payloadJson: String) {
        mainHandler.post { onMessage(event, payloadJson) }
    }

    companion object {
        const val JS_NAME = "OptiTryAndroid"
    }
}

/**
 * WebView configurée pour le module tryon :
 *  - fichiers servis depuis les assets (WebViewAssetLoader, HTTPS) ;
 *  - pont JavaScript -> Kotlin ([onMessage]) ;
 *  - Kotlin -> JavaScript : [onWebViewCreated] donne la WebView, sur laquelle
 *    appeler evaluateJavascript ;
 *  - <input type="file"> géré (sélecteur de photos Android) ;
 *  - caméra accordée à la page si [allowCamera] et si la permission CAMERA
 *    a déjà été donnée à l'application ;
 *  - bouton Retour : page précédente de la WebView, sinon [onExit].
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TryonWebView(
    url: String,
    onMessage: (event: String, payloadJson: String) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    allowCamera: Boolean = false,
    onWebViewCreated: (WebView) -> Unit = {},
) {
    val currentOnMessage by rememberUpdatedState(onMessage)
    var webView by remember { mutableStateOf<WebView?>(null) }

    // <input type="file"> : la WebView fournit un callback à rappeler avec les fichiers choisis.
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val fileChooser = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        pendingFileCallback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data))
        pendingFileCallback = null
    }

    BackHandler {
        val view = webView
        if (view != null && view.canGoBack()) view.goBack() else onExit()
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
            val assetLoader = WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
                .build()

            WebView(context).apply {
                // Sans paramètres explicites, la WebView se comporte en wrap_content
                // et l'unité CSS `100vh` (utilisée par la page d'essayage) vaut 0.
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true            // IndexedDB / localStorage du module
                settings.mediaPlaybackRequiresUserGesture = false // flux vidéo de la caméra
                settings.allowFileAccess = false             // tout passe par l'asset loader
                settings.allowContentAccess = false

                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                        assetLoader.shouldInterceptRequest(request.url)

                    // Liens externes (aucun prévu) : ouverts dans le navigateur, pas dans l'app.
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (request.url.host == WebViewAssetLoader.DEFAULT_DOMAIN) return false
                        runCatching { view.context.startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                        return true
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onPermissionRequest(request: PermissionRequest) {
                        val wantsCamera = PermissionRequest.RESOURCE_VIDEO_CAPTURE in request.resources
                        if (allowCamera && wantsCamera && hasCameraPermission(context)) {
                            request.grant(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE))
                        } else {
                            request.deny()
                        }
                    }

                    override fun onShowFileChooser(
                        view: WebView,
                        callback: ValueCallback<Array<Uri>>,
                        params: FileChooserParams,
                    ): Boolean {
                        pendingFileCallback?.onReceiveValue(null)
                        pendingFileCallback = callback
                        return try {
                            fileChooser.launch(params.createIntent())
                            true
                        } catch (e: Exception) {
                            pendingFileCallback = null
                            false
                        }
                    }

                    override fun onConsoleMessage(message: android.webkit.ConsoleMessage): Boolean {
                        if (BuildConfig.DEBUG) Log.d("TryonWebView", "${message.message()} (${message.sourceId()}:${message.lineNumber()})")
                        return true
                    }
                }

                addJavascriptInterface(TryonJsBridge { event, json -> currentOnMessage(event, json) }, TryonJsBridge.JS_NAME)
                loadUrl(url)
                webView = this
                onWebViewCreated(this)
            }
        },
        onRelease = { view ->
            view.stopLoading()
            view.removeJavascriptInterface(TryonJsBridge.JS_NAME)
            view.destroy()
        },
    )
}

private fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
