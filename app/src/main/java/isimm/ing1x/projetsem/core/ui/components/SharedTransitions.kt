package isimm.ing1x.projetsem.core.ui.components

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape

/*
 * Transition partagée « carte du catalogue -> fiche monture » : la photo de la
 * carte s'agrandit jusqu'à l'emplacement héros de la fiche (transformation de
 * conteneur). Les deux écrans marquent la photo avec la même clé
 * (Modifier.sharedFrameImage(frameId)) ; hors d'un NavHost animé (aperçus,
 * écrans sans transition) le modificateur ne fait rien.
 */

@OptIn(ExperimentalSharedTransitionApi::class)
private val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
private val LocalNavAnimatedScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** À placer autour du NavHost : rend possibles les transitions partagées entre ses écrans. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SharedTransitionHost(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    SharedTransitionLayout(modifier) {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) { content() }
    }
}

/** Dans un `composable<Route> { … }` : expose l'animation de l'écran à ses éléments partagés. */
@Composable
fun AnimatedContentScope.SharedScreen(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNavAnimatedScope provides this) { content() }
}

@OptIn(ExperimentalSharedTransitionApi::class)
private val FrameBoundsTransform = BoundsTransform { _, _ -> tween(450, easing = Emphasized) }

/**
 * Photo de monture partagée entre la carte et la fiche. [shape] : découpe
 * appliquée pendant le vol (coins arrondis conservés). [enabled] = false
 * quand la même monture apparaît deux fois à l'écran (une seule doit voler).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedFrameImage(frameId: String, shape: Shape, enabled: Boolean = true): Modifier {
    if (!enabled) return this
    val transitionScope = LocalSharedTransitionScope.current ?: return this
    val animatedScope = LocalNavAnimatedScope.current ?: return this
    return with(transitionScope) {
        this@sharedFrameImage.sharedBounds(
            sharedContentState = rememberSharedContentState("frame-image-$frameId"),
            animatedVisibilityScope = animatedScope,
            boundsTransform = FrameBoundsTransform,
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}
