package nl.vlugverkoop.app

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.ktor3.KtorNetworkFetcherFactory
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import nl.vlugverkoop.app.data.AccountRepository
import nl.vlugverkoop.app.data.ApiChatRepository
import nl.vlugverkoop.app.data.ChatRepository
import nl.vlugverkoop.app.data.ApiAccountRepository
import nl.vlugverkoop.app.data.ApiFavoriteRepository
import nl.vlugverkoop.app.data.ApiLiveLocationRepository
import nl.vlugverkoop.app.data.LiveLocationRepository
import nl.vlugverkoop.app.data.ApiReviewRepository
import nl.vlugverkoop.app.data.ApiSavedSearchRepository
import nl.vlugverkoop.app.data.DataStoreSettings
import nl.vlugverkoop.app.data.FavoriteRepository
import nl.vlugverkoop.app.data.ReviewRepository
import nl.vlugverkoop.app.data.SavedSearchRepository
import nl.vlugverkoop.app.data.SettingsStore
import nl.vlugverkoop.app.data.cache.CacheDatabase
import nl.vlugverkoop.app.data.cache.RoomListingCache
import nl.vlugverkoop.app.data.ApiListingRepository
import nl.vlugverkoop.app.data.ApiReservationRepository
import nl.vlugverkoop.app.data.ListingRepository
import nl.vlugverkoop.app.data.ReservationRepository
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.session.EncryptedSessionStore
import nl.vlugverkoop.app.data.session.TokenCipher

private val Context.sessionDataStore by preferencesDataStore("session")
private val Context.settingsDataStore by preferencesDataStore("settings")

/**
 * Builds the objects the app shares, once. Written by hand instead of with a framework such as
 * Hilt: there are only a few, and you can read here what depends on what.
 */
class AppContainer(context: Context) {
    private val sessionStore = EncryptedSessionStore(context.sessionDataStore, TokenCipher())
    val api = ApiClient(BuildConfig.API_URL, sessionStore, OkHttp.create())

    private val cache = Room.databaseBuilder(context, CacheDatabase::class.java, "cache.db").build()

    val accounts: AccountRepository = ApiAccountRepository(api, sessionStore)
    val listings: ListingRepository = ApiListingRepository(api, RoomListingCache(cache.listings()))
    val favorites: FavoriteRepository = ApiFavoriteRepository(api)
    val searches: SavedSearchRepository = ApiSavedSearchRepository(api)
    val reviews: ReviewRepository = ApiReviewRepository(api)
    val settings: SettingsStore = DataStoreSettings(context.settingsDataStore)
    val reservations: ReservationRepository = ApiReservationRepository(api)
    val chats: ChatRepository = ApiChatRepository(api)
    val liveLocations: LiveLocationRepository = ApiLiveLocationRepository(api)

    /** For work that must finish when its screen is already closed, such as "stop sharing". */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}

class VlugVerkoopApp : Application(), SingletonImageLoader.Factory {
    val container: AppContainer by lazy { AppContainer(this) }

    /** Coil loads pictures with our own client, which knows the token. */
    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .components { add(KtorNetworkFetcherFactory(httpClient = { container.api.imageClient })) }
        .build()
}
