package isimm.ing1x.projetsem.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

/** Écran provisoire d'une fonctionnalité prévue dans une phase ultérieure. */
@Composable
fun ComingSoonScreen(title: String, description: String, icon: ImageVector) {
    EmptyView(
        title = title,
        message = "$description\n\nBientôt disponible.",
        icon = icon,
    )
}
