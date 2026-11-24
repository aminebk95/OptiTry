package isimm.ing1x.projetsem.core.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StarHalf
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Doré des étoiles (lu dans le thème, contraste ≥ 3:1 sur les cartes). */
val StarColor: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.extraColors.star

/** Note de 0 à 5 en étoiles (demi-étoiles comprises), lisible par TalkBack. */
@Composable
fun RatingStars(rating: Double, modifier: Modifier = Modifier, starSize: Dp = 16.dp) {
    val label = "Note : ${formatRating(rating)} sur 5"
    Row(modifier.semantics { contentDescription = label }) {
        for (i in 1..5) {
            val icon = when {
                rating >= i - 0.25 -> Icons.Filled.Star
                rating >= i - 0.75 -> Icons.AutoMirrored.Filled.StarHalf
                else -> Icons.Outlined.StarOutline
            }
            Icon(icon, contentDescription = null, tint = StarColor, modifier = Modifier.size(starSize))
        }
    }
}

/** « ★ 4,6 (12) » compact, ou « Nouveau » sans avis. */
@Composable
fun RatingSummary(ratingAvg: Double, ratingCount: Int, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (ratingCount == 0) {
            Text("Pas encore d'avis", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Icon(Icons.Filled.Star, contentDescription = null, tint = StarColor, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(2.dp))
            Text(
                "${formatRating(ratingAvg)} ($ratingCount)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 4.6 -> « 4,6 » */
fun formatRating(rating: Double): String = String.format(java.util.Locale.FRANCE, "%.1f", rating)
