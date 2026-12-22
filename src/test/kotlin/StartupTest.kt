package nl.vlugverkoop

import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals

/** Checks the application as a whole, loaded from application.yaml. */
class StartupTest {

    @Test
    fun `the API documentation is served`() = testApplication {
        configureTestApp()

        assertEquals(HttpStatusCode.OK, client.get("/openapi").status)
    }

    @Test
    fun `the unprotected template endpoints are gone`() = testApplication {
        configureTestApp()

        assertEquals(HttpStatusCode.NotFound, client.get("/").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/json/kotlinx-serialization").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/users/1").status)
    }
}
