package nl.vlugverkoop

import nl.vlugverkoop.photo.PhotoResult
import nl.vlugverkoop.photo.exifOrientation
import nl.vlugverkoop.photo.processPhoto
import java.awt.Color
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PhotoProcessorTest {

    private fun processed(upload: ByteArray): ByteArray = (processPhoto(upload) as PhotoResult.Ok).jpeg

    private fun assertColor(expected: Color, image: BufferedImage, x: Int, y: Int) {
        val actual = Color(image.getRGB(x, y))
        // JPEG changes colours a little
        assertTrue(
            kotlin.math.abs(expected.red - actual.red) < 40 && kotlin.math.abs(expected.blue - actual.blue) < 40 &&
                kotlin.math.abs(expected.green - actual.green) < 40,
            "expected $expected at $x,$y but was $actual"
        )
    }

    @Test
    fun `the GPS position and all other metadata are gone`() {
        val upload = jpegWithGps(redBlueImage(40, 20), orientation = 1)
        // First be sure that the test picture really has them
        assertTrue(upload.contains("Exif".toByteArray()))
        assertTrue(upload.contains(GPS_MARKER))

        val stored = processed(upload)

        assertFalse(stored.contains("Exif".toByteArray()))
        assertFalse(stored.contains(GPS_MARKER))
        // No APP1 segment at all, where EXIF and XMP live
        assertFalse(stored.contains(byteArrayOf(0xFF.toByte(), 0xE1.toByte())))
    }

    @Test
    fun `a sideways photo is turned upright before the metadata is dropped`() {
        val upload = jpegWithGps(redBlueImage(40, 20), orientation = 6)
        assertEquals(6, exifOrientation(upload))

        val stored = decode(processed(upload))

        // Turned a quarter to the right: the red left half is now on top
        assertEquals(20, stored.width)
        assertEquals(40, stored.height)
        assertColor(Color.RED, stored, 10, 5)
        assertColor(Color.BLUE, stored, 10, 35)
    }

    @Test
    fun `every orientation gives the right shape`() {
        for (orientation in 1..8) {
            val stored = decode(processed(jpegWithGps(redBlueImage(40, 20), orientation)))
            val expected = if (orientation >= 5) 20 to 40 else 40 to 20

            assertEquals(expected, stored.width to stored.height, "orientation $orientation")
        }
    }

    @Test
    fun `a large picture is made smaller`() {
        val stored = decode(processed(encode(redBlueImage(4000, 2000), "jpg")))

        assertEquals(1600, stored.width)
        assertEquals(800, stored.height)
    }

    @Test
    fun `a transparent PNG becomes a JPEG on white`() {
        val transparent = BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB)

        val stored = decode(processed(encode(transparent, "png")))

        assertColor(Color.WHITE, stored, 5, 5)
    }

    @Test
    fun `only JPEG and PNG, judged by the content`() {
        assertEquals(PhotoResult.NotAnImage, processPhoto("<html>not a photo</html>".toByteArray()))
        assertEquals(PhotoResult.NotAnImage, processPhoto(encode(redBlueImage(10, 10), "gif")))
        assertEquals(PhotoResult.NotAnImage, processPhoto(byteArrayOf()))
        // The right first bytes, then nothing useful
        assertEquals(PhotoResult.NotAnImage, processPhoto(byteArrayOf(-1, -40, -1, 1, 2, 3)))
    }

    @Test
    fun `too many pixels are refused from the header`() {
        assertEquals(PhotoResult.TooManyPixels, processPhoto(pngClaiming(20_000, 20_000)))
    }

    @Test
    fun `broken metadata does not stop a photo`() {
        val upload = jpegWithGps(redBlueImage(40, 20), orientation = 6)
        // Let the directory offset point far outside the file
        val tiff = upload.indices.first { upload[it] == 'M'.code.toByte() && upload[it + 1] == 'M'.code.toByte() }
        upload[tiff + 4] = 0x7F

        assertEquals(1, exifOrientation(upload))
    }
}
