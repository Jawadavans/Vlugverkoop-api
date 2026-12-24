package nl.vlugverkoop.app.data.session

import kotlinx.coroutines.flow.Flow

/** Who is logged in on this phone. */
class Session(val token: String, val userId: Int, val displayName: String)

/** Keeps the session. An interface, so tests can keep it in memory. */
interface SessionStore {
    /** The session, and every change of it: null means logged out. */
    val session: Flow<Session?>

    suspend fun current(): Session?
    suspend fun save(session: Session)
    suspend fun clear()
}
