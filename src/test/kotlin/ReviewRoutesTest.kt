package nl.vlugverkoop

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import nl.vlugverkoop.dto.ErrorCode
import nl.vlugverkoop.dto.SellerReviewsResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

private const val GOOD = """{"rating":5,"text":"Netjes geregeld"}"""

/** Demo listings 1, 4 and 7 belong to Sanne. */
class ReviewRoutesTest {

    /** Daan asks for the listing, Sanne accepts and completes. @return the reservation id. */
    private suspend fun completed(people: People, listingId: Int = 1): Int {
        val id = people.daan.reserve(listingId).id
        people.sanne.act("accept", id, 0)
        people.sanne.act("complete", id, 1)
        return id
    }

    private suspend fun HttpClient.reviewsOf(userId: Int): SellerReviewsResponse =
        Json.decodeFromString(get("/users/$userId/reviews").bodyAsText())

    @Test
    fun `the buyer reviews the seller once and everyone can read it`() = testApplication {
        configureTestApp()
        val people = people()
        val id = completed(people)

        assertEquals(HttpStatusCode.NotFound, people.daan.get("/reservations/$id/review").status)
        assertEquals(HttpStatusCode.Created, people.daan.postJson("/reservations/$id/review", GOOD).status)

        val again = people.daan.postJson("/reservations/$id/review", GOOD)
        assertEquals(HttpStatusCode.Conflict, again.status)
        assertEquals(ErrorCode.ALREADY_REVIEWED, again.code())

        assertEquals(HttpStatusCode.OK, people.sanne.get("/reservations/$id/review").status)
        assertEquals(HttpStatusCode.NotFound, people.noor.get("/reservations/$id/review").status)

        val body = client.get("/users/$SANNE/reviews").bodyAsText()
        assertFalse("@example.com" in body)
        val reviews = client.reviewsOf(SANNE)
        assertEquals(1, reviews.count)
        assertEquals(5.0, reviews.average)
        assertEquals("Daan", reviews.reviews.single().buyerName)
    }

    @Test
    fun `the average is over all sales of the seller`() = testApplication {
        configureTestApp()
        val people = people()
        people.daan.postJson("/reservations/${completed(people, 1)}/review", GOOD)
        people.daan.postJson("/reservations/${completed(people, 4)}/review", """{"rating":2,"text":"Te laat"}""")

        assertEquals(3.5, client.reviewsOf(SANNE).average)
        assertNull(client.reviewsOf(NOOR).average)
        assertEquals(HttpStatusCode.NotFound, client.get("/users/999/reviews").status)
    }

    @Test
    fun `only the buyer, and only after completing`() = testApplication {
        configureTestApp()
        val people = people()
        val id = people.daan.reserve(1).id

        val early = people.daan.postJson("/reservations/$id/review", GOOD)
        assertEquals(HttpStatusCode.Conflict, early.status)
        assertEquals(ErrorCode.INVALID_STATE, early.code())

        people.sanne.act("accept", id, 0)
        assertEquals(HttpStatusCode.Conflict, people.daan.postJson("/reservations/$id/review", GOOD).status)

        people.sanne.act("complete", id, 1)
        assertEquals(HttpStatusCode.Forbidden, people.sanne.postJson("/reservations/$id/review", GOOD).status)
        assertEquals(HttpStatusCode.NotFound, people.noor.postJson("/reservations/$id/review", GOOD).status)
        assertEquals(HttpStatusCode.Unauthorized, client.postJson("/reservations/$id/review", GOOD).status)
    }

    @Test
    fun `a review needs 1 to 5 stars and a text`() = testApplication {
        configureTestApp()
        val people = people()
        val id = completed(people)

        val wrong = listOf(
            """{"rating":0,"text":"x"}""",
            """{"rating":6,"text":"x"}""",
            """{"rating":3,"text":"  "}""",
            """{"rating":3,"text":"${"a".repeat(1001)}"}""",
            """{"rating":3}"""
        )
        for (body in wrong) {
            val response = people.daan.postJson("/reservations/$id/review", body)
            assertEquals(HttpStatusCode.BadRequest, response.status, body.take(40))
        }
    }

    @Test
    fun `two reviews at the same moment give one`() = testApplication {
        configureTestApp()
        val people = people()
        val id = completed(people)

        val statuses = coroutineScope {
            List(6) { async { people.daan.postJson("/reservations/$id/review", GOOD).status } }.awaitAll()
        }

        assertEquals(1, statuses.count { it == HttpStatusCode.Created })
        assertEquals(5, statuses.count { it == HttpStatusCode.Conflict })
    }
}
