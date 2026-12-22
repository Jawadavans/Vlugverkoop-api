package nl.vlugverkoop.app.ui.auth

import nl.vlugverkoop.app.R

private val EMAIL = Regex("""[^@\s]+@[^@\s]+\.[^@\s]+""")
private const val MIN_PASSWORD = 8
private const val MAX_PASSWORD_BYTES = 72
private const val MAX_NAME = 50

/*
 * The same limits as the server, so the user sees the problem at the field, in their own
 * language. The server checks everything again.
 */

fun emailError(email: String): Int? =
    if (EMAIL.matches(email.trim())) null else R.string.validation_email

fun passwordError(password: String): Int? = when {
    password.length < MIN_PASSWORD -> R.string.validation_password_length
    password.encodeToByteArray().size > MAX_PASSWORD_BYTES -> R.string.validation_password_too_long
    else -> null
}

fun displayNameError(name: String): Int? =
    if (name.isBlank() || name.trim().length > MAX_NAME) R.string.validation_name else null
