package com.sorenson.androidtest.data.repository

import com.sorenson.androidtest.data.remote.PexelsApi
import com.sorenson.androidtest.data.remote.PexelsErrorMapper
import com.sorenson.androidtest.data.remote.dto.PexelsPageDto
import com.sorenson.androidtest.data.remote.dto.VideoDto
import com.sorenson.androidtest.domain.util.AppResult
import com.sorenson.androidtest.domain.util.VideoError
import com.sorenson.androidtest.testing.Fixtures
import com.sorenson.androidtest.testing.TestVideos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.net.UnknownHostException

/**
 * The repository is the boundary where exceptions stop.
 *
 * `PexelsErrorMapper` is covered on its own and `PexelsApi` parsing is covered on its own, but the
 * glue that joins them is what the whole "no `Throwable` ever reaches the ui layer" claim of AC-11
 * actually rests on. Without this, reordering the `catch` blocks would silently swallow coroutine
 * cancellation and nothing would fail.
 */
class VideoRepositoryImplTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun repository(api: PexelsApi) = VideoRepositoryImpl(api = api, errorMapper = PexelsErrorMapper())

    /** Minimal hand-written stand-in; only the two methods under test are meaningful. */
    private class FakeApi(
        val onPopular: suspend () -> PexelsPageDto = { error("not stubbed") },
        val onSearch: suspend (String) -> PexelsPageDto = { error("not stubbed") },
        val onVideo: suspend (Long) -> VideoDto = { error("not stubbed") },
    ) : PexelsApi {
        override suspend fun popular(
            page: Int,
            perPage: Int,
        ): PexelsPageDto = onPopular()

        override suspend fun search(
            query: String,
            page: Int,
            perPage: Int,
        ): PexelsPageDto = onSearch(query)

        override suspend fun video(id: Long): VideoDto = onVideo(id)
    }

    @Test
    fun `a successful page is mapped to domain videos wrapped in Success`() =
        runTest {
            // Given the api returns the captured real page
            val page = json.decodeFromString<PexelsPageDto>(Fixtures.popularPage1)
            val repository = repository(FakeApi(onPopular = { page }))

            // When popular videos are requested
            val result = repository.popularVideos(page = 1, perPage = 20)

            // Then the dto never escapes: the caller receives domain models
            assertTrue("expected Success but was $result", result is AppResult.Success)
            val videoPage = (result as AppResult.Success).data
            assertEquals(2, videoPage.videos.size)
            assertEquals(8000, videoPage.totalResults)
            assertEquals(1, videoPage.page)
            assertEquals(TestVideos.EUCALYPTUS_ID, videoPage.videos[0].id)
            assertEquals("Cup of  Couple", videoPage.videos[0].author.name)
        }

    @Test
    fun `a transport failure becomes a Failure carrying a VideoError, not a thrown exception`() =
        runTest {
            // Given the api cannot reach the host
            val repository = repository(FakeApi(onPopular = { throw UnknownHostException("api.pexels.com") }))

            // When popular videos are requested
            val result = repository.popularVideos(page = 1, perPage = 20)

            // Then nothing is thrown and the failure arrives as data
            assertEquals(AppResult.Failure(VideoError.NoInternet), result)
        }

    @Test
    fun `a detail failure is mapped the same way`() =
        runTest {
            // Given the detail call fails
            val repository = repository(FakeApi(onVideo = { throw UnknownHostException("api.pexels.com") }))

            // When a video is requested
            val result = repository.video(TestVideos.EUCALYPTUS_ID)

            // Then the same typed failure is produced
            assertEquals(AppResult.Failure(VideoError.NoInternet), result)
        }

    @Test
    fun `the detail call requests the id it was given`() =
        runTest {
            // Given an api that records the id it was asked for
            val requested = mutableListOf<Long>()
            val detail = json.decodeFromString<VideoDto>(Fixtures.videoDetail)
            val repository =
                repository(
                    FakeApi(onVideo = { id ->
                        requested += id
                        detail
                    }),
                )

            // When a specific video is requested
            repository.video(TestVideos.EUCALYPTUS_ID)

            // Then that id reached the api unchanged
            assertEquals(listOf(TestVideos.EUCALYPTUS_ID), requested)
        }

    @Test
    fun `CancellationException is rethrown rather than swallowed into a Failure`() =
        runTest {
            // Given a call that is cancelled while in flight
            val repository = repository(FakeApi(onPopular = { throw CancellationException("screen left") }))

            // When popular videos are requested
            // Then cancellation propagates: catching it would leave coroutines running after their
            // scope died, and would report a normal navigation away as a user-facing error
            try {
                repository.popularVideos(page = 1, perPage = 20)
                fail("CancellationException must propagate, but the call returned normally")
            } catch (expected: CancellationException) {
                assertEquals("screen left", expected.message)
            }
        }

    @Test
    fun `a search page is mapped to domain videos wrapped in Success`() =
        runTest {
            // Given the search endpoint answering with the captured page shape
            val page = json.decodeFromString<PexelsPageDto>(Fixtures.popularPage1)
            var receivedQuery: String? = null
            val repository =
                repository(
                    FakeApi(onSearch = { query ->
                        receivedQuery = query
                        page
                    }),
                )

            // When a search is requested
            val result = repository.searchVideos(query = "nature", page = 1, perPage = 20)

            // Then the query reached the api and the dto never escapes to the caller
            assertEquals("nature", receivedQuery)
            assertTrue("expected Success but was $result", result is AppResult.Success)
            assertEquals(2, (result as AppResult.Success).data.videos.size)
        }

    @Test
    fun `a search failure is mapped to a typed error like any other call`() =
        runTest {
            // Given the search endpoint failing
            val repository = repository(FakeApi(onSearch = { throw UnknownHostException("api.pexels.com") }))

            // When a search is requested
            val result = repository.searchVideos(query = "nature", page = 1, perPage = 20)

            // Then the failure arrives as data, not as an exception
            assertEquals(AppResult.Failure(VideoError.NoInternet), result)
        }
}
