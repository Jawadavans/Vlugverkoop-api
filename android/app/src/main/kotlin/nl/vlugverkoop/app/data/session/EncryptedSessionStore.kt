package nl.vlugverkoop.app.data.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val TOKEN = stringPreferencesKey("token")
private val USER_ID = intPreferencesKey("user_id")
private val DISPLAY_NAME = stringPreferencesKey("display_name")

/** The session in DataStore, with the token encrypted. */
class EncryptedSessionStore(
    private val dataStore: DataStore<Preferences>,
    private val cipher: TokenCipher
) : SessionStore {

    override val session: Flow<Session?> = dataStore.data.map { it.toSession() }

    override suspend fun current(): Session? = session.first()

    override suspend fun save(session: Session) {
        val encrypted = cipher.encrypt(session.token)
        dataStore.edit {
            it[TOKEN] = encrypted
            it[USER_ID] = session.userId
            it[DISPLAY_NAME] = session.displayName
        }
    }

    override suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    private fun Preferences.toSession(): Session? {
        val token = this[TOKEN]?.let(cipher::decrypt) ?: return null
        val userId = this[USER_ID] ?: return null
        return Session(token, userId, this[DISPLAY_NAME].orEmpty())
    }
}
