package dev.leeeet.wallpapermoe.service

import android.app.WallpaperColors
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import com.materialkolor.quantize.QuantizerCelebi
import dev.leeeet.wallpapermoe.model.Appearance
import java.io.File
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class Frame(val bitmap: Bitmap, val swatch: Bitmap)

suspend fun decodeFrame(file: File, width: Int, height: Int, extra: Float, rtl: Boolean): Frame = withContext(Dispatchers.Default) {
    val source = ImageDecoder.createSource(file)
    val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.cover(info.size.width, info.size.height, width, height, extra, rtl)
        decoder.allocator = ImageDecoder.ALLOCATOR_HARDWARE
    }
    val scale = min(1.0, sqrt(EXTRACTION_AREA.toDouble() / (width.toLong() * height)))
    val swatch = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.cover(info.size.width, info.size.height, max(1, (width * scale).toInt()), max(1, (height * scale).toInt()))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
    Frame(bitmap, swatch)
}

private fun ImageDecoder.cover(sourceWidth: Int, sourceHeight: Int, width: Int, height: Int, extra: Float = 0f, rtl: Boolean = false) {
    val centeredWidth = width * (1f + 2f * extra)
    val scale = min(1f, max(centeredWidth / sourceWidth, height.toFloat() / sourceHeight))
    val scaledWidth = max(1, ceil(sourceWidth * scale).toInt())
    val scaledHeight = max(1, ceil(sourceHeight * scale).toInt())
    setTargetSize(scaledWidth, scaledHeight)
    val centered = centerCrop(scaledWidth, scaledHeight, centeredWidth.roundToInt(), height)
    val hidden = (centered.width() * extra / (1f + 2f * extra)).roundToInt()
    crop = if (rtl) {
        Rect(centered.left, centered.top, centered.right - hidden, centered.bottom)
    } else {
        Rect(centered.left + hidden, centered.top, centered.right, centered.bottom)
    }
}

fun centerCrop(sourceWidth: Int, sourceHeight: Int, width: Int, height: Int): Rect {
    val wide = sourceWidth.toLong() * height > width.toLong() * sourceHeight
    return if (wide) {
        val cropWidth = (sourceHeight.toLong() * width / height).toInt().coerceIn(1, sourceWidth)
        val left = (sourceWidth - cropWidth) / 2
        Rect(left, 0, left + cropWidth, sourceHeight)
    } else {
        val cropHeight = (sourceWidth.toLong() * height / width).toInt().coerceIn(1, sourceHeight)
        val top = (sourceHeight - cropHeight) / 2
        Rect(0, top, sourceWidth, top + cropHeight)
    }
}

fun Appearance.colorFilter(): ColorMatrixColorFilter? {
    if (brightness == 1f && contrast == 1f) return null
    val scale = brightness * contrast
    val offset = brightness * 127.5f * (1f - contrast)
    return ColorMatrixColorFilter(
        ColorMatrix(
            floatArrayOf(
                scale, 0f, 0f, 0f, offset,
                0f, scale, 0f, 0f, offset,
                0f, 0f, scale, 0f, offset,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
}

fun Appearance.renderEffect(width: Int): RenderEffect? {
    val colors = colorFilter()?.let(RenderEffect::createColorFilterEffect)
    val radius = blur * width * BLUR_FRACTION
    return when {
        radius < 0.5f -> colors
        colors == null -> RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
        else -> RenderEffect.createBlurEffect(radius, radius, colors, Shader.TileMode.CLAMP)
    }
}

fun Appearance.mix(other: Appearance, fraction: Float) = Appearance(
    brightness + (other.brightness - brightness) * fraction,
    contrast + (other.contrast - contrast) * fraction,
    blur + (other.blur - blur) * fraction,
)

suspend fun Frame.colors(appearance: Appearance): WallpaperColors = withContext(Dispatchers.Default) {
    val filter = appearance.colorFilter()
    val sample = if (filter == null) {
        swatch
    } else {
        createBitmap(swatch.width, swatch.height).also {
            Canvas(it).drawBitmap(swatch, 0f, 0f, Paint().apply { colorFilter = filter })
        }
    }
    val pixels = IntArray(sample.width * sample.height)
    sample.getPixels(pixels, 0, sample.width, 0, 0, sample.width, sample.height)
    val populations = QuantizerCelebi.quantize(pixels, MAX_COLORS)
    val hints = WallpaperColors.fromBitmap(sample).colorHints
    if (sample !== swatch) sample.recycle()
    val seeds = seedColors(populations).ifEmpty { listOf(populations.maxBy { it.value }.key) }
    WallpaperColors(
        Color.valueOf(seeds[0]),
        seeds.getOrNull(1)?.let(Color::valueOf),
        seeds.getOrNull(2)?.let(Color::valueOf),
        hints,
    )
}

private const val EXTRACTION_AREA = 112 * 112
private const val MAX_COLORS = 128
private const val BLUR_FRACTION = 0.03f
