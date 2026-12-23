package nl.vlugverkoop.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.DistrictChoice
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.ListingChange
import nl.vlugverkoop.app.data.model.ListingFilter
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.form.ListingFormViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class ViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @Test
    fun `a slow answer to an old search does not replace the new one`() {
        val slow = CompletableDeferred<List<Listing>>()
        val repository = object : FakeListingRepository() {
            override suspend fun search(filter: ListingFilter) =
                if (filter.search == "old") slow.await() else listOf(listing(id = 2))
        }
        val viewModel = listingsViewModel(repository)

        viewModel.onSearch("old")
        viewModel.refresh()
        viewModel.onSearch("new")
        viewModel.refresh()
        slow.complete(listOf(listing(id = 1)))

        val shown = viewModel.state.value.listings as Loadable.Loaded
        assertEquals(listOf(2), shown.value.map { it.id })
    }

    @Test
    fun `going back from the map shows the list and remembers that`() = runTest {
        val settings = FakeSettings(showMap = true)
        val viewModel = listingsViewModel(FakeListingRepository(), settings = settings)

        viewModel.showList()
        viewModel.showList()

        assertEquals(false, viewModel.state.value.showMap)
        assertEquals(false, settings.showMap())
    }

    @Test
    fun `no connection shows an error`() {
        val repository = object : FakeListingRepository() {
            override suspend fun search(filter: ListingFilter): List<Listing> = throw ApiException(status = null)
        }
        val viewModel = listingsViewModel(repository)

        viewModel.refresh()

        assertEquals(
            Loadable.Failed(R.string.error_no_connection),
            viewModel.state.value.listings
        )
    }

    /** A listing that someone else changes: the first save is refused with 409. */
    private class ChangedElsewhere(private val code: String) : FakeListingRepository() {
        var reads = 0
        override suspend fun districts() = emptyList<DistrictChoice>()
        override suspend fun get(id: Int) =
            if (reads++ == 0) listing(price = 5_000.0) else listing(price = 4_500.0, version = 1)

        override suspend fun update(id: Int, change: ListingChange): Listing =
            throw ApiException(status = 409, code = code)
    }

    @Test
    fun `after a change elsewhere the form shows the new data`() {
        val viewModel = ListingFormViewModel(ChangedElsewhere("CHANGED"), listingId = 1, currentYear = 2026)

        viewModel.onChange(viewModel.state.value.form.copy(price = "4000"))
        viewModel.save()

        assertEquals("4500", viewModel.state.value.form.price)
        assertEquals(R.string.error_changed, viewModel.state.value.message)
        assertNull(viewModel.state.value.savedId)
    }

    @Test
    fun `when the server is only busy, what was typed stays`() {
        val repository = ChangedElsewhere("BUSY")
        val viewModel = ListingFormViewModel(repository, listingId = 1, currentYear = 2026)

        viewModel.onChange(viewModel.state.value.form.copy(price = "4000"))
        viewModel.save()

        assertEquals("4000", viewModel.state.value.form.price)
        assertEquals(R.string.error_busy, viewModel.state.value.message)
        assertEquals(1, repository.reads)
    }
}
