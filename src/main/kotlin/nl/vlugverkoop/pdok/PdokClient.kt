package nl.vlugverkoop.pdok

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import nl.vlugverkoop.model.DistrictDetails
import java.io.Closeable
import java.io.IOException
import java.nio.channels.UnresolvedAddressException

private const val TIMEOUT_MILLIS = 3_000L

/**
 * PDOK always answers with the nearest address, also for a spot at sea or abroad.
 * An address further away than this does not count.
 */
private const val MAX_DISTANCE_METERS = 2_000.0

/** For example "POINT(4.77 51.58)": PDOK writes the longitude first. */
private val POINT = Regex("""POINT\(([0-9.]+) ([0-9.]+)\)""")

/**
 * Asks the PDOK Locatieserver (https://www.pdok.nl) in which district a spot is.
 * The service is free and needs no key. PDOK asks to send a Referer header.
 *
 * Every function returns null when PDOK has no answer or cannot be reached, so the seller
 * can always pick a place by hand instead.
 */
class PdokClient(
    private val httpClient: HttpClient,
    private val baseUrl: String,
    private val referer: String
) : Closeable {

    /** The code of the district at this spot, for example "WK075800". */
    suspend fun findDistrictCode(latitude: Double, longitude: Double): String? {
        val address = firstResult(
            "reverse",
            "lat" to latitude.toString(),
            "lon" to longitude.toString(),
            "type" to "adres",
            "fl" to "wijkcode,afstand"
        ) ?: return null

        val distance = address.text("afstand")?.toDoubleOrNull() ?: return null
        if (distance > MAX_DISTANCE_METERS) {
            return null
        }
        return address.text("wijkcode")
    }

    /** The name, municipality and centre of the district with this [code]. */
    suspend fun findDistrict(code: String): DistrictDetails? {
        val district = firstResult(
            "free",
            "q" to "*",
            "fq" to "type:wijk",
            "fq" to "wijkcode:$code",
            "fl" to "wijknaam,gemeentenaam,centroide_ll"
        ) ?: return null

        val name = district.text("wijknaam") ?: return null
        val city = district.text("gemeentenaam") ?: return null
        val point = district.text("centroide_ll")?.let { POINT.matchEntire(it) } ?: return null
        val (longitude, latitude) = point.destructured
        return DistrictDetails(code, name, city, latitude.toDouble(), longitude.toDouble())
    }

    /** Sends one request and returns the first result, or null when anything goes wrong. */
    private suspend fun firstResult(path: String, vararg parameters: Pair<String, String>): JsonObject? {
        val body = try {
            val response = httpClient.get("$baseUrl/$path") {
                header(HttpHeaders.Referrer, referer)
                parameters.forEach { (name, value) -> parameter(name, value) }
                parameter("rows", 1)
            }
            if (!response.status.isSuccess()) return null
            response.bodyAsText()
        } catch (e: IOException) {
            // No internet, a refused connection or a timeout
            return null
        } catch (e: UnresolvedAddressException) {
            return null
        }

        // Expected: {"response":{"docs":[{...}]}}. Anything else, such as an error page, is no answer.
        val json = try {
            Json.parseToJsonElement(body)
        } catch (e: IllegalArgumentException) {
            return null
        }
        val docs = (json as? JsonObject)?.get("response").field("docs")
        return (docs as? JsonArray)?.firstOrNull() as? JsonObject
    }

    private fun JsonElement?.field(name: String): JsonElement? = (this as? JsonObject)?.get(name)

    private fun JsonObject.text(field: String): String? = (this[field] as? JsonPrimitive)?.content

    override fun close() = httpClient.close()

    companion object {
        /** A client that really talks to PDOK and gives up after a few seconds. */
        fun create(baseUrl: String, referer: String): PdokClient = PdokClient(
            HttpClient(CIO) {
                install(HttpTimeout) {
                    requestTimeoutMillis = TIMEOUT_MILLIS
                }
            },
            baseUrl,
            referer
        )
    }
}
