package nl.vlugverkoop.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

private const val H2_DRIVER = "org.h2.Driver"

/**
 * Opens the H2 database, creates the missing tables and fills an empty database with demo data.
 *
 * @param url JDBC address, for example a file (kept after a restart) or memory (for tests).
 * @param reset true throws away all data first, so the demo can start over.
 */
fun connectDatabase(url: String, reset: Boolean): Database {
    val database = Database.connect(url, driver = H2_DRIVER)
    transaction(database) {
        if (reset) {
            SchemaUtils.drop(*allTables)
        }
        SchemaUtils.create(*allTables)

        // Users are only there after the first start, so a deleted vehicle does not come back
        if (Users.selectAll().empty()) {
            insertDemoData()
        }
    }
    return database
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
