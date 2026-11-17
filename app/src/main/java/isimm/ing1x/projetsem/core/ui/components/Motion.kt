package isimm.ing1x.projetsem.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

// Animations des moments forts (docs/decisions.md, D26) : résultat de l'analyse
// du visage, commande confirmée, ajout au panier, ajout aux favoris.
// Courtes (< 1 s) et ponctuelles : elles récompensent une action, elles ne
// décorent pas. Si l'utilisateur a désactivé les animations dans Android,
// Compose les rend instantanées.
//
// À utiliser hors des listes « lazy » : un élément qui revient à l'écran en
// défilant rejouerait son entrée.

private val BouncySpring = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
private val QuickBounce = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)

/** Progression 0 → 1 lancée à la première apparition, après [delayMillis]. */
@Composable
private fun rememberEntrance(delayMillis: Int, bouncy: Boolean): State<Float> {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMillis.toLong())
        progress.animateTo(1f, if (bouncy) BouncySpring else tween(400, easing = FastOutSlowInEasing))
    }
    return progress.asState()
}

/** Apparition « pop » : l'élément grandit de 60 % à 100 % avec un léger rebond. */
fun Modifier.popIn(delayMillis: Int = 0): Modifier = composed {
    val progress by rememberEntrance(delayMillis, bouncy = true)
    graphicsLayer {
        val scale = 0.6f + 0.4f * progress
        scaleX = scale
        scaleY = scale
        alpha = progress.coerceIn(0f, 1f)
    }
}

/** Apparition en fondu, en montant de 16 dp (pour enchaîner les blocs d'un écran). */
fun Modifier.fadeInUp(delayMillis: Int = 0): Modifier = composed {
    val progress by rememberEntrance(delayMillis, bouncy = false)
    graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * 16.dp.toPx()
    }
}

/** Valeur qui monte de 0 à [target] (jauge, pourcentage qui défile). */
@Composable
fun animateFromZero(target: Float, delayMillis: Int = 0, durationMillis: Int = 900): State<Float> {
    val value = remember { Animatable(0f) }
    LaunchedEffect(target) {
        delay(delayMillis.toLong())
        value.animateTo(target, tween(durationMillis, easing = FastOutSlowInEasing))
    }
    return value.asState()
}

/** Petit rebond (×1,35 → ×1) à chaque fois que [count] augmente : badge du panier. */
fun Modifier.bounceOnIncrease(count: Int): Modifier = composed {
    var previous by remember { mutableIntStateOf(count) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(count) {
        if (count > previous) {
            scale.snapTo(1.35f)
            scale.animateTo(1f, QuickBounce)
        }
        previous = count
    }
    graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/** Petit rebond quand [active] passe à vrai (pas à l'affichage initial) : cœur des favoris. */
fun Modifier.bounceWhenActivated(active: Boolean): Modifier = composed {
    var previous by remember { mutableStateOf(active) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(active) {
        if (active && !previous) {
            scale.snapTo(1.35f)
            scale.animateTo(1f, QuickBounce)
        }
        previous = active
    }
    graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}
