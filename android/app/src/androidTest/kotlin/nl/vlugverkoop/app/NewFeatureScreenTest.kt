package nl.vlugverkoop.app

import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import nl.vlugverkoop.app.data.model.Car
import nl.vlugverkoop.app.data.model.District
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.ListingStatus
import nl.vlugverkoop.app.data.model.Person
import nl.vlugverkoop.app.data.model.PriceIndication
import nl.vlugverkoop.app.data.model.PriceLabel
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.form.FormData
import nl.vlugverkoop.app.ui.form.ListingFormScreen
import nl.vlugverkoop.app.ui.form.ListingFormUiState
import nl.vlugverkoop.app.ui.listings.ListingsScreen
import nl.vlugverkoop.app.ui.listings.ListingsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/**
 * Price indication, licence plate, back on the map and the search button.
 * Each text is checked in Dutch and in English, with the words as a user reads them.
 */
class NewFeatureScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** Shows [content] with the texts of [language], whatever the phone is set to. */
    @Composable
    private fun InLanguage(language: String, content: @Composable () -> Unit) {
        val base = LocalContext.current
        val configuration = Configuration(LocalConfiguration.current)
            .apply { setLocale(Locale.forLanguageTag(language)) }
        val resources = base.createConfigurationContext(configuration).resources
        // A wrapper, so the screen can still find its activity
        val context = object : ContextWrapper(base) {
            override fun getResources() = resources
        }
        CompositionLocalProvider(
            LocalContext provides context,
            LocalConfiguration provides configuration,
            content = content
        )
    }

    private fun showForm(language: String, state: ListingFormUiState, onLookUp: () -> Unit = {}) =
        compose.setContent {
            InLanguage(language) {
                ListingFormScreen(state, isNew = true, {}, {}, {}, {}, {}, onLookUpPlate = onLookUp)
            }
        }

    private val corsa = Listing(
        id = 4,
        status = ListingStatus.AVAILABLE,
        version = 0,
        price = 5_000.0,
        seller = Person(7, "Sam"),
        district = District("Centrum", "Breda"),
        vehicle = Car("Opel", "Corsa", 2019, 5_000.0, 60_000, 3_000.0, doors = 5)
    )

    private fun placed(price: PriceIndication) = ListingFormUiState(
        data = Loadable.Loaded(FormData(districts = emptyList(), current = null)),
        placed = corsa,
        price = Loadable.Loaded(price)
    )

    private val tooLittle = PriceIndication(PriceLabel.NOT_ENOUGH_DATA)
    private val tooExpensive = PriceIndication(PriceLabel.TOO_EXPENSIVE, 4_000, 25.0, listOf(1, 2, 3))

    @Test
    fun tooLittleToCompareWithIsSaidInDutch() {
        showForm("nl", placed(tooLittle))

        compose.onNodeWithText("Te weinig gegevens").assertIsDisplayed()
        compose.onNodeWithText("minder dan 2 vergelijkbare", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Indicatieprijs", substring = true).assertDoesNotExist()
    }

    @Test
    fun tooLittleToCompareWithIsSaidInEnglish() {
        showForm("en", placed(tooLittle))

        compose.onNodeWithText("Not enough data").assertIsDisplayed()
        compose.onNodeWithText("fewer than 2 similar", substring = true).assertIsDisplayed()
    }

    @Test
    fun anIndicationShowsThePriceAndTheDifferenceInDutch() {
        showForm("nl", placed(tooExpensive))

        compose.onNodeWithText("Te duur").assertIsDisplayed()
        compose.onNodeWithText("De vraagprijs ligt 25,0% hoger.").assertIsDisplayed()
        compose.onNodeWithText("Vergeleken met 3 vergelijkbare voertuigen.").assertIsDisplayed()
    }

    @Test
    fun anIndicationShowsThePriceAndTheDifferenceInEnglish() {
        showForm("en", placed(tooExpensive))

        compose.onNodeWithText("Too expensive").assertIsDisplayed()
        compose.onNodeWithText("The asking price is 25.0% above it.").assertIsDisplayed()
    }

    @Test
    fun backAfterPlacingGoesOnAndDoesNotReturnToTheForm() {
        var done: Boolean? = null
        compose.setContent {
            ListingFormScreen(placed(tooLittle), isNew = true, {}, {}, {}, {}, {}, onDone = { done = it })
        }

        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        compose.runOnIdle { assertEquals(false, done) }
    }

    private fun emptyForm(message: Int? = null) = ListingFormUiState(
        data = Loadable.Loaded(FormData(districts = emptyList(), current = null)),
        plateMessage = message
    )

    @Test
    fun thePlateIsOptionalAndCanBeLookedUpInDutch() {
        var lookups = 0
        showForm("nl", emptyForm(), onLookUp = { lookups++ })

        compose.onNodeWithText("Kenteken (niet verplicht)").assertIsDisplayed()
        compose.onNodeWithText("Opzoeken").performClick()

        assertEquals(1, lookups)
    }

    @Test
    fun aFailedLookupSaysToFillInByHandInDutch() {
        showForm("nl", emptyForm(R.string.error_rdw_unavailable))

        compose.onNodeWithText("Vul het formulier zelf in.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Opslaan").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aFailedLookupSaysToFillInByHandInEnglish() {
        showForm("en", emptyForm(R.string.error_plate_not_found))

        compose.onNodeWithText("Licence plate (optional)").assertIsDisplayed()
        compose.onNodeWithText("Fill in the form yourself.", substring = true).assertIsDisplayed()
    }

    private fun showListings(
        language: String,
        showMap: Boolean = false,
        onApply: () -> Unit = {},
        onShowList: () -> Unit = {}
    ) = compose.setContent {
        InLanguage(language) {
            ListingsScreen(
                ListingsUiState(listings = Loadable.Loaded(emptyList()), showMap = showMap),
                {}, {}, {}, {}, onApply = onApply, onOpen = {}, onShowList = onShowList
            )
        }
    }

    @Test
    fun theSearchButtonSearchesInDutch() {
        var searches = 0
        showListings("nl", onApply = { searches++ })

        compose.onNodeWithText("Zoeken").performClick()

        assertEquals(1, searches)
    }

    @Test
    fun theSearchButtonSearchesInEnglish() {
        var searches = 0
        showListings("en", onApply = { searches++ })

        compose.onNodeWithText("Search").performClick()

        assertEquals(1, searches)
    }

    @Test
    fun theKeyOnTheKeyboardStillSearches() {
        var searches = 0
        showListings("en", onApply = { searches++ })

        compose.onNodeWithText("Max. price").performTextInput("3000")
        compose.onNodeWithText("Max. price").performImeAction()

        assertEquals(1, searches)
    }

    @Test
    fun backOnTheMapAsksForTheList() {
        var asked = 0
        showListings("nl", showMap = true, onShowList = { asked++ })

        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        compose.runOnIdle { assertEquals(1, asked) }
    }

    @Test
    fun backOnTheListIsLeftToTheSystem() {
        showListings("nl")

        compose.activityRule.scenario.onActivity {
            assertFalse(it.onBackPressedDispatcher.hasEnabledCallbacks())
        }
    }
}
