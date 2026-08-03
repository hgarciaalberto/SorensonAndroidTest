package com.sorenson.androidtest.ui.screens.detail

import app.cash.turbine.test
import com.sorenson.androidtest.domain.model.VideoQuality
import com.sorenson.androidtest.domain.usecase.SelectPlaybackFile
import com.sorenson.androidtest.domain.util.AppResult
import com.sorenson.androidtest.domain.util.VideoError
import com.sorenson.androidtest.testing.FakeVideoRepository
import com.sorenson.androidtest.testing.MainDispatcherRule
import com.sorenson.androidtest.testing.TestVideos
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The detail state machine.
 *
 * The screen re-fetches by id instead of receiving the video through navigation, which is what gives
 * it real `Loading` and `Error` states to test. The ViewModel's only contribution to playback is the
 * URL: ExoPlayer lives in the composable, so nothing here needs an Android runtime.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DetailViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeVideoRepository()
    private val selectPlaybackFile = SelectPlaybackFile()

    private fun viewModel(videoId: Int = TestVideos.EUCALYPTUS_ID): DetailViewModel =
        DetailViewModel(
            videoId = videoId,
            repository = repository,
            selectPlaybackFile = selectPlaybackFile,
        )

    @Test
    fun `AC-05 the detail emits Loading first while the request is in flight`() =
        runTest {
            // Given a detail request that has not answered yet
            repository.videoResult = AppResult.Success(TestVideos.video())
            repository.suspendNextCalls()
            val viewModel = viewModel()

            viewModel.uiState.test {
                // When the state is collected before the response arrives
                val first = awaitItem()
                runCurrent()

                // Then the first state is Loading and the request is genuinely in flight
                assertEquals(DetailUiState.Loading, first)
                assertEquals(listOf(TestVideos.EUCALYPTUS_ID), repository.requestedVideoIds)
                expectNoEvents()

                repository.releaseCalls()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `AC-06 the detail exposes author formatted duration and the source resolution`() =
        runTest {
            // Given the detail endpoint returns the captured video, 1080x1920 and 7 seconds long
            repository.videoResult =
                AppResult.Success(
                    TestVideos.video(width = 1080, height = 1920, durationSeconds = 7, authorName = "Cup of  Couple"),
                )
            val viewModel = viewModel()

            viewModel.uiState.test {
                // When the detail finishes loading
                assertEquals(DetailUiState.Loading, awaitItem())
                val state = awaitItem()

                // Then the metadata the screen renders is available, already formatted
                assertTrue("expected Content but was $state", state is DetailUiState.Content)
                val content = state as DetailUiState.Content
                assertEquals(TestVideos.EUCALYPTUS_ID, content.videoId)
                assertEquals("Cup of  Couple", content.authorName)
                assertEquals("0:07", content.formattedDuration)
                assertEquals("1080x1920", content.resolution)

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `AC-06 the displayed resolution is the source one and not that of the played file`() =
        runTest {
            // Given a 2160x4096 video whose best file under the hd cap is only 1080x2048
            val files = TestVideos.capturedMonkFiles()
            repository.videoResult =
                AppResult.Success(
                    TestVideos.video(id = TestVideos.MONK_ID, width = 2160, height = 4096, files = files),
                )
            val viewModel = viewModel(videoId = TestVideos.MONK_ID)

            viewModel.uiState.test {
                // When the detail finishes loading
                assertEquals(DetailUiState.Loading, awaitItem())
                val content = awaitItem() as DetailUiState.Content

                // Then the metadata reports the source resolution, untouched by the quality cap
                assertEquals("2160x4096", content.resolution)

                // And the stream actually selected is a different, smaller file
                val selected = files.first { it.id == 9686707 }
                assertEquals(selected.link, content.playbackUrl)
                assertNotEquals("${selected.width}x${selected.height}", content.resolution)

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `AC-07 the content exposes the playback url of the file the selector returns`() =
        runTest {
            // Given the five renditions the live API returns for video 6963395
            val files = TestVideos.capturedEucalyptusFiles()
            repository.videoResult = AppResult.Success(TestVideos.video(files = files))
            val viewModel = viewModel()

            viewModel.uiState.test {
                // When the detail finishes loading
                assertEquals(DetailUiState.Loading, awaitItem())
                val content = awaitItem() as DetailUiState.Content

                // Then the URL is the link of the file the selector picked — the hd 1080x1920 one,
                // not the hd 720x1280 one that a naive "first hd" rule would have chosen
                val expected = selectPlaybackFile(files)
                assertEquals(expected?.link, content.playbackUrl)
                assertEquals(files.first { it.id == 10253142 }.link, content.playbackUrl)
                assertTrue(content.playbackUrl.isNotBlank())

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `AC-08 a failing detail surfaces the typed error`() =
        runTest {
            // Given the detail endpoint fails for the requested id
            repository.videoResult = AppResult.Failure(VideoError.NotFound)
            val viewModel = viewModel()

            viewModel.uiState.test {
                // When the detail finishes loading
                assertEquals(DetailUiState.Loading, awaitItem())
                val state = awaitItem()

                // Then the state is Error and carries the domain error
                assertEquals(DetailUiState.Error(VideoError.NotFound), state)

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `AC-08 retry re-requests the same video id and recovers to Content`() =
        runTest {
            // Given a detail screen opened on video 6963395 whose first request failed
            repository.videoResult = AppResult.Failure(VideoError.Server(httpCode = 503))
            val viewModel = viewModel(videoId = TestVideos.EUCALYPTUS_ID)

            viewModel.uiState.test {
                assertEquals(DetailUiState.Loading, awaitItem())
                assertEquals(DetailUiState.Error(VideoError.Server(httpCode = 503)), awaitItem())

                // When the endpoint is healthy again and the retry action is invoked
                repository.videoResult = AppResult.Success(TestVideos.video())
                viewModel.retry()

                // Then the screen goes back through Loading and lands on Content
                assertEquals(DetailUiState.Loading, awaitItem())
                val state = awaitItem()
                assertTrue("expected Content but was $state", state is DetailUiState.Content)

                // And both requests asked for the very id the screen was opened with
                assertEquals(
                    listOf(TestVideos.EUCALYPTUS_ID, TestVideos.EUCALYPTUS_ID),
                    repository.requestedVideoIds,
                )

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `AC-10 a video with no playable file becomes an error state instead of a blank player`() =
        runTest {
            // Given a video the API returned with no renditions at all
            repository.videoResult = AppResult.Success(TestVideos.video(files = emptyList()))
            val viewModel = viewModel()

            viewModel.uiState.test {
                // When the detail finishes loading
                assertEquals(DetailUiState.Loading, awaitItem())
                val state = awaitItem()

                // Then the screen shows an error rather than binding a player to nothing. The spec
                // fixes the shape (Error carrying a VideoError) but not which variant, so only the
                // shape is asserted here.
                assertTrue("expected Error but was $state", state is DetailUiState.Error)

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `AC-10 a video whose files are all non mp4 becomes an error state`() =
        runTest {
            // Given renditions the player cannot open
            val files =
                listOf(
                    TestVideos.file(
                        id = 1,
                        quality = VideoQuality.HD,
                        width = 1920,
                        height = 1080,
                        fileType = "video/webm",
                    ),
                )
            repository.videoResult = AppResult.Success(TestVideos.video(files = files))
            val viewModel = viewModel()

            viewModel.uiState.test {
                // When the detail finishes loading
                assertEquals(DetailUiState.Loading, awaitItem())
                val state = awaitItem()

                // Then the same safe outcome: an error state, never a broken player surface
                assertTrue("expected Error but was $state", state is DetailUiState.Error)

                cancelAndIgnoreRemainingEvents()
            }
        }
}
