package nl.vlugverkoop.app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.LiveLocationRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.location.GeoPoint
import nl.vlugverkoop.app.data.model.SharedLocation
import nl.vlugverkoop.app.ui.common.messageRes

/** How often your position is sent. The server ends a share after a minute of silence. */
const val LOCATION_SEND_MILLIS = 10_000L

private const val MINUTES = 30L

/**
 * @property starting looking for your position, before anything is shared.
 * @property other the position the other person shares with you now.
 */
data class LiveLocationUiState(
    val starting: Boolean = false,
    val sharing: Boolean = false,
    val minutesLeft: Long = 0,
    val other: SharedLocation? = null,
    val message: Int? = null
)

/**
 * Sharing your live location in one conversation, and seeing that of the other.
 *
 * @param stopScope outlives this ViewModel: "stop" must reach the server also when the screen
 *   is closed.
 */
class LiveLocationViewModel(
    private val locations: LiveLocationRepository,
    private val conversationId: Int,
    private val stopScope: CoroutineScope
) : ViewModel() {
    private val _state = MutableStateFlow(LiveLocationUiState())
    val state = _state.asStateFlow()

    // One request at a time, so "stop" cannot overtake a "start" that is still on its way
    private val requests = Mutex()

    // Goes up with every start and stop, so a start that was stopped meanwhile does nothing
    private var attempt = 0
    private var lastPoint: GeoPoint? = null

    /** Only after the user said yes. [find] gives where the phone is now, or null. */
    fun start(find: suspend () -> GeoPoint?) {
        if (state.value.sharing || state.value.starting) return
        val current = ++attempt
        _state.update { it.copy(starting = true, message = null) }
        viewModelScope.launch {
            val point = find()
            requests.withLock {
                if (current != attempt) return@withLock
                if (point == null) {
                    _state.update { it.copy(starting = false, message = R.string.location_unavailable) }
                    return@withLock
                }
                try {
                    locations.start(conversationId, point)
                    lastPoint = point
                    _state.update { it.copy(starting = false, sharing = true, minutesLeft = MINUTES) }
                } catch (e: ApiException) {
                    _state.update { it.copy(starting = false, message = e.messageRes()) }
                }
            }
        }
    }

    fun stop() {
        if (!state.value.sharing && !state.value.starting) return
        attempt++
        _state.update { it.copy(starting = false, sharing = false) }
        stopScope.launch {
            requests.withLock {
                try {
                    locations.stop(conversationId)
                } catch (e: ApiException) {
                    // Without a connection the server ends it itself after a minute of silence
                }
            }
        }
    }

    /** Asks for the shared positions every few seconds. Runs while the screen is visible. */
    suspend fun watch() {
        while (true) {
            check()
            delay(CHAT_POLL_MILLIS)
        }
    }

    /** Sends your position while you share it. Runs while the screen is visible. */
    suspend fun sendPositions(find: suspend () -> GeoPoint?) {
        while (true) {
            delay(LOCATION_SEND_MILLIS)
            if (!state.value.sharing) continue
            // No new position: send the last one, so the server knows the app is still open
            val point = find() ?: lastPoint ?: continue
            lastPoint = point
            requests.withLock {
                if (!state.value.sharing) return@withLock
                try {
                    locations.update(conversationId, point)
                } catch (e: ApiException) {
                    if (e.code == "NOT_SHARING") ended()
                }
            }
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }

    override fun onCleared() = stop()

    private suspend fun check() = requests.withLock {
        try {
            val shares = locations.all(conversationId)
            val mine = shares.firstOrNull { it.mine }
            _state.update {
                it.copy(
                    other = shares.firstOrNull { share -> !share.mine },
                    // Rounded up: "1 min left" until the very end
                    minutesLeft = mine?.let { share -> (share.secondsLeft + 59) / 60 } ?: it.minutesLeft
                )
            }
            // The server ended it: the time is up, or it heard nothing for too long
            if (mine == null && state.value.sharing) ended()
        } catch (e: ApiException) {
            // Better no position than an old one; the chat already says there is no connection
            _state.update { it.copy(other = null) }
        }
    }

    private fun ended() {
        attempt++
        _state.update { it.copy(sharing = false, message = R.string.location_ended) }
    }
}
