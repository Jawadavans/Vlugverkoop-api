package nl.vlugverkoop

import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.zip.CRC32
import javax.imageio.ImageIO

/** A picture with a red left half and a blue right half, so turning it can be seen. */
fun redBlueImage(width: Int, height: Int): BufferedImage {
    val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
    val graphics = image.createGraphics()
    graphics.color = Color.RED
    graphics.fillRect(0, 0, width / 2, height)
    graphics.color = Color.BLUE
    graphics.fillRect(width / 2, 0, width - width / 2, height)
    graphics.dispose()
    return image
}

fun encode(image: BufferedImage, format: String): ByteArray =
    ByteArrayOutputStream().also { check(ImageIO.write(image, format, it)) }.toByteArray()

fun decode(bytes: ByteArray): BufferedImage = ImageIO.read(ByteArrayInputStream(bytes))

/** The GPS latitude written into [jpegWithGps], as it appears in the file. */
val GPS_MARKER: ByteArray = ByteBuffer.allocate(8).putInt(51_590_134).putInt(1_000_000).array()

/**
 * A JPEG as a phone makes it: with an EXIF block that holds the GPS position and says how the
 * picture must be turned.
 */
fun jpegWithGps(image: BufferedImage, orientation: Int): ByteArray {
    // A small big-endian TIFF file. Offsets count from its first byte.
    val gpsDirectory = 38 // header 8 + directory with two entries 30
    val latitude = gpsDirectory + 30 // the GPS directory also has two entries
    val tiff = ByteBuffer.allocate(latitude + 24)
    tiff.put("MM".toByteArray()).putShort(42).putInt(8)
    tiff.putShort(2)
    tiff.putShort(0x0112).putShort(3).putInt(1).putShort(orientation.toShort()).putShort(0)
    tiff.putShort(0x8825.toShort()).putShort(4).putInt(1).putInt(gpsDirectory)
    tiff.putInt(0)
    tiff.putShort(2)
    tiff.putShort(1).putShort(2).putInt(2).put("N\u0000\u0000\u0000".toByteArray())
    tiff.putShort(2).putShort(5).putInt(3).putInt(latitude)
    tiff.putInt(0)
    tiff.put(GPS_MARKER).putInt(0).putInt(1).putInt(0).putInt(1)

    val exif = "Exif\u0000\u0000".toByteArray() + tiff.array()
    val segment = byteArrayOf(0xFF.toByte(), 0xE1.toByte()) +
        ByteBuffer.allocate(2).putShort((exif.size + 2).toShort()).array() + exif
    val jpeg = encode(image, "jpg")
    // Right after the start marker of the JPEG
    return jpeg.copyOfRange(0, 2) + segment + jpeg.copyOfRange(2, jpeg.size)
}

/** A tiny PNG whose header claims to be [width] by [height]. */
fun pngClaiming(width: Int, height: Int): ByteArray {
    val png = encode(BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png")
    // Signature 8, chunk length 4, "IHDR" 4, then width and height, and after 13 bytes of data the checksum
    ByteBuffer.wrap(png).putInt(16, width).putInt(20, height)
    val checksum = CRC32().apply { update(png, 12, 17) }.value
    ByteBuffer.wrap(png).putInt(29, checksum.toInt())
    return png
}

fun ByteArray.contains(part: ByteArray): Boolean =
    (0..size - part.size).any { start -> part.indices.all { this[start + it] == part[it] } }
