package nl.vlugverkoop.dto

import kotlinx.serialization.Serializable
import nl.vlugverkoop.model.User
import nl.vlugverkoop.model.Validatable
import nl.vlugverkoop.security.PasswordHasher

private const val MIN_PASSWORD_LENGTH = 8
private const val MAX_EMAIL_LENGTH = 254
private const val MAX_DISPLAY_NAME_LENGTH = 50

/** Something, an @, something, a dot, something. Only a mail can prove an address really exists. */
private val EMAIL_PATTERN = Regex("""[^@\s]+@[^@\s]+\.[^@\s]+""")

/** The same address typed with capitals or spaces is the same account. */
fun normalizeEmail(email: String): String = email.trim().lowercase()

// The requests with a password are not data classes: toString() of a data class prints every value.

@Serializable
class RegisterRequest(val email: String, val password: String, val displayName: String) : Validatable {

    override fun validate(): List<String> {
        val errors = mutableListOf<String>()
        val address = normalizeEmail(email)
        if (address.length > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matches(address)) {
            errors.add("email is not a valid email address")
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            errors.add("password must be at least $MIN_PASSWORD_LENGTH characters")
        }
        if (PasswordHasher.isTooLong(password)) {
            errors.add("password must be at most ${PasswordHasher.MAX_PASSWORD_BYTES} bytes")
        }
        errors.addAll(displayNameErrors(displayName))
        return errors
    }
}

@Serializable
class LoginRequest(val email: String, val password: String)

@Serializable
data class UpdateProfileRequest(val displayName: String) : Validatable {
    override fun validate(): List<String> = displayNameErrors(displayName)
}

private fun displayNameErrors(displayName: String): List<String> =
    if (displayName.isBlank() || displayName.trim().length > MAX_DISPLAY_NAME_LENGTH) {
        listOf("displayName must be 1 to $MAX_DISPLAY_NAME_LENGTH characters")
    } else {
        emptyList()
    }

/** Your own account. Other users never see the email address. */
@Serializable
data class UserResponse(val id: Int, val email: String, val displayName: String)

/** The answer to registering and logging in. The app sends the token with every protected request. */
@Serializable
data class AuthResponse(val token: String, val user: UserResponse)

fun User.toResponse(): UserResponse = UserResponse(id, email, displayName)
