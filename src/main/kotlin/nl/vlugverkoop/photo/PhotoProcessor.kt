package nl.vlugverkoop.photo

import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.AffineTransform
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.math.max
import kotlin.math.roundToInt

/** The largest upload that is read. */
const val MAX_PHOTO_BYTES = 10 * 1024 * 1024

/** More pixels would need too much memory to decode. A 48 megapixel phone photo still fits. */
private const val MAX_PIXELS = 50_000_000L

/** The longest side of a stored photo: enough for a phone screen. */
private const val MAX_SIDE = 1600

private val JPEG_START = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
private val PNG_START = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

sealed interface PhotoResult {
    /** A new JPEG without any metadata. */
    class Ok(val jpeg: ByteArray) : PhotoResult
    data object NotAnImage : PhotoResult
    data object TooManyPixels : PhotoResult
}

/**
 * Turns an upload into the picture that is stored.
 *
 * The upload is never stored itself. It is decoded to pixels and saved as a new JPEG, so nothing
 * else survives: no GPS position, no camera model, no date, and no hidden extra content.
 * The type is read from the content; the file name and Content-Type are not trusted.
 */
fun processPhoto(upload: ByteArray): PhotoResult {
    val isJpeg = upload.startsWith(JPEG_START)
    if (!isJpeg && !upload.startsWith(PNG_START)) return PhotoResult.NotAnImage

    return try {
        ImageIO.createImageInputStream(ByteArrayInputStream(upload)).use { input ->
            val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull() ?: return PhotoResult.NotAnImage
            try {
                reader.input = input
                // The size is in the header: check it before using memory for the pixels
                val width = reader.getWidth(0)
                val height = reader.getHeight(0)
                if (width.toLong() * height > MAX_PIXELS) return PhotoResult.TooManyPixels

                // Read every second or third pixel of a large photo; it is scaled down anyway
                val parameters = reader.defaultReadParam
                val step = max(1, max(width, height) / (2 * MAX_SIDE))
                parameters.setSourceSubsampling(step, step, 0, 0)

                val orientation = if (isJpeg) exifOrientation(upload) else 1
                PhotoResult.Ok(encodeJpeg(draw(reader.read(0, parameters), orientation)))
            } finally {
                reader.dispose()
            }
        }
    } catch (e: Exception) {
        // A damaged or unusual file (for example CMYK) makes the decoder throw
        PhotoResult.NotAnImage
    }
}

/** Draws the picture upright and at most [MAX_SIDE] large, on white (a JPEG has no transparency). */
private fun draw(source: BufferedImage, orientation: Int): BufferedImage {
    val sideways = orientation >= 5
    val uprightWidth = if (sideways) source.height else source.width
    val uprightHeight = if (sideways) source.width else source.height
    val scale = minOf(1.0, MAX_SIDE.toDouble() / max(uprightWidth, uprightHeight))
    val width = max(1, (uprightWidth * scale).roundToInt())
    val height = max(1, (uprightHeight * scale).roundToInt())

    val target = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
    val graphics = target.createGraphics()
    try {
        graphics.color = Color.WHITE
        graphics.fillRect(0, 0, width, height)
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        val transform = AffineTransform.getScaleInstance(
            width.toDouble() / uprightWidth,
            height.toDouble() / uprightHeight
        )
        transform.concatenate(upright(orientation, source.width.toDouble(), source.height.toDouble()))
        graphics.drawImage(source, transform, null)
    } finally {
        graphics.dispose()
    }
    return target
}

/** How to turn or mirror a picture of [width] by [height] for each EXIF orientation. */
private fun upright(orientation: Int, width: Double, height: Double): AffineTransform = when (orientation) {
    2 -> AffineTransform(-1.0, 0.0, 0.0, 1.0, width, 0.0)
    3 -> AffineTransform(-1.0, 0.0, 0.0, -1.0, width, height)
    4 -> AffineTransform(1.0, 0.0, 0.0, -1.0, 0.0, height)
    5 -> AffineTransform(0.0, 1.0, 1.0, 0.0, 0.0, 0.0)
    6 -> AffineTransform(0.0, 1.0, -1.0, 0.0, height, 0.0)
    7 -> AffineTransform(0.0, -1.0, -1.0, 0.0, height, width)
    8 -> AffineTransform(0.0, -1.0, 1.0, 0.0, 0.0, width)
    else -> AffineTransform()
}

private fun encodeJpeg(image: BufferedImage): ByteArray {
    val output = ByteArrayOutputStream()
    check(ImageIO.write(image, "jpg", output)) { "No JPEG writer" }
    return output.toByteArray()
}

private fun ByteArray.startsWith(start: ByteArray): Boolean =
    size >= start.size && start.indices.all { this[it] == start[it] }
