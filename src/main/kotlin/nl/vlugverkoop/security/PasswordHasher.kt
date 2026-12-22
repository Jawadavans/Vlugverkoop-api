package nl.vlugverkoop.security

import at.favre.lib.crypto.bcrypt.BCrypt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Turns passwords into bcrypt hashes and checks them.
 *
 * bcrypt puts a random salt in every hash and is slow on purpose. Hashing is calculating,
 * not waiting, so it runs on [Dispatchers.Default] (one thread per processor core) and
 * not on the threads that handle requests.
 *
 * @property cost each step higher doubles the work. Tests use a low value.
 */
class PasswordHasher(private val cost: Int) {

    /** Compared against when an email address is unknown, so that answer takes just as long. */
    private val dummyHash by lazy { hashBlocking("not a real password") }

    /** Hashes on the calling thread. Only for filling the database at startup. */
    fun hashBlocking(password: String): String = BCrypt.withDefaults().hashToString(cost, password.toCharArray())

    suspend fun hash(password: String): String = withContext(Dispatchers.Default) { hashBlocking(password) }

    /** True when [password] belongs to [hash]. A missing hash (unknown user) is always false. */
    suspend fun matches(password: String, hash: String?): Boolean = withContext(Dispatchers.Default) {
        // bcrypt cannot read more than 72 bytes, so a longer password can never be right
        if (isTooLong(password)) {
            return@withContext false
        }
        val result = BCrypt.verifyer().verify(password.toCharArray(), hash ?: dummyHash)
        hash != null && result.verified
    }

    companion object {
        /** The most bcrypt can use. Letters with accents and emoji take more than one byte. */
        const val MAX_PASSWORD_BYTES = 72

        fun isTooLong(password: String): Boolean = password.toByteArray().size > MAX_PASSWORD_BYTES
    }
}
