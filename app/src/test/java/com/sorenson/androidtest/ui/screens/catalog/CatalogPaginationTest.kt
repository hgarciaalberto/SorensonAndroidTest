package com.sorenson.androidtest.ui.screens.catalog

import com.sorenson.androidtest.domain.model.VideoPage
import com.sorenson.androidtest.domain.util.AppResult
import com.sorenson.androidtest.domain.util.VideoError
import com.sorenson.androidtest.testing.FakeVideoRepository
import com.sorenson.androidtest.testing.MainDispatcherRule
import com.sorenson.androidtest.testing.TestVideos
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Spec 002, AC-05 to AC-13: infinite scroll.
 *
 * The load-bearing case is AC-08. Probed against the live API, a search returned **19** items for
 * `per_page=20` on page 1 while `total_results` was 3057, and pages 2 and 3 returned a full 20. The
 * intuitive rule — "fewer items than requested means we are done" — would silently truncate the
 * whole feature to one page for such a query, and `popular` does not reproduce it, so it would look
 * correct in casual testing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CatalogPaginationTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeVideoRepository()

    private fun viewModel(pageSize: Int = 20) =
        CatalogViewModel(repository = repository, debounceMillis = 0L, pageSize = pageSize)

    private fun videos(range: IntRange) = range.map { TestVideos.video(id = it.toLong()) }

    private lateinit var currentViewModel: CatalogViewModel

    private fun viewModelState(): CatalogUiState.Content = currentViewModel.uiState.value as CatalogUiState.Content

    private fun startWith(
        page1: List<Int>,
        total: Int,
        pageSize: Int = 20,
    ): CatalogViewModel {
        repository.popularPages[1] =
            AppResult.Success(
                VideoPage(page1.map { TestVideos.video(id = it.toLong()) }, page = 1, totalResults = total),
            )
        currentViewModel = viewModel(pageSize)
        return currentViewModel
    }

    @Test
    fun `AC-05 reaching the end requests the next page and appends it`() =
        runTest {
            // Given page 1 with 20 items out of 8000
            val viewModel = startWith((1..20).toList(), total = 8000)
            advanceUntilIdle()
            repository.popularPages[2] =
                AppResult.Success(VideoPage(videos(21..40), page = 2, totalResults = 8000))

            // When more results are requested
            viewModel.onLoadMore()
            advanceUntilIdle()

            // Then page 2 was requested and appended after page 1, not prepended or replacing
            assertEquals(listOf(1, 2), repository.requestedPages)
            val items = viewModelState().items
            assertEquals(40, items.size)
            assertEquals((1L..40L).toList(), items.map { it.id })
        }

    @Test
    fun `AC-06 the next page is built from the page parameter, never from next_page`() =
        runTest {
            // Given a first page. The live API's next_page is malformed (duplicated /v1/v1/), so the
            // only safe way to paginate is to increment the page parameter.
            val viewModel = startWith((1..20).toList(), total = 8000)
            advanceUntilIdle()
            repository.popularPages[2] = AppResult.Success(VideoPage(videos(21..40), page = 2, totalResults = 8000))

            // When the next page is requested
            viewModel.onLoadMore()
            advanceUntilIdle()

            // Then it asked for page 2 with the same page size
            val second = repository.requests[1]
            assertEquals(2, second.page)
            assertEquals(20, second.perPage)
        }

    @Test
    fun `AC-07 paging stops once total_results has been reached`() =
        runTest {
            // Given a first page that already holds every result there is
            val viewModel = startWith((1..20).toList(), total = 20)
            advanceUntilIdle()

            // Then there is no more to load
            assertFalse(viewModelState().canLoadMore)

            // And asking anyway issues no further request
            viewModel.onLoadMore()
            advanceUntilIdle()
            assertEquals(1, repository.popularCallCount)
        }

    @Test
    fun `AC-08 a short page does NOT end pagination`() =
        runTest {
            // Given page 1 returning 19 items for a page size of 20, with 3057 total results —
            // exactly what the live search endpoint did
            val viewModel = startWith((1..19).toList(), total = 3057)
            advanceUntilIdle()

            // Then paging must continue: treating this as the end would truncate the whole feature
            assertTrue("a short page must not be treated as the end of the list", viewModelState().canLoadMore)

            // And requesting more really does ask for page 2
            repository.popularPages[2] = AppResult.Success(VideoPage(videos(20..39), page = 2, totalResults = 3057))
            viewModel.onLoadMore()
            advanceUntilIdle()
            assertEquals(listOf(1, 2), repository.requestedPages)
            assertEquals(39, viewModelState().items.size)
        }

    @Test
    fun `AC-08b a page with zero items ends pagination and keeps what is on screen`() =
        runTest {
            // Given a first page, then an empty second page
            val viewModel = startWith((1..20).toList(), total = 8000)
            advanceUntilIdle()
            repository.popularPages[2] = AppResult.Success(VideoPage(emptyList(), page = 2, totalResults = 8000))

            // When the empty page arrives
            viewModel.onLoadMore()
            advanceUntilIdle()

            // Then paging stops and the existing results are untouched
            assertFalse(viewModelState().canLoadMore)
            assertEquals(20, viewModelState().items.size)

            viewModel.onLoadMore()
            advanceUntilIdle()
            assertEquals(2, repository.popularCallCount)
        }

    @Test
    fun `AC-09 only one page request is in flight at a time`() =
        runTest {
            // Given a page-2 request that has not answered yet
            val viewModel = startWith((1..20).toList(), total = 8000)
            advanceUntilIdle()
            repository.popularPages[2] = AppResult.Success(VideoPage(videos(21..40), page = 2, totalResults = 8000))
            repository.suspendNextCalls()

            // When the end of the list is reached three times before it answers
            viewModel.onLoadMore()
            runCurrent()
            viewModel.onLoadMore()
            viewModel.onLoadMore()
            runCurrent()

            // Then exactly one page-2 request was issued, and the state says it is loading
            assertEquals(listOf(1, 2), repository.requestedPages)
            assertTrue(viewModelState().isLoadingMore)

            repository.releaseCalls()
            advanceUntilIdle()
            assertFalse(viewModelState().isLoadingMore)
        }

    @Test
    fun `AC-10 a failing page keeps the existing results and is not a full-screen error`() =
        runTest {
            // Given 20 items on screen and a page 2 that times out
            val viewModel = startWith((1..20).toList(), total = 8000)
            advanceUntilIdle()
            repository.popularPages[2] = AppResult.Failure(VideoError.Timeout)

            // When the next page fails
            viewModel.onLoadMore()
            advanceUntilIdle()

            // Then the screen still shows Content with its 20 items, and the failure is inline
            val state = currentViewModel.uiState.value
            assertTrue("a failing page must not blow away the list: $state", state is CatalogUiState.Content)
            val content = state as CatalogUiState.Content
            assertEquals(20, content.items.size)
            assertEquals(VideoError.Timeout, content.pageError)
            assertFalse(content.isLoadingMore)
        }

    @Test
    fun `AC-11 retrying a failed page clears the inline error and appends`() =
        runTest {
            // Given a failed page 2
            val viewModel = startWith((1..20).toList(), total = 8000)
            advanceUntilIdle()
            repository.popularPages[2] = AppResult.Failure(VideoError.Timeout)
            viewModel.onLoadMore()
            advanceUntilIdle()
            assertEquals(VideoError.Timeout, viewModelState().pageError)

            // When the endpoint recovers and the page retry is invoked
            repository.popularPages[2] = AppResult.Success(VideoPage(videos(21..40), page = 2, totalResults = 8000))
            viewModel.retryPage()
            advanceUntilIdle()

            // Then the inline error clears and the page is appended
            val content = viewModelState()
            assertNull(content.pageError)
            assertEquals(40, content.items.size)
        }

    @Test
    fun `AC-13 a video repeated across pages appears only once`() =
        runTest {
            // Given page 2 that repeats an id from page 1 — duplicate keys crash a LazyColumn
            val viewModel = startWith(listOf(1, 2, 3), total = 8000)
            advanceUntilIdle()
            repository.popularPages[2] =
                AppResult.Success(
                    VideoPage(listOf(3L, 4L, 5L).map { TestVideos.video(id = it) }, page = 2, totalResults = 8000),
                )

            // When both pages are loaded
            viewModel.onLoadMore()
            advanceUntilIdle()

            // Then the repeated video appears once, keeping its first position
            val ids = viewModelState().items.map { it.id }
            assertEquals(listOf(1L, 2L, 3L, 4L, 5L), ids)
            assertEquals(ids.size, ids.toSet().size)
        }

    @Test
    fun `AC-10 a failing FIRST page is still a full-screen error`() =
        runTest {
            // Given the very first page fails, so there is nothing on screen to preserve
            repository.popularPages[1] = AppResult.Failure(VideoError.NoInternet)
            currentViewModel = viewModel()
            advanceUntilIdle()

            // Then the full-screen error is correct here, unlike the paging case
            val state = currentViewModel.uiState.value
            assertEquals(CatalogUiState.Error(VideoError.NoInternet), state)
        }
}
