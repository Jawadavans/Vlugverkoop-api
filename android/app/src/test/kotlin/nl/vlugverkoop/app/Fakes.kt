package nl.vlugverkoop.app

import kotlinx.coroutines.flow.MutableStateFlow
import nl.vlugverkoop.app.data.session.Session
import nl.vlugverkoop.app.data.session.SessionStore

/** A session kept in memory, instead of encrypted on a phone. */
class InMemorySessionStore(initial: Session? = null) : SessionStore {
    override val session = MutableStateFlow(initial)

    override suspend fun current() = session.value
    override suspend fun save(session: Session) {
        this.session.value = session
    }
    override suspend fun clear() {
        session.value = null
    }
}
