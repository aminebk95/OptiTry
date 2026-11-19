package isimm.ing1x.projetsem.feature.faceshape.domain

import kotlin.math.max
import kotlin.math.roundToInt

/** Rectangle en pixels (bornes droite / bas exclues). */
data class PixelBox(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/** Placement de l'image redimensionnée dans le carré du modèle. */
data class Letterbox(val scaledWidth: Int, val scaledHeight: Int, val offsetX: Int, val offsetY: Int)

/**
 * Géométrie du prétraitement, IDENTIQUE à l'entraînement du modèle :
 * 1. boîte du visage élargie (+25 % de la largeur à gauche et à droite,
 *    +45 % de la hauteur en haut, +25 % en bas), limitée aux bords ;
 * 2. letterbox : côté le plus long ramené à [size], ratio conservé, image
 *    centrée sur fond noir. Ne jamais étirer : cela changerait la forme du
 *    visage, donc la prédiction.
 */
object FaceCropGeometry {
    const val MODEL_SIZE = 224

    private const val SIDE_MARGIN = 0.25f
    private const val TOP_MARGIN = 0.45f
    private const val BOTTOM_MARGIN = 0.25f

    fun expand(left: Float, top: Float, right: Float, bottom: Float, imageWidth: Int, imageHeight: Int): PixelBox {
        val w = right - left
        val h = bottom - top
        return PixelBox(
            left = (left - SIDE_MARGIN * w).roundToInt().coerceIn(0, imageWidth),
            top = (top - TOP_MARGIN * h).roundToInt().coerceIn(0, imageHeight),
            right = (right + SIDE_MARGIN * w).roundToInt().coerceIn(0, imageWidth),
            bottom = (bottom + BOTTOM_MARGIN * h).roundToInt().coerceIn(0, imageHeight),
        )
    }

    fun letterbox(width: Int, height: Int, size: Int = MODEL_SIZE): Letterbox {
        require(width > 0 && height > 0) { "Image vide" }
        val scale = size.toFloat() / max(width, height)
        val w = (width * scale).roundToInt().coerceIn(1, size)
        val h = (height * scale).roundToInt().coerceIn(1, size)
        // Division entière, comme (size - w) // 2 en Python.
        return Letterbox(w, h, (size - w) / 2, (size - h) / 2)
    }
}

/** Problème de cadrage qui empêche l'analyse. */
enum class FaceIssue(val message: String) {
    NO_FACE("Aucun visage détecté. Placez votre visage dans l'ovale, face à la caméra."),
    MULTIPLE_FACES("Plusieurs visages détectés. Une seule personne doit être dans le cadre."),
    TOO_SMALL("Visage trop petit : rapprochez-vous de la caméra."),
    CUT_OFF("Visage coupé : centrez votre visage entier dans l'ovale."),
}

/** Boîte d'un visage détecté (coordonnées de l'image, peuvent déborder). */
data class FaceBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val area: Float get() = width * height
}

/**
 * Choix du visage à analyser : le plus grand, à condition qu'il soit seul
 * (un autre visage de taille comparable = ambigu), assez grand et entier.
 */
object FaceSelection {
    /** Un 2e visage d'au moins 40 % de la surface du 1er rend la photo ambiguë. */
    private const val SECOND_FACE_RATIO = 0.4f
    /** Largeur minimale du visage, en part du plus petit côté de l'image. */
    private const val MIN_FACE_RATIO = 0.15f
    /** Débordement toléré hors de l'image avant de considérer le visage coupé. */
    private const val CUT_TOLERANCE = 0.02f

    sealed interface Outcome {
        data class Ok(val face: FaceBox) : Outcome
        data class Rejected(val issue: FaceIssue) : Outcome
    }

    fun select(faces: List<FaceBox>, imageWidth: Int, imageHeight: Int): Outcome {
        val sorted = faces.sortedByDescending { it.area }
        val main = sorted.firstOrNull() ?: return Outcome.Rejected(FaceIssue.NO_FACE)
        if (sorted.size > 1 && sorted[1].area >= SECOND_FACE_RATIO * main.area) {
            return Outcome.Rejected(FaceIssue.MULTIPLE_FACES)
        }
        if (main.width < MIN_FACE_RATIO * minOf(imageWidth, imageHeight)) {
            return Outcome.Rejected(FaceIssue.TOO_SMALL)
        }
        val tolX = CUT_TOLERANCE * imageWidth
        val tolY = CUT_TOLERANCE * imageHeight
        if (main.left < -tolX || main.top < -tolY || main.right > imageWidth + tolX || main.bottom > imageHeight + tolY) {
            return Outcome.Rejected(FaceIssue.CUT_OFF)
        }
        return Outcome.Ok(main)
    }
}
