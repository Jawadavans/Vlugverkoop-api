package nl.vlugverkoop.photo

/*
 * A phone camera often stores a picture sideways and writes in the EXIF data how to turn it.
 * The metadata is thrown away, so the turning must be done first. This reads only that number.
 */

private const val ORIENTATION_TAG = 0x0112
private const val MARKER = 0xFF
private const val APP1 = 0xE1
private const val START_OF_SCAN = 0xDA

/** @return 1 to 8 as defined by EXIF; 1 (nothing to do) when there is none or it is broken. */
fun exifOrientation(jpeg: ByteArray): Int {
    var position = 2 // after the start marker FF D8
    while (position + 4 <= jpeg.size && jpeg.byteAt(position) == MARKER) {
        val marker = jpeg.byteAt(position + 1)
        if (marker == START_OF_SCAN) break
        val length = jpeg.number(position + 2, 2, bigEndian = true)
        val content = position + 4
        if (marker == APP1 && jpeg.startsWithAt(content, "Exif\u0000\u0000")) {
            return orientationInTiff(jpeg, content + 6)
        }
        position += 2 + length
    }
    return 1
}

/** EXIF is a small TIFF file: a header, then a list of 12-byte entries. */
private fun orientationInTiff(bytes: ByteArray, start: Int): Int {
    if (start + 8 > bytes.size) return 1
    val bigEndian = bytes.startsWithAt(start, "MM")
    val entries = start + bytes.number(start + 4, 4, bigEndian)
    if (entries < start || entries + 2 > bytes.size) return 1

    repeat(bytes.number(entries, 2, bigEndian)) { index ->
        val entry = entries + 2 + index * 12
        if (entry + 12 > bytes.size) return 1
        if (bytes.number(entry, 2, bigEndian) == ORIENTATION_TAG) {
            return bytes.number(entry + 8, 2, bigEndian).takeIf { it in 1..8 } ?: 1
        }
    }
    return 1
}

private fun ByteArray.byteAt(position: Int): Int = this[position].toInt() and 0xFF

private fun ByteArray.number(position: Int, length: Int, bigEndian: Boolean): Int {
    var result = 0
    repeat(length) { index ->
        val next = if (bigEndian) position + index else position + length - 1 - index
        result = (result shl 8) or byteAt(next)
    }
    return result
}

private fun ByteArray.startsWithAt(position: Int, text: String): Boolean =
    position >= 0 && position + text.length <= size && text.indices.all { byteAt(position + it) == text[it].code }
