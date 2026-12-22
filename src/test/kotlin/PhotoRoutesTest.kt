package nl.vlugverkoop

import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.listDirectoryEntries
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Listing 1 belongs to Sanne. */
class PhotoRoutesTest {
    private val directory: Path = Files.createTempDirectory("photo-test")
    private fun files() = directory.listDirectoryEntries().size

    private val photo = encode(redBlueImage(40, 20), "jpg")

    private suspend fun HttpClient.upload(
        bytes: ByteArray,
        listingId: Int = 1,
        type: ContentType = ContentType.Image.JPEG
    ): HttpResponse = post("/listings/$listingId/photos") {
        contentType(type)
        setBody(bytes)
    }

    private suspend fun HttpResponse.photoIds(): List<Int> =
        Json.parseToJsonElement(bodyAsText()).jsonObject["photos"]!!.jsonArray.map { it.jsonPrimitive.int }

    @Test
    fun `the seller adds a photo that others can see, without its GPS position`() = testApplication {
        configureTestApp(photoDirectory = directory.toString())
        val sanne = authorizedClient()

        val response = sanne.upload(jpegWithGps(redBlueImage(40, 20), orientation = 6))

        assertEquals(HttpStatusCode.Created, response.status)
        val id = response.photoIds().single()
        assertEquals(1, files())

        val download = client.get("/photos/$id")
        assertEquals(HttpStatusCode.OK, download.status)
        assertEquals(ContentType.Image.JPEG, download.contentType())
        val bytes = download.bodyAsBytes()
        assertFalse(bytes.contains("Exif".toByteArray()))
        assertFalse(bytes.contains(GPS_MARKER))
        assertEquals(20, decode(bytes).width)

        // The photo ids are part of the listing everywhere
        assertEquals(listOf(id), client.get("/listings/1").photoIds())
    }

    @Test
    fun `only the seller can add or remove photos`() = testApplication {
        configureTestApp(photoDirectory = directory.toString())
        val sanne = authorizedClient()
        val daan = authorizedClient("daan@example.com")
        val id = sanne.upload(photo).photoIds().single()

        assertEquals(HttpStatusCode.Unauthorized, client.upload(photo).status)
        assertEquals(HttpStatusCode.Forbidden, daan.upload(photo).status)
        assertEquals(HttpStatusCode.Forbidden, daan.delete("/listings/1/photos/$id").status)
        assertEquals(HttpStatusCode.NotFound, sanne.upload(photo, listingId = 999).status)
        // A photo of another listing cannot be removed through your own
        assertEquals(HttpStatusCode.NotFound, daan.delete("/listings/2/photos/$id").status)
        assertEquals(1, files())

        assertEquals(HttpStatusCode.NoContent, sanne.delete("/listings/1/photos/$id").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/photos/$id").status)
        assertEquals(0, files())
    }

    @Test
    fun `what is not a picture is refused and leaves nothing behind`() = testApplication {
        configureTestApp(photoDirectory = directory.toString())
        val sanne = authorizedClient()

        // Called a JPEG, but it is text
        val fake = sanne.upload("<script>alert(1)</script>".toByteArray())
        val tooLarge = sanne.upload(ByteArray(10 * 1024 * 1024 + 1) { if (it < 3) photo[it] else 0 })
        val tooManyPixels = sanne.upload(pngClaiming(20_000, 20_000), type = ContentType.Image.PNG)

        assertEquals(HttpStatusCode.UnsupportedMediaType, fake.status)
        assertEquals(HttpStatusCode.PayloadTooLarge, tooLarge.status)
        assertEquals(HttpStatusCode.PayloadTooLarge, tooManyPixels.status)
        assertEquals(emptyList(), client.get("/listings/1").photoIds())
        assertEquals(0, files())
    }

    @Test
    fun `a listing has at most six photos, also when they arrive together`() = testApplication {
        configureTestApp(photoDirectory = directory.toString())
        val sanne = authorizedClient()

        val statuses = coroutineScope {
            (1..10).map { async { sanne.upload(photo).status } }.awaitAll()
        }

        assertEquals(6, statuses.count { it == HttpStatusCode.Created }, statuses.toString())
        assertEquals(4, statuses.count { it == HttpStatusCode.Conflict }, statuses.toString())
        assertEquals(6, client.get("/listings/1").photoIds().size)
        assertEquals(6, files())
        assertTrue("TOO_MANY_PHOTOS" in sanne.upload(photo).bodyAsText())
    }

    @Test
    fun `photos of a reserved listing cannot be changed`() = testApplication {
        configureTestApp(photoDirectory = directory.toString())
        val sanne = authorizedClient()
        val daan = authorizedClient("daan@example.com")
        val id = sanne.upload(photo).photoIds().single()
        daan.post("/listings/1/reservations")
        assertEquals(HttpStatusCode.OK, sanne.postJson("/reservations/1/accept", """{"version":0}""").status)

        assertEquals(HttpStatusCode.Conflict, sanne.upload(photo).status)
        assertEquals(HttpStatusCode.Conflict, sanne.delete("/listings/1/photos/$id").status)
        assertEquals(HttpStatusCode.OK, client.get("/photos/$id").status)
        assertEquals(1, files())
    }

    @Test
    fun `deleting a listing deletes its photo files`() = testApplication {
        configureTestApp(photoDirectory = directory.toString())
        val sanne = authorizedClient()
        val id = sanne.upload(photo).photoIds().single()

        assertEquals(HttpStatusCode.NoContent, sanne.delete("/listings/1").status)

        assertEquals(HttpStatusCode.NotFound, client.get("/photos/$id").status)
        assertEquals(0, files())
    }

    @Test
    fun `a withdrawn listing keeps its photos for those with a history`() = testApplication {
        configureTestApp(photoDirectory = directory.toString())
        val sanne = authorizedClient()
        val daan = authorizedClient("daan@example.com")
        val noor = authorizedClient("noor@example.com")
        val id = sanne.upload(photo).photoIds().single()
        daan.post("/listings/1/reservations")

        assertEquals(HttpStatusCode.NoContent, sanne.delete("/listings/1").status)

        assertEquals(1, files())
        assertEquals(HttpStatusCode.OK, sanne.get("/photos/$id").status)
        assertEquals(HttpStatusCode.OK, daan.get("/photos/$id").status)
        assertEquals(HttpStatusCode.NotFound, noor.get("/photos/$id").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/photos/$id").status)
    }

    @Test
    fun `starting with a reset removes the photo files`() {
        val database = "jdbc:h2:file:" + directory.resolveSibling("${directory.fileName}-db").resolve("db")
        testApplication {
            configureTestApp(databaseUrl = database, photoDirectory = directory.toString())
            authorizedClient().upload(photo)
        }
        assertEquals(1, files())

        testApplication {
            configureTestApp(databaseUrl = database, reset = true, photoDirectory = directory.toString())
            assertEquals(emptyList(), client.get("/listings/1").photoIds())
        }

        assertEquals(0, files())
    }
}
