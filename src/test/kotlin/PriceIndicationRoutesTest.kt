package nl.vlugverkoop

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import nl.vlugverkoop.dto.PriceIndicationResponse
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.pricing.PriceLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Integration tests for the three price indication endpoints, using the seed data
 * of the repositories. PRIJSINDICATIE-UITLEG.md shows how the scooter numbers are calculated.
 */
class PriceIndicationRoutesTest {

    @Test
    fun `scooter price indication gives 200, 400 for an invalid id and 404 for an unknown id`() = testApplication {
        configureTestApp()

        // Scooter 4 (Peugeot Kisbee, 45 km/h) is compared with the other 45 km/h scooters 1 and 6
        val response = client.get("/scooters/4/price-indication")
        assertEquals(HttpStatusCode.OK, response.status)
        val result = Json.decodeFromString<PriceIndicationResponse>(response.bodyAsText())
        assertEquals(4, result.vehicleId)
        assertEquals(1750.0, result.askingPrice)
        assertEquals(2661, result.indicationPrice)
        assertEquals(-34.2, result.differencePercent)
        assertEquals(PriceLabel.GOOD_DEAL, result.label)
        assertEquals(listOf(1, 6), result.comparedWithIds)

        val invalid = client.get("/scooters/abc/price-indication")
        assertEquals(HttpStatusCode.BadRequest, invalid.status)
        assertEquals(
            listOf("id must be a whole number"),
            Json.decodeFromString<ValidationErrorResponse>(invalid.bodyAsText()).errors
        )

        val unknown = client.get("/scooters/99/price-indication")
        assertEquals(HttpStatusCode.NotFound, unknown.status)
        assertEquals(
            listOf("Scooter not found"),
            Json.decodeFromString<ValidationErrorResponse>(unknown.bodyAsText()).errors
        )
    }

    @Test
    fun `car price indication gives 200, 400 for an invalid id and 404 for an unknown id`() = testApplication {
        configureTestApp()

        // Car 1 (Volkswagen Golf, 2018): every other car is at most 5 years older or newer
        val response = client.get("/cars/1/price-indication")
        assertEquals(HttpStatusCode.OK, response.status)
        val result = Json.decodeFromString<PriceIndicationResponse>(response.bodyAsText())
        assertEquals(1, result.vehicleId)
        assertEquals(10933, result.indicationPrice)
        assertEquals(32.6, result.differencePercent)
        assertEquals(PriceLabel.TOO_EXPENSIVE, result.label)
        assertEquals(listOf(2, 3, 4, 5, 6), result.comparedWithIds)

        assertEquals(HttpStatusCode.BadRequest, client.get("/cars/abc/price-indication").status)

        val unknown = client.get("/cars/99/price-indication")
        assertEquals(HttpStatusCode.NotFound, unknown.status)
        assertEquals(
            listOf("Car not found"),
            Json.decodeFromString<ValidationErrorResponse>(unknown.bodyAsText()).errors
        )
    }

    @Test
    fun `motorcycle price indication gives 200, 400 for an invalid id and 404 for an unknown id`() = testApplication {
        configureTestApp()

        // Motorcycle 1 (Yamaha MT-07, A2) has only one other A2 motorcycle: not enough data
        val response = client.get("/motorcycles/1/price-indication")
        assertEquals(HttpStatusCode.OK, response.status)
        val result = Json.decodeFromString<PriceIndicationResponse>(response.bodyAsText())
        assertEquals(PriceLabel.NOT_ENOUGH_DATA, result.label)
        assertNull(result.indicationPrice)
        assertNull(result.differencePercent)
        assertEquals(listOf(4), result.comparedWithIds)

        // Motorcycle 3 (BMW R 1250 GS, A) is compared with the other A motorcycles 5 and 6
        val bmw = Json.decodeFromString<PriceIndicationResponse>(
            client.get("/motorcycles/3/price-indication").bodyAsText()
        )
        assertEquals(10309, bmw.indicationPrice)
        assertEquals(PriceLabel.TOO_EXPENSIVE, bmw.label)
        assertEquals(listOf(5, 6), bmw.comparedWithIds)

        assertEquals(HttpStatusCode.BadRequest, client.get("/motorcycles/abc/price-indication").status)

        val unknown = client.get("/motorcycles/99/price-indication")
        assertEquals(HttpStatusCode.NotFound, unknown.status)
        assertEquals(
            listOf("Motorcycle not found"),
            Json.decodeFromString<ValidationErrorResponse>(unknown.bodyAsText()).errors
        )
    }
}
