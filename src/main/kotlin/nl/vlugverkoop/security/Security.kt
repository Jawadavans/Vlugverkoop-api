package nl.vlugverkoop.security

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.auth.principal
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.response.respond
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.repository.UserRepository
import kotlin.time.Duration.Companion.minutes

/** Name of the login check, used as `authenticate(AUTH_JWT) { ... }` around protected routes. */
const val AUTH_JWT = "auth-jwt"

/** Name of the limit on login attempts. */
val LOGIN_LIMIT = RateLimitName("login")

private const val LOGIN_ATTEMPTS_PER_MINUTE = 10
private const val NOT_LOGGED_IN = "log in to do this"

/** Who is making the request, according to the token. */
data class AuthenticatedUser(val id: Int)

/** Installs the check of the token and the limit on login attempts. */
fun Application.configureSecurity(tokens: TokenService, users: UserRepository) {
    install(Authentication) {
        jwt(AUTH_JWT) {
            // Step 1: signature, issuer and expiry date
            verifier(tokens.verifier)
            // Step 2: the user in the token must still exist
            validate { credential ->
                val userId = credential.payload.subject?.toIntOrNull()
                if (userId != null && users.findById(userId) != null) AuthenticatedUser(userId) else null
            }
            // No token, or one that did not pass the steps above
            challenge { _, _ ->
                call.respond(HttpStatusCode.Unauthorized, ValidationErrorResponse(listOf(NOT_LOGGED_IN)))
            }
        }
    }

    install(RateLimit) {
        register(LOGIN_LIMIT) {
            rateLimiter(limit = LOGIN_ATTEMPTS_PER_MINUTE, refillPeriod = 1.minutes)
            requestKey { call -> call.request.origin.remoteHost }
        }
    }
}

/** The id of the logged-in user. Only for routes inside `authenticate(AUTH_JWT)`. */
fun ApplicationCall.userId(): Int = checkNotNull(principal<AuthenticatedUser>()).id

/** The id of the logged-in user, or null on a route where logging in is optional. */
fun ApplicationCall.userIdOrNull(): Int? = principal<AuthenticatedUser>()?.id
