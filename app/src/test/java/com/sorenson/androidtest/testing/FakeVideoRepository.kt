package com.sorenson.androidtest.testing

import com.sorenson.androidtest.domain.model.Video
import com.sorenson.androidtest.domain.model.VideoPage
import com.sorenson.androidtest.domain.repository.VideoRepository
import com.sorenson.androidtest.domain.util.AppResult
import com.sorenson.androidtest.domain.util.VideoError
import kotlinx.coroutines.CompletableDeferred

/** One recorded call, so tests can assert on *which requests were issued*, not only on the state. */
data class RecordedRequest(
    val endpoint: Endpoint,
    val query: String?,
    val page: Int,
    val perPage: Int,
) {
    enum class Endpoint { POPULAR, SEARCH }
}

/**
 * Hand-written stand-in for the real repository.
 *
 * Preferred over a mocking framework: the fake is readable, it records what was asked of it, and it
 * can hold a call open with [suspendNextCalls] so the "still loading" window is observable instead
 * of instantaneous.
 *
 * Spec 002 added per-page scripting and a call log, because several of its criteria are about the
 * requests themselves — that only one is in flight at a time, that the `page` parameter drives
 * paging rather than the malformed `next_page`, and that a blank query never reaches search.
 */
class FakeVideoRepository : VideoRepository {
    /** Every request issued, in order. */
    val requests: MutableList<RecordedRequest> = mutableListOf()

    /** Per-page answers for `popular`, keyed by page number. */
    val popularPages: MutableMap<Int, AppResult<VideoPage>> = mutableMapOf()

    /** Per-page answers for `search`, keyed by page number. */
    val searchPages: MutableMap<Int, AppResult<VideoPage>> = mutableMapOf()

    /** Fallback when no page-specific answer is scripted. */
    var defaultPage: AppResult<VideoPage> = AppResult.Success(VideoPage(emptyList(), page = 1, totalResults = 0))

    /** What [video] answers. Reassign between calls to script a retry. */
    var videoResult: AppResult<Video> = AppResult.Failure(VideoError.NotFound)

    /** Every id passed to [video], in call order — used to prove a retry re-requests the same id. */
    val requestedVideoIds: MutableList<Long> = mutableListOf()

    val popularCallCount: Int get() = requests.count { it.endpoint == RecordedRequest.Endpoint.POPULAR }
    val searchCallCount: Int get() = requests.count { it.endpoint == RecordedRequest.Endpoint.SEARCH }
    val requestedPages: List<Int> get() = requests.map { it.page }

    private var gate: CompletableDeferred<Unit>? = null

    /** Holds every subsequent call open until [releaseCalls] is invoked. */
    fun suspendNextCalls() {
        gate = CompletableDeferred()
    }

    /** Lets the calls held by [suspendNextCalls] complete. */
    fun releaseCalls() {
        gate?.complete(Unit)
        gate = null
    }

    /** Convenience for the common case of a single page of popular videos. */
    fun setPopular(
        videos: List<Video>,
        totalResults: Int = videos.size,
    ) {
        popularPages[1] = AppResult.Success(VideoPage(videos, page = 1, totalResults = totalResults))
    }

    /** Convenience for a single page of search results. */
    fun setSearch(
        videos: List<Video>,
        totalResults: Int = videos.size,
    ) {
        searchPages[1] = AppResult.Success(VideoPage(videos, page = 1, totalResults = totalResults))
    }

    override suspend fun popularVideos(
        page: Int,
        perPage: Int,
    ): AppResult<VideoPage> {
        requests += RecordedRequest(RecordedRequest.Endpoint.POPULAR, query = null, page = page, perPage = perPage)
        gate?.await()
        return popularPages[page] ?: defaultPage
    }

    override suspend fun searchVideos(
        query: String,
        page: Int,
        perPage: Int,
    ): AppResult<VideoPage> {
        requests += RecordedRequest(RecordedRequest.Endpoint.SEARCH, query = query, page = page, perPage = perPage)
        gate?.await()
        return searchPages[page] ?: defaultPage
    }

    override suspend fun video(id: Long): AppResult<Video> {
        requestedVideoIds += id
        gate?.await()
        return videoResult
    }
}
