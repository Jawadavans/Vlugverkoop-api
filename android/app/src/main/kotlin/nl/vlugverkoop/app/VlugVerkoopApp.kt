package nl.vlugverkoop.app

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import io.ktor.client.engine.okhttp.OkHttp
import nl.vlugverkoop.app.data.AccountRepository
import nl.vlugverkoop.app.data.ApiAccountRepository
import nl.vlugverkoop.app.data.ApiListingRepository
import nl.vlugverkoop.app.data.ApiReservationRepository
import nl.vlugverkoop.app.data.ListingRepository
import nl.vlugverkoop.app.data.ReservationRepository
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.session.EncryptedSessionStore
import nl.vlugverkoop.app.data.session.TokenCipher

private val Context.sessionDataStore by preferencesDataStore("session")

/**
 * Builds the objects the app shares, once. Written by hand instead of with a framework such as
 * Hilt: there are only a few, and you can read here what depends on what.
 */
class AppContainer(context: Context) {
    private val sessionStore = EncryptedSessionStore(context.sessionDataStore, TokenCipher())
    private val api = ApiClient(BuildConfig.API_URL, sessionStore, OkHttp.create())

    val accounts: AccountRepository = ApiAccountRepository(api, sessionStore)
    val listings: ListingRepository = ApiListingRepository(api)
    val reservations: ReservationRepository = ApiReservationRepository(api)
}

class VlugVerkoopApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
