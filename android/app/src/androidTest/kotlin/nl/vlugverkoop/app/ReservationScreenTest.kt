package nl.vlugverkoop.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import nl.vlugverkoop.app.data.model.Car
import nl.vlugverkoop.app.data.model.District
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.ListingStatus
import nl.vlugverkoop.app.data.model.Person
import nl.vlugverkoop.app.data.model.Reservation
import nl.vlugverkoop.app.data.model.ReservationAction
import nl.vlugverkoop.app.data.model.ReservationStatus
import nl.vlugverkoop.app.data.model.Role
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.reservations.ReservationDetailScreen
import nl.vlugverkoop.app.ui.reservations.ReservationDetailUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ReservationScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun text(id: Int, vararg arguments: Any) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *arguments)

    private val request = Reservation(
        id = 9,
        status = ReservationStatus.REQUESTED,
        version = 0,
        price = 5_000.0,
        secondsLeft = 7_260,
        yourRole = Role.SELLER,
        actions = listOf(ReservationAction.ACCEPT, ReservationAction.REJECT),
        buyer = Person(3, "Kim"),
        listing = Listing(
            id = 4,
            status = ListingStatus.AVAILABLE,
            version = 0,
            price = 5_000.0,
            seller = Person(7, "Sam"),
            district = District("Centrum", "Breda"),
            vehicle = Car("Opel", "Corsa", 2019, 5_000.0, 60_000, 3_000.0, doors = 5)
        )
    )

    private fun show(onAction: (ReservationAction) -> Unit) = compose.setContent {
        ReservationDetailScreen(ReservationDetailUiState(Loadable.Loaded(request)), {}, {}, onAction, {}, {})
    }

    @Test
    fun onlyTheActionsOfTheServerAreOfferedWithTheTimeLeft() {
        show {}

        compose.onNodeWithText(text(R.string.action_accept)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.action_reject)).assertIsDisplayed()
        compose.onAllNodesWithText(text(R.string.action_complete)).assertCountEquals(0)
        compose.onAllNodesWithText(text(R.string.action_cancel_reservation)).assertCountEquals(0)
        compose.onNodeWithText(text(R.string.time_left_hours, 2, 1)).assertIsDisplayed()
    }

    @Test
    fun anActionIsOnlyDoneAfterSayingYes() {
        val done = mutableListOf<ReservationAction>()
        show { done.add(it) }

        compose.onNodeWithText(text(R.string.action_accept)).performClick()
        assertEquals(emptyList<ReservationAction>(), done)
        compose.onNodeWithText(text(R.string.action_yes)).performClick()

        assertEquals(listOf(ReservationAction.ACCEPT), done)
    }
}
