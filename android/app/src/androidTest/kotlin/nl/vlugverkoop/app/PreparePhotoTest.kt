package nl.vlugverkoop.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.runBlocking
import nl.vlugverkoop.app.ui.photo.preparePhoto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on the phone, because reading pictures is something only Android can do. */
@RunWith(AndroidJUnit4::class)
class PreparePhotoTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun jpeg(name: String, width: Int, height: Int, orientation: Int? = null): File {
        val file = File(context.cacheDir, name)
        file.outputStream().use {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it)
        }
        if (orientation != null) {
            ExifInterface(file.path).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
                saveAttributes()
            }
        }
        return file
    }

    private fun sizeAfterPreparing(file: File): Pair<Int, Int> = runBlocking {
        val bytes = checkNotNull(preparePhoto(context, Uri.fromFile(file)))
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        bitmap.width to bitmap.height
    }

    @Test
    fun aPhotoTakenSidewaysComesOutUpright() {
        // Orientation 6: the phone was held upright, the sensor lies on its side
        assertEquals(20 to 40, sizeAfterPreparing(jpeg("sideways.jpg", 40, 20, orientation = 6)))
    }

    @Test
    fun aLargePhotoIsMadeSmallerAndASmallOneIsNotMadeBigger() {
        assertEquals(1600 to 800, sizeAfterPreparing(jpeg("large.jpg", 3200, 1600)))
        assertEquals(40 to 20, sizeAfterPreparing(jpeg("small.jpg", 40, 20)))
    }

    @Test
    fun somethingThatIsNotAPictureGivesNothing() = runBlocking {
        val file = File(context.cacheDir, "text.jpg").apply { writeText("not a picture") }

        assertNull(preparePhoto(context, Uri.fromFile(file)))
    }
}
