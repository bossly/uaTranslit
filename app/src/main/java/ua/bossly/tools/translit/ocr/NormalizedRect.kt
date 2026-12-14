package ua.bossly.tools.translit.ocr

import kotlin.math.roundToInt

/**
 * Normalized rectangle in [0f, 1f] image coordinates.
 */
data class NormalizedRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    fun isFullImage(): Boolean =
        left <= 0.001f && top <= 0.001f && right >= 0.999f && bottom >= 0.999f
}

/**
 * Pixel-space crop bounds for [android.graphics.Bitmap.createBitmap].
 */
data class CropBounds(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
)

/**
 * Converts a [NormalizedRect] into safe pixel-space [CropBounds] within [imageWidth] x [imageHeight].
 */
fun computeCropBounds(
    imageWidth: Int,
    imageHeight: Int,
    rect: NormalizedRect
): CropBounds {
    val safeLeft = rect.left.coerceIn(0f, 1f)
    val safeTop = rect.top.coerceIn(0f, 1f)
    val safeRight = rect.right.coerceIn(safeLeft, 1f)
    val safeBottom = rect.bottom.coerceIn(safeTop, 1f)

    val x = (safeLeft * imageWidth).roundToInt().coerceIn(0, (imageWidth - 1).coerceAtLeast(0))
    val y = (safeTop * imageHeight).roundToInt().coerceIn(0, (imageHeight - 1).coerceAtLeast(0))
    val rightPx = (safeRight * imageWidth).roundToInt().coerceIn(x + 1, imageWidth)
    val bottomPx = (safeBottom * imageHeight).roundToInt().coerceIn(y + 1, imageHeight)

    return CropBounds(
        x = x,
        y = y,
        width = (rightPx - x).coerceAtLeast(1),
        height = (bottomPx - y).coerceAtLeast(1)
    )
}
