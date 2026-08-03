package com.sorenson.androidtest.ui.screens.catalog

import app.cash.turbine.test
import com.sorenson.androidtest.domain.model.VideoPage
import com.sorenson.androidtest.domain.util.AppResult
import com.sorenson.androidtest.testing.FakeVideoRepository
import com.sorenson.androidtest.testing.MainDispatcherRule
import com.sorenson.androidtest.testing.RecordedRequest
import com.sorenson.androidtest.testing.TestVideos
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Spec 002, AC-01 to AC-04: debounced text search over the catalog.
 *
 * The debounce window is injected, so these run on `runTest`'s virtual clock rather than sleeping.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CatalogSearchTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeVideoRepository()
    private val debounce = 300L

    private fun viewModel() = CatalogViewModel(repository = repository, debounceMillis = debounce)

    private fun videos(vararg ids: Long) = ids.map { TestVideos.video(id = it) }

    @Test
    fun `AC-01 typing a word within the debounce window issues exactly one search`() =
        runTest {
            // Given a catalog showing popular videos
            repository.setPopular(videos(1L, 2L))
            repository.setSearch(videos(10L))
            val viewModel = viewModel()
            advanceUntilIdle()

            // When the user types "nature" one character at a time, faster than the debounce
            viewModel.uiState.test {
                skipItems(1)
                "nature".forEachIndexed { index, _ ->
                    viewModel.onQueryChange("nature".take(index + 1))
                    advanceTimeBy(debounce / 3)
                }
                advanceUntilIdle()

                // Then only one search request was issued, and it carried the final term
                assertEquals(1, repository.searchCallCount)
                val search = repository.requests.last { it.endpoint == RecordedRequest.Endpoint.SEARCH }
                assertEquals("nature", search.query)

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `AC-02 a search replaces the catalog with its results and reports the query`() =
        runTest {
            // Given popular videos on screen and a search endpoint with three results
            repository.setPopular(videos(1L, 2L))
            repository.searchPages[1] =
                AppResult.Success(VideoPage(videos(10L, 11L, 12L), page = 1, totalResults = 3))
            val viewModel = viewModel()
            advanceUntilIdle()

            // When a query is applied and the debounce elapses
            viewModel.onQueryChange("nature")
            advanceUntilIdle()

            // Then the results replace the popular list and the state reports the current query
            val state = viewModel.uiState.value
            assertTrue("expected Content but was $state", state is CatalogUiState.Content)
            val content = state as CatalogUiState.Content
            assertEquals(listOf(10L, 11L, 12L), content.items.map { it.id })
            assertEquals("nature", content.query)
            assertEquals(1, repository.searchCallCount)
        }

    @Test
    fun `AC-03 clearing the query restores the popular catalog`() =
        runTest {
            // Given a catalog showing search results
            repository.setPopular(videos(1L, 2L))
            repository.setSearch(videos(10L))
            val viewModel = viewModel()
            advanceUntilIdle()
            viewModel.onQueryChange("nature")
            advanceUntilIdle()
            val searchesAfterQuery = repository.searchCallCount

            // When the query is cleared
            viewModel.onQueryChange("")
            advanceUntilIdle()

            // Then popular is requested again and no extra search was issued for the blank term
            val content = viewModel.uiState.value as CatalogUiState.Content
            assertEquals(listOf(1L, 2L), content.items.map { it.id })
            assertEquals("", content.query)
            assertEquals(searchesAfterQuery, repository.searchCallCount)
            assertTrue("popular should have been requested again", repository.popularCallCount >= 2)
        }

    @Test
    fun `AC-04 a whitespace only query never reaches the search endpoint`() =
        runTest {
            // Given the popular catalog
            repository.setPopular(videos(1L, 2L))
            val viewModel = viewModel()
            advanceUntilIdle()

            // When the user types only spaces
            viewModel.onQueryChange("   ")
            advanceUntilIdle()

            // Then no search request is issued at all — the live API answers a blank query with
            // 400 "No query param given", so the app must never send one
            assertEquals(0, repository.searchCallCount)
            val content = viewModel.uiState.value as CatalogUiState.Content
            assertEquals(listOf(1L, 2L), content.items.map { it.id })
        }

    @Test
    fun `AC-14 changing the query resets paging back to page one`() =
        runTest {
            // Given three pages of popular videos already accumulated
            repository.popularPages[1] = AppResult.Success(VideoPage(videos(1L, 2L), page = 1, totalResults = 100))
            repository.popularPages[2] = AppResult.Success(VideoPage(videos(3L, 4L), page = 2, totalResults = 100))
            repository.searchPages[1] = AppResult.Success(VideoPage(videos(10L), page = 1, totalResults = 1))
            val viewModel = viewModel()
            advanceUntilIdle()
            viewModel.onLoadMore()
            advanceUntilIdle()
            assertEquals(4, (viewModel.uiState.value as CatalogUiState.Content).items.size)

            // When a new search is applied
            viewModel.onQueryChange("nature")
            advanceUntilIdle()

            // Then the first search request is for page 1 and the accumulated items are discarded
            val firstSearch = repository.requests.first { it.endpoint == RecordedRequest.Endpoint.SEARCH }
            assertEquals(1, firstSearch.page)
            val content = viewModel.uiState.value as CatalogUiState.Content
            assertEquals(listOf(10L), content.items.map { it.id })
        }

    @Test
    fun `AC-12 an empty result set is an empty content state, not an error`() =
        runTest {
            // Given a search that returns nothing. Defensive: the live Pexels search never actually
            // returns an empty set, it falls back to a fuzzy result set.
            repository.setPopular(videos(1L))
            repository.searchPages[1] = AppResult.Success(VideoPage(emptyList(), page = 1, totalResults = 0))
            val viewModel = viewModel()
            advanceUntilIdle()

            // When the query is applied
            viewModel.onQueryChange("zzzzzzzz")
            advanceUntilIdle()

            // Then it is empty Content, not Error, and there is nothing more to page
            val state = viewModel.uiState.value
            assertTrue("expected Content but was $state", state is CatalogUiState.Content)
            val content = state as CatalogUiState.Content
            assertTrue(content.items.isEmpty())
            assertEquals(false, content.canLoadMore)
        }

    @Test
    fun `AC-02 every request carries the explicit page size`() =
        runTest {
            // Given the catalog and a search
            repository.setPopular(videos(1L))
            repository.setSearch(videos(10L))
            val viewModel = CatalogViewModel(repository = repository, debounceMillis = debounce, pageSize = 20)
            advanceUntilIdle()
            viewModel.onQueryChange("nature")
            advanceUntilIdle()

            // Then per_page is always sent: the live API defaults to 20 on popular but 15 on search,
            // so relying on the default would make the paging arithmetic drift between endpoints
            assertTrue(repository.requests.isNotEmpty())
            assertTrue(
                "every request must send per_page explicitly: ${repository.requests}",
                repository.requests.all { it.perPage == 20 },
            )
        }
}
