package nl.vlugverkoop.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.vlugverkoop.security.PasswordHasher
import org.jetbrains.exposed.v1.core.DatabaseConfig
import org.jetbrains.exposed.v1.exceptions.ExposedSQLException
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.sql.Connection

private const val H2_DRIVER = "org.h2.Driver"

/**
 * Opens the H2 database, creates the missing tables and fills an empty database with demo data.
 *
 * @param url JDBC address, for example a file (kept after a restart) or memory (for tests).
 * @param reset true throws away all data first, so the demo can start over.
 * @param passwords hashes the password of the demo sellers.
 */
fun connectDatabase(url: String, reset: Boolean, passwords: PasswordHasher): Database {
    val database = Database.connect(
        url,
        driver = H2_DRIVER,
        // After waiting for a locked row, a transaction must see what the other one saved
        databaseConfig = DatabaseConfig { defaultIsolationLevel = Connection.TRANSACTION_READ_COMMITTED }
    )
    transaction(database) {
        if (reset) {
            SchemaUtils.drop(*allTables)
        }
        SchemaUtils.create(*allTables)
    }

    transaction(database) {
        // Users are only there after the first start, so a deleted vehicle does not come back
        if (hasNoUsers()) {
            insertDemoData(passwords.hashBlocking(DEMO_PASSWORD))
        }
    }
    return database
}

/**
 * SchemaUtils.create adds missing tables, but not missing columns. Reading a user shows
 * whether a database file from an older version is still there.
 */
private fun hasNoUsers(): Boolean = try {
    Users.selectAll().limit(1).toList().isEmpty()
} catch (e: ExposedSQLException) {
    throw IllegalStateException(
        "The database was made by an older version. Start once with -P:database.reset=true " +
            "(SQL state ${e.sqlState})."
    )
}

/**
 * Runs [block] in one database transaction, on a thread that is made for waiting.
 *
 * JDBC blocks the thread until the database answers. `withContext(Dispatchers.IO)` moves that
 * wait away from the threads that handle requests; this function is `suspend`, so the request
 * pauses here without holding one of those threads.
 */
suspend fun <T> Database.query(block: JdbcTransaction.() -> T): T = withContext(Dispatchers.IO) {
    transaction(this@query) { block() }
}
