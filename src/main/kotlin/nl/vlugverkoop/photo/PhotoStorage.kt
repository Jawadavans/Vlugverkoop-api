package nl.vlugverkoop.photo

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes

private val PHOTO_NAME = Regex("""photo-[0-9a-f-]{36}\.jpg""")

/**
 * The photo files. The database keeps the name of each file; see PhotoRepository.
 *
 * File work is done here, outside database transactions, so no row stays locked during it.
 */
class PhotoStorage(private val directory: Path) {

    init {
        Files.createDirectories(directory)
    }

    /** Stores the bytes under a new random name, never a name chosen by a user. */
    suspend fun save(jpeg: ByteArray): String = withContext(Dispatchers.IO) {
        val fileName = "photo-${UUID.randomUUID()}.jpg"
        directory.resolve(fileName).writeBytes(jpeg)
        fileName
    }

    /** @return null when the file is gone. */
    suspend fun read(fileName: String): ByteArray? = withContext(Dispatchers.IO) {
        directory.resolve(fileName).takeIf { it.exists() }?.readBytes()
    }

    suspend fun delete(fileNames: List<String>): Unit = withContext(Dispatchers.IO) {
        fileNames.forEach { directory.resolve(it).deleteIfExists() }
    }

    /** For a database reset. Only touches files with the names this class makes. */
    fun clear() {
        directory.listDirectoryEntries().filter { PHOTO_NAME.matches(it.name) }.forEach { it.deleteIfExists() }
    }
}
