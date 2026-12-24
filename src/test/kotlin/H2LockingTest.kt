package nl.vlugverkoop

import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** What the database itself does, which the reservation code relies on. */
class H2LockingTest {

    private fun connect(url: String): Connection = DriverManager.getConnection(url).apply { autoCommit = false }

    private fun Connection.run(sql: String) = createStatement().use { it.execute(sql) }

    private fun Connection.lockAndRead(id: Int): String = createStatement().use { statement ->
        val rows = statement.executeQuery("SELECT name FROM things WHERE id = $id FOR UPDATE")
        rows.next()
        rows.getString(1)
    }

    private fun tableWithTwoRows(): String {
        val url = newTestDatabaseUrl() + ";LOCK_TIMEOUT=5000"
        connect(url).use {
            it.run("CREATE TABLE things (id INT PRIMARY KEY, name VARCHAR(20))")
            it.run("INSERT INTO things VALUES (1, 'old'), (2, 'other')")
            it.commit()
        }
        return url
    }

    @Test
    fun `a second transaction waits for a locked row and then sees the new value`() {
        val url = tableWithTwoRows()
        connect(url).use { first ->
            connect(url).use { second ->
                first.lockAndRead(1)

                val waiting = CompletableFuture.supplyAsync { second.lockAndRead(1) }

                // Its thread is blocked inside the database: in SQL Server this session is "suspended"
                assertFailsWith<TimeoutException> { waiting.get(300, TimeUnit.MILLISECONDS) }

                first.run("UPDATE things SET name = 'new' WHERE id = 1")
                first.commit()

                assertEquals("new", waiting.get(5, TimeUnit.SECONDS))
                second.rollback()
            }
        }
    }

    @Test
    fun `locking in opposite order is a deadlock, with SQL state 40001`() {
        val url = tableWithTwoRows()
        connect(url).use { first ->
            connect(url).use { second ->
                first.lockAndRead(1)
                second.lockAndRead(2)

                val firstWaits = CompletableFuture.supplyAsync { runCatching { first.lockAndRead(2) } }
                Thread.sleep(200)
                val secondResult = runCatching { second.lockAndRead(1) }
                // H2 stops one of the two; rolling that one back lets the other continue
                if (secondResult.isFailure) second.rollback()
                val firstResult = firstWaits.get(10, TimeUnit.SECONDS)
                if (firstResult.isFailure) first.rollback()

                val error = listOf(firstResult, secondResult).mapNotNull { it.exceptionOrNull() }.single()
                assertEquals("40001", (error as SQLException).sqlState)
            }
        }
    }

    @Test
    fun `Exposed runs a transaction again after a database error`() {
        val database = openDatabase(newTestDatabaseUrl())
        var runs = 0

        transaction(database) {
            maxAttempts = 3
            runs++
            if (runs < 3) throw SQLException("waited too long", "HYT00")
        }

        // So a block must be safe to run again: it may not do anything outside the database
        assertEquals(3, runs)
    }
}
