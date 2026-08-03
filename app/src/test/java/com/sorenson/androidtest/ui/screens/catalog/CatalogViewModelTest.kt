package com.sorenson.androidtest.ui.screens.catalog

import app.cash.turbine.test
import com.sorenson.androidtest.domain.util.AppResult
import com.sorenson.androidtest.domain.util.VideoError
import com.sorenson.androidtest.testing.FakeVideoRepository
import com.sorenson.androidtest.testing.MainDispatcherRule
import com.sorenson.androidtest.testing.TestVideos
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The catalog state machine, driven by a hand-written fake repository.
 *
 * No Koin, no Robolectric and no `Context`: the ViewModel only depends on the `domain` repository
 * interface, which is exactly what keeps it a plain JVM test target.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CatalogViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeVideoRepository()

    @Test
    fun `AC-01 the catalog emits Loading first while the popular videos request is in flight`() =
        runTest {
            // Given a popular-videos request that has not answered yet
            repository.setPopular(listOf(TestVideos.video()))
            repository.suspendNextCalls()
            val viewModel = CatalogViewModel(repository = repository, debounceMillis = 0L)

            viewModel.uiState.test {
                // When the state is collected before the response arrives
                val first = awaitItem()
                runCurrent()

                // Then the first state is Loading, the request is genuinely in flight, and that
                // state carries neither list content nor an error action
                assertEquals(CatalogUiState.Loading, first)
                assertTrue(first !is CatalogUiState.Content)
                assertTrue(first !is CatalogUiState.Error)
                assertEquals(1, repository.popularCallCount)
                expectNoEvents()

                repository.releaseCalls()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `AC-02 the catalog exposes one item per video with thumbnail author and formatted duration`() =
        runTest {
            // Given a page of two videos of different lengths
            val videos =
                listOf(
                    TestVideos.video(id = TestVideos.EUCALYPTUS_ID, durationSeconds = 7, authorName = "Cup of  Couple"),
                    TestVideos.video(id = TestVideos.MONK_ID, durationSeconds = 95, authorName = "cottonbro studio"),
                )
            repository.setPopular(videos)
            val viewModel = CatalogViewModel(repository = repository, debounceMillis = 0L)

            viewModel.uiState.test {
                // When the catalog finishes loading
                assertEquals(CatalogUiState.Loading, awaitItem())
                val state = awaitItem()

                // Then there is exactly one item per video, each carrying what the row renders
                assertTrue("expected Content but was $state", state is CatalogUiState.Content)
                val items = (state as CatalogUiState.Content).items
                assertEquals(videos.size, items.size)

                assertEquals(TestVideos.EUCALYPTUS_ID, items[0].id)
                assertEquals(videos[0].thumbnailUrl, items[0].thumbnailUrl)
                assertTrue(items[0].thumbnailUrl.isNotBlank())
                assertEquals("Cup of  Couple", items[0].authorName)
                assertEquals("0:07", items[0].formattedDuration)

                assertEquals(TestVideos.MONK_ID, items[1].id)
                assertEquals("cottonbro studio", items[1].authorName)
                assertEquals("1:35", items[1].formattedDuration)

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `AC-02 an empty page produces empty content rather than an error`() =
        runTest {
            // Given the endpoint answers with no videos
            repository.setPopular(emptyList())
            val viewModel = CatalogViewModel(repository = repository, debounceMillis = 0L)

            viewModel.uiState.test {
                // When the catalog finishes loading
                assertEquals(CatalogUiState.Loading, awaitItem())
                val state = awaitItem()

                // Then an empty list is a successful outcome, not a failure
                assertEquals(CatalogUiState.Content(emptyList()), state)

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `AC-03 a failing catalog surfaces the typed error`() =
        runTest {
            // Given the popular-videos endpoint fails
            repository.popularPages[1] = AppResult.Failure(VideoError.Timeout)
            val viewModel = CatalogViewModel(repository = repository, debounceMillis = 0L)

            viewModel.uiState.test {
                // When the catalog finishes loading
                assertEquals(CatalogUiState.Loading, awaitItem())
                val state = awaitItem()

                // Then the state is Error and it carries the domain error, not an exception
                assertEquals(CatalogUiState.Error(VideoError.Timeout), state)

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `AC-03 retry moves the catalog from Error through Loading to Content`() =
        runTest {
            // Given a catalog that failed
            repository.popularPages[1] = AppResult.Failure(VideoError.NoInternet)
            val viewModel = CatalogViewModel(repository = repository, debounceMillis = 0L)

            viewModel.uiState.test {
                assertEquals(CatalogUiState.Loading, awaitItem())
                assertEquals(CatalogUiState.Error(VideoError.NoInternet), awaitItem())

                // When the endpoint is healthy again and the retry action is invoked
                repository.setPopular(listOf(TestVideos.video(durationSeconds = 7)))
                viewModel.retry()

                // Then the screen goes back through Loading and lands on Content, so the error
                // state is no longer present
                assertEquals(CatalogUiState.Loading, awaitItem())
                val state = awaitItem()
                assertTrue("expected Content but was $state", state is CatalogUiState.Content)
                assertEquals(1, (state as CatalogUiState.Content).items.size)

                // And the endpoint really was called a second time
                assertEquals(2, repository.popularCallCount)

                cancelAndIgnoreRemainingEvents()
            }
        }
}
