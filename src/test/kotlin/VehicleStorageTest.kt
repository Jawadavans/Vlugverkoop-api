package nl.vlugverkoop

import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import nl.vlugverkoop.dto.CarResponse
import nl.vlugverkoop.dto.ScooterResponse
import nl.vlugverkoop.dto.ValidationErrorResponse
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val CAR_JSON =
    """{"brand":"Audi","model":"A3","year":2019,"price":17500.0,"mileage":60000,"doors":5}"""
private const val SCOOTER_JSON =
    """{"brand":"Peugeot","model":"Kisbee","year":2022,"price":1750.0,"mileage":2500,"maxSpeedKmh":25}"""
private const val MOTORCYCLE_JSON =
    """{"brand":"Triumph","model":"Trident","year":2022,"price":7250.0,"mileage":3000,
        "engineCc":660,"powerKw":35,"style":"NAKED","licenseCategory":"A2"}"""

private suspend fun HttpClient.postJson(path: String, json: String): HttpResponse = post(path) {
    contentType(ContentType.Application.Json)
    setBody(json)
}

private suspend fun HttpClient.putJson(path: String, json: String): HttpResponse = put(path) {
    contentType(ContentType.Application.Json)
    setBody(json)
}

/** What the database adds on top of the old in-memory lists. */
class VehicleStorageTest {

    @Test
    fun `vehicles survive a restart, and a reset brings the demo data back`() {
        val folder = Files.createTempDirectory("vlugverkoop-test").toFile()
        // Without DB_CLOSE_DELAY the file is really closed between the two applications
        val url = "jdbc:h2:file:${folder.absolutePath}/vlugverkoop"
        try {
            testApplication {
                configureTestApp(url)
                assertEquals(HttpStatusCode.Created, client.postJson("/cars", CAR_JSON).status)
                assertEquals(HttpStatusCode.NoContent, client.delete("/cars/1").status)
            }

            testApplication {
                configureTestApp(url)
                val added = Json.decodeFromString<CarResponse>(client.get("/cars/7").bodyAsText())
                assertEquals("Audi", added.brand)
                assertEquals(HttpStatusCode.NotFound, client.get("/cars/1").status, "stays deleted")
            }

            testApplication {
                configureTestApp(url, reset = true)
                assertEquals(HttpStatusCode.OK, client.get("/cars/1").status)
                assertEquals(HttpStatusCode.NotFound, client.get("/cars/7").status)
            }
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun `a vehicle that belongs to a listing cannot be changed or deleted through the old routes`() =
        testApplication {
            configureTestApp()

            val bodies = mapOf("/cars/3" to CAR_JSON, "/scooters/3" to SCOOTER_JSON, "/motorcycles/3" to MOTORCYCLE_JSON)
            for ((path, json) in bodies) {
                val before = client.get(path).bodyAsText()

                val changed = client.putJson(path, json)
                assertEquals(HttpStatusCode.Conflict, changed.status, path)
                assertEquals(
                    listOf("this vehicle belongs to a listing and can only be changed through /listings"),
                    Json.decodeFromString<ValidationErrorResponse>(changed.bodyAsText()).errors
                )
                assertEquals(HttpStatusCode.Conflict, client.delete(path).status, path)

                assertEquals(before, client.get(path).bodyAsText(), "nothing changed")
            }
        }

    @Test
    fun `every vehicle type numbers its own vehicles, and a number is never used twice`() = testApplication {
        configureTestApp()

        val firstScooter = client.postJson("/scooters", SCOOTER_JSON)
        assertEquals(7, Json.decodeFromString<ScooterResponse>(firstScooter.bodyAsText()).id)
        assertEquals(HttpStatusCode.NoContent, client.delete("/scooters/7").status)

        val secondScooter = client.postJson("/scooters", SCOOTER_JSON)
        assertEquals(8, Json.decodeFromString<ScooterResponse>(secondScooter.bodyAsText()).id)
    }

    @Test
    fun `a brand that does not fit in the database gives 400, not a server error`() = testApplication {
        configureTestApp()

        val longBrand = "x".repeat(51)
        val bodies = mapOf("/cars" to CAR_JSON, "/scooters" to SCOOTER_JSON, "/motorcycles" to MOTORCYCLE_JSON)
        for ((path, json) in bodies) {
            val response = client.postJson(path, json.replace(Regex("\"brand\":\"\\w+\""), "\"brand\":\"$longBrand\""))
            assertEquals(HttpStatusCode.BadRequest, response.status, path)
            assertTrue("at most 50 characters" in response.bodyAsText(), path)
        }
    }
}
