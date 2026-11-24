package isimm.ing1x.projetsem.core.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/** État de la permission CAMERA pour un écran (essayage, analyse du visage). */
class CameraPermissionState(
    val granted: Boolean,
    /** Refus définitif (« Ne plus demander ») : seuls les paramètres peuvent l'accorder. */
    val permanentlyDenied: Boolean,
    val request: () -> Unit,
    val openSettings: () -> Unit,
)

/**
 * Permission CAMERA demandée dès l'ouverture de l'écran. La WebView ne
 * transmet la caméra à getUserMedia que si l'application l'a déjà
 * (cf. TryonWebView.onPermissionRequest).
 */
@Composable
fun rememberCameraPermission(): CameraPermissionState {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(context.hasCameraPermission()) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        denied = !ok
    }
    LaunchedEffect(Unit) {
        if (!granted) launcher.launch(Manifest.permission.CAMERA)
    }
    val activity = context.findActivity()
    return CameraPermissionState(
        granted = granted,
        permanentlyDenied = denied && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA),
        request = { launcher.launch(Manifest.permission.CAMERA) },
        openSettings = {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
            )
        },
    )
}

/**
 * Écran affiché tant que la caméra n'est pas autorisée ; [reason] explique
 * pourquoi, [privacyNote] ce que deviennent les images.
 */
@Composable
fun CameraPermissionView(
    state: CameraPermissionState,
    reason: String,
    modifier: Modifier = Modifier,
    privacyNote: String = "Les images restent sur votre téléphone : rien n'est envoyé.",
) {
    EmptyView(
        title = "Caméra nécessaire",
        message = "$reason $privacyNote" +
            if (state.permanentlyDenied) "\n\nAutorisez la caméra dans les paramètres de l'application." else "",
        icon = Icons.Outlined.NoPhotography,
        actionLabel = if (state.permanentlyDenied) "Ouvrir les paramètres" else "Autoriser la caméra",
        onAction = if (state.permanentlyDenied) state.openSettings else state.request,
        modifier = modifier,
    )
}

private fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
