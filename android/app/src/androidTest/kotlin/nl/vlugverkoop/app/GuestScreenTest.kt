package nl.vlugverkoop.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import nl.vlugverkoop.app.data.model.Car
import nl.vlugverkoop.app.data.model.District
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.ListingStatus
import nl.vlugverkoop.app.data.model.Person
import nl.vlugverkoop.app.data.model.SellerReviews
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.detail.ListingDetailScreen
import nl.vlugverkoop.app.ui.detail.ListingDetailUiState
import nl.vlugverkoop.app.ui.listings.ListingsScreen
import nl.vlugverkoop.app.ui.listings.ListingsUiState
import nl.vlugverkoop.app.ui.review.SellerScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Without logging in you can see everything, but not do anything. */
class GuestScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun text(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private val corsa = Listing(
        id = 4,
        status = ListingStatus.AVAILABLE,
        version = 0,
        price = 5_000.0,
        seller = Person(7, "Sam"),
        district = District("Centrum", "Breda"),
        vehicle = Car("Opel", "Corsa", 2019, 5_000.0, 60_000, 3_000.0, doors = 5)
    )

    private fun showDetail(isGuest: Boolean, onLogin: () -> Unit = {}) = compose.setContent {
        ListingDetailScreen(
            ListingDetailUiState(Loadable.Loaded(corsa)), {}, {}, {}, {}, {}, {},
            isGuest = isGuest, onLogin = onLogin
        )
    }

    @Test
    fun aGuestGetsALoginButtonInsteadOfTheActions() {
        var logins = 0
        showDetail(isGuest = true, onLogin = { logins++ })

        compose.onNodeWithText("Opel Corsa").assertIsDisplayed()
        compose.onAllNodesWithText(text(R.string.action_reserve)).assertCountEquals(0)
        compose.onAllNodesWithText(text(R.string.action_chat)).assertCountEquals(0)
        compose.onAllNodesWithText(text(R.string.action_report_listing)).assertCountEquals(0)
        compose.onNodeWithText(text(R.string.action_log_in)).performScrollTo().performClick()

        assertEquals(1, logins)
    }

    @Test
    fun aUserGetsTheActionsAndNoLoginButton() {
        showDetail(isGuest = false)

        compose.onNodeWithText(text(R.string.action_reserve)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(text(R.string.action_chat)).performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText(text(R.string.action_log_in)).assertCountEquals(0)
    }

    @Test
    fun aGuestSeesTheListButCannotSaveASearch() {
        compose.setContent {
            ListingsScreen(
                ListingsUiState(listings = Loadable.Loaded(listOf(corsa))), {}, {}, {}, {}, {}, {}, isGuest = true
            )
        }

        compose.onNodeWithText("Opel Corsa", substring = true).assertIsDisplayed()
        compose.onAllNodesWithText(text(R.string.action_save_search)).assertCountEquals(0)
    }

    @Test
    fun aGuestCannotReportASeller() {
        val nobody = SellerReviews(userId = 7, displayName = "Sam", average = null, count = 0, reviews = emptyList())
        compose.setContent { SellerScreen(Loadable.Loaded(nobody), canReport = false, {}, {}, {}) }

        compose.onNodeWithText(text(R.string.seller_no_reviews)).assertIsDisplayed()
        compose.onAllNodesWithText(text(R.string.action_report_user)).assertCountEquals(0)
    }
}
