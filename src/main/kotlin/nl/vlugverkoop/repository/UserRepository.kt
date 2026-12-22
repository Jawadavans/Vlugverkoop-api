package nl.vlugverkoop.repository

import nl.vlugverkoop.database.Users
import nl.vlugverkoop.database.query
import nl.vlugverkoop.model.Credentials
import nl.vlugverkoop.model.User
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.exceptions.ExposedSQLException
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/** SQL state of "this value must be unique and already exists". */
private const val DUPLICATE_KEY = "23505"

/** Stores accounts. Email addresses are passed in already in lower case. */
class UserRepository(private val database: Database) {

    /**
     * Returns the new user, or null when the email address is already registered.
     * The unique index decides this, so it also works when two people register at the same moment.
     */
    suspend fun add(email: String, displayName: String, passwordHash: String): User? = try {
        database.query {
            val id = Users.insertAndGetId {
                it[Users.email] = email
                it[Users.displayName] = displayName
                it[Users.passwordHash] = passwordHash
            }
            User(id.value, email, displayName)
        }
    } catch (e: ExposedSQLException) {
        if (e.sqlState != DUPLICATE_KEY) throw e
        null
    }

    suspend fun findById(id: Int): User? = database.query {
        Users.selectAll().where { Users.id eq id }.singleOrNull()?.toUser()
    }

    suspend fun findCredentials(email: String): Credentials? = database.query {
        Users.selectAll().where { Users.email eq email }.singleOrNull()
            ?.let { Credentials(it[Users.id].value, it[Users.passwordHash]) }
    }

    /** Changes the name that other users see. Returns null when the user does not exist. */
    suspend fun updateDisplayName(id: Int, displayName: String): User? = database.query {
        Users.update({ Users.id eq id }) { it[Users.displayName] = displayName }
        Users.selectAll().where { Users.id eq id }.singleOrNull()?.toUser()
    }

    private fun ResultRow.toUser() = User(this[Users.id].value, this[Users.email], this[Users.displayName])
}
