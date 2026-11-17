package isimm.ing1x.projetsem.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage

/**
 * Avatar d'un utilisateur : sa photo (celle de son compte Google, recopiée dans
 * profiles.avatar_url à l'inscription), sinon ses initiales. Les initiales
 * servent aussi pendant le chargement et si la photo est inaccessible.
 */
@Composable
fun UserAvatar(name: String, photoUrl: String?, size: Dp, modifier: Modifier = Modifier) {
    val box = modifier.size(size).clip(CircleShape)
    if (photoUrl.isNullOrBlank()) {
        Initials(name, size, box)
        return
    }
    SubcomposeAsyncImage(
        model = photoUrl,
        contentDescription = "Photo de profil",
        contentScale = ContentScale.Crop,
        loading = { Initials(name, size, Modifier.fillMaxSize()) },
        error = { Initials(name, size, Modifier.fillMaxSize()) },
        modifier = box,
    )
}

@Composable
private fun Initials(name: String, size: Dp, modifier: Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
    ) {
        Text(
            initials(name),
            // Taille proportionnelle à l'avatar (40 % du diamètre).
            style = initialsStyle(size),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun initialsStyle(size: Dp): TextStyle =
    if (size >= 64.dp) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleMedium

/** « Salma Ben Ali » -> « SB ». */
fun initials(name: String): String =
    name.split(' ').filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }
