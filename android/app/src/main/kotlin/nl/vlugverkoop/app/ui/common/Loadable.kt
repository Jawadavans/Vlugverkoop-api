package nl.vlugverkoop.app.ui.common

import androidx.annotation.StringRes

/** Something that comes from the server: still loading, failed, or there. */
sealed interface Loadable<out T> {
    data object Loading : Loadable<Nothing>
    data class Failed(@param:StringRes val message: Int) : Loadable<Nothing>
    data class Loaded<T>(val value: T) : Loadable<T>
}
