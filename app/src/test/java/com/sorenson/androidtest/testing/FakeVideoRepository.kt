package com.sorenson.androidtest.testing

import com.sorenson.androidtest.domain.model.Video
import com.sorenson.androidtest.domain.repository.VideoRepository
import com.sorenson.androidtest.domain.util.AppResult
import com.sorenson.androidtest.domain.util.VideoError
import kotlinx.coroutines.CompletableDeferred

/**
 * Hand-written stand-in for the real repository.
 *
 * Preferred over a mocking framework: the fake is readable, it records what was asked of it, and it
 * can hold a call open with [suspendNextCalls] so the "still loading" window of AC-01 and AC-05 is
 * observable instead of instantaneous.
 */
class FakeVideoRepository : VideoRepository {
    /** What [popularVideos] answers. Reassign between calls to script a retry. */
    var popularResult: AppResult<List<Video>> = AppResult.Success(emptyList())

    /** What [video] answers. Reassign between calls to script a retry. */
    var videoResult: AppResult<Video> = AppResult.Failure(VideoError.NotFound)

    /** Every id passed to [video], in call order — used to prove a retry re-requests the same id. */
    val requestedVideoIds: MutableList<Int> = mutableListOf()

    var popularCallCount: Int = 0
        private set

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

    override suspend fun popularVideos(): AppResult<List<Video>> {
        popularCallCount++
        gate?.await()
        return popularResult
    }

    override suspend fun video(id: Int): AppResult<Video> {
        requestedVideoIds += id
        gate?.await()
        return videoResult
    }
}
