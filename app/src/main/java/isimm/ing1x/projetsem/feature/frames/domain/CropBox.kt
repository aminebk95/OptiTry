package isimm.ing1x.projetsem.feature.frames.domain

import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Cadre de recadrage du scanner de lunettes, en pixels de l'image analysée
 * (et non de l'écran) : il reste juste quelle que soit la taille d'affichage.
 */
data class CropBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    fun contains(x: Float, y: Float): Boolean = x in left..right && y in top..bottom

    /** Pixels entiers pour Bitmap.createBitmap, toujours au moins 1 × 1 et dans l'image. */
    fun toPixels(imageWidth: Int, imageHeight: Int): IntArray {
        val l = left.roundToInt().coerceIn(0, imageWidth - 1)
        val t = top.roundToInt().coerceIn(0, imageHeight - 1)
        val r = right.roundToInt().coerceIn(l + 1, imageWidth)
        val b = bottom.roundToInt().coerceIn(t + 1, imageHeight)
        return intArrayOf(l, t, r - l, b - t)
    }
}

/**
 * Ce que le doigt déplace : une des 8 poignées (4 coins + 4 milieux de côté,
 * comme CamScanner) ou le cadre entier. Les booléens disent quels bords
 * suivent le doigt.
 */
enum class BoxHandle(val movesLeft: Boolean, val movesTop: Boolean, val movesRight: Boolean, val movesBottom: Boolean) {
    TOP_LEFT(true, true, false, false),
    TOP(false, true, false, false),
    TOP_RIGHT(false, true, true, false),
    RIGHT(false, false, true, false),
    BOTTOM_RIGHT(false, false, true, true),
    BOTTOM(false, false, false, true),
    BOTTOM_LEFT(true, false, false, true),
    LEFT(true, false, false, false),

    /** Glisser à l'intérieur du cadre : déplacement sans changer la taille. */
    MOVE(true, true, true, true),
}

object CropBoxGeometry {

    /** Position des 8 poignées (MOVE n'en a pas). */
    fun handlePosition(box: CropBox, handle: BoxHandle): Pair<Float, Float>? {
        val cx = (box.left + box.right) / 2
        val cy = (box.top + box.bottom) / 2
        return when (handle) {
            BoxHandle.TOP_LEFT -> box.left to box.top
            BoxHandle.TOP -> cx to box.top
            BoxHandle.TOP_RIGHT -> box.right to box.top
            BoxHandle.RIGHT -> box.right to cy
            BoxHandle.BOTTOM_RIGHT -> box.right to box.bottom
            BoxHandle.BOTTOM -> cx to box.bottom
            BoxHandle.BOTTOM_LEFT -> box.left to box.bottom
            BoxHandle.LEFT -> box.left to cy
            BoxHandle.MOVE -> null
        }
    }

    /**
     * Cible touchée en ([x], [y]) : la poignée la plus proche à moins de
     * [touchRadius], sinon MOVE si le doigt est dans le cadre, sinon null.
     * Les poignées passent avant l'intérieur : sur un petit cadre, elles
     * restent attrapables.
     */
    fun hitTest(box: CropBox, x: Float, y: Float, touchRadius: Float): BoxHandle? {
        val nearest = BoxHandle.entries
            .mapNotNull { h -> handlePosition(box, h)?.let { (hx, hy) -> h to hypot(hx - x, hy - y) } }
            .minByOrNull { it.second }
        return when {
            nearest != null && nearest.second <= touchRadius -> nearest.first
            box.contains(x, y) -> BoxHandle.MOVE
            else -> null
        }
    }

    /**
     * Applique un glissement ([dx], [dy] en pixels d'image) : le cadre reste
     * dans l'image et ne descend pas sous [minSize] de côté (un bord ne peut
     * pas passer de l'autre côté).
     */
    fun drag(
        box: CropBox,
        handle: BoxHandle,
        dx: Float,
        dy: Float,
        imageWidth: Float,
        imageHeight: Float,
        minSize: Float,
    ): CropBox {
        if (handle == BoxHandle.MOVE) {
            val mx = dx.coerceIn(-box.left, imageWidth - box.right)
            val my = dy.coerceIn(-box.top, imageHeight - box.bottom)
            return CropBox(box.left + mx, box.top + my, box.right + mx, box.bottom + my)
        }
        val min = minSize.coerceAtMost(minOf(imageWidth, imageHeight))
        return CropBox(
            left = if (handle.movesLeft) (box.left + dx).coerceIn(0f, box.right - min) else box.left,
            top = if (handle.movesTop) (box.top + dy).coerceIn(0f, box.bottom - min) else box.top,
            right = if (handle.movesRight) (box.right + dx).coerceIn(box.left + min, imageWidth) else box.right,
            bottom = if (handle.movesBottom) (box.bottom + dy).coerceIn(box.top + min, imageHeight) else box.bottom,
        )
    }

    /**
     * Cadre automatique à partir du masque de détourage ([confidence] =
     * confiance 0..1 par pixel, ligne par ligne) : boîte englobante des pixels
     * au-dessus de [threshold], en ignorant les lignes / colonnes qui n'ont
     * que quelques pixels isolés (bruit), plus une marge de [marginRatio].
     * null si le sujet couvre moins de [minCoverage] de l'image : aucune
     * lunette détectée.
     */
    fun autoBox(
        confidence: FloatArray,
        width: Int,
        height: Int,
        threshold: Float = 0.5f,
        minCoverage: Float = 0.005f,
        marginRatio: Float = 0.03f,
    ): CropBox? {
        require(confidence.size == width * height) { "Masque de taille inattendue" }
        val rows = IntArray(height)
        val cols = IntArray(width)
        var total = 0
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                if (confidence[offset + x] > threshold) {
                    rows[y]++
                    cols[x]++
                    total++
                }
            }
        }
        if (total < minCoverage * width * height) return null

        // Une ligne (colonne) ne compte que si elle a assez de pixels du sujet.
        val minPerRow = maxOf(2, (width * 0.002f).roundToInt())
        val minPerCol = maxOf(2, (height * 0.002f).roundToInt())
        val top = rows.indexOfFirst { it >= minPerRow }
        val bottom = rows.indexOfLast { it >= minPerRow }
        val left = cols.indexOfFirst { it >= minPerCol }
        val right = cols.indexOfLast { it >= minPerCol }
        if (top < 0 || left < 0 || bottom <= top || right <= left) return null

        val margin = marginRatio * maxOf(width, height)
        return CropBox(
            left = (left - margin).coerceAtLeast(0f),
            top = (top - margin).coerceAtLeast(0f),
            right = (right + 1 + margin).coerceAtMost(width.toFloat()),
            bottom = (bottom + 1 + margin).coerceAtMost(height.toFloat()),
        )
    }
}
