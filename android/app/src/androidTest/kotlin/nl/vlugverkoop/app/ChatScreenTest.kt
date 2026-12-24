package nl.vlugverkoop.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.platform.app.InstrumentationRegistry
import nl.vlugverkoop.app.data.model.ChatMessage
import nl.vlugverkoop.app.data.model.Conversation
import nl.vlugverkoop.app.ui.chat.ChatScreen
import nl.vlugverkoop.app.ui.chat.ChatUiState
import nl.vlugverkoop.app.ui.chat.LiveLocationBar
import nl.vlugverkoop.app.ui.chat.LiveLocationUiState
import nl.vlugverkoop.app.ui.common.Loadable
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ChatScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun text(id: Int, vararg arguments: Any) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *arguments)

    @Test
    fun messagesAreShownAndATypedOneCanBeSent() {
        var state by mutableStateOf(
            ChatUiState(
                conversation = Loadable.Loaded(Conversation(5, 1, "Opel Corsa", 7, "Sam")),
                messages = listOf(ChatMessage(1, false, "Nog te koop?", "2027-01-04T12:00:00Z"))
            )
        )
        var sent = 0
        compose.setContent {
            ChatScreen(state, {}, {}, { state = state.copy(draft = it) }, { sent++ }, {}, {})
        }

        compose.onNodeWithText("Nog te koop?").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.chat_hint)).performTextInput("Ja")
        compose.onNodeWithContentDescription(text(R.string.action_send)).performClick()

        assertEquals(1, sent)
    }

    @Test
    fun sharingStartsOnlyAfterSayingYesEveryTime() {
        var shared = 0
        compose.setContent { LiveLocationBar(LiveLocationUiState(), "Sam", { shared++ }, {}) { _, _ -> } }

        compose.onNodeWithText(text(R.string.action_share_location)).performClick()
        compose.onNodeWithText(text(R.string.share_text, "Sam")).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.action_cancel)).performClick()
        assertEquals(0, shared)

        compose.onNodeWithText(text(R.string.action_share_location)).performClick()
        compose.onNodeWithText(text(R.string.action_share)).performClick()
        assertEquals(1, shared)
    }

    @Test
    fun whileSharingThereIsAStopButton() {
        var stopped = 0
        compose.setContent {
            LiveLocationBar(LiveLocationUiState(sharing = true, minutesLeft = 29), "Sam", {}, { stopped++ }) { _, _ -> }
        }

        compose.onNodeWithText(text(R.string.sharing_now, 29L)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.action_stop_sharing)).performClick()

        assertEquals(1, stopped)
    }
}
