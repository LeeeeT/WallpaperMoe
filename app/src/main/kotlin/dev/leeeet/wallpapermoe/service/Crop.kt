package dev.leeeet.wallpapermoe.service

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class Area(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

data class Crop(val scaledWidth: Int, val scaledHeight: Int, val area: Area)

fun coverCrop(sourceWidth: Int, sourceHeight: Int, width: Int, height: Int, extra: Float = 0f, rtl: Boolean = false): Crop {
    val centeredWidth = width * (1f + 2f * extra)
    val scale = min(1f, max(centeredWidth / sourceWidth, height.toFloat() / sourceHeight))
    val scaledWidth = max(1, ceil(sourceWidth * scale).toInt())
    val scaledHeight = max(1, ceil(sourceHeight * scale).toInt())
    val centered = centerCrop(scaledWidth, scaledHeight, centeredWidth.roundToInt(), height)
    val hidden = (centered.width * extra / (1f + 2f * extra)).roundToInt()
    val area = if (rtl) centered.copy(right = centered.right - hidden) else centered.copy(left = centered.left + hidden)
    return Crop(scaledWidth, scaledHeight, area)
}

fun centerCrop(sourceWidth: Int, sourceHeight: Int, width: Int, height: Int): Area {
    val wide = sourceWidth.toLong() * height > width.toLong() * sourceHeight
    return if (wide) {
        val cropWidth = (sourceHeight.toLong() * width / height).toInt().coerceIn(1, sourceWidth)
        val left = (sourceWidth - cropWidth) / 2
        Area(left, 0, left + cropWidth, sourceHeight)
    } else {
        val cropHeight = (sourceWidth.toLong() * height / width).toInt().coerceIn(1, sourceHeight)
        val top = (sourceHeight - cropHeight) / 2
        Area(0, top, sourceWidth, top + cropHeight)
    }
}
