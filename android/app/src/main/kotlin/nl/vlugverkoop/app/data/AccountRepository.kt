package nl.vlugverkoop.app.data

import io.ktor.http.HttpMethod
import kotlinx.coroutines.flow.Flow
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.model.AuthResponse
import nl.vlugverkoop.app.data.model.LoginRequest
import nl.vlugverkoop.app.data.model.RegisterRequest
import nl.vlugverkoop.app.data.model.UpdateProfileRequest
import nl.vlugverkoop.app.data.model.User
import nl.vlugverkoop.app.data.session.Session
import nl.vlugverkoop.app.data.session.SessionStore

/** Accounts: what the screens need, without knowing about HTTP. */
interface AccountRepository {
    val session: Flow<Session?>

    suspend fun login(email: String, password: String)
    suspend fun register(email: String, password: String, displayName: String)
    suspend fun me(): User
    suspend fun updateName(displayName: String): User
    suspend fun logout()
}

class ApiAccountRepository(private val api: ApiClient, private val store: SessionStore) : AccountRepository {

    override val session: Flow<Session?> = store.session

    override suspend fun login(email: String, password: String) =
        keep(api.call(HttpMethod.Post, "auth/login", LoginRequest(email, password)))

    override suspend fun register(email: String, password: String, displayName: String) =
        keep(api.call(HttpMethod.Post, "auth/register", RegisterRequest(email, password, displayName)))

    override suspend fun me(): User = api.call(HttpMethod.Get, "me")

    override suspend fun updateName(displayName: String): User =
        api.call(HttpMethod.Put, "me", UpdateProfileRequest(displayName))

    override suspend fun logout() = store.clear()

    private suspend fun keep(response: AuthResponse) =
        store.save(Session(response.token, response.user.id, response.user.displayName))
}
