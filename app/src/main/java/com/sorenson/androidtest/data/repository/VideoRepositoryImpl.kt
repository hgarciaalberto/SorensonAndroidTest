package com.sorenson.androidtest.data.repository

import com.sorenson.androidtest.data.remote.PexelsApi
import com.sorenson.androidtest.data.remote.PexelsErrorMapper
import com.sorenson.androidtest.data.remote.dto.PexelsPageDto
import com.sorenson.androidtest.data.remote.mapper.toDomain
import com.sorenson.androidtest.domain.model.Video
import com.sorenson.androidtest.domain.model.VideoPage
import com.sorenson.androidtest.domain.repository.VideoRepository
import com.sorenson.androidtest.domain.util.AppResult
import kotlinx.coroutines.CancellationException

/**
 * Network-backed implementation of [VideoRepository].
 *
 * This is the boundary where exceptions stop: every call is wrapped and any failure is translated
 * into a [com.sorenson.androidtest.domain.util.VideoError] by [errorMapper], so no layer above this
 * one ever sees a `Throwable` or needs a `catch`.
 */
class VideoRepositoryImpl(
    private val api: PexelsApi,
    private val errorMapper: PexelsErrorMapper,
) : VideoRepository {
    override suspend fun popularVideos(
        page: Int,
        perPage: Int,
    ): AppResult<VideoPage> = request { api.popular(page = page, perPage = perPage).toDomainPage() }

    override suspend fun searchVideos(
        query: String,
        page: Int,
        perPage: Int,
    ): AppResult<VideoPage> = request { api.search(query = query, page = page, perPage = perPage).toDomainPage() }

    /**
     * `nextPage` is read and discarded on purpose: the live API returns it malformed, with a
     * duplicated `/v1/v1/` segment, on both endpoints. Paging is driven by the `page` parameter.
     */
    private fun PexelsPageDto.toDomainPage(): VideoPage =
        VideoPage(
            videos = videos.map { it.toDomain() },
            page = page,
            totalResults = totalResults,
        )

    override suspend fun video(id: Long): AppResult<Video> = request { api.video(id).toDomain() }

    private inline fun <T> request(block: () -> T): AppResult<T> =
        try {
            AppResult.Success(block())
        } catch (cancellation: CancellationException) {
            // Never swallowed: cancelling a screen must cancel its request, not surface as an error.
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Failure(errorMapper.map(throwable))
        }
}
