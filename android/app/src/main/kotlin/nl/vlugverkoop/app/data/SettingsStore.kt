package nl.vlugverkoop.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Small choices the app remembers on this phone. */
interface SettingsStore {
    /** Whether you last looked at the map instead of the list. */
    suspend fun showMap(): Boolean
    suspend fun setShowMap(value: Boolean)
}

private val SHOW_MAP = booleanPreferencesKey("show_map")

class DataStoreSettings(private val store: DataStore<Preferences>) : SettingsStore {

    override suspend fun showMap(): Boolean = store.data.map { it[SHOW_MAP] ?: false }.first()

    override suspend fun setShowMap(value: Boolean) {
        store.edit { it[SHOW_MAP] = value }
    }
}
