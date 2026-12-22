package nl.vlugverkoop

import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import nl.vlugverkoop.database.Reports
import nl.vlugverkoop.model.ListingStatus
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.Test
import kotlin.test.assertEquals

private const val FRAUD = """{"reason":"FRAUD","details":"Vraagt geld vooraf"}"""

/** Demo listing 1 belongs to Sanne. */
class ReportRoutesTest {

    @Test
    fun `a listing and a user can be reported, and each only once per person`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureTestApp(url)
            val daan = authorizedClient("daan@example.com")

            repeat(2) {
                assertEquals(HttpStatusCode.NoContent, daan.postJson("/listings/1/reports", FRAUD).status)
                val user = daan.postJson("/users/$SANNE/reports", """{"reason":"SPAM"}""")
                assertEquals(HttpStatusCode.NoContent, user.status)
            }

            assertEquals(2L, transaction(openDatabase(url)) { Reports.selectAll().count() })
        }
    }

    @Test
    fun `reports that make no sense are refused`() = testApplication {
        configureTestApp()
        val sanne = authorizedClient()
        val daan = authorizedClient("daan@example.com")

        assertEquals(HttpStatusCode.Unauthorized, client.postJson("/listings/1/reports", FRAUD).status)
        assertEquals(HttpStatusCode.Forbidden, sanne.postJson("/listings/1/reports", FRAUD).status)
        assertEquals(HttpStatusCode.Forbidden, sanne.postJson("/users/$SANNE/reports", FRAUD).status)
        assertEquals(HttpStatusCode.NotFound, daan.postJson("/listings/999/reports", FRAUD).status)
        assertEquals(HttpStatusCode.NotFound, daan.postJson("/users/999/reports", FRAUD).status)
        for (body in listOf("""{"details":"x"}""", """{"reason":"BORING"}""",
            """{"reason":"OTHER","details":"${"a".repeat(501)}"}""")) {
            val response = daan.postJson("/listings/1/reports", body)
            assertEquals(HttpStatusCode.BadRequest, response.status, body.take(40))
        }
    }

    @Test
    fun `deleting a reported listing only withdraws it, so the report stays`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureTestApp(url)
            val sanne = authorizedClient()
            val daan = authorizedClient("daan@example.com")
            daan.postJson("/listings/1/reports", FRAUD)

            assertEquals(HttpStatusCode.NoContent, sanne.delete("/listings/1").status)

            assertEquals(HttpStatusCode.NotFound, client.get("/listings/1").status)
            assertEquals(ListingStatus.WITHDRAWN, storedListingStatus(openDatabase(url), 1))
            assertEquals(1L, transaction(openDatabase(url)) { Reports.selectAll().count() })
        }
    }
}
