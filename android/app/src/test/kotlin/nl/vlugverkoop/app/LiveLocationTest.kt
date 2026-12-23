package nl.vlugverkoop.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import nl.vlugverkoop.app.data.LiveLocationRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.location.GeoPoint
import nl.vlugverkoop.app.data.model.SharedLocation
import nl.vlugverkoop.app.ui.chat.CHAT_POLL_MILLIS
import nl.vlugverkoop.app.ui.chat.LOCATION_SEND_MILLIS
import nl.vlugverkoop.app.ui.chat.LiveLocationViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private val HERE = GeoPoint(51.589, 4.776)
private val THERE = GeoPoint(51.555, 5.091)

/** Writes down what the app asked the server. */
private class FakeShares : LiveLocationRepository {
    val calls = mutableListOf<String>()
    var shares = emptyList<SharedLocation>()
    var ended = false

    override suspend fun all(conversationId: Int) = shares

    override suspend fun start(conversationId: Int, point: GeoPoint) {
        calls.add("start ${point.latitude}")
        shares = listOf(SharedLocation(true, point.latitude, point.longitude, 0, 1800))
    }

    override suspend fun update(conversationId: Int, point: GeoPoint) {
        if (ended) throw ApiException(status = 409, code = "NOT_SHARING")
        calls.add("update ${point.latitude}")
    }

    override suspend fun stop(conversationId: Int) {
        calls.add("stop")
        shares = emptyList()
    }
}

class LiveLocationTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val shares = FakeShares()

    private fun TestScope.viewModel() = LiveLocationViewModel(shares, conversationId = 5, stopScope = backgroundScope)

    @Test
    fun `nothing is sent before the user starts sharing`() = runTest {
        val viewModel = viewModel()
        val sending = launch { viewModel.sendPositions { HERE } }

        advanceTimeBy(LOCATION_SEND_MILLIS * 3)

        assertEquals(emptyList<String>(), shares.calls)
        sending.cancel()
    }

    @Test
    fun `sharing sends a position every ten seconds, also when there is no new one`() = runTest {
        val viewModel = viewModel()
        var now: GeoPoint? = HERE
        val sending = launch { viewModel.sendPositions { now } }

        viewModel.start { HERE }
        advanceTimeBy(LOCATION_SEND_MILLIS + 1)
        now = THERE
        advanceTimeBy(LOCATION_SEND_MILLIS)
        now = null
        advanceTimeBy(LOCATION_SEND_MILLIS)

        assertEquals(listOf("start 51.589", "update 51.589", "update 51.555", "update 51.555"), shares.calls)
        assertTrue(viewModel.state.value.sharing)
        sending.cancel()
    }

    @Test
    fun `without a location nothing is shared`() = runTest {
        val viewModel = viewModel()

        viewModel.start { null }

        assertFalse(viewModel.state.value.sharing)
        assertEquals(R.string.location_unavailable, viewModel.state.value.message)
        assertEquals(emptyList<String>(), shares.calls)
    }

    @Test
    fun `stopping while the location is still being looked up shares nothing`() = runTest {
        val viewModel = viewModel()
        val found = CompletableDeferred<GeoPoint?>()

        viewModel.start { found.await() }
        viewModel.stop()
        runCurrent()
        found.complete(HERE)
        runCurrent()

        assertFalse(viewModel.state.value.sharing)
        assertEquals(listOf("stop"), shares.calls)
    }

    @Test
    fun `stop removes the position at the server and ends the sending`() = runTest {
        val viewModel = viewModel()
        val sending = launch { viewModel.sendPositions { HERE } }
        viewModel.start { HERE }

        viewModel.stop()
        advanceTimeBy(LOCATION_SEND_MILLIS * 3)

        assertFalse(viewModel.state.value.sharing)
        assertEquals(listOf("start 51.589", "stop"), shares.calls)
        sending.cancel()
    }

    @Test
    fun `when the server has ended the share, the app says so and stops`() = runTest {
        val viewModel = viewModel()
        val sending = launch { viewModel.sendPositions { HERE } }
        viewModel.start { HERE }

        shares.ended = true
        advanceTimeBy(LOCATION_SEND_MILLIS + 1)

        assertFalse(viewModel.state.value.sharing)
        assertEquals(R.string.location_ended, viewModel.state.value.message)
        sending.cancel()
    }

    @Test
    fun `the position of the other is shown, and disappears when they stop`() = runTest {
        val viewModel = viewModel()
        val other = SharedLocation(false, 51.5, 5.0, 4, 100)
        shares.shares = listOf(other)
        val watching = launch { viewModel.watch() }
        runCurrent()
        assertEquals(other, viewModel.state.value.other)

        shares.shares = emptyList()
        advanceTimeBy(CHAT_POLL_MILLIS + 1)

        assertNull(viewModel.state.value.other)
        assertNull(viewModel.state.value.message)
        watching.cancel()
    }
}
