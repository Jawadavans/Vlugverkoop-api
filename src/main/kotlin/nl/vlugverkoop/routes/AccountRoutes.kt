package nl.vlugverkoop.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import nl.vlugverkoop.dto.AuthResponse
import nl.vlugverkoop.dto.LoginRequest
import nl.vlugverkoop.dto.RegisterRequest
import nl.vlugverkoop.dto.UpdateProfileRequest
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.dto.normalizeEmail
import nl.vlugverkoop.dto.toResponse
import nl.vlugverkoop.repository.UserRepository
import nl.vlugverkoop.security.AUTH_JWT
import nl.vlugverkoop.security.LOGIN_LIMIT
import nl.vlugverkoop.security.PasswordHasher
import nl.vlugverkoop.security.TokenService
import nl.vlugverkoop.security.userId

private const val INVALID_BODY = "request body must be valid account JSON"
private const val EMAIL_TAKEN = "this email address is already registered"

/** The same text for an unknown address and a wrong password, so nobody can tell which it was. */
private const val WRONG_LOGIN = "email address or password is wrong"

/** Registering, logging in and your own profile. */
fun Route.accountRoutes(users: UserRepository, passwords: PasswordHasher, tokens: TokenService) {
    route("/auth") {

        // POST /auth/register → a new account, logged in right away
        post("/register") {
            val request = call.receiveOrNull<RegisterRequest>()
            if (request == null) {
                call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_BODY)))
                return@post
            }
            val errors = request.validate()
            if (errors.isNotEmpty()) {
                call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(errors))
                return@post
            }

            // Hashing takes a while, so it happens before the database transaction
            val hash = passwords.hash(request.password)
            val user = users.add(normalizeEmail(request.email), request.displayName.trim(), hash)
            if (user == null) {
                call.respond(HttpStatusCode.Conflict, ValidationErrorResponse(listOf(EMAIL_TAKEN)))
                return@post
            }
            call.respond(HttpStatusCode.Created, AuthResponse(tokens.createToken(user.id), user.toResponse()))
        }

        // POST /auth/login → a token for 24 hours
        rateLimit(LOGIN_LIMIT) {
            post("/login") {
                val request = call.receiveOrNull<LoginRequest>()
                if (request == null) {
                    call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_BODY)))
                    return@post
                }

                val credentials = users.findCredentials(normalizeEmail(request.email))
                // Also checked when the address is unknown, so both cases take equally long
                val correct = passwords.matches(request.password, credentials?.passwordHash)
                val user = if (correct && credentials != null) users.findById(credentials.userId) else null
                if (user == null) {
                    call.respond(HttpStatusCode.Unauthorized, ValidationErrorResponse(listOf(WRONG_LOGIN)))
                    return@post
                }
                call.respond(AuthResponse(tokens.createToken(user.id), user.toResponse()))
            }
        }
    }

    authenticate(AUTH_JWT) {
        // GET /me → your own account
        get("/me") {
            val user = users.findById(call.userId())
            if (user == null) {
                call.respond(HttpStatusCode.Unauthorized)
                return@get
            }
            call.respond(user.toResponse())
        }

        // PUT /me → change your display name
        put("/me") {
            val request = call.receiveOrNull<UpdateProfileRequest>()
            if (request == null) {
                call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_BODY)))
                return@put
            }
            val errors = request.validate()
            if (errors.isNotEmpty()) {
                call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(errors))
                return@put
            }

            val user = users.updateDisplayName(call.userId(), request.displayName.trim())
            if (user == null) {
                call.respond(HttpStatusCode.Unauthorized)
                return@put
            }
            call.respond(user.toResponse())
        }
    }
}
