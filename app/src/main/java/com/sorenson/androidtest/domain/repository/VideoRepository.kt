package com.sorenson.androidtest.domain.repository

import com.sorenson.androidtest.domain.model.Video
import com.sorenson.androidtest.domain.util.AppResult

/**
 * Read access to the video catalog.
 *
 * Declared in `domain` and implemented in `data`, so the ViewModels depend on this interface and can
 * be constructed in a plain JVM test with a hand-written fake. Every method returns [AppResult]:
 * failures arrive as data, never as exceptions.
 *
 * Pagination is deliberately absent — spec 001 loads the first page only; spec 002 owns paging.
 */
interface VideoRepository {
    /** Popular videos, first page. */
    suspend fun popularVideos(): AppResult<List<Video>>

    /** A single video, re-fetched by id so the detail screen owns its own loading and error states. */
    suspend fun video(id: Int): AppResult<Video>
}
