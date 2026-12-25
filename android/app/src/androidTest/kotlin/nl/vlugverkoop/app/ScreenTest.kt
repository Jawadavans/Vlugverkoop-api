package nl.vlugverkoop.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import nl.vlugverkoop.app.data.model.Car
import nl.vlugverkoop.app.data.model.District
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.ListingStatus
import nl.vlugverkoop.app.data.model.Person
import nl.vlugverkoop.app.ui.auth.LoginScreen
import nl.vlugverkoop.app.ui.auth.LoginUiState
import nl.vlugverkoop.app.ui.common.LOADING_TAG
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.form.FormData
import nl.vlugverkoop.app.ui.form.ListingForm
import nl.vlugverkoop.app.ui.form.ListingFormScreen
import nl.vlugverkoop.app.ui.form.ListingFormUiState
import nl.vlugverkoop.app.ui.listings.ListingsScreen
import nl.vlugverkoop.app.ui.listings.ListingsUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * The screens on their own: they only get a state and callbacks, so no server is needed.
 * Texts are looked up in the resources, so the tests pass in Dutch and in English.
 */
class ScreenTest {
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

    private fun showListings(
        listings: Loadable<List<Listing>>,
        onRetry: () -> Unit = {},
        onOpen: (Int) -> Unit = {}
    ) = compose.setContent {
        ListingsScreen(ListingsUiState(listings = listings), {}, {}, {}, {}, onApply = onRetry, onOpen = onOpen)
    }

    @Test
    fun loginPassesOnWhatIsTypedAndTheClick() {
        // Kept as state, like the ViewModel does: a field that stays empty would throw the text away
        var email by mutableStateOf("")
        var logins = 0
        compose.setContent {
            LoginScreen(LoginUiState(email = email), { email = it }, {}, onLogin = { logins++ }, onRegister = {})
        }

        compose.onNodeWithText(text(R.string.field_email)).performTextInput("sam@example.com")
        // The title of the screen has the same text as the button: the button is the clickable one
        compose.onNode(hasText(text(R.string.action_log_in)) and hasClickAction()).performClick()

        assertEquals("sam@example.com", email)
        assertEquals(1, logins)
    }

    @Test
    fun loginShowsTheMessage() {
        compose.setContent {
            LoginScreen(LoginUiState(message = R.string.error_wrong_login), {}, {}, {}, {})
        }

        compose.onNodeWithText(text(R.string.error_wrong_login)).assertIsDisplayed()
    }

    @Test
    fun listShowsASpinnerWhileLoading() {
        showListings(Loadable.Loading)

        compose.onNodeWithTag(LOADING_TAG).assertIsDisplayed()
    }

    @Test
    fun listShowsTheErrorAndCanTryAgain() {
        var retries = 0
        showListings(Loadable.Failed(R.string.error_no_connection), onRetry = { retries++ })

        compose.onNodeWithText(text(R.string.error_no_connection)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.action_retry)).performClick()

        assertEquals(1, retries)
        compose.onAllNodesWithTag(LOADING_TAG).assertCountEquals(0)
    }

    @Test
    fun emptyListSaysSo() {
        showListings(Loadable.Loaded(emptyList()))

        compose.onNodeWithText(text(R.string.listings_empty)).assertIsDisplayed()
    }

    @Test
    fun aListingCanBeOpened() {
        var opened = 0
        showListings(Loadable.Loaded(listOf(corsa)), onOpen = { opened = it })

        compose.onNodeWithText("Opel Corsa").performClick()

        assertEquals(4, opened)
    }

    @Test
    fun formShowsWhatIsWrong() {
        val state = ListingFormUiState(
            data = Loadable.Loaded(FormData(districts = emptyList(), current = null)),
            errors = ListingForm().errors(currentYear = 2026, locationRequired = true)
        )
        compose.setContent { ListingFormScreen(state, isNew = true, {}, {}, {}, {}, {}) }

        compose.onNodeWithText(text(R.string.validation_year)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(text(R.string.validation_district)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription(text(R.string.action_back)).assertIsDisplayed()
    }
}
