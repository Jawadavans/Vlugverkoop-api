package nl.vlugverkoop.app.ui.photo

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.toBitmap
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_SIDE = 1600
private const val JPEG_QUALITY = 85

/**
 * Reads a picture from the camera or the gallery and makes it a JPEG that stands upright and is
 * at most 1600 pixels wide or high. So a HEIC or WebP photo is fine too, and little is sent.
 *
 * Coil does the reading: it already knows how a camera notes which side is up.
 *
 * @return null when the file is not a picture.
 */
suspend fun preparePhoto(context: Context, uri: Uri): ByteArray? {
    val request = ImageRequest.Builder(context)
        .data(uri)
        .size(MAX_SIDE)
        // Never make a small picture bigger
        .precision(Precision.INEXACT)
        // A hardware bitmap cannot be compressed
        .allowHardware(false)
        // The camera writes every picture to the same file
        .memoryCachePolicy(CachePolicy.DISABLED)
        .build()
    val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult ?: return null
    return withContext(Dispatchers.Default) {
        val bytes = ByteArrayOutputStream()
        result.image.toBitmap().compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, bytes)
        bytes.toByteArray()
    }
}
