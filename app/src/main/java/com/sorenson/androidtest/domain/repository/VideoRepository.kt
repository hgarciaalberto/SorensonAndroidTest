package com.sorenson.androidtest.domain.repository

import com.sorenson.androidtest.domain.model.Video
import com.sorenson.androidtest.domain.model.VideoPage
import com.sorenson.androidtest.domain.util.AppResult

/**
 * Read access to the video catalog.
 *
 * Declared in `domain` and implemented in `data`, so the ViewModels depend on this interface and can
 * be constructed in a plain JVM test with a hand-written fake. Every method returns [AppResult]:
 * failures arrive as data, never as exceptions.
 *
 * `perPage` is always explicit. The live API defaults differ per endpoint — 20 on `popular` but 15
 * on `search` — so relying on the default would make the paging arithmetic drift depending on which
 * endpoint happened to be in use.
 */
interface VideoRepository {
    /** A page of popular videos. */
    suspend fun popularVideos(
        page: Int,
        perPage: Int,
    ): AppResult<VideoPage>

    /** A page of search results for [query]. Never called with a blank query. */
    suspend fun searchVideos(
        query: String,
        page: Int,
        perPage: Int,
    ): AppResult<VideoPage>

    /** A single video, re-fetched by id so the detail screen owns its own loading and error states. */
    suspend fun video(id: Long): AppResult<Video>
}
