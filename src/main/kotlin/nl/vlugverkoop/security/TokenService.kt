package nl.vlugverkoop.security

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import java.time.Duration
import java.time.Instant

/** The only claims in a token are who issued it, the id of the user and when it expires. */
const val TOKEN_ISSUER = "vlugverkoop"

private val TOKEN_LIFETIME: Duration = Duration.ofHours(24)
private const val MIN_SECRET_LENGTH = 32

/**
 * Makes and checks the JSON Web Tokens. A token is signed with [secret], so the server can see
 * that it made the token itself without storing it. There are no refresh tokens: after 24 hours
 * the user logs in again.
 *
 * @throws IllegalArgumentException when the secret is missing or too short, which stops the server.
 */
class TokenService(secret: String) {

    init {
        require(secret.length >= MIN_SECRET_LENGTH) {
            "The environment variable JWT_SECRET is missing or shorter than $MIN_SECRET_LENGTH characters. " +
                "Set it before starting the server, see .env.example."
        }
    }

    private val algorithm = Algorithm.HMAC256(secret)

    /** Accepts only tokens with our signature and issuer that have not expired. */
    val verifier: JWTVerifier = JWT.require(algorithm).withIssuer(TOKEN_ISSUER).build()

    fun createToken(userId: Int): String = JWT.create()
        .withIssuer(TOKEN_ISSUER)
        .withSubject(userId.toString())
        .withExpiresAt(Instant.now() + TOKEN_LIFETIME)
        .sign(algorithm)
}
